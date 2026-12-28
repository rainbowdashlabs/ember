/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.service.AuthService;
import dev.chojo.ember.feature.account.service.SetupMail;
import dev.chojo.ember.feature.accountlink.entity.LinkAnswer;
import dev.chojo.ember.feature.accountlink.entity.LinkOrigin;
import dev.chojo.ember.feature.accountlink.repository.AccountLinkRepository;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.members.entity.ProfileAuthor;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.InviteCandidateRepository;
import dev.chojo.ember.feature.members.service.MemberImportRows.RowAction;
import dev.chojo.ember.feature.members.service.MemberImportRows.RowChoice;
import dev.chojo.ember.feature.members.service.MemberImportRows.RowState;
import dev.chojo.ember.feature.members.service.MemberImportService.ColumnMapping;
import dev.chojo.ember.feature.members.service.MemberImportService.ImportResult;
import dev.chojo.ember.feature.members.service.MemberImportService.MemberPreview;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.WrittenDay;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

/**
 * Reading a list in over the people a station already has.
 *
 * <p>Accounts cannot be merged, so the one thing an import must never do on its own is take somebody already here
 * for somebody new. Every row is matched in the preview and decided there; a row that may be somebody here waits for
 * a choice, and the import does what was chosen and nothing else.
 */
class MemberImportUpdateTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();
    private static final List<ColumnMapping> NAME_AND_MAIL =
            List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Mail", "email"));

    private static MemberImportService service;
    private static Station station;

    @BeforeAll
    static void setup() {
        service = new MemberImportService(
                accountRepo,
                stationMemberRepo,
                memberGroupRepo,
                newGroupMemberships(),
                profileFieldRepo,
                TestAccountLinks.inviteService(
                        accountRepo, stationRepo, stationMemberRepo, newGroupMemberships(), mock(AuthService.class)),
                new AccountLinkRepository(),
                profileFieldService,
                new InviteCandidateService(
                        new InviteCandidateRepository(), new InviteCandidateRateLimiter(Clock.systemUTC())),
                new DomainEventBus(Set.of()));
        station = stationRepo.create("ImportUpdateStation");
    }

    @AfterEach
    void clean() {
        for (var member : stationMemberRepo.findByStation(station.id(), true)) {
            var account = member.accountId();
            stationMemberRepo.delete(member.id());
            if (account != null) accountRepo.delete(account);
        }
        for (var group : memberGroupRepo.findByStation(station.id())) memberGroupRepo.delete(group.id());
    }

    private static ColumnMapping map(String column, String target) {
        return new ColumnMapping(column, target, 0, " ", Map.of(), "", 0);
    }

    private static MemberImportService.ImportOptions options(List<RowChoice> choices, boolean overwrite) {
        return new MemberImportService.ImportOptions(
                choices, overwrite, SetupMail.LATER, ProfileAuthor.unknown(), ProfileWriter.station(true, Set.of()));
    }

    private static List<MemberPreview> preview(String csv, List<ColumnMapping> mappings) {
        return service.preview(station.id(), csv, ";", WrittenDay.Format.AUTO, mappings, List.of(), null)
                .members();
    }

    private static ImportResult importRows(
            String csv, List<ColumnMapping> mappings, List<RowChoice> choices, boolean overwrite) {
        return service.importMembers(
                station.id(), csv, ";", WrittenDay.Format.AUTO, mappings, List.of(), options(choices, overwrite));
    }

    private static StationMember member(String first, String last, String email) {
        var account = accountRepo.create(email, first, last);
        var member = stationMemberRepo.create(station.id(), account.id());
        stationMemberRepo.setUserType(member.id(), StationUserType.MEMBER);
        return member;
    }

    private static int field(String name) {
        var created = profileFieldRepo.create(
                station.id(),
                name + " " + NAMES.incrementAndGet(),
                FieldType.TEXT,
                ProfileFieldConfig.empty(),
                false,
                false,
                null);
        profileFieldRepo.assignToRole(created.id(), ProfileFieldScope.MEMBER, 99, null, null, null);
        return created.id();
    }

    private static void answer(int memberId, int fieldId, String text) {
        profileFieldRepo.setValue(
                memberId, fieldId, Json.MAPPER.getNodeFactory().stringNode(text));
    }

    private static @Nullable String stored(int memberId, int fieldId) {
        return profileFieldRepo.findValues(memberId).stream()
                .filter(value -> value.fieldId() == fieldId)
                .map(value -> value.value())
                .findFirst()
                .orElse(null);
    }

    private static int count() {
        return stationMemberRepo.findByStation(station.id(), true).size();
    }

    private static String refusalCode(Runnable call) {
        return assertThrows(RefusalResponse.class, call::run).refusal().code();
    }

    /** The same name with another address may be the same person, and is neither created nor updated unasked. */
    @Test
    void theSameNameWithAnotherAddressWaitsForAChoice() {
        var max = member("Max", "Müller", "max@one.example");
        String csv = "Vorname;Name;Mail\nMax;Müller;max@two.example\n";

        var row = preview(csv, NAME_AND_MAIL).getFirst().match();
        assertEquals(RowState.MAYBE_SAME, row.state());
        assertNull(row.action(), "no default for a row that may be somebody here");
        assertEquals(max.uid(), row.candidates().getFirst().uid());
        assertEquals("max@one.example", row.candidates().getFirst().email());

        assertEquals("M-288", refusalCode(() -> importRows(csv, NAME_AND_MAIL, List.of(), false)));
        assertEquals(1, count(), "a refused import writes nothing");
    }

    /** A deliberate choice to create is followed, and a choice to update leaves the member's address as it was. */
    @Test
    void aChoiceDecidesTheRowAndAnUpdateLeavesTheAddressAlone() {
        var max = member("Max", "Müller", "max@one.example");
        String csv = "Vorname;Name;Mail\nMax;Müller;max@two.example\n";

        var updated = importRows(csv, NAME_AND_MAIL, List.of(new RowChoice(0, RowAction.UPDATE, null)), false);
        assertEquals(1, updated.membersUpdated());
        assertEquals(0, updated.membersCreated());
        assertEquals(
                "max@one.example",
                accountRepo.findById(max.accountId()).orElseThrow().email());

        var created = importRows(csv, NAME_AND_MAIL, List.of(new RowChoice(0, RowAction.CREATE, null)), false);
        assertEquals(1, created.membersCreated());
        assertEquals(2, count());
    }

    /** A row without an address waits as well where the member here has one: either may be missing it. */
    @Test
    void aRowWithoutAnAddressWaitsWhereTheMemberHasOne() {
        member("Max", "Müller", "max@one.example");

        var row = preview("Vorname;Name;Mail\nMax;Müller;\n", NAME_AND_MAIL)
                .getFirst()
                .match();

        assertEquals(RowState.MAYBE_SAME, row.state());
        assertNull(row.action());
    }

    /** Neither side holding an address, the whole name is the member, and the row updates them by default. */
    @Test
    void theWholeNameWithoutAnyAddressIsTheMember() {
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));
        service.importMembers(
                station.id(),
                "Vorname;Name\nLena;Fischer\n",
                ";",
                WrittenDay.Format.AUTO,
                mappings,
                List.of(),
                options(List.of(), false));

        var row = preview("Vorname;Name\nLena;Fischer\n", mappings).getFirst().match();
        assertEquals(RowState.PRESENT, row.state());
        assertEquals(RowAction.UPDATE, row.action());

        var again = importRows("Vorname;Name\n lena ; FISCHER \n", mappings, List.of(), false);
        assertEquals(0, again.membersCreated());
        assertEquals(1, again.membersUpdated());
        assertEquals(1, count());
    }

    /** An update fills what is empty unless told to overwrite, and records the change in the member's history. */
    @Test
    void anUpdateFillsTheEmptyAndOverwritesOnlyWhenAskedTo() {
        int shoe = field("Schuhgröße");
        int shirt = field("Shirt");
        var max = member("Max", "Müller", "max@one.example");
        answer(max.id(), shoe, "42");
        var mappings = List.of(
                map("Mail", "email"),
                map("Vorname", "firstName"),
                map("Name", "lastName"),
                map("Schuh", "field:" + shoe),
                map("Shirt", "field:" + shirt));
        String csv = "Vorname;Name;Mail;Schuh;Shirt\nMax;Müller;max@one.example;44;L\n";

        var row = preview(csv, mappings).getFirst().match();
        assertEquals(RowState.PRESENT, row.state());
        assertTrue(row.byAddress());
        assertEquals("42", row.candidates().getFirst().answers().get(String.valueOf(shoe)));

        var filled = importRows(csv, mappings, List.of(), false);
        assertEquals(1, filled.membersUpdated());
        assertEquals("\"42\"", stored(max.id(), shoe), "an answer the member has is kept");
        assertEquals("\"L\"", stored(max.id(), shirt), "an empty one is filled");

        importRows(csv, mappings, List.of(), true);
        assertEquals("\"44\"", stored(max.id(), shoe), "and replaced when the import overwrites");
        assertFalse(profileFieldChangeRepo.findByMember(max.id()).isEmpty(), "the change history holds it");
    }

    /** A group is added to a member the row updates, the join date only filled or overwritten, contacts linked once. */
    @Test
    void anUpdateAddsTheGroupAndLinksAContactOnce() {
        var max = member("Max", "Müller", "max@one.example");
        stationMemberRepo.setJoinDate(max.id(), LocalDate.of(2015, 1, 1));
        var mappings = List.of(
                map("Mail", "email"),
                map("Vorname", "firstName"),
                map("Name", "lastName"),
                map("Gruppe", "group"),
                map("Seit", "joinDate"),
                map("Eltern", "manager:0:firstName"),
                map("Eltern Name", "manager:0:lastName"));
        String csv = "Vorname;Name;Mail;Gruppe;Seit;Eltern;Eltern Name\n"
                + "Max;Müller;max@one.example;Jugend;01.02.2020;Petra;Müller\n";

        var first = importRows(csv, mappings, List.of(), false);
        var second = importRows(csv, mappings, List.of(), false);

        assertEquals(1, first.groupsAssigned());
        assertEquals(0, second.groupsAssigned(), "a group the member is in is not counted again");
        assertEquals(1, first.managersLinked());
        assertEquals(0, second.managersLinked(), "a contact already linked is not linked again");
        assertEquals(1, stationMemberRepo.findManagers(max.id()).size());
        assertEquals(
                LocalDate.of(2015, 1, 1),
                stationMemberRepo.findById(max.id()).orElseThrow().joinDate(),
                "a join date the member has is kept unless the import overwrites");

        importRows(csv, mappings, List.of(), true);
        assertEquals(
                LocalDate.of(2020, 2, 1),
                stationMemberRepo.findById(max.id()).orElseThrow().joinDate());
    }

    /**
     * A former member is not brought back by a list; updating them writes their answers and nothing else, neither a
     * group nor a join date nor guardians.
     */
    @Test
    void aFormerMemberIsSkippedUnlessUpdatedAndStaysFormer() {
        int shoe = field("Schuhgröße");
        var max = member("Max", "Müller", "max@one.example");
        stationMemberRepo.setFormer(max.id(), true);
        var joined = stationMemberRepo.findById(max.id()).orElseThrow().joinDate();
        var mappings = List.of(
                map("Mail", "email"),
                map("Name", "lastName"),
                map("Vorname", "firstName"),
                map("Schuh", "field:" + shoe),
                map("Gruppe", "group"),
                map("Seit", "joinDate"),
                map("Eltern", "manager:0:firstName"),
                map("Eltern Name", "manager:0:lastName"));
        String csv = "Vorname;Name;Mail;Schuh;Gruppe;Seit;Eltern;Eltern Name\n"
                + "Max;Müller;max@one.example;44;Jugend;01.02.2020;Petra;Müller\n";

        var row = preview(csv, mappings).getFirst().match();
        assertEquals(RowState.FORMER, row.state());
        assertEquals(RowAction.SKIP, row.action());
        assertFalse(row.actions().contains(RowAction.CREATE), "the address is theirs");

        assertEquals(1, importRows(csv, mappings, List.of(), false).rowsSkipped());
        importRows(csv, mappings, List.of(new RowChoice(0, RowAction.UPDATE, null)), false);

        var after = stationMemberRepo.findById(max.id()).orElseThrow();
        assertEquals("\"44\"", stored(max.id(), shoe));
        assertTrue(after.former());
        assertEquals(joined, after.joinDate());
        assertTrue(memberGroupRepo.findByStation(station.id()).stream()
                .noneMatch(group ->
                        memberGroupRepo.findMembers(group.id()).stream().anyMatch(member -> member.id() == max.id())));
        assertTrue(stationMemberRepo.findManagers(max.id()).isEmpty());
        assertEquals(1, count(), "no guardian was created");
    }

    /** A member of another station cannot be named for a row, and nothing is written on either side. */
    @Test
    void aMemberOfAnotherStationCannotBeNamed() {
        int shoe = field("Schuhgröße");
        var elsewhere = stationRepo.create("ImportUpdateForeign");
        var account = accountRepo.create("foreign@other.example", "Fremd", "Person");
        var foreign = stationMemberRepo.create(elsewhere.id(), account.id());
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Schuh", "field:" + shoe));
        try {
            assertEquals(
                    "M-289",
                    refusalCode(() -> importRows(
                            "Vorname;Name;Schuh\nFremd;Person;44\n",
                            mappings,
                            List.of(new RowChoice(0, RowAction.UPDATE, foreign.uid())),
                            false)));
            assertNull(stored(foreign.id(), shoe));
            assertEquals(0, count());
        } finally {
            stationMemberRepo.delete(foreign.id());
            stationRepo.delete(elsewhere.id());
            accountRepo.delete(account.id());
        }
    }

    /** Two choices for one row are refused rather than one quietly winning. */
    @Test
    void twoChoicesForOneRowAreRefused() {
        assertEquals(
                "M-289",
                refusalCode(() -> importRows(
                        "Vorname;Name;Mail\nLena;Fischer;\n",
                        NAME_AND_MAIL,
                        List.of(new RowChoice(0, RowAction.CREATE, null), new RowChoice(0, RowAction.SKIP, null)),
                        false)));
        assertEquals(0, count());
    }

    /** The team import updates the people it finds too, and links no contacts for adults, neither new nor found. */
    @Test
    void theTeamImportUpdatesAndLinksNoContacts() {
        int shoe = field("Schuhgröße");
        var max = member("Max", "Müller", "max@one.example");
        var mappings = List.of(
                map("Mail", "email"),
                map("Vorname", "firstName"),
                map("Name", "lastName"),
                map("Schuh", "field:" + shoe),
                map("Kontakt", "manager:0:firstName"),
                map("Kontakt Name", "manager:0:lastName"));
        String csv = "Vorname;Name;Mail;Schuh;Kontakt;Kontakt Name\n"
                + "Max;Müller;max@one.example;44;Petra;Müller\n"
                + "Lena;Fischer;;40;Olaf;Fischer\n";

        var result = service.importTeamMembers(
                station.id(), csv, ";", WrittenDay.Format.AUTO, mappings, List.of(), options(List.of(), false));

        assertEquals(1, result.membersUpdated());
        assertEquals(1, result.membersCreated());
        assertEquals("\"44\"", stored(max.id(), shoe));
        assertEquals(2, count(), "no contact was created for either");
        assertTrue(stationMemberRepo.findManagers(max.id()).isEmpty());
    }

    /** A loose match offers its members to choose from, and updating it needs one of them named. */
    @Test
    void aLooseMatchOffersItsMembersAndUpdatesTheOneChosen() {
        int shoe = field("Schuhgröße");
        var hans = member("Hans", "Müller", "hans@one.example");
        var jo = member("Johannes", "Müller", "jo@one.example");
        var mappings = List.of(map("Name", "lastName"), map("Schuh", "field:" + shoe));
        String csv = "Name;Schuh\nMüller;44\n";

        var row = preview(csv, mappings).getFirst().match();
        assertEquals(RowState.POSSIBLE, row.state());
        assertNull(row.action());
        assertEquals(2, row.candidates().size());

        assertEquals(
                "M-289",
                refusalCode(() -> importRows(csv, mappings, List.of(new RowChoice(0, RowAction.UPDATE, null)), false)));
        importRows(csv, mappings, List.of(new RowChoice(0, RowAction.UPDATE, jo.uid())), false);

        assertEquals("\"44\"", stored(jo.id(), shoe));
        assertNull(stored(hans.id(), shoe));
    }

    /** A row its address ties to a member updates that member and no other, and cannot create a second one. */
    @Test
    void aRowTiedByItsAddressUpdatesOnlyThatMember() {
        member("Max", "Müller", "max@one.example");
        var other = member("Erika", "Muster", "erika@one.example");
        String csv = "Vorname;Name;Mail\nMaximilian;Müller;max@one.example\n";

        assertEquals(
                "M-289",
                refusalCode(() -> importRows(
                        csv, NAME_AND_MAIL, List.of(new RowChoice(0, RowAction.UPDATE, other.uid())), false)));
        assertEquals(
                "M-289",
                refusalCode(() ->
                        importRows(csv, NAME_AND_MAIL, List.of(new RowChoice(0, RowAction.CREATE, null)), false)));
    }

    /** Two rows on one member are both held back, and choosing to update with both is refused. */
    @Test
    void twoRowsOnOneMemberAreHeldBack() {
        var max = member("Max", "Müller", "max@one.example");
        String csv = "Vorname;Name;Mail\nMax;Müller;max@one.example\nM.;Müller;max@one.example\n";

        var rows = preview(csv, NAME_AND_MAIL);
        assertNull(rows.get(0).match().action());
        assertEquals(List.of(1), rows.get(0).match().sameMemberRows());
        assertEquals(List.of(0), rows.get(1).match().sameMemberRows());

        assertEquals("M-288", refusalCode(() -> importRows(csv, NAME_AND_MAIL, List.of(), false)));
        assertEquals(
                "M-290",
                refusalCode(() -> importRows(
                        csv,
                        NAME_AND_MAIL,
                        List.of(
                                new RowChoice(0, RowAction.UPDATE, null),
                                new RowChoice(1, RowAction.UPDATE, max.uid())),
                        false)));

        var one = importRows(
                csv,
                NAME_AND_MAIL,
                List.of(new RowChoice(1, RowAction.SKIP, null), new RowChoice(0, RowAction.UPDATE, null)),
                false);
        assertEquals(1, one.membersUpdated());
        assertEquals(1, one.rowsSkipped());
    }

    /** The same new person twice in one list is held back too, so the list does not make two of them. */
    @Test
    void theSameNewPersonTwiceIsHeldBack() {
        var rows = preview("Vorname;Name;Mail\nLena;Fischer;\nLena;Fischer;\n", NAME_AND_MAIL);

        assertEquals(RowState.NEW, rows.get(0).match().state());
        assertNull(rows.get(0).match().action());
        assertEquals(List.of(1), rows.get(0).match().sameMemberRows());
    }

    /**
     * A member still waiting for their account link is found by the name they were entered under and by the address
     * they were asked about.
     */
    @Test
    void aMemberWaitingForTheirLinkIsFoundByNameAndAddress() {
        var elsewhere = stationRepo.create("ImportUpdateElsewhere");
        var account = accountRepo.create("anna@other.example", "Anna", "Schmidt");
        var theirs = stationMemberRepo.create(elsewhere.id(), account.id());
        try {
            importRows("Vorname;Name;Mail\nAnna;Schmidt;anna@other.example\n", NAME_AND_MAIL, List.of(), false);
            var waiting = stationMemberRepo.findByStation(station.id(), true).getFirst();
            assertNull(waiting.accountId());

            var byAddress = preview("Vorname;Name;Mail\nA.;Schmidt;anna@other.example\n", NAME_AND_MAIL)
                    .getFirst()
                    .match();
            assertEquals(RowState.PRESENT, byAddress.state());
            assertTrue(byAddress.byAddress());

            var byName = preview("Vorname;Name;Mail\nAnna;Schmidt;\n", NAME_AND_MAIL)
                    .getFirst()
                    .match();
            assertEquals(RowState.MAYBE_SAME, byName.state(), "the member has an address through the request");
            assertEquals(waiting.uid(), byName.candidates().getFirst().uid());
        } finally {
            stationMemberRepo.delete(theirs.id());
            stationRepo.delete(elsewhere.id());
            accountRepo.delete(account.id());
        }
    }

    /** An address that belongs to an account at another station is somebody new whose owner is asked to link. */
    @Test
    void anAddressFromAnotherStationIsNewAndAsked() {
        var account = accountRepo.create("ole@other.example", "Ole", "Berg");
        try {
            var row = preview("Vorname;Name;Mail\nOle;Berg;ole@other.example\n", NAME_AND_MAIL)
                    .getFirst()
                    .match();

            assertEquals(RowState.NEW_ACCOUNT_ASKED, row.state());
            assertEquals(RowAction.CREATE, row.action());
            assertTrue(row.candidates().isEmpty());
        } finally {
            accountRepo.delete(account.id());
        }
    }

    /** A station the importer belongs to, with a member of the given name there, for people outside to be known. */
    private record Known(Station home, StationSession importer, StationMember person) {}

    private static Known known(String first, String last) {
        var home = stationRepo.create("ImportUpdateHome" + NAMES.incrementAndGet());
        var importerAccount = accountRepo.create("importer" + System.nanoTime() + "@test.example", "Ida", "Import");
        var importer = stationMemberRepo.create(station.id(), importerAccount.id());
        stationMemberRepo.create(home.id(), importerAccount.id());
        var personAccount = accountRepo.create("known" + System.nanoTime() + "@test.example", first, last);
        var person = stationMemberRepo.create(home.id(), personAccount.id());
        return new Known(home, StationSession.of(signedIn(importer, StationPermission.MEMBER_EDIT)), person);
    }

    private static List<MemberPreview> preview(String csv, List<ColumnMapping> mappings, StationSession by) {
        return service.preview(station.id(), csv, ";", WrittenDay.Format.AUTO, mappings, List.of(), by)
                .members();
    }

    private static ImportResult importRows(
            String csv, List<ColumnMapping> mappings, List<RowChoice> choices, StationSession by) {
        return service.importMembers(
                station.id(),
                csv,
                ";",
                WrittenDay.Format.AUTO,
                mappings,
                List.of(),
                new MemberImportService.ImportOptions(
                        choices,
                        false,
                        SetupMail.LATER,
                        ProfileAuthor.member(by.member()),
                        ProfileWriter.station(true, Set.of()),
                        by));
    }

    private static void forget(Known known) {
        var personAccount = known.person().accountId();
        stationRepo.delete(known.home().id());
        if (personAccount != null) accountRepo.delete(personAccount);
    }

    /**
     * Somebody the importer shares a station with and who carries the whole name of a row nobody here fits is
     * offered by name and through what they share, never by address, and is only invited when chosen; the member
     * then waits for their link and carries the row's values.
     */
    @Test
    void aKnownPersonIsOfferedAndInvitedWithTheRowsValues() {
        int shoe = field("Schuhgröße");
        var known = known("Anna", "Schmidt");
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Schuh", "field:" + shoe));
        String csv = "Vorname;Name;Schuh\nAnna;Schmidt;38\n";
        try {
            var row = preview(csv, mappings, known.importer()).getFirst().match();
            assertEquals(RowState.KNOWN, row.state());
            assertNull(row.action(), "nobody is invited unasked");
            assertTrue(row.actions().contains(RowAction.ASK_KNOWN));
            var person = row.known().getFirst();
            assertEquals("Anna Schmidt", person.name());
            assertEquals(known.home().name(), person.through());
            assertTrue(person.askable());

            assertEquals(RowState.NEW, preview(csv, mappings).getFirst().match().state(), "nobody outside unasked");
            assertEquals("M-288", refusalCode(() -> importRows(csv, mappings, List.of(), known.importer())));

            var result =
                    importRows(csv, mappings, List.of(new RowChoice(0, RowAction.ASK_KNOWN, null)), known.importer());

            assertEquals(1, result.membersInvited());
            assertEquals(0, result.membersCreated());
            var waiting = stationMemberRepo.findByStation(station.id(), true).stream()
                    .filter(member -> member.accountId() == null)
                    .findFirst()
                    .orElseThrow();
            assertEquals("\"38\"", stored(waiting.id(), shoe));
            var request = new AccountLinkRepository()
                    .findLatestByStation(station.id())
                    .get(waiting.id());
            assertEquals(known.person().accountId(), request.accountId());

            var again = preview(csv, mappings, known.importer()).getFirst().match();
            assertEquals(RowState.MAYBE_SAME, again.state(), "the waiting member is here now");
        } finally {
            forget(known);
        }
    }

    /** A part of a name finds nobody outside the station, so a list of fragments cannot list who is here. */
    @Test
    void aPartOfANameFindsNobodyOutside() {
        var known = known("Anna", "Schmidt");
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));
        try {
            var rows = preview("Vorname;Name\n;Schmidt\nA.;Schmidt\nAnna Maria;Schmidt\n", mappings, known.importer());

            assertTrue(rows.stream().allMatch(row -> row.match().state() == RowState.NEW));
            assertTrue(rows.stream().allMatch(row -> row.match().known().isEmpty()));
        } finally {
            forget(known);
        }
    }

    /** Somebody invited by name within the last day cannot be asked again, and choosing to is refused. */
    @Test
    void somebodyInvitedLatelyCannotBeAskedAgain() {
        var known = known("Ole", "Berg");
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));
        String csv = "Vorname;Name\nOle;Berg\n";
        try {
            importRows(csv, mappings, List.of(new RowChoice(0, RowAction.ASK_KNOWN, null)), known.importer());
            for (var member : stationMemberRepo.findByStation(station.id(), true)) {
                if (member.accountId() == null) stationMemberRepo.delete(member.id());
            }

            var row = preview(csv, mappings, known.importer()).getFirst().match();
            assertEquals(RowState.KNOWN_NOT_ASKABLE, row.state());
            assertFalse(row.known().getFirst().askable());
            assertFalse(row.actions().contains(RowAction.ASK_KNOWN));
            assertEquals(
                    "M-289",
                    refusalCode(() -> importRows(
                            csv, mappings, List.of(new RowChoice(0, RowAction.ASK_KNOWN, null)), known.importer())));
        } finally {
            forget(known);
        }
    }

    /** Two rows inviting the same person are refused, and a person not offered for a row cannot be named. */
    @Test
    void aKnownPersonIsInvitedOnceAndOnlyWhereOffered() {
        var known = known("Mia", "Lang");
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));
        String twice = "Vorname;Name\nMia;Lang\nLang;Mia\n";
        try {
            var rows = preview(twice, mappings, known.importer());
            assertEquals(RowState.KNOWN, rows.get(1).match().state());
            UUID mia = rows.getFirst().match().known().getFirst().accountUid();

            assertEquals(
                    "M-290",
                    refusalCode(() -> importRows(
                            twice,
                            mappings,
                            List.of(
                                    new RowChoice(0, RowAction.ASK_KNOWN, null, mia),
                                    new RowChoice(1, RowAction.ASK_KNOWN, null, mia)),
                            known.importer())));
            assertEquals(
                    "M-289",
                    refusalCode(() -> importRows(
                            "Vorname;Name\nLena;Fischer\n",
                            mappings,
                            List.of(new RowChoice(0, RowAction.ASK_KNOWN, null, mia)),
                            known.importer())));
        } finally {
            forget(known);
        }
    }

    /** Somebody who declined the station lately is shown but cannot be asked, and choosing to is refused. */
    @Test
    void somebodyWhoDeclinedLatelyCannotBeAsked() {
        var known = known("Tim", "Kurz");
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));
        String csv = "Vorname;Name\nTim;Kurz\n";
        var placeholder =
                stationMemberRepo.createWithoutAccount(station.id(), "Platzhalter " + NAMES.incrementAndGet());
        var links = new AccountLinkRepository();
        var request = links.create(
                station.id(),
                placeholder.id(),
                known.person().accountId(),
                LinkOrigin.INVITE,
                null,
                null,
                Instant.now().plus(1, ChronoUnit.DAYS));
        links.answer(request.id(), LinkAnswer.DECLINED);
        try {
            var row = preview(csv, mappings, known.importer()).getFirst().match();
            assertEquals(RowState.KNOWN_NOT_ASKABLE, row.state());
            assertFalse(row.known().getFirst().askable());
        } finally {
            forget(known);
        }
    }

    /**
     * A search budget spent elsewhere leaves the preview with a warning, and refuses an import that invites with the
     * limit, not with a choice that seems wrong.
     */
    @Test
    void aSpentSearchBudgetWarnsInThePreviewAndRefusesTheInvitation() {
        var limiter =
                new InviteCandidateRateLimiter(Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC));
        var limited = new MemberImportService(
                accountRepo,
                stationMemberRepo,
                memberGroupRepo,
                newGroupMemberships(),
                profileFieldRepo,
                TestAccountLinks.inviteService(
                        accountRepo, stationRepo, stationMemberRepo, newGroupMemberships(), mock(AuthService.class)),
                new AccountLinkRepository(),
                profileFieldService,
                new InviteCandidateService(new InviteCandidateRepository(), limiter),
                new DomainEventBus(Set.of()));
        var known = known("Eva", "Rot");
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));
        String csv = "Vorname;Name\nEva;Rot\n";
        try {
            for (int i = 0; i < InviteCandidateRateLimiter.CAPACITY; i++)
                limiter.trySearch(known.importer().accountId());

            var preview = limited.preview(
                    station.id(), csv, ";", WrittenDay.Format.AUTO, mappings, List.of(), known.importer());
            assertEquals(RowState.NEW, preview.members().getFirst().match().state());
            assertFalse(preview.warnings().isEmpty());

            var refused = assertThrows(
                    RefusalResponse.class,
                    () -> limited.importMembers(
                            station.id(),
                            csv,
                            ";",
                            WrittenDay.Format.AUTO,
                            mappings,
                            List.of(),
                            new MemberImportService.ImportOptions(
                                    List.of(new RowChoice(0, RowAction.ASK_KNOWN, null)),
                                    false,
                                    SetupMail.LATER,
                                    ProfileAuthor.member(known.importer().member()),
                                    ProfileWriter.station(true, Set.of()),
                                    known.importer())));
            assertEquals(MemberRefusal.INVITE_SEARCHING_TOO_OFTEN, refused.refusal());
        } finally {
            forget(known);
        }
    }

    /** A row with the address of an account elsewhere asks that account, whoever else carries its name. */
    @Test
    void anAddressOfAnAccountElsewhereDecidesOverAKnownName() {
        var known = known("Udo", "Hahn");
        var other = accountRepo.create("udo.other" + System.nanoTime() + "@other.example", "Udo", "Hahn");
        try {
            var row = preview("Vorname;Name;Mail\nUdo;Hahn;" + other.email() + "\n", NAME_AND_MAIL, known.importer())
                    .getFirst()
                    .match();

            assertEquals(RowState.NEW_ACCOUNT_ASKED, row.state());
            assertTrue(row.known().isEmpty());
        } finally {
            accountRepo.delete(other.id());
            forget(known);
        }
    }

    /** The team import invites known people too, as members of the team. */
    @Test
    void theTeamImportInvitesKnownPeopleIntoTheTeam() {
        var known = known("Kai", "Wolf");
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));
        try {
            var result = service.importTeamMembers(
                    station.id(),
                    "Vorname;Name\nKai;Wolf\n",
                    ";",
                    WrittenDay.Format.AUTO,
                    mappings,
                    List.of(),
                    new MemberImportService.ImportOptions(
                            List.of(new RowChoice(0, RowAction.ASK_KNOWN, null)),
                            false,
                            SetupMail.LATER,
                            ProfileAuthor.member(known.importer().member()),
                            ProfileWriter.station(true, Set.of()),
                            known.importer()));

            assertEquals(1, result.membersInvited());
            var waiting = stationMemberRepo.findByStation(station.id(), true).stream()
                    .filter(member -> member.accountId() == null)
                    .findFirst()
                    .orElseThrow();
            assertEquals(StationUserType.TEAM, waiting.userType());
        } finally {
            forget(known);
        }
    }

    /**
     * A row asking a known person and an earlier row with that person's address leave one member waiting for them,
     * not two.
     */
    @Test
    void anAddressRowAndAKnownRowForOnePersonLeaveOneMember() {
        var known = known("Pia", "Brand");
        String address =
                accountRepo.findById(known.person().accountId()).orElseThrow().email();
        String csv = "Vorname;Name;Mail\nP.;Brand;" + address + "\nPia;Brand;\n";
        try {
            var rows = preview(csv, NAME_AND_MAIL, known.importer());
            assertEquals(RowState.NEW_ACCOUNT_ASKED, rows.get(0).match().state());
            assertEquals(RowState.KNOWN, rows.get(1).match().state());

            var result = importRows(
                    csv,
                    NAME_AND_MAIL,
                    List.of(new RowChoice(0, RowAction.CREATE, null), new RowChoice(1, RowAction.ASK_KNOWN, null)),
                    known.importer());

            assertEquals(1, result.membersCreated());
            assertEquals(0, result.membersInvited());
            assertFalse(result.warnings().isEmpty());
            assertEquals(
                    1,
                    stationMemberRepo.findByStation(station.id(), true).stream()
                            .filter(member -> member.accountId() == null)
                            .count());
        } finally {
            forget(known);
        }
    }

    /**
     * Where one invitation of a file is refused at the import, the others are not counted either, so the people they
     * name can still be asked once the file is put right; and the refusal names the row.
     */
    @Test
    void aRefusedInvitationLeavesTheOthersUncounted() {
        var limiter = new InviteCandidateRateLimiter(Clock.systemUTC());
        var candidates = spy(new InviteCandidateService(new InviteCandidateRepository(), limiter));
        var checking = new MemberImportService(
                accountRepo,
                stationMemberRepo,
                memberGroupRepo,
                newGroupMemberships(),
                profileFieldRepo,
                TestAccountLinks.inviteService(
                        accountRepo, stationRepo, stationMemberRepo, newGroupMemberships(), mock(AuthService.class)),
                new AccountLinkRepository(),
                profileFieldService,
                candidates,
                new DomainEventBus(Set.of()));
        var known = known("Rita", "Feld");
        var secondAccount = accountRepo.create("known" + System.nanoTime() + "@test.example", "Bert", "Acker");
        stationMemberRepo.create(known.home().id(), secondAccount.id());
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));
        String csv = "Vorname;Name\nRita;Feld\nBert;Acker\n";
        try {
            doThrow(MemberRefusal.INVITE_ACCOUNT_DECLINED_LATELY.raise())
                    .when(candidates)
                    .checkedInvitable(any(), eq(secondAccount.uid()));

            var refused = assertThrows(
                    RefusalResponse.class,
                    () -> checking.importMembers(
                            station.id(),
                            csv,
                            ";",
                            WrittenDay.Format.AUTO,
                            mappings,
                            List.of(),
                            new MemberImportService.ImportOptions(
                                    List.of(
                                            new RowChoice(0, RowAction.ASK_KNOWN, null),
                                            new RowChoice(1, RowAction.ASK_KNOWN, null)),
                                    false,
                                    SetupMail.LATER,
                                    ProfileAuthor.member(known.importer().member()),
                                    ProfileWriter.station(true, Set.of()),
                                    known.importer())));

            assertEquals(MemberRefusal.INVITE_ACCOUNT_DECLINED_LATELY, refused.refusal());
            assertEquals(
                    RefusalDetail.count(3, RefusalDetail.CountUnit.LINE),
                    refused.detail(),
                    "the refusal names the line");
            verify(candidates, never()).countInvitation(any(), any());
            assertTrue(limiter.mayInvite(station.id(), known.person().accountId()));
            assertEquals(1, count(), "nothing but the importer is here");
        } finally {
            forget(known);
            accountRepo.delete(secondAccount.id());
        }
    }
}

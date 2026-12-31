/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.service.AuthService;
import dev.chojo.ember.feature.account.service.SetupMail;
import dev.chojo.ember.feature.accountlink.repository.AccountLinkRepository;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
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
import dev.chojo.ember.feature.members.service.MemberImportService.MemberPreview;
import dev.chojo.ember.feature.members.service.MemberImportService.UpdateImportResult;
import dev.chojo.ember.feature.members.service.MemberImportService.UpdateScope;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.WrittenDay;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * Reading a list of values into the members a station already has, by whoever manages members or looks after a
 * field of them.
 *
 * <p>Nobody is created: a row is matched by name among the members the importer may write into, and writes the
 * fields the importer writes that the member is asked. A caretaker never reaches a field they only read, nor the
 * join date, the group, an address or a contact.
 */
class MemberImportValuesTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();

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
        station = stationRepo.create("ImportValuesStation");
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

    private static UpdateScope editor() {
        var all = Set.copyOf(profileFieldRepo.findByStation(station.id()).stream()
                .map(field -> field.id())
                .toList());
        return new UpdateScope(true, true, all, null);
    }

    private static UpdateScope caretaker(Set<Integer> fields, Map<Integer, Set<Integer>> askedOf) {
        return new UpdateScope(false, false, fields, askedOf);
    }

    private static List<MemberPreview> preview(String csv, List<ColumnMapping> mappings, UpdateScope scope) {
        return service.previewUpdate(station.id(), csv, ";", WrittenDay.Format.AUTO, mappings, List.of(), scope)
                .members();
    }

    private static UpdateImportResult importValues(
            String csv, List<ColumnMapping> mappings, List<RowChoice> choices, UpdateScope scope) {
        return importValues(csv, mappings, choices, scope, false);
    }

    private static UpdateImportResult importValues(
            String csv, List<ColumnMapping> mappings, List<RowChoice> choices, UpdateScope scope, boolean overwrite) {
        var writer = scope.editsMembers()
                ? ProfileWriter.station(true, Set.of())
                : ProfileWriter.caretaker(scope.fieldIds(), Set.of());
        var options = new MemberImportService.ImportOptions(
                choices, overwrite, SetupMail.LATER, ProfileAuthor.unknown(), writer);
        return service.importUpdate(
                station.id(), csv, ";", WrittenDay.Format.AUTO, mappings, List.of(), options, scope);
    }

    private static StationMember member(String first, String last) {
        var account =
                accountRepo.create(first.toLowerCase() + NAMES.incrementAndGet() + "@values.example", first, last);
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

    private static @Nullable String stored(int memberId, int fieldId) {
        return profileFieldRepo.findValues(memberId).stream()
                .filter(value -> value.fieldId() == fieldId)
                .map(value -> value.value())
                .findFirst()
                .orElse(null);
    }

    private static String refusalCode(Runnable call) {
        return assertThrows(RefusalResponse.class, call::run).refusal().code();
    }

    /**
     * A list holding only names and values fills the member it names, although the member has an address and the
     * list none; a name nobody here carries is skipped, and nobody is created.
     */
    @Test
    void aNameOnlyListFillsTheMemberItNamesAndCreatesNobody() {
        var hans = member("Hans", "Müller");
        int allergy = field("Allergien");
        var mappings = List.of(map("Name", MemberImportService.MATCH_NAME), map("Allergie", "field:" + allergy));
        String csv = "Name;Allergie\nMüller, Hans;Pollen\nUnbekannt Niemand;Staub\n";

        var rows = preview(csv, mappings, editor());
        assertEquals(RowState.PRESENT, rows.get(0).match().state(), "an address on the member raises no doubt here");
        assertEquals(RowAction.UPDATE, rows.get(0).match().action());
        assertEquals(RowState.NEW, rows.get(1).match().state());
        assertEquals(RowAction.SKIP, rows.get(1).match().action());
        assertEquals(
                List.of(RowAction.UPDATE, RowAction.SKIP), rows.get(1).match().actions());

        var result = importValues(csv, mappings, List.of(), editor());
        assertEquals(1, result.membersUpdated());
        assertEquals(1, result.rowsSkipped());
        assertEquals("\"Pollen\"", stored(hans.id(), allergy));
        assertEquals(1, stationMemberRepo.findByStation(station.id(), true).size(), "nobody was created");
    }

    /** Creating somebody is no choice in an import of values. */
    @Test
    void creatingIsRefused() {
        member("Hans", "Müller");
        int allergy = field("Allergien");
        var mappings = List.of(map("Name", MemberImportService.MATCH_NAME), map("Allergie", "field:" + allergy));

        assertEquals(
                "M-289",
                refusalCode(() -> importValues(
                        "Name;Allergie\nNeu Person;Pollen\n",
                        mappings,
                        List.of(new RowChoice(0, RowAction.CREATE, null)),
                        editor())));
    }

    /**
     * Whoever edits members writes the join date and the group as well; the join date replaces the day the member
     * was entered on only where the import overwrites.
     */
    @Test
    void anEditorWritesTheJoinDateAndTheGroup() {
        var hans = member("Hans", "Müller");
        field("Allergien");
        var mappings = List.of(
                map("Vorname", "firstName"),
                map("Nachname", "lastName"),
                map("Eintritt", "joinDate"),
                map("Gruppe", "group"));

        importValues(
                "Vorname;Nachname;Eintritt;Gruppe\nHans;Müller;01.04.2019;JF 1\n", mappings, List.of(), editor(), true);

        var after = stationMemberRepo.findRichMembers(station.id(), true).stream()
                .filter(member -> member.id() == hans.id())
                .findFirst()
                .orElseThrow();
        assertEquals(LocalDate.of(2019, 4, 1), after.joinDate());
        assertEquals(1, memberGroupRepo.findByStation(station.id()).size());
    }

    /** An address or a contact is no target of an import of values, even for an editor. */
    @Test
    void anAddressOrAContactIsNoTarget() {
        member("Hans", "Müller");
        field("Allergien");

        for (String target : List.of("email", "manager:1:firstName")) {
            var mappings = List.of(map("Name", MemberImportService.MATCH_NAME), map("Spalte", target));
            assertEquals(
                    "M-292", refusalCode(() -> preview("Name;Spalte\nHans Müller;x\n", mappings, editor())), target);
        }
    }

    /**
     * A caretaker matches only among the members their written fields are asked of, writes only those fields of
     * each, and is refused a column mapped to a field they only read or to the join date.
     */
    @Test
    void aCaretakerWritesOnlyTheirFieldsOfTheMembersAskedThem() {
        var hans = member("Hans", "Müller");
        var lena = member("Lena", "Schmidt");
        int size = field("Größe");
        int allergy = field("Allergien");
        int readOnly = field("Notiz");
        var scope = caretaker(Set.of(size, allergy), Map.of(hans.id(), Set.of(size), lena.id(), Set.of()));
        var mappings = List.of(
                map("Name", MemberImportService.MATCH_NAME),
                map("Größe", "field:" + size),
                map("Allergie", "field:" + allergy));
        String csv = "Name;Größe;Allergie\nHans Müller;164;Pollen\nLena Schmidt;152;Staub\n";

        var rows = preview(csv, mappings, scope);
        assertEquals(RowState.PRESENT, rows.get(0).match().state());
        assertEquals(RowState.NEW, rows.get(1).match().state(), "a member not asked their fields is out of reach");

        var result = importValues(csv, mappings, List.of(), scope);
        assertEquals(1, result.membersUpdated());
        assertEquals("\"164\"", stored(hans.id(), size));
        assertNull(stored(hans.id(), allergy), "a field not asked of the member is not written");
        assertNull(stored(lena.id(), size));

        var reading = List.of(map("Name", MemberImportService.MATCH_NAME), map("Notiz", "field:" + readOnly));
        assertEquals("M-292", refusalCode(() -> preview("Name;Notiz\nHans Müller;x\n", reading, scope)));
        var joining = List.of(map("Name", MemberImportService.MATCH_NAME), map("Eintritt", "joinDate"));
        assertEquals("M-292", refusalCode(() -> preview("Name;Eintritt\nHans Müller;01.04.2019\n", joining, scope)));
    }

    /**
     * A caretaker who only lists members finds in the preview no more than their member list shows: no address, no
     * join date, no former member, and of the answers only those of the fields they write of that member.
     */
    @Test
    void aCaretakerPreviewShowsNothingTheirListHides() {
        var hans = member("Hans", "Müller");
        var lena = member("Lena", "Schmidt");
        int size = field("Größe");
        int allergy = field("Allergien");
        stationMemberRepo.setJoinDate(hans.id(), LocalDate.of(2019, 4, 1));
        stationMemberRepo.setFormer(lena.id(), true);
        var answering = List.of(map("Name", MemberImportService.MATCH_NAME), map("Allergie", "field:" + allergy));
        importValues("Name;Allergie\nHans Müller;Nuss\n", answering, List.of(), editor());
        var scope = caretaker(Set.of(size, allergy), Map.of(hans.id(), Set.of(size), lena.id(), Set.of(size)));
        var mappings = List.of(
                map("Name", MemberImportService.MATCH_NAME),
                map("Größe", "field:" + size),
                map("Allergie", "field:" + allergy));

        var rows = preview("Name;Größe;Allergie\nHans Müller;164;Staub\nLena Schmidt;152;Staub\n", mappings, scope);

        var shown = rows.get(0).match().candidates().getFirst();
        assertNull(shown.email(), "no address without the register");
        assertNull(shown.joinDate(), "no join date without the register");
        assertFalse(shown.answers().containsKey(String.valueOf(allergy)), "no answer to a field not written of him");
        assertEquals(RowState.NEW, rows.get(1).match().state(), "a former member is not shown");
    }

    /** An editor of a station without fields still imports join dates and groups. */
    @Test
    void anEditorWithoutFieldsImportsJoinDates() {
        var hans = member("Hans", "Müller");
        var scope = new UpdateScope(true, true, Set.of(), null);
        var mappings = List.of(map("Name", MemberImportService.MATCH_NAME), map("Eintritt", "joinDate"));

        var result = importValues("Name;Eintritt\nHans Müller;01.04.2019\n", mappings, List.of(), scope, true);

        assertEquals(1, result.membersUpdated());
        assertEquals(
                LocalDate.of(2019, 4, 1),
                stationMemberRepo.findById(hans.id()).orElseThrow().joinDate());
    }

    /** A row whose member already holds every value of the list counts as skipped, not as updated. */
    @Test
    void aRowThatChangesNothingIsSkipped() {
        member("Hans", "Müller");
        int size = field("Größe");
        var mappings = List.of(map("Name", MemberImportService.MATCH_NAME), map("Größe", "field:" + size));
        importValues("Name;Größe\nHans Müller;164\n", mappings, List.of(), editor());

        var again = importValues("Name;Größe\nHans Müller;164\n", mappings, List.of(), editor());

        assertEquals(0, again.membersUpdated());
        assertEquals(1, again.rowsSkipped());
    }

    /**
     * The scope a caretaker gets from their groups: a field looked after with editing is imported, one looked after
     * only with reading is refused.
     */
    @Test
    void aCaretakerImportsWhatTheirGroupEditsAndNotWhatItReads() {
        var caretaker = member("Clara", "Betreuer");
        var hans = member("Hans", "Müller");
        int size = field("Größe");
        int note = field("Notiz");
        var group = memberGroupRepo.create(station.id(), "Betreuung " + NAMES.incrementAndGet());
        memberGroupRepo.addMember(group.id(), caretaker.id());
        fieldCareRepo.replaceForField(size, Map.of(group.id(), FieldCareAccess.EDIT));
        fieldCareRepo.replaceForField(note, Map.of(group.id(), FieldCareAccess.READ));
        var reader = new FieldReader(station.id(), caretaker.id(), Set.of(StationPermission.MEMBER_LIST), true);
        var scope = new UpdateScope(
                false, false, fieldAccess.caredFieldIds(reader, true), fieldAccess.caredFieldIdsByMember(reader, true));

        var sizing = List.of(map("Name", MemberImportService.MATCH_NAME), map("Größe", "field:" + size));
        importValues("Name;Größe\nHans Müller;164\n", sizing, List.of(), scope);
        assertEquals("\"164\"", stored(hans.id(), size));
        var noting = List.of(map("Name", MemberImportService.MATCH_NAME), map("Notiz", "field:" + note));
        assertEquals("M-292", refusalCode(() -> preview("Name;Notiz\nHans Müller;x\n", noting, scope)));
    }

    /** Somebody who writes no field of other members has nothing to import. */
    @Test
    void nobodyWithoutAWrittenFieldImports() {
        var mappings = List.of(map("Name", MemberImportService.MATCH_NAME));

        assertEquals(
                "M-291", refusalCode(() -> preview("Name\nHans Müller\n", mappings, caretaker(Set.of(), Map.of()))));
    }
}

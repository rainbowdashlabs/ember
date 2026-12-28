/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.api.refusal.SystemRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.service.AuthService;
import dev.chojo.ember.feature.account.service.SetupMail;
import dev.chojo.ember.feature.accountlink.repository.AccountLinkRepository;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.members.entity.ProfileAuthor;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.entity.RuleNode;
import dev.chojo.ember.feature.members.entity.RuleOwner;
import dev.chojo.ember.feature.members.repository.InviteCandidateRepository;
import dev.chojo.ember.feature.members.service.MemberImportService.ColumnMapping;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.FieldTypes;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.WrittenDay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

/**
 * Reading a list of people out of a spreadsheet.
 *
 * <p>Two things went wrong here and both were quiet. An answer written into a profile is stored as
 * JSON, and the import handed the cell over as it stood, so a telephone number or a surname ended the
 * whole import in an error from the database. And a list read a second time is the ordinary way a
 * station keeps up to date, which only works if the second reading recognises the people from the
 * first.
 */
class MemberImportServiceTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();

    private static MemberImportService service;
    private static Station station;
    private static AuthService authService;

    private static MemberImportService.ImportResult importMembers(
            int stationId, String csv, String separator, List<ColumnMapping> mappings, List<Integer> ignored) {
        return service.importMembers(
                stationId, csv, separator, WrittenDay.Format.AUTO, mappings, ignored, options(SetupMail.SEND_NOW));
    }

    private static MemberImportService.ImportOptions options(SetupMail setupMail) {
        return new MemberImportService.ImportOptions(
                List.of(), false, setupMail, ProfileAuthor.unknown(), ProfileWriter.station(true, Set.of()));
    }

    @BeforeAll
    static void setup() {
        authService = mock(AuthService.class);
        service = new MemberImportService(
                accountRepo,
                stationMemberRepo,
                memberGroupRepo,
                newGroupMemberships(),
                profileFieldRepo,
                TestAccountLinks.inviteService(
                        accountRepo, stationRepo, stationMemberRepo, newGroupMemberships(), authService),
                new AccountLinkRepository(),
                profileFieldService,
                new InviteCandidateService(
                        new InviteCandidateRepository(), new InviteCandidateRateLimiter(Clock.systemUTC())),
                new DomainEventBus(Set.of()));
        station = stationRepo.create("ImportStation");
    }

    @BeforeEach
    void clean() {
        reset(authService);
        for (var member : stationMemberRepo.findByStation(station.id(), true)) {
            var account = member.accountId();
            stationMemberRepo.delete(member.id());
            if (account != null) accountRepo.delete(account);
        }
    }

    @AfterEach
    void tidy() {
        clean();
    }

    /**
     * Somebody read in from a list is somebody who was invited.
     *
     * <p>The import used to write the account and a random password itself, which meant no setup mail
     * ever went out and, worse, that none could be sent afterwards either: the invite path refuses an
     * account that already carries a password, so those people were left with no way in at all.
     */
    @Test
    void anImportedMemberIsInvitedAndCarriesNoPassword() {
        String csv = "Vorname;Name;Mail\nMax;Müller;max.mueller@example.org\n";

        var result = importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Mail", "email")),
                List.of());

        assertEquals(1, result.membersCreated());
        int accountId = stationMemberRepo.findById(onlyMember()).orElseThrow().accountId();
        assertTrue(accountRepo.findCredential(accountId).isEmpty(), "the import must not set a password nobody knows");
        verify(authService).sendPasswordSetup(accountId);
    }

    /**
     * A sheet of a spreadsheet quotes every cell that holds the separator, and a list typed by hand may
     * break a line inside a quoted cell. Both are one cell, not the start of the next one.
     */
    @Test
    void aQuotedCellHoldingTheSeparatorOrALineBreakStaysOneCell() {
        var parsed = service.parseCsv(
                "Vorname;Name;Notiz\r\nHans;\"Müller; geb. Schulz\";\"erste\nzweite\"\r\nErika\r\n;;\r\n", ";");

        assertEquals(List.of("Vorname", "Name", "Notiz"), parsed.headers());
        assertEquals(
                List.of(List.of("Hans", "Müller; geb. Schulz", "erste\nzweite"), List.of("Erika", "", "")),
                parsed.rows());
    }

    @Test
    void aQuoteThatNeverClosesIsRefused() {
        assertEquals(
                SystemRefusal.CSV_NOT_READ,
                assertThrows(RefusalResponse.class, () -> service.parseCsv("Vorname\n\"Hans\n", ";"))
                        .refusal());
    }

    /**
     * A group named on a row that does not take members is left out with a warning on that row, and
     * the member is still imported: whoever wrote the list cannot fix a group a manager set up.
     */
    @Test
    void aGroupThatTakesNoMembersIsLeftOutWithAWarning() {
        var trainers = memberGroupRepo.create(station.id(), "Ausbilder");
        memberGroupRepo.replaceUserTypes(trainers.id(), List.of(StationUserType.TEAM));
        String csv = "Vorname;Name;Gruppe\nMia;Klein;Ausbilder\nTom;Groß;Jugend\n";

        var result = importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Gruppe", "group")),
                List.of());

        assertEquals(2, result.membersCreated());
        assertEquals(1, result.groupsAssigned());
        assertEquals(
                List.of("Zeile 2: Die Gruppe Ausbilder nimmt dieses Mitglied nicht auf, nicht zugeordnet"),
                result.warnings());
        assertTrue(memberGroupRepo.findMembers(trainers.id()).isEmpty());
        memberGroupRepo.findByStation(station.id()).forEach(group -> memberGroupRepo.delete(group.id()));
    }

    /** A group a rule fills is left to its rule: the import goes on and notes it on the row. */
    @Test
    void aGroupARuleFillsIsLeftOutWithAWarning() {
        var ruled = memberGroupRepo.create(station.id(), "Jugend");
        memberRuleRepo.replace(station.id(), RuleOwner.group(ruled.id()), RuleNode.all());
        String csv = "Vorname;Name;Gruppe\nMia;Klein;Jugend\n";

        var result = importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Gruppe", "group")),
                List.of());

        assertEquals(1, result.membersCreated());
        assertEquals(0, result.groupsAssigned());
        assertEquals(
                List.of("Zeile 2: Die Gruppe Jugend nimmt dieses Mitglied nicht auf, nicht zugeordnet"),
                result.warnings());
        assertTrue(memberGroupRepo.findMembers(ruled.id()).isEmpty());
        memberGroupRepo.findByStation(station.id()).forEach(group -> memberGroupRepo.delete(group.id()));
    }

    /**
     * A whole year group is often written down long before anybody is meant to hear about it, so the
     * import can be set to leave the mails for later without leaving the accounts unusable.
     */
    @Test
    void anImportCanBeToldToHoldTheSetupMailsBack() {
        String csv = "Vorname;Name;Mail\nMerle;Später;merle.spaeter@example.org\n";

        var result = service.importMembers(
                station.id(),
                csv,
                ";",
                WrittenDay.Format.AUTO,
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Mail", "email")),
                List.of(),
                options(SetupMail.LATER));

        assertEquals(1, result.membersCreated());
        int accountId = stationMemberRepo.findById(onlyMember()).orElseThrow().accountId();
        assertTrue(accountRepo.findCredential(accountId).isEmpty());
        verify(authService, never()).sendPasswordSetup(anyInt());
    }

    /** The contacts a row names are held back with the member they belong to, not sent on their own. */
    @Test
    void aHeldBackImportDoesNotWriteToTheContactsEither() {
        String csv = "Vorname;Name;Mail;EVorname;EName;EMail\n"
                + "Kai;Später;kai.spaeter@example.org;Petra;Später;petra.spaeter@example.org\n";

        service.importMembers(
                station.id(),
                csv,
                ";",
                WrittenDay.Format.AUTO,
                List.of(
                        map("Vorname", "firstName"),
                        map("Name", "lastName"),
                        map("Mail", "email"),
                        map("EVorname", "manager:1:firstName"),
                        map("EName", "manager:1:lastName"),
                        map("EMail", "manager:1:email")),
                List.of(),
                options(SetupMail.LATER));

        verify(authService, never()).sendPasswordSetup(anyInt());
    }

    /** Somebody without an address of their own is not written to, because there is nowhere to write. */
    @Test
    void aMemberWithoutAnAddressIsNotWrittenTo() {
        String csv = "Vorname;Name\nErika;Musterfrau\n";

        importMembers(station.id(), csv, ";", List.of(map("Vorname", "firstName"), map("Name", "lastName")), List.of());

        verify(authService, never()).sendPasswordSetup(anyInt());
    }

    /** The day a member joined is taken from the file, however a spreadsheet wrote it. */
    @ParameterizedTest
    @ValueSource(strings = {"01.04.2019", "1.4.19", "01-04-19", "2019-04-01"})
    void theJoinDateIsTakenFromTheFile(String written) {
        String csv = "Vorname;Name;Eintritt\nMax;Müller;" + written + "\n";

        importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Eintritt", "joinDate")),
                List.of());

        assertEquals(
                LocalDate.of(2019, 4, 1),
                stationMemberRepo.findById(onlyMember()).orElseThrow().joinDate());
    }

    /** A day is read in the order picked for the file, even where day first would also read it. */
    @Test
    void thePickedDateFormatReadsJoinDateAndDateAnswers() {
        int birthday = field("Geburtstag", FieldType.DATE);
        String csv = "Vorname;Name;Eintritt;Geburtstag\nMax;Müller;04/01/19;03/04/78\n";

        service.importMembers(
                station.id(),
                csv,
                ";",
                WrittenDay.Format.MONTH_DAY_YEAR,
                List.of(
                        map("Vorname", "firstName"),
                        map("Name", "lastName"),
                        map("Eintritt", "joinDate"),
                        map("Geburtstag", "field:" + birthday)),
                List.of(),
                options(SetupMail.SEND_NOW));

        int member = onlyMember();
        assertEquals(
                LocalDate.of(2019, 4, 1),
                stationMemberRepo.findById(member).orElseThrow().joinDate());
        assertEquals("\"1978-03-04\"", storedValue(member, birthday));
    }

    /** A birth date written month first with dashes and a two-digit year reaches the profile. */
    @Test
    void aMonthFirstDashedBirthDateIsRead() {
        int birthday = field("Geburtstag", FieldType.DATE);
        String csv = "Vorname;Name;Geburtstag\nMax;Müller;03-16-60\n";

        importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Geburtstag", "field:" + birthday)),
                List.of());

        assertEquals("\"1960-03-16\"", storedValue(onlyMember(), birthday));
    }

    /** One day past the twelfth is enough to read a whole column of slashed days day first. */
    @Test
    void anAutomaticFormatIsDetectedOverTheWholeColumn() {
        String csv = "Vorname;Name;Eintritt\nMax;Müller;01/04/19\nLena;Meier;13/05/20\n";

        importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Eintritt", "joinDate")),
                List.of());

        var joined = stationMemberRepo.findByStation(station.id()).stream()
                .map(member -> member.joinDate())
                .collect(Collectors.toSet());
        assertEquals(Set.of(LocalDate.of(2019, 4, 1), LocalDate.of(2020, 5, 13)), joined);
    }

    /** A cell no date reads leaves the member joining on the day of the import, as without the column. */
    @Test
    void anUnreadableJoinDateLeavesTheDayOfTheImport() {
        String csv = "Vorname;Name;Eintritt\nMax;Müller;irgendwann\n";

        importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Eintritt", "joinDate")),
                List.of());

        assertEquals(
                LocalDate.now(),
                stationMemberRepo.findById(onlyMember()).orElseThrow().joinDate());
    }

    private ColumnMapping map(String column, String target) {
        return new ColumnMapping(column, target, 0, " ", Map.of(), "", 0);
    }

    /** A question of this station, named apart from every other test's so the station can hold them all. */
    private int field(String name, FieldType type) {
        String unique = name + " " + NAMES.incrementAndGet();
        var created =
                profileFieldRepo.create(station.id(), unique, type, ProfileFieldConfig.empty(), false, false, null);
        profileFieldRepo.assignToRole(created.id(), ProfileFieldScope.MEMBER, 99, null, null, null);
        return created.id();
    }

    private String storedValue(int memberId, int fieldId) {
        return profileFieldRepo.findValues(memberId).stream()
                .filter(value -> value.fieldId() == fieldId)
                .map(value -> value.value())
                .findFirst()
                .orElseThrow(() -> new AssertionError("nothing was written for field " + fieldId));
    }

    private int guardian() {
        return stationMemberRepo.findByStation(station.id()).stream()
                .filter(member -> member.userType() == StationUserType.GUARDIAN)
                .findFirst()
                .orElseThrow(() -> new AssertionError("nobody joined as a guardian"))
                .id();
    }

    private int onlyMember() {
        var members = stationMemberRepo.findByStation(station.id());
        assertEquals(1, members.size(), "exactly one person was read in");
        return members.getFirst().id();
    }

    /**
     * A telephone number is text, whatever it looks like.
     *
     * <p>01700000000 is not a JSON value: it reads as a number with a leading zero, which JSON does
     * not allow, and the database refused the whole import over it. The reported fault, and this is
     * its guard.
     */
    @Test
    void aPhoneNumberSurvivesBeingImported() {
        int phone = field("Mobilnummer", FieldType.TEXT);
        String csv = "Vorname;Name;Telefon\nMax;Müller;01700000000\n";

        var result = importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Telefon", "field:" + phone)),
                List.of());

        assertEquals(1, result.membersCreated());
        assertEquals("\"01700000000\"", storedValue(onlyMember(), phone), "kept as the text it is");
    }

    /** A surname is not JSON either, and quotes inside one must not break the document. */
    @Test
    void textWithQuotesIsStoredAsText() {
        int nickname = field("Spitzname", FieldType.TEXT);
        String csv = "Vorname;Name;Spitzname\nMax;Müller;der \"Lange\"\n";

        importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Spitzname", "field:" + nickname)),
                List.of());

        assertEquals("\"der \\\"Lange\\\"\"", storedValue(onlyMember(), nickname));
    }

    /** What a cell means follows the question it answers. */
    @Test
    void datesNumbersAndYesNoAreStoredAsWhatTheyAre() {
        int birthday = field("Geburtstag", FieldType.DATE);
        int shoes = field("Schuhgröße", FieldType.NUMBER);
        int juleica = field("Juleica", FieldType.BOOLEAN);
        String csv = "Vorname;Name;Geburtstag;Schuhe;Juleica\nMax;Müller;04.03.2011;42;Ja\n";

        importMembers(
                station.id(),
                csv,
                ";",
                List.of(
                        map("Vorname", "firstName"),
                        map("Name", "lastName"),
                        map("Geburtstag", "field:" + birthday),
                        map("Schuhe", "field:" + shoes),
                        map("Juleica", "field:" + juleica)),
                List.of());

        int member = onlyMember();
        assertEquals("\"2011-03-04\"", storedValue(member, birthday), "a German date is stored as an ISO one");
        assertEquals("42", storedValue(member, shoes));
        assertEquals("true", storedValue(member, juleica));
    }

    /** Spaces around a cell are how a spreadsheet looks, not part of the answer. */
    @Test
    void spacesAroundACellAreNotPartOfIt() {
        int nickname = field("Spitzname", FieldType.TEXT);
        String csv = "Vorname;Name;Spitzname\n  Max  ;  Müller  ;  Maxi  \n";

        importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Spitzname", "field:" + nickname)),
                List.of());

        int member = onlyMember();
        var account = accountRepo
                .findById(stationMemberRepo.findById(member).orElseThrow().accountId())
                .orElseThrow();
        assertEquals("Max", account.firstName());
        assertEquals("Müller", account.lastName());
        assertEquals("\"Maxi\"", storedValue(member, nickname));
    }

    /** The same list read twice leaves one of each, matched on the address, and updates them the second time. */
    @Test
    void aSecondReadingRecognisesPeopleByTheirAddress() {
        String csv = "Vorname;Name;Email\nMax;Müller;max@example.com\n";
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Email", "email"));

        importMembers(station.id(), csv, ";", mappings, List.of());
        var again = importMembers(station.id(), csv, ";", mappings, List.of());

        assertEquals(0, again.membersCreated(), "nobody new the second time");
        assertEquals(1, again.membersUpdated(), "the member already here is updated");
        assertEquals(1, stationMemberRepo.findByStation(station.id()).size());
    }

    /**
     * Somebody with an account at another station of this instance is new to this one: the row is taken
     * in with everything it carries, and the owner of the account is asked to link it. Reading the list
     * again recognises the member waiting for that answer.
     */
    @Test
    void somebodyFromAnotherStationIsTakenInAndAskedToLink() {
        int phone = field("Mobilnummer", FieldType.TEXT);
        var elsewhere = stationRepo.create("ImportElsewhere");
        var account = accountRepo.create("anna@example.com", "Anna", "Schmidt");
        var theirs = stationMemberRepo.create(elsewhere.id(), account.id());
        String csv = "Vorname;Name;Email;Telefon\nAnna;Schmidt;anna@example.com;01700000000\n";
        var mappings = List.of(
                map("Vorname", "firstName"),
                map("Name", "lastName"),
                map("Email", "email"),
                map("Telefon", "field:" + phone));
        try {
            var result = importMembers(station.id(), csv, ";", mappings, List.of());
            var again = importMembers(station.id(), csv, ";", mappings, List.of());

            assertEquals(1, result.membersCreated());
            var member = stationMemberRepo.findById(onlyMember()).orElseThrow();
            assertNull(member.accountId(), "the account is not attached before its owner agrees");
            assertEquals("\"01700000000\"", storedValue(member.id(), phone));
            assertEquals(0, again.membersCreated(), "the member waiting for the answer is recognised");
        } finally {
            stationMemberRepo.delete(theirs.id());
            accountRepo.delete(account.id());
        }
    }

    /**
     * Without an address, the name decides, and only within this station.
     *
     * <p>A youth list rarely carries addresses for the children on it. Read twice without this, every
     * child would be on the books twice over.
     */
    @Test
    void aSecondReadingRecognisesPeopleByTheirNameWhenNoAddressIsGiven() {
        String csv = "Vorname;Name\nMax;Müller\n";
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));

        importMembers(station.id(), csv, ";", mappings, List.of());
        var again = importMembers(station.id(), "Vorname;Name\n  max  ;  MÜLLER  \n", ";", mappings, List.of());

        assertEquals(0, again.membersCreated(), "spelling and spacing do not make a second person");
        assertEquals(1, stationMemberRepo.findByStation(station.id()).size());
    }

    /** A row struck out in the preview is walked past. */
    @Test
    void aRowStruckOutIsNotImported() {
        String csv = "Vorname;Name\nMax;Müller\nLena;Fischer\n";
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));

        var result = importMembers(station.id(), csv, ";", mappings, List.of(0));

        assertEquals(1, result.membersCreated());
        var members = stationMemberRepo.findByStation(station.id());
        var account = accountRepo.findById(members.getFirst().accountId()).orElseThrow();
        assertEquals("Lena", account.firstName(), "the first row was the one struck out");
    }

    /**
     * The telephone number of a parent is text as much as the member's own is.
     *
     * <p>The reported fault, and the second of its kind: the member's own answers were put through
     * the conversion, the parent's telephone number was written straight to the database and ended
     * the reading in an error. A youth list carries a parent on nearly every row, so this was the
     * common case rather than the rare one.
     */
    @Test
    void theTelephoneNumberOfAParentSurvivesToo() {
        var phoneField = profileFieldRepo.create(
                station.id(), "Mobilnummer", FieldType.TEXT, ProfileFieldConfig.empty(), false, false, null);
        profileFieldRepo.assignToRole(phoneField.id(), ProfileFieldScope.GUARDIAN, 99, null, null, null);
        int phone = phoneField.id();
        String csv = "Vorname;Name;Kontakt;Telefon;Kontakt Email\n"
                + "Lena;Sommer;Rita Sommer;01700000000;rita@example.com\n";

        var result = importMembers(
                station.id(),
                csv,
                ";",
                List.of(
                        map("Vorname", "firstName"),
                        map("Name", "lastName"),
                        map("Kontakt", "manager:1:firstName"),
                        map("Telefon", "manager:1:phone"),
                        map("Kontakt Email", "manager:1:email")),
                List.of());

        assertEquals(1, result.membersCreated());
        assertEquals(1, result.managersCreated(), "the parent joined as a guardian");
        assertEquals("\"01700000000\"", storedValue(guardian(), phone), "kept as the text it is");
        assertEquals(1, result.managersLinked(), "and was linked to their child");
    }

    /**
     * A parent the list gives no address for is a parent all the same.
     *
     * <p>A contact without one used to be dropped where it stood: nobody written down, nobody linked,
     * and nothing reported about it. A youth list gives a telephone number far more often than an address.
     */
    @Test
    void aParentWithoutAnAddressIsStillWrittenDown() {
        String csv = "Vorname;Name;Kontakt;Telefon\nLena;Sommer;Rita Sommer;01700000000\n";

        var result = importMembers(
                station.id(),
                csv,
                ";",
                List.of(
                        map("Vorname", "firstName"),
                        map("Name", "lastName"),
                        map("Kontakt", "manager:1:firstName"),
                        map("Telefon", "manager:1:phone")),
                List.of());

        assertEquals(1, result.managersCreated());
        assertEquals(1, result.managersLinked());
    }

    /**
     * A contact given in one column is two names, not one.
     *
     * <p>The wizard points a column headed "Kontakt" at the given name by itself, which left the
     * surname empty and the child's standing in for it: "Rita Sommer Sommer".
     */
    @Test
    void aWholeNameInOneColumnIsReadAsTwo() {
        String csv = "Vorname;Name;Kontakt\nLena;Sommer;Rita Sommer\n";

        importMembers(
                station.id(),
                csv,
                ";",
                List.of(map("Vorname", "firstName"), map("Name", "lastName"), map("Kontakt", "manager:1:firstName")),
                List.of());

        var account = accountRepo
                .findById(stationMemberRepo.findById(guardian()).orElseThrow().accountId())
                .orElseThrow();
        assertEquals("Rita", account.firstName());
        assertEquals("Sommer", account.lastName());
    }

    /**
     * Whatever a question is for, a cell answering it either reaches the database or is named in a
     * warning, and never fails the import.
     *
     * <p>An answer is held as JSON and a cell is not JSON, so every kind of question has to be
     * converted before it is stored. This walks all of them with a cell that is awkward for each: a
     * leading zero is not a JSON number, and it is neither a date nor a yes, so those two leave it
     * out. An age is left out of the walk: it counts itself from a date and takes no cell at all.
     */
    @Test
    void everyKindOfQuestionKeepsOrNamesAnAwkwardCell() {
        var types = FieldTypes.PROFILE.stream().filter(FieldType::holdsValue).toList();
        var mappings = new ArrayList<ColumnMapping>(List.of(map("Vorname", "firstName"), map("Name", "lastName")));
        var fieldsByType = new LinkedHashMap<FieldType, Integer>();
        var header = new StringBuilder("Vorname;Name");
        var row = new StringBuilder("Max;Müller");
        for (var type : types) {
            int id = field(type.name(), type);
            fieldsByType.put(type, id);
            header.append(';').append(type.name());
            row.append(";01700000000");
            mappings.add(map(type.name(), "field:" + id));
        }

        var result = importMembers(station.id(), header + "\n" + row + "\n", ";", mappings, List.of());

        assertEquals(1, result.membersCreated());
        int member = onlyMember();
        for (var entry : fieldsByType.entrySet()) {
            boolean kept =
                    profileFieldRepo.findValues(member).stream().anyMatch(value -> value.fieldId() == entry.getValue());
            boolean named = result.warnings().stream()
                    .anyMatch(
                            warning -> warning.contains("Feld " + entry.getKey().name() + " "));
            assertNotEquals(kept, named, "a " + entry.getKey() + " question either kept its answer or named it");
        }
    }

    /** The preview shows where each row came from, which is what striking one out refers to. */
    @Test
    void thePreviewNumbersItsRowsAndMarksTheStruckOutOnes() {
        String csv = "Vorname;Name\nMax;Müller\nLena;Fischer\n";
        var mappings = List.of(map("Vorname", "firstName"), map("Name", "lastName"));

        var preview = service.preview(station.id(), csv, ";", WrittenDay.Format.AUTO, mappings, List.of(1), null);

        assertEquals(2, preview.members().size(), "both are shown, one of them struck out");
        assertEquals(0, preview.members().getFirst().row());
        assertFalse(preview.members().getFirst().ignored());
        assertTrue(preview.members().get(1).ignored());
    }
}

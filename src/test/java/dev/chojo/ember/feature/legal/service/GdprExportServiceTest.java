/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.legal.service;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.attendance.entity.AttendanceEntry;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.finance.service.FinanceMemberFiles;
import dev.chojo.ember.feature.knowledgebase.service.KbFileStorageService;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.messages.service.MessageFixtures;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.signing.service.SignatureImageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import tools.jackson.databind.node.StringNode;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GdprExportServiceTest extends RepositoryTestBase {
    private static GdprExportService gdprService;
    private static Account account;
    private static int stationId;
    private static StationMember member;

    @Test
    @Order(1)
    void setup() {
        gdprService = new GdprExportService(
                accountRepo,
                stationMemberRepo,
                memberLookupService,
                mock(KbFileStorageService.class),
                memberDocumentRepo,
                mock(DocumentService.class),
                mock(SignatureImageService.class),
                mock(FinanceMemberFiles.class),
                new LendingCartRepository());

        account = accountRepo.create("gdpr-test@example.com", "Max", "Mustermann", true);
        assertNotNull(account);

        var station = stationRepo.create("Teststation");
        stationId = station.id();

        member = stationMemberRepo.create(stationId, account.id());
        assertNotNull(member);

        accountRepo.createSession(
                account.id(),
                "test-token-gdpr",
                Instant.now().plus(1, ChronoUnit.HOURS),
                "Mozilla/5.0 Test Agent",
                null);

        var field = profileFieldRepo.create(
                stationId, "Telefon", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.setValue(member.id(), field.id(), StringNode.valueOf("0151 12345678"));

        var group = memberGroupRepo.create(stationId, "Anfänger");
        memberGroupRepo.addMember(group.id(), member.id());

        var template = attendanceRepo.createTemplate(stationId, "Test Template");
        var session = attendanceRepo.createSession(
                template.id(), Instant.now().minus(1, ChronoUnit.HOURS), Instant.now(), null, "Test Session", null);
        attendanceRepo.createEntry(
                session.id(),
                member.id(),
                AttendanceEntry.AttendanceStatus.PRESENT,
                AttendanceEntry.EntrySource.EXPECTED);

        var event = eventRepo.create(
                stationId,
                "Test Event",
                "Description",
                StationEvent.EventType.ONE_TIME,
                null,
                Instant.now(),
                Instant.now().plus(2, ChronoUnit.HOURS),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        eventRegistrationRepo.create(event.id(), member.id(), LocalDate.now(), RegistrationStatus.ACCEPTED, null);

        attendanceRepo.createAbsence(
                member.id(), LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), "Urlaub", null);
    }

    @Test
    @Order(10)
    void exportAccountDataContainsAccount() {
        var data = gdprService.exportAccountData(account.id());
        assertNotNull(data);
        assertEquals("GDPR/DSGVO Data Export", data.get("exportType"));

        @SuppressWarnings("unchecked")
        var accountData = (Map<String, Object>) data.get("account");
        assertNotNull(accountData);
        assertEquals("gdpr-test@example.com", accountData.get("email"));
        assertEquals("Max", accountData.get("firstName"));
        assertEquals("Mustermann", accountData.get("lastName"));
    }

    @Test
    @Order(11)
    void exportAccountDataContainsSessionsViaAccountTables() {
        var data = gdprService.exportAccountData(account.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("accountTables");
        assertNotNull(tables);
        var sessions = tables.get("account_session");
        assertNotNull(sessions, "account_session should be in accountTables for an ACCOUNT_ID identity");
        assertFalse(sessions.isEmpty());
        assertTrue(sessions.stream().anyMatch(s -> "Mozilla/5.0 Test Agent".equals(s.get("user_agent"))));
    }

    @Test
    @Order(12)
    void exportAccountDataContainsStationMemberships() {
        var data = gdprService.exportAccountData(account.id());
        @SuppressWarnings("unchecked")
        var memberships = (List<Map<String, Object>>) data.get("stationMemberships");
        assertNotNull(memberships);
        assertEquals(1, memberships.size());

        var membership = memberships.getFirst();
        assertEquals(member.id(), membership.get("memberId"));
        assertEquals(stationId, membership.get("stationId"));
    }

    /** The export holds the account's own messages and the conversations it is in, never what others wrote. */
    @Test
    @Order(13)
    void exportAccountDataContainsOwnMessagesOnly() {
        var other = accountRepo.create("gdpr-other@example.com", "Erika", "Musterfrau", true);
        stationMemberRepo.create(stationId, other.id());
        var messages = MessageFixtures.build();
        var direct = messages.conversations().openDirect(account.id(), other.uid());
        messages.messages().send(account.id(), direct.uid(), "Meine Nachricht", null);
        messages.messages().send(other.id(), direct.uid(), "Ihre Nachricht", null);

        var data = gdprService.exportAccountData(account.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("accountTables");

        var written =
                tables.get("message").stream().map(row -> row.get("content")).toList();
        assertEquals(List.of("Meine Nachricht"), written);
        assertEquals(1, tables.get("conversation_member").size());
    }

    @Test
    @Order(20)
    void exportMemberDataContainsProfileFieldValues() {
        var data = gdprService.exportMemberData(member.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("memberTables");
        assertNotNull(tables);
        var values = tables.get("profile_field_value");
        assertNotNull(values, "profile_field_value should be in memberTables");
        assertFalse(values.isEmpty());
    }

    @Test
    @Order(21)
    void exportMemberDataContainsGroupMembership() {
        var data = gdprService.exportMemberData(member.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("memberTables");
        var groups = tables.get("member_group_entry");
        assertNotNull(groups);
        assertFalse(groups.isEmpty());
    }

    @Test
    @Order(22)
    void exportMemberDataContainsAttendance() {
        var data = gdprService.exportMemberData(member.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("memberTables");
        var attendance = tables.get("attendance_entry");
        assertNotNull(attendance);
        assertFalse(attendance.isEmpty());
        assertTrue(attendance.stream().anyMatch(a -> "PRESENT".equals(a.get("status"))));
    }

    @Test
    @Order(23)
    void exportMemberDataContainsEventRegistrations() {
        var data = gdprService.exportMemberData(member.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("memberTables");
        var regs = tables.get("event_registration");
        assertNotNull(regs);
        assertFalse(regs.isEmpty());
    }

    @Test
    @Order(24)
    void exportMemberDataContainsAbsences() {
        var data = gdprService.exportMemberData(member.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("memberTables");
        var absences = tables.get("member_absence");
        assertNotNull(absences);
        assertFalse(absences.isEmpty());
        assertTrue(absences.stream().anyMatch(a -> "Urlaub".equals(a.get("reason"))));
    }

    /** The gear a member borrowed from their station is theirs to see, whoever made the loan. */
    @Test
    @Order(25)
    void exportMemberDataContainsTheirLoans() {
        var loan = new LendingRepository()
                .createBorrowerLoan(
                        stationRepo.requireUid(stationId),
                        new LoanBorrower.Member(member.id(), "Max Mustermann"),
                        LocalDate.of(2026, 12, 20),
                        LocalDate.of(2026, 12, 22),
                        null,
                        "Zeltlager",
                        null);

        var data = gdprService.exportMemberData(member.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("memberTables");
        var loans = tables.get("lending_request");
        assertNotNull(loans, "lending_request should be in memberTables");
        assertTrue(loans.stream().anyMatch(row -> Integer.valueOf(loan.id()).equals(row.get("id"))));
    }

    /**
     * A member's own list of gear to borrow holds what they are about to ask for, so it is theirs to see: the list
     * with its days, occasion and note among their tables, and its lines beside it. The station's list for its
     * partners is no member's and stays out.
     */
    @Test
    @Order(24)
    void exportMemberDataContainsTheMembersOwnListOfGearToBorrow() {
        var lists = new LendingCartRepository();
        var own = CartOwner.member(stationId, member.id());
        var stationUid = stationRepo.findById(stationId).orElseThrow().uid();
        lists.setDetails(own, LocalDate.of(2030, 6, 12), null, "Zeltlager", "Abholung Freitag");
        lists.addLine(own, stationUid, 7, 3, null, null, 4, "Bierbänke", "Bank", null);
        lists.addLine(CartOwner.station(stationId), stationUid, 9, null, null, null, 1, "Zelte", "", null);

        var data = gdprService.exportMemberData(member.id());
        @SuppressWarnings("unchecked")
        var tables = (Map<String, List<Map<String, Object>>>) data.get("memberTables");
        var list = tables.get("lending_cart");
        assertNotNull(list, "lending_cart should be in memberTables");
        assertEquals(1, list.size());
        assertEquals("Zeltlager", list.getFirst().get("occasion"));
        assertEquals("Abholung Freitag", list.getFirst().get("note"));
        @SuppressWarnings("unchecked")
        var lines = (List<Map<String, Object>>) data.get("lendingListLines");
        assertEquals(1, lines.size());
        assertEquals("Bierbänke", lines.getFirst().get("inventoryName"));
        assertEquals("Bank", lines.getFirst().get("lineName"));
        assertEquals(4, lines.getFirst().get("quantity"));
    }

    @Test
    @Order(30)
    void exportMemberDataReturnsEmptyForNonexistentMember() {
        var data = gdprService.exportMemberData(99999);
        assertTrue(data.isEmpty());
    }

    @Test
    @Order(31)
    void exportAccountDataForNonexistentAccountReturnsMinimalData() {
        var data = gdprService.exportAccountData(99999);
        assertNotNull(data);
        assertNull(data.get("account"));
        @SuppressWarnings("unchecked")
        var memberships = (List<?>) data.get("stationMemberships");
        assertTrue(memberships.isEmpty());
    }

    /**
     * The per-table payload lives under {@code memberTables}, keyed by table name and driven by the
     * export identity columns in the data tracking.
     */
    @Test
    @Order(40)
    void exportMemberDataContainsExpectedEnvelopeKeys() {
        var data = gdprService.exportMemberData(member.id());
        for (var key : List.of("memberId", "stationId", "former", "memberTables", "memberUidTables")) {
            assertTrue(data.containsKey(key), "Missing envelope key: " + key);
        }
    }

    /**
     * A document hangs off a binding table rather than off a column naming its member, so the
     * metadata-driven part of the export cannot reach it. What somebody asks for when they ask for
     * their data includes the documents held about them, the withheld ones included.
     */
    @Test
    @Order(41)
    void exportMemberDataCarriesTheDocumentsHeldAboutThem() {
        memberDocumentRepo.create(
                stationId,
                "Einverstaendnis",
                "einverstaendnis.pdf",
                "application/pdf",
                12,
                false,
                true,
                Uploader.member(member.id()),
                List.of(member.id()));
        memberDocumentRepo.create(
                stationId,
                "Vermerk",
                "vermerk.pdf",
                "application/pdf",
                12,
                true,
                false,
                Uploader.member(member.id()),
                List.of(member.id()));

        var data = gdprService.exportMemberData(member.id());

        @SuppressWarnings("unchecked")
        var documents = (List<Map<String, Object>>) data.get("documents");
        assertNotNull(documents, "the export names the documents");
        var titles = documents.stream().map(document -> document.get("title")).toList();
        assertTrue(titles.contains("Einverstaendnis"));
        assertTrue(titles.contains("Vermerk"), "a document withheld in the interface is still data held about them");
    }

    /** The signature picture is kept in the account's file store, so the archive carries it as a file of its own. */
    @Test
    @Order(42)
    void theArchiveCarriesTheSavedSignaturePicture() throws IOException {
        byte[] picture = {(byte) 0x89, 'P', 'N', 'G'};
        var signatureImages = mock(SignatureImageService.class);
        when(signatureImages.image(account.id())).thenReturn(Optional.of(picture));
        var withPicture = new GdprExportService(
                accountRepo,
                stationMemberRepo,
                memberLookupService,
                mock(KbFileStorageService.class),
                memberDocumentRepo,
                mock(DocumentService.class),
                signatureImages,
                mock(FinanceMemberFiles.class),
                new LendingCartRepository());

        var entries = new HashMap<String, byte[]>();
        try (var zip =
                new ZipInputStream(new ByteArrayInputStream(withPicture.exportAccountDataAsZip(account.id(), "de")))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                entries.put(entry.getName(), zip.readAllBytes());
            }
        }

        assertArrayEquals(picture, entries.get("files/signature.png"));
    }
}

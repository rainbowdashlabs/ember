/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.legal.service;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import dev.chojo.ember.feature.finance.entity.StatementFileFormat;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.finance.service.FinanceMemberFiles;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.knowledgebase.service.KbFileStorageService;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.signing.service.SignatureImageService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * A member's personal data export carries their own finances: their bank details, the bookings naming them, their
 * reimbursements with the receipt files, their dues, and the documents issued to them with their files. The
 * station's own records that name nobody, such as its accounts, stay out.
 */
class FinanceGdprExportTest extends RepositoryTestBase {
    private static final LocalDate DAY = LocalDate.of(2026, 5, 4);
    private static final byte[] RECEIPT = "%PDF-1.4 receipt\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] DONATION = "%PDF-1.4 donation\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] DUES_INVOICE = "%PDF-1.4 dues invoice\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PAID_COPY = "%PDF-1.4 dues invoice paid\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] OTHER_RECEIPT = "%PDF-1.4 other receipt\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] OTHER_DONATION = "%PDF-1.4 other donation\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final String MAILED_TO = "erna@example.org";
    private static GdprExportService export;
    private static Station station;
    private static Account account;
    private static Account otherAccount;
    private static StationMember member;
    private static StationMember other;

    @BeforeAll
    static void setup() {
        DocumentService documents = newDocumentService();
        export = new GdprExportService(
                accountRepo,
                stationMemberRepo,
                memberLookupService,
                mock(KbFileStorageService.class),
                memberDocumentRepo,
                documents,
                mock(SignatureImageService.class),
                new FinanceMemberFiles(new FinanceDocumentRepository(), memberDocumentRepo, documents),
                new LendingCartRepository());
        station = stationRepo.create("Finance Export Station");
        account = accountRepo.create("finance-export@test.com", "Erna", "Export", true);
        member = stationMemberRepo.create(station.id(), account.id());
        otherAccount = accountRepo.create("finance-export-other@test.com", "Otto", "Other", true);
        other = stationMemberRepo.create(station.id(), otherAccount.id());
        int stationId = station.id();

        var holder = new FinanceHolderRepository()
                .create(
                        stationId,
                        new HolderDraft(
                                "Förderverein",
                                "Wachstraße 1",
                                null,
                                null,
                                ExemptionKind.EXEMPTION_NOTICE,
                                DAY,
                                null,
                                null,
                                null,
                                null,
                                null));
        var giro = new FinanceAccountRepository()
                .create(
                        stationId,
                        new AccountDraft(holder.id(), "Girokonto", AccountKind.BANK, null, null, null, false));
        var categories = new FinanceCategoryRepository();
        var fees = categories.create(stationId, new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        var gifts = categories.create(stationId, new CategoryDraft(null, "Spenden", CategoryDirection.INCOME, true));
        new FinanceAddressBookRepository().saveBank(member.id(), "Erna Export", "DE89370400440532013000", null);
        var bookings = new FinanceBookingRepository();
        var payment = bookings.create(booking(bookings, giro.id(), fees.id(), 6000, "Beitrag"));
        var gift = bookings.create(booking(bookings, giro.id(), gifts.id(), 2500, "Spende"));

        var receiptDocument = documents.storeInvoice(
                stationId, "Beleg", "beleg.pdf", "application/pdf", RECEIPT, Uploader.member(member.id()));
        var invoice = new FinanceInvoiceRepository()
                .create(stationId, receiptDocument.id(), InvoiceDirection.INCOMING, member.id(), null, null);
        new FinanceInvoiceRepository()
                .update(
                        invoice.id(),
                        invoice.status(),
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                member.id(),
                                null,
                                null,
                                null,
                                null,
                                1200L,
                                null,
                                null,
                                "Getränke"),
                        "Erna Export");
        new FinanceReimbursementRepository().create(stationId, member.id(), invoice.id(), "Getränke", 1200, null);

        var dues = new FinanceDuesRepository();
        int plan = dues.createPlan(stationId, giro.id(), fees.id(), "Beitrag 2026", 2026, 6000, DAY, member.id());
        int entry = dues.createEntry(plan, member.id(), "Erna Export", 6000).orElseThrow();
        new FinanceClaimRepository()
                .addPayment(
                        payment.id(),
                        new FinanceClaimRepository()
                                .findByDuesEntry(entry)
                                .orElseThrow()
                                .id());

        var financeDocuments = new FinanceDocumentRepository();
        var donationDocument = documents.storeInvoice(
                stationId, "SP-2026-0001", "sp.pdf", "application/pdf", DONATION, Uploader.member(member.id()));
        int number = financeDocuments.nextNumber(holder.id(), FinanceDocumentKind.DONATION_RECEIPT, 2026);
        int receipt = financeDocuments.create(new FinanceDocumentRepository.Issued(
                stationId,
                holder.id(),
                FinanceDocumentKind.DONATION_RECEIPT,
                2026,
                number,
                "SP-2026-0001",
                donationDocument.id(),
                null,
                member.id(),
                null,
                "Erna Export",
                "",
                "",
                2500,
                DAY,
                "Spende",
                null,
                member.id()));
        financeDocuments.addBooking(receipt, gift.id());

        var invoices = new FinanceInvoiceRepository();
        var duesInvoiceDocument = documents.storeInvoice(
                stationId, "RE-2026-0001", "re.pdf", "application/pdf", DUES_INVOICE, Uploader.member(member.id()));
        var duesInvoice = invoices.createBilling(
                stationId,
                duesInvoiceDocument.id(),
                new FinanceClaimRepository()
                        .findByDuesEntry(entry)
                        .orElseThrow()
                        .id(),
                member.id());
        invoices.describe(
                duesInvoice.id(),
                new InvoiceDraft(
                        InvoiceDirection.OUTGOING,
                        giro.id(),
                        fees.id(),
                        null,
                        member.id(),
                        null,
                        "RE-2026-0001",
                        DAY,
                        DAY,
                        6000L,
                        null,
                        null,
                        "Beitrag 2026"));
        int invoiceNumber = financeDocuments.nextNumber(holder.id(), FinanceDocumentKind.INVOICE, 2026);
        int issuedInvoice = financeDocuments.create(new FinanceDocumentRepository.Issued(
                stationId,
                holder.id(),
                FinanceDocumentKind.INVOICE,
                2026,
                invoiceNumber,
                "RE-2026-0001",
                duesInvoiceDocument.id(),
                duesInvoice.id(),
                member.id(),
                null,
                "Erna Export",
                "Musterweg 2",
                "",
                6000,
                DAY,
                "Beitrag 2026",
                null,
                member.id()));
        financeDocuments.addMail(issuedInvoice, MAILED_TO, member.id());
        documents.storePaidCopy(duesInvoiceDocument, PAID_COPY);

        var otherReceipt = documents.storeInvoice(
                stationId, "Beleg Otto", "otto.pdf", "application/pdf", OTHER_RECEIPT, Uploader.member(other.id()));
        var otherInvoice =
                invoices.create(stationId, otherReceipt.id(), InvoiceDirection.INCOMING, other.id(), null, null);
        new FinanceReimbursementRepository().create(stationId, other.id(), otherInvoice.id(), "Kuchen", 800, null);
        var otherDonation = documents.storeInvoice(
                stationId, "SP-2026-0002", "sp2.pdf", "application/pdf", OTHER_DONATION, Uploader.member(other.id()));
        int otherNumber = financeDocuments.nextNumber(holder.id(), FinanceDocumentKind.DONATION_RECEIPT, 2026);
        int otherReceiptDocument = financeDocuments.create(new FinanceDocumentRepository.Issued(
                stationId,
                holder.id(),
                FinanceDocumentKind.DONATION_RECEIPT,
                2026,
                otherNumber,
                "SP-2026-0002",
                otherDonation.id(),
                null,
                other.id(),
                null,
                "Otto Other",
                "",
                "otto@example.org",
                1000,
                DAY,
                "Spende",
                null,
                member.id()));
        financeDocuments.addMail(otherReceiptDocument, "otto@example.org", member.id());

        var years = new FinanceYearRepository();
        years.close(giro.id(), 2025, member.id(), 0);
        years.reopen(giro.id(), 2025, member.id(), "Beleg nachgetragen");
        var statements = new FinanceStatementRepository();
        statements.saveFormat(giro.id(), new FinanceStatementRepository.SavedFormat("SPARKASSE", null));
        var statement = statements.create(
                stationId,
                giro.id(),
                "auszug.csv",
                StatementFileFormat.CSV,
                0,
                member.id(),
                FinanceStatementService.fingerprinted(
                        List.of(new StatementEntry(DAY, 6000, "Beitrag", "Erna Export", null, ""))));
        statements.settle(statements.lines(statement.id()).getFirst().id(), StatementOutcome.SETTLED, payment.id());

        var partner = new FederationRepository().createPartner(stationId, UUID.randomUUID(), null, null, null);
        var mirror = new FinancePartnerRepository()
                .noteAccount(stationId, partner.id(), UUID.randomUUID(), "Jugendkasse", FinanceShareLevel.MANAGER);
        restrictionService.setAudience(
                RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS,
                mirror.id(),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.OR));
        new FinanceChangeRepository()
                .record(
                        new ChangeActor.Partner(partner.partnerStationId(), "Partnerwache", "Paula Partner"),
                        ChangeEntry.of(stationId, ChangeSubject.BOOKING, null, ChangeAction.CREATED, "2026-1")
                                .on(giro.id(), null));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
        accountRepo.delete(otherAccount.id());
    }

    /**
     * The member's own finance rows are exported: their bank details, bookings, invoices, reimbursement, dues, the
     * documents issued to them, and the accounts of partner stations they are named to keep, as their roles on the
     * station's own accounts are. Every finance table the tracking file leaves out of the export stays out, even
     * where it names the member, as a statement they uploaded or a year they reopened; what the people of a partner
     * station changed names no member here.
     */
    @Test
    void theExportCarriesTheMembersOwnFinances() throws IOException {
        var tables = memberTables();

        assertEquals(1, tables.get("finance_member_bank").size());
        assertEquals(2, tables.get("finance_booking").size());
        assertEquals(2, tables.get("finance_claim").size());
        assertEquals(1, tables.get("finance_reimbursement").size());
        assertEquals(1, tables.get("finance_dues_entry").size());
        assertEquals(2, tables.get("finance_document").size());
        assertEquals(
                1, tables.get("finance_partner_account_bookkeeper_restriction").size());
        var ignored = ignoredFinanceTables();
        assertTrue(ignored.containsAll(List.of(
                "finance_statement", "finance_statement_line", "finance_year_reopening", "finance_document_booking")));
        for (var table : ignored) assertFalse(tables.containsKey(table), table);
        assertTrue(tables.getOrDefault("finance_change", List.of()).isEmpty());
        for (var table : List.of("finance_claim", "finance_reimbursement", "finance_document")) {
            assertTrue(
                    tables.get(table).stream()
                            .allMatch(row -> Integer.valueOf(member.id()).equals(row.get("member_id"))),
                    () -> table + " holds another member's rows: " + tables.get(table));
        }
    }

    /** The mailings of the documents issued to the member are exported, and only theirs. */
    @Test
    void theExportCarriesTheMailsOfTheMembersDocuments() {
        var mails = (List<?>) export.exportMemberData(member.id()).get("financeDocumentMails");

        assertEquals(1, mails.size());
        var mail = (FinanceDocumentRepository.MemberMail) mails.getFirst();
        assertEquals(MAILED_TO, mail.sentTo());
        assertEquals("RE-2026-0001", mail.reference());
    }

    /** The finance tables the tracking file leaves out of a member's export. */
    private static List<String> ignoredFinanceTables() throws IOException {
        try (var tracking = FinanceGdprExportTest.class.getResourceAsStream("/data_tracking.json")) {
            var tables = Json.MAPPER.readTree(Objects.requireNonNull(tracking)).get("tables");
            return tables.propertyNames().stream()
                    .filter(name -> name.startsWith("finance_"))
                    .filter(name -> "IGNORED"
                            .equals(tables.get(name)
                                    .get("gdprExport")
                                    .get("status")
                                    .asString()))
                    .toList();
        }
    }

    /**
     * The archive carries the receipt of the reimbursement and the donation receipt and dues invoice issued to the
     * member, the dues invoice also as its stamped paid copy, and no file of another member.
     */
    @Test
    void theArchiveCarriesTheFinanceFiles() throws IOException {
        var entries = new HashMap<String, byte[]>();
        try (var zip =
                new ZipInputStream(new ByteArrayInputStream(export.exportAccountDataAsZip(account.id(), "de")))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                entries.put(entry.getName(), zip.readAllBytes());
            }
        }

        var finance = entries.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith("files/finance/"))
                .toList();
        assertEquals(4, finance.size());
        assertTrue(finance.stream().anyMatch(entry -> Arrays.equals(RECEIPT, entry.getValue())));
        assertTrue(finance.stream().anyMatch(entry -> Arrays.equals(DONATION, entry.getValue())));
        assertTrue(finance.stream().anyMatch(entry -> Arrays.equals(DUES_INVOICE, entry.getValue())));
        assertTrue(finance.stream()
                .anyMatch(entry -> Arrays.equals(PAID_COPY, entry.getValue())
                        && entry.getKey().contains("paid-re.pdf")));
        assertFalse(entries.values().stream()
                .anyMatch(data -> Arrays.equals(OTHER_RECEIPT, data) || Arrays.equals(OTHER_DONATION, data)));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, List<Map<String, Object>>> memberTables() {
        return (Map<String, List<Map<String, Object>>>)
                export.exportMemberData(member.id()).get("memberTables");
    }

    private static FinanceBooking booking(
            FinanceBookingRepository bookings, int accountId, int categoryId, long cents, String purpose) {
        return new FinanceBooking(
                0,
                station.id(),
                accountId,
                null,
                2026,
                bookings.nextNumber(accountId, 2026),
                DAY,
                cents,
                categoryId,
                null,
                member.id(),
                "Erna Export",
                purpose,
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
    }
}

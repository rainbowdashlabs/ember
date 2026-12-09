/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.legal.service;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deleting a member who has finance records: the booked records stay and lose the link to the member, their bank
 * details go, the files of the booked records can still be read, and their reimbursements that still run are
 * withdrawn with their receipts.
 */
class FinanceGdprDeletionTest extends RepositoryTestBase {
    private static final LocalDate DAY = LocalDate.of(2026, 5, 4);
    private static final byte[] PAID_RECEIPT = "%PDF-1.4 paid receipt\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] OPEN_RECEIPT = "%PDF-1.4 open receipt\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ISSUED = "%PDF-1.4 issued\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final String NAME = "Dirk Delete";

    private static DocumentService documents;
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int paidReceiptDocument;
    private static int openReceiptDocument;
    private static int issuedDocument;
    private static int paidReimbursement;
    private static int runningReimbursement;
    private static int runningInvoice;

    @BeforeAll
    static void setup() {
        documents = newDocumentService();
        station = stationRepo.create("Finance Deletion Station");
        account = accountRepo.create("finance-delete@test.com", "Dirk", "Delete", true);
        member = stationMemberRepo.create(station.id(), account.id());
        int stationId = station.id();
        int memberId = member.id();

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
        var gear = categories.create(stationId, new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        new FinanceAddressBookRepository().saveBank(memberId, NAME, "DE89370400440532013000", null);

        var bookings = new FinanceBookingRepository();
        var duesPayment = bookings.create(booking(bookings, giro.id(), fees.id(), 6000, "Beitrag"));
        var paidOut = bookings.create(booking(bookings, giro.id(), gear.id(), -1200, "Getränke"));

        var invoices = new FinanceInvoiceRepository();
        var reimbursements = new FinanceReimbursementRepository();
        var paidDocument = documents.storeInvoice(
                stationId, "Beleg", "beleg.pdf", "application/pdf", PAID_RECEIPT, Uploader.member(memberId));
        paidReceiptDocument = paidDocument.id();
        var paid = invoices.create(stationId, paidDocument.id(), InvoiceDirection.INCOMING, memberId, null, null);
        invoices.update(paid.id(), InvoiceStatus.INBOX, receipt(giro.id(), gear.id(), 1200), NAME)
                .orElseThrow();
        invoices.approve(paid.id());
        new FinanceClaimRepository()
                .addPayment(
                        paidOut.id(), invoices.findById(paid.id()).orElseThrow().claimId());
        paidReimbursement = reimbursements.create(stationId, memberId, paid.id(), "Getränke", 1200, null);

        var openDocument = documents.storeInvoice(
                stationId, "Beleg offen", "offen.pdf", "application/pdf", OPEN_RECEIPT, Uploader.member(memberId));
        openReceiptDocument = openDocument.id();
        var open = invoices.create(stationId, openDocument.id(), InvoiceDirection.INCOMING, memberId, null, null);
        invoices.update(open.id(), InvoiceStatus.INBOX, receipt(null, null, 800), NAME)
                .orElseThrow();
        runningInvoice = open.id();
        runningReimbursement = reimbursements.create(stationId, memberId, open.id(), "Kuchen", 800, null);

        var dues = new FinanceDuesRepository();
        int plan = dues.createPlan(stationId, giro.id(), fees.id(), "Beitrag 2026", 2026, 6000, DAY, memberId);
        int entry = dues.createEntry(plan, memberId, NAME, 6000).orElseThrow();
        new FinanceClaimRepository()
                .addPayment(
                        duesPayment.id(),
                        new FinanceClaimRepository()
                                .findByDuesEntry(entry)
                                .orElseThrow()
                                .id());
        int unpaidPlan = dues.createPlan(stationId, giro.id(), fees.id(), "Beitrag 2027", 2027, 6000, DAY, memberId);
        dues.createEntry(unpaidPlan, memberId, NAME, 6000).orElseThrow();

        var issued = documents.storeInvoice(
                stationId, "SP-2026-0001", "sp.pdf", "application/pdf", ISSUED, Uploader.member(memberId));
        issuedDocument = issued.id();
        var financeDocuments = new FinanceDocumentRepository();
        int number = financeDocuments.nextNumber(holder.id(), FinanceDocumentKind.DONATION_RECEIPT, 2026);
        financeDocuments.create(new FinanceDocumentRepository.Issued(
                stationId,
                holder.id(),
                FinanceDocumentKind.DONATION_RECEIPT,
                2026,
                number,
                "SP-2026-0001",
                issued.id(),
                null,
                memberId,
                null,
                NAME,
                "",
                "",
                2500,
                DAY,
                "Spende",
                null,
                memberId));

        new FinanceYearRepository().close(giro.id(), 2025, memberId, 0);

        newGdprDeletionService().anonymizeMember(memberId);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    /**
     * The booked rows stay, unlinked from the member, while the bank details go: bookings, the paid reimbursement,
     * the dues entries, the issued document, the dues plan and the closed year.
     */
    @Test
    void theBookedRecordsStayUnlinked() {
        assertEquals(2, count("finance_booking", "member_id IS NULL AND created_by IS NULL"));
        assertEquals(0, count("finance_booking", "member_id IS NOT NULL OR created_by IS NOT NULL"));
        assertEquals(1, count("finance_reimbursement", "id = " + paidReimbursement + " AND member_id IS NULL"));
        assertEquals(
                2, count("finance_dues_entry e JOIN finance_dues_plan p ON p.id = e.plan_id", "e.member_id IS NULL"));
        assertEquals(1, count("finance_document", "member_id IS NULL AND created_by IS NULL"));
        assertEquals(2, count("finance_dues_plan", "created_by IS NULL"));
        assertEquals(
                1, count("finance_closed_year c JOIN finance_account a ON a.id = c.account_id", "c.closed_by IS NULL"));
        assertEquals(0, count("finance_claim", "member_id IS NOT NULL"));
        assertTrue(new FinanceAddressBookRepository().bankOf(member.id()).isEmpty());
    }

    /** An unpaid dues entry keeps the name it was made out to, as the station's open claim. */
    @Test
    void anUnpaidDuesEntryKeepsItsName() {
        assertEquals(
                2,
                count(
                        "finance_dues_entry e JOIN finance_dues_plan p ON p.id = e.plan_id",
                        "e.member_name = '" + NAME + "'"));
    }

    /** The files of the paid receipt and the issued document can still be read. */
    @Test
    void theBookedFilesCanStillBeRead() {
        assertArrayEquals(PAID_RECEIPT, read(paidReceiptDocument));
        assertArrayEquals(ISSUED, read(issuedDocument));
    }

    /** The reimbursement that still ran is withdrawn, and its receipt goes with it. */
    @Test
    void aRunningReimbursementIsWithdrawnWithItsReceipt() {
        var running = new FinanceReimbursementRepository()
                .findById(station.id(), runningReimbursement)
                .orElseThrow();
        assertEquals(ReimbursementStatus.WITHDRAWN, running.status());
        assertTrue(new FinanceInvoiceRepository().findById(runningInvoice).isEmpty());
        assertTrue(memberDocumentRepo.findById(openReceiptDocument).isEmpty());
        var paid = new FinanceReimbursementRepository()
                .findById(station.id(), paidReimbursement)
                .orElseThrow();
        assertEquals(ReimbursementStatus.PAID, paid.status());
    }

    private static byte[] read(int documentId) {
        return documents
                .read(memberDocumentRepo.findById(documentId).orElseThrow())
                .orElseThrow();
    }

    private static long count(String from, String where) {
        String stationColumn = from.contains(" JOIN finance_dues_plan p")
                ? "p.station_id"
                : from.contains(" JOIN finance_account a") ? "a.station_id" : "station_id";
        return query("SELECT count(*) AS n FROM " + from + " WHERE " + stationColumn + " = :station_id AND (" + where
                        + ");")
                .single(call().bind("station_id", station.id()))
                .map(row -> row.getLong("n"))
                .first()
                .orElseThrow();
    }

    private static InvoiceDraft receipt(Integer accountId, Integer categoryId, long cents) {
        return new InvoiceDraft(
                InvoiceDirection.INCOMING,
                accountId,
                categoryId,
                null,
                member.id(),
                null,
                "",
                DAY,
                null,
                cents,
                null,
                null,
                "Getränke");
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
                NAME,
                purpose,
                null,
                member.id(),
                Instant.EPOCH,
                Instant.EPOCH);
    }
}

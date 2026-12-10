/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDonations;
import dev.chojo.ember.feature.finance.entity.FinanceOwnReceipt;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService;
import dev.chojo.ember.feature.finance.service.FinanceOwnDonationGuards;
import dev.chojo.ember.feature.finance.service.FinanceOwnDonationService;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A member's own donations: every member of a station with finances reads them and draws receipts, and a receipt's
 * file is reached only through the guard that checks it is addressed to the caller or a child they look after.
 */
class FinanceDonationRoutesTest {
    private static final int STATION = 31;

    private final FinanceOwnDonationService donations = mock(FinanceOwnDonationService.class);
    private final FinanceDocumentService documents = mock(FinanceDocumentService.class);
    private final FinanceDocumentRepository stored = mock(FinanceDocumentRepository.class);
    private final GuardianPolicy guardians = mock(GuardianPolicy.class);
    private final RouteHarness harness = RouteHarness.serving(
            new FinanceDonationRoutes(donations, new FinanceOwnDonationGuards(stored, guardians), documents));

    /** Every member reads their donations, and a station that switched its finances off answers none. */
    @Test
    void everyMemberReadsTheirDonations() {
        when(donations.donations(any())).thenReturn(new FinanceOwnDonations(List.of(), List.of("Ort"), List.of()));
        var session = harness.as(TestSessions.member(STATION));

        var read = json(harness.request(client -> client.get(PREFIX + "/finance/donations/mine", session)));

        assertEquals("Ort", read.get("addressFields").get(0).asText());

        harness.withModulesOff(StationModule.FINANCE);
        var switchedOff = harness.request(client -> client.get(PREFIX + "/finance/donations/mine", session));
        assertEquals(GeneralRefusal.MODULE_SWITCHED_OFF, refusalOf(switchedOff));
    }

    /** A signed-out caller reaches nothing. */
    @Test
    void signedOutCallersAreTurnedAway() {
        var listed = harness.request(client -> client.get(PREFIX + "/finance/donations/mine"));
        var drawn = harness.request(client -> client.post(
                PREFIX + "/finance/donations/mine/receipts", RouteHarness.body("{\"holderId\":2,\"year\":2026}")));

        assertEquals(401, listed.code());
        assertEquals(401, drawn.code());
        verify(donations, never()).donations(any());
        verify(donations, never()).issue(any(), anyInt(), anyInt());
    }

    /** A receipt is drawn for the holder and year of the request, and a refusal of the service reaches the caller. */
    @Test
    void aReceiptIsDrawnForTheRequest() {
        var receipt = new FinanceOwnReceipt(
                5, 2, FinanceDocumentKind.COLLECTIVE_RECEIPT, "SP-2026-0003", LocalDate.of(2026, 12, 6), 7500, 2026);
        when(donations.issue(any(), eq(2), eq(2026))).thenReturn(receipt);
        when(donations.issue(any(), eq(3), eq(2026))).thenThrow(FinanceRefusal.HOLDER_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var own = harness.request(client -> client.post(
                PREFIX + "/finance/donations/mine/receipts",
                RouteHarness.body("{\"holderId\":2,\"year\":2026}"),
                session));
        var foreign = harness.request(client -> client.post(
                PREFIX + "/finance/donations/mine/receipts",
                RouteHarness.body("{\"holderId\":3,\"year\":2026}"),
                session));

        assertEquals(201, own.code());
        assertEquals(7500, json(own).get("amountCents").asLong());
        assertEquals(FinanceRefusal.HOLDER_NOT_HERE, refusalOf(foreign));
    }

    /**
     * The file of a receipt is read only once the guard finds it at the caller's station, as a receipt, addressed
     * to somebody the caller acts for; an invoice addressed to the caller and a receipt of somebody else stay out.
     */
    @Test
    void aReceiptFileGoesThroughTheGuard() {
        int me = TestSessions.MEMBER_ID;
        when(stored.findById(STATION, 1))
                .thenReturn(Optional.of(document(1, FinanceDocumentKind.COLLECTIVE_RECEIPT, me)));
        when(stored.findById(STATION, 2)).thenReturn(Optional.of(document(2, FinanceDocumentKind.INVOICE, me)));
        when(stored.findById(STATION, 3))
                .thenReturn(Optional.of(document(3, FinanceDocumentKind.COLLECTIVE_RECEIPT, 99)));
        when(stored.findById(STATION, 4))
                .thenReturn(Optional.of(document(4, FinanceDocumentKind.DONATION_RECEIPT, null)));
        when(guardians.mayActFor(any(), eq(me))).thenReturn(true);
        when(documents.file(any())).thenReturn(new byte[] {'%', 'P', 'D', 'F'});
        var session = harness.as(TestSessions.member(STATION));

        var own = harness.request(client -> client.get(PREFIX + "/finance/donations/mine/receipts/1/file", session));
        var invoice =
                harness.request(client -> client.get(PREFIX + "/finance/donations/mine/receipts/2/file", session));
        var foreign =
                harness.request(client -> client.get(PREFIX + "/finance/donations/mine/receipts/3/file", session));
        var unnamed =
                harness.request(client -> client.get(PREFIX + "/finance/donations/mine/receipts/4/file", session));
        var elsewhere =
                harness.request(client -> client.get(PREFIX + "/finance/donations/mine/receipts/9/file", session));

        assertEquals(200, own.code());
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(invoice));
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(foreign));
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(unnamed));
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(elsewhere));
        verify(documents).file(any());
    }

    /**
     * The own document route serves receipts and invoices addressed to somebody the caller acts for, and refuses a
     * cancelled invoice and a document of somebody else.
     */
    @Test
    void ownDocumentsServeReceiptsAndInvoicesNotCancelled() {
        int me = TestSessions.MEMBER_ID;
        when(stored.findById(STATION, 1))
                .thenReturn(Optional.of(document(1, FinanceDocumentKind.COLLECTIVE_RECEIPT, me)));
        when(stored.findById(STATION, 2)).thenReturn(Optional.of(invoice(2, InvoiceStatus.OPEN, me)));
        when(stored.findById(STATION, 3)).thenReturn(Optional.of(invoice(3, InvoiceStatus.CANCELLED, me)));
        when(stored.findById(STATION, 4)).thenReturn(Optional.of(invoice(4, InvoiceStatus.PAID, 99)));
        when(stored.findById(STATION, 5))
                .thenReturn(Optional.of(addressedToEntry(invoice(5, InvoiceStatus.OPEN, null))));
        when(guardians.mayActFor(any(), eq(me))).thenReturn(true);
        when(documents.file(any())).thenReturn(new byte[] {'%', 'P', 'D', 'F'});
        var session = harness.as(TestSessions.member(STATION));

        var receipt = harness.request(client -> client.get(PREFIX + "/finance/documents/mine/1/file", session));
        var open = harness.request(client -> client.get(PREFIX + "/finance/documents/mine/2/file", session));
        var cancelled = harness.request(client -> client.get(PREFIX + "/finance/documents/mine/3/file", session));
        var foreign = harness.request(client -> client.get(PREFIX + "/finance/documents/mine/4/file", session));
        var entry = harness.request(client -> client.get(PREFIX + "/finance/documents/mine/5/file", session));

        assertEquals(200, receipt.code());
        assertEquals(200, open.code());
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(cancelled));
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(foreign));
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(entry));
        verify(documents, times(2)).file(any());
    }

    /** The same document addressed to an address book entry instead of a member. */
    private static FinanceDocument addressedToEntry(FinanceDocument document) {
        return new FinanceDocument(
                document.id(),
                document.stationId(),
                document.holderId(),
                document.kind(),
                document.year(),
                document.number(),
                document.reference(),
                document.documentId(),
                document.invoiceId(),
                document.invoiceStatus(),
                document.accountId(),
                null,
                8,
                "Lieferant",
                "",
                "",
                document.amountCents(),
                document.issuedOn(),
                "",
                document.fileName(),
                null,
                null,
                Instant.EPOCH,
                List.of());
    }

    private static FinanceDocument invoice(int id, InvoiceStatus status, @Nullable Integer memberId) {
        var base = document(id, FinanceDocumentKind.INVOICE, memberId);
        return new FinanceDocument(
                base.id(),
                base.stationId(),
                base.holderId(),
                base.kind(),
                base.year(),
                base.number(),
                "RE-2026-000" + id,
                base.documentId(),
                60 + id,
                status,
                7,
                memberId,
                null,
                base.recipientName(),
                "",
                "",
                base.amountCents(),
                base.issuedOn(),
                "",
                "re.pdf",
                null,
                null,
                Instant.EPOCH,
                List.of());
    }

    private static FinanceDocument document(int id, FinanceDocumentKind kind, @Nullable Integer memberId) {
        return new FinanceDocument(
                id,
                STATION,
                2,
                kind,
                2026,
                id,
                "SP-2026-000" + id,
                40 + id,
                null,
                null,
                null,
                memberId,
                null,
                "Mara Nager",
                "",
                "",
                7500,
                LocalDate.of(2026, 12, 6),
                "",
                "sp.pdf",
                null,
                null,
                Instant.EPOCH,
                List.of());
    }
}

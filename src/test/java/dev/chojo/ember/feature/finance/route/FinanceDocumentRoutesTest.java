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
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceDocumentGuards;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService;
import dev.chojo.ember.feature.finance.service.FinanceDuesGuards;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Finance document routes: the template list is no id, a receipt goes to its booking, and mailing checks the document first. */
class FinanceDocumentRoutesTest {
    private static final int STATION = 23;

    private final FinanceDocumentService documents = mock(FinanceDocumentService.class);
    private final FinanceDocumentGuards guards = mock(FinanceDocumentGuards.class);
    private final FinanceBookingGuards bookings = mock(FinanceBookingGuards.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FinanceDocumentRoutes(documents, guards, bookings, mock(FinanceDuesGuards.class)));

    /** Templates are no longer picked: the old list of a kind's templates is gone, and issuing sends no template. */
    @Test
    void templatesAreNotPicked() {
        var session = harness.as(TestSessions.member(STATION));

        var gone = harness.request(client -> client.get(PREFIX + "/finance/documents/templates?kind=INVOICE", session));

        assertNotEquals(200, gone.code());
        verify(guards, never()).requireDocument(any(), any(Integer.class));
    }

    /** A receipt is issued for the booking of the path; a document out of reach is not mailed. */
    @Test
    void receiptsAndMailsGoThroughTheirPath() {
        var booking = new FinanceBooking(
                7,
                STATION,
                1,
                null,
                2026,
                1,
                LocalDate.of(2026, 9, 1),
                12050,
                4,
                null,
                7,
                "Dora Donor",
                "Spende",
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
        when(bookings.requireBooking(any(), eq(7))).thenReturn(booking);
        when(documents.issueDonationReceipt(any(), eq(booking), any())).thenReturn(document());
        when(guards.requireDocument(any(), eq(9))).thenThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var issued = harness.request(
                client -> client.post(PREFIX + "/finance/bookings/7/receipt", RouteHarness.body("{}"), session));
        var outOfReach = harness.request(
                client -> client.post(PREFIX + "/finance/documents/9/send", RouteHarness.body("{}"), session));

        assertEquals(201, issued.code());
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(outOfReach));
        verify(documents, never()).send(any(), any(), isNull());
    }

    /**
     * The routes of a document go through the real guard, which finds the document and asks the service whether the
     * caller keeps the books of every account it concerns, before the file or the mail log is read; a station that
     * switched its finances off reaches none of them.
     */
    @Test
    void documentRoutesAskTheGuardFirst() {
        var service = mock(FinanceDocumentService.class);
        var stored = mock(FinanceDocumentRepository.class);
        var gated = RouteHarness.serving(new FinanceDocumentRoutes(
                service,
                new FinanceDocumentGuards(service, stored, mock(StationMemberRepository.class)),
                bookings,
                mock(FinanceDuesGuards.class)));
        when(stored.findById(STATION, 9)).thenReturn(Optional.of(document()));
        var session = gated.as(TestSessions.member(STATION));

        var file = gated.request(client -> client.get(PREFIX + "/finance/documents/9/file", session));
        var mails = gated.request(client -> client.get(PREFIX + "/finance/documents/9/mails", session));
        var detail = gated.request(client -> client.get(PREFIX + "/finance/documents/9", session));

        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(file));
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(mails));
        assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(detail));
        verify(service, never()).file(any());
        verify(service, never()).mails(any());

        gated.withModulesOff(StationModule.FINANCE);
        var switchedOff = gated.request(client -> client.get(PREFIX + "/finance/documents", session));
        assertEquals(GeneralRefusal.MODULE_SWITCHED_OFF, refusalOf(switchedOff));
        verify(service, never()).documents(any());
    }

    private static FinanceDocument document() {
        return new FinanceDocument(
                1,
                STATION,
                2,
                FinanceDocumentKind.DONATION_RECEIPT,
                2026,
                1,
                "SP-2026-0001",
                4,
                null,
                null,
                null,
                7,
                null,
                "Dora Donor",
                "",
                "",
                12050,
                LocalDate.of(2026, 10, 1),
                "Spende",
                "sp.pdf",
                null,
                null,
                Instant.EPOCH,
                List.of());
    }
}

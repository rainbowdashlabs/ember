/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.service.FinanceAddressBookGuards;
import dev.chojo.ember.feature.finance.service.FinanceAddressBookService;
import dev.chojo.ember.feature.finance.service.FinanceBankReads;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.header;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The address book routes hand the reader and the query on to the service and answer images as images. */
class FinanceAddressBookRoutesTest {
    private static final int STATION = 11;

    private final FinanceAddressBookService book = mock(FinanceAddressBookService.class);
    private final FinanceAddressBookGuards guards = mock(FinanceAddressBookGuards.class);
    private final FinanceBankReads reads = mock(FinanceBankReads.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceAddressBookRoutes(book, guards, reads));

    /** A payment code is answered as a PNG with the amount read from the query. */
    @Test
    void aPaymentCodeIsAPicture() {
        when(guards.requireCounterparty(any(), eq(3))).thenReturn(counterparty(3));
        when(book.counterpartyCode(any(), eq(1250L), eq("Rechnung"))).thenReturn(new byte[] {1, 2});
        var session = harness.as(TestSessions.member(STATION));

        var response = harness.request(client ->
                client.get(PREFIX + "/finance/counterparties/3/payment-code?amountCents=1250&text=Rechnung", session));

        assertTrue(header(response, "Content-Type").startsWith("image/png"));
    }

    /** An amount that is not a number is refused before anything is drawn. */
    @Test
    void anAmountThatIsNoNumberIsRefused() {
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(
                client -> client.get(PREFIX + "/finance/members/3/payment-code?amountCents=abc", session));

        assertEquals(FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE, refusalOf(refused));
    }

    /** Own bank details that were never given answer with no content; given ones are shown. */
    @Test
    void ownBankDetailsAreShownWhenGiven() {
        var session = harness.as(TestSessions.member(STATION));
        when(book.ownBank(any())).thenReturn(Optional.empty());
        assertEquals(
                204,
                harness.request(client -> client.get(PREFIX + "/finance/me/bank", session))
                        .code());

        when(book.ownBank(any()))
                .thenReturn(
                        Optional.of(new MemberBankDetails(1, "Mia", "DE89370400440532013000", null, Instant.EPOCH)));
        var shown = json(harness.request(client -> client.get(PREFIX + "/finance/me/bank", session)));

        assertEquals("Mia", shown.get("accountHolder").asText());
    }

    /** Removing a counterparty takes the books of a whole account and hands its id to the service. */
    @Test
    void removingACounterpartyGoesToTheService() {
        when(guards.requireCounterpartyToChange(any(), eq(5))).thenReturn(counterparty(5));
        var session = harness.as(TestSessions.member(STATION));

        var response = harness.request(client -> client.delete(PREFIX + "/finance/counterparties/5", null, session));

        assertEquals(204, response.code());
        verify(book).delete(eq(counterparty(5)), any());
    }

    /** An entry of another station answers as not being there and nothing is drawn. */
    @Test
    void anEntryOfAnotherStationIsNotHere() {
        when(guards.requireCounterparty(any(), eq(9))).thenThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(client -> client.get(PREFIX + "/finance/counterparties/9/payment-code", session));

        assertEquals(FinanceRefusal.COUNTERPARTY_NOT_HERE, refusalOf(refused));
        verify(book, never()).counterpartyCode(any(), any(), any());
    }

    /**
     * One entry is read through the bank reads, which decide on a fund bookkeeper's payee; a payment code asks them
     * first, so a refused read draws nothing.
     */
    @Test
    void oneEntryAndItsCodeGoThroughTheBankReads() {
        when(guards.requireCounterparty(any(), eq(3))).thenReturn(counterparty(3));
        when(reads.counterparty(any(), eq(counterparty(3)))).thenReturn(counterparty(3));
        doThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE.raise()).when(reads).requireCounterpartyCode(any(), any());
        var session = harness.as(TestSessions.member(STATION));

        var one = harness.request(client -> client.get(PREFIX + "/finance/counterparties/3", session));
        var code = harness.request(client -> client.get(PREFIX + "/finance/counterparties/3/payment-code", session));

        assertEquals(200, one.code());
        assertEquals(FinanceRefusal.COUNTERPARTY_NOT_HERE, refusalOf(code));
        verify(book, never()).counterpartyCode(any(), any(), any());
    }

    /** Changing an entry or a member's bank details asks for the books of a whole account. */
    @Test
    void changesAskForTheBooksOfAWholeAccount() {
        when(guards.requireCounterpartyToChange(any(), eq(3))).thenReturn(counterparty(3));
        when(guards.requireMemberToChange(any(), eq(7))).thenReturn(7);
        var session = harness.as(TestSessions.member(STATION));

        harness.request(
                client -> client.put(PREFIX + "/finance/counterparties/3", body("{\"name\":\"Lieferant\"}"), session));
        harness.request(client ->
                client.put(PREFIX + "/finance/counterparties/3/archived", body("{\"archived\":true}"), session));
        harness.request(client -> client.put(
                PREFIX + "/finance/members/7/bank",
                body("{\"accountHolder\":\"Mia\",\"iban\":\"DE89370400440532013000\"}"),
                session));
        harness.request(client -> client.delete(PREFIX + "/finance/members/7/bank", null, session));

        verify(guards, times(2)).requireCounterpartyToChange(any(), eq(3));
        verify(guards, times(2)).requireMemberToChange(any(), eq(7));
        verify(guards, never()).requireCounterparty(any(), anyInt());
        verify(guards, never()).requireMember(any(), anyInt());
    }

    private static Counterparty counterparty(int id) {
        return new Counterparty(id, STATION, "Lieferant", null, null, "", null, "", false, Instant.EPOCH);
    }
}

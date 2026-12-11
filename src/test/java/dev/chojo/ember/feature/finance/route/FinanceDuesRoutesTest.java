/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.route.EventAuthorityStub;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDues;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.PartnerSignUpPayment;
import dev.chojo.ember.feature.finance.entity.PartnerSignUpState;
import dev.chojo.ember.feature.finance.entity.SignUpPayment;
import dev.chojo.ember.feature.finance.entity.SignUpPaymentState;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.feature.finance.service.FinanceDuesGuards;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.finance.service.PartnerSignUpBillingService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Dues routes: the member's own dues and the missing list are not ids, and actions check the dues first. */
class FinanceDuesRoutesTest {
    private static final int STATION = 19;

    private final FinanceDuesService dues = mock(FinanceDuesService.class);
    private final FinanceDuesGuards guards = mock(FinanceDuesGuards.class);
    private final EventDuesService eventDues = mock(EventDuesService.class);
    private static final int MANAGED_CATEGORY = 6;
    private static final int OTHER_CATEGORY_EVENT = 5;

    private final PartnerSignUpBillingService partnerBilling = mock(PartnerSignUpBillingService.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceDuesRoutes(
            dues,
            guards,
            eventDues,
            partnerBilling,
            visibility(),
            EventAuthorityStub.managing(MANAGED_CATEGORY),
            mock(EventGroupService.class)));

    /** Event 4 is in the category the caller manages, the other event in one they do not. */
    private static EventVisibility visibility() {
        var visibility = mock(EventVisibility.class);
        var managed = mock(StationEvent.class);
        when(managed.id()).thenReturn(4);
        when(managed.categoryId()).thenReturn(MANAGED_CATEGORY);
        var elsewhere = mock(StationEvent.class);
        when(elsewhere.id()).thenReturn(OTHER_CATEGORY_EVENT);
        when(elsewhere.categoryId()).thenReturn(MANAGED_CATEGORY + 1);
        when(visibility.requireVisibleEvent(any(), eq(4))).thenReturn(managed);
        when(visibility.requireVisibleEvent(any(), eq(OTHER_CATEGORY_EVENT))).thenReturn(elsewhere);
        return visibility;
    }

    /**
     * A member without the right to handle every sign-up reads the payment marks of an appointment whose category they
     * manage, and those of any other appointment are refused without being read.
     */
    @Test
    void aCategoryManagerReadsThePaymentsOfTheirCategoryOnly() {
        var date = LocalDate.of(2047, 9, 20);
        when(eventDues.paymentsOf(STATION, 4, date)).thenReturn(List.of());
        when(partnerBilling.paymentsOf(STATION, 4, date)).thenReturn(List.of());
        var member = harness.as(TestSessions.member(STATION, StationPermission.USER));

        var own = harness.request(client -> client.get(PREFIX + "/events/4/dates/2047-09-20/payments", member));
        var other = harness.request(client ->
                client.get(PREFIX + "/events/" + OTHER_CATEGORY_EVENT + "/dates/2047-09-20/payments", member));

        assertEquals(200, own.code());
        assertEquals(EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, refusalOf(other));
        verify(eventDues, never()).paymentsOf(anyInt(), eq(OTHER_CATEGORY_EVENT), any());
        verify(partnerBilling, never()).paymentsOf(anyInt(), eq(OTHER_CATEGORY_EVENT), any());
    }

    /** A member who manages no category and handles no sign-ups reads no payment marks. */
    @Test
    void aPlainMemberReadsNoPayments() {
        var plain = RouteHarness.serving(new FinanceDuesRoutes(
                dues,
                guards,
                eventDues,
                partnerBilling,
                visibility(),
                EventAuthorityStub.none(),
                mock(EventGroupService.class)));

        var response = plain.request(client -> client.get(
                PREFIX + "/events/4/dates/2047-09-20/payments",
                plain.as(TestSessions.member(STATION, StationPermission.USER))));

        assertEquals(EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, refusalOf(response));
        verify(eventDues, never()).paymentsOf(anyInt(), anyInt(), any());
    }

    /**
     * The payments of a date answer the station's members and the partner sign-ups together; the partner billings are
     * read and a collective invoice is issued for the appointment and date of the path.
     */
    @Test
    void partnerSignUpsAreReadAndBilledForTheDateOfThePath() {
        var date = LocalDate.of(2047, 9, 20);
        when(eventDues.paymentsOf(STATION, 4, date)).thenReturn(List.of(new SignUpPayment(8, SignUpPaymentState.PAID)));
        when(partnerBilling.paymentsOf(STATION, 4, date))
                .thenReturn(List.of(new PartnerSignUpPayment(11, PartnerSignUpState.OPEN)));
        when(partnerBilling.billingsOf(any(), eq(4), eq(date))).thenReturn(List.of());
        when(partnerBilling.bill(any(), eq(4), eq(date), any()))
                .thenReturn(new FinanceDocument(
                        1,
                        STATION,
                        2,
                        FinanceDocumentKind.INVOICE,
                        2047,
                        1,
                        "RE-2047-0001",
                        4,
                        30,
                        InvoiceStatus.OPEN,
                        5,
                        null,
                        9,
                        "Feuerwehr Nachbarort",
                        "",
                        "",
                        4000,
                        date,
                        "Zeltlager",
                        "re.pdf",
                        null,
                        null,
                        Instant.EPOCH,
                        List.of()));
        var organiser = harness.as(TestSessions.member(STATION, StationPermission.EVENT_REGISTRATION));
        var member = harness.as(TestSessions.member(STATION));

        var payments = RouteHarness.json(
                harness.request(client -> client.get(PREFIX + "/events/4/dates/2047-09-20/payments", organiser)));
        var billings =
                harness.request(client -> client.get(PREFIX + "/events/4/dates/2047-09-20/partner-billings", member));
        var issued = harness.request(client -> client.post(
                PREFIX + "/events/4/dates/2047-09-20/collective-invoices",
                RouteHarness.body(
                        "{\"planId\":7,\"partnerId\":3,\"positions\":[{\"registrationId\":11,\"amountCents\":4000,\"vatRate\":0}]}"),
                member));

        assertEquals(8, payments.get("members").get(0).get("memberId").asInt());
        assertEquals("OPEN", payments.get("partners").get(0).get("state").asText());
        assertEquals(200, billings.code());
        assertEquals(201, issued.code());
        verify(partnerBilling).bill(any(), eq(4), eq(date), any());
    }

    /** The member's own dues and the missing list are read without any dues of the path. */
    @Test
    void theOwnAndMissingListsAreNotIds() {
        when(dues.own(any())).thenReturn(List.of());
        when(dues.missing(any())).thenReturn(List.of(entry()));
        var session = harness.as(TestSessions.member(STATION));

        var own = harness.request(client -> client.get(PREFIX + "/finance/dues/mine", session));
        var missing = harness.request(client -> client.get(PREFIX + "/finance/dues/missing", session));

        assertEquals(200, own.code());
        assertEquals(200, missing.code());
        verify(guards, never()).requireEntry(any(), any(Integer.class));
    }

    /** A payment goes to the dues of the path, the amount left out to pay what is left; one out of reach is left alone. */
    @Test
    void paymentsCheckTheDuesFirst() {
        var entry = entry();
        when(guards.requireEntry(any(), eq(5))).thenReturn(entry);
        when(dues.pay(any(), eq(entry), any(), any(), any())).thenReturn(booking());
        when(guards.requireEntry(any(), eq(9))).thenThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var paid = harness.request(client -> client.post(
                PREFIX + "/finance/dues/entries/5/payments",
                RouteHarness.body("{\"paidOn\":\"2027-03-01\"}"),
                session));
        var undone =
                harness.request(client -> client.delete(PREFIX + "/finance/dues/entries/5/payments/12", null, session));
        var outOfReach = harness.request(client -> client.post(
                PREFIX + "/finance/dues/entries/9/payments",
                RouteHarness.body("{\"paidOn\":\"2027-03-01\"}"),
                session));

        assertEquals(201, paid.code());
        assertEquals(204, undone.code());
        assertEquals(FinanceRefusal.DUES_ENTRY_NOT_HERE, refusalOf(outOfReach));
        verify(dues).pay(any(), eq(entry), eq(LocalDate.of(2027, 3, 1)), isNull(), isNull());
        verify(dues).undoPayment(any(), eq(entry), eq(12));
    }

    /** Adding members to a period or removing their dues answers with the refusal that its payers come from the fee. */
    @Test
    void aPeriodRefusesMembersByHand() {
        var entry = entry();
        when(guards.requireEntry(any(), eq(5))).thenReturn(entry);
        when(guards.requirePlan(any(), eq(2))).thenReturn(null);
        when(dues.addMembers(any(), any(), any())).thenThrow(FinanceRefusal.DUES_PERIOD_PAYERS_FROM_FEE.raise());
        doThrow(FinanceRefusal.DUES_PERIOD_PAYERS_FROM_FEE.raise()).when(dues).removeEntry(any(), eq(entry));
        var session = harness.as(TestSessions.member(STATION));

        var added = harness.request(client -> client.post(
                PREFIX + "/finance/dues/plans/2/entries", RouteHarness.body("{\"memberIds\":[4]}"), session));
        var removed = harness.request(client -> client.delete(PREFIX + "/finance/dues/entries/5", null, session));

        assertEquals(FinanceRefusal.DUES_PERIOD_PAYERS_FROM_FEE, refusalOf(added));
        assertEquals(FinanceRefusal.DUES_PERIOD_PAYERS_FROM_FEE, refusalOf(removed));
    }

    private static FinanceBooking booking() {
        return new FinanceBooking(
                12,
                STATION,
                3,
                null,
                2027,
                1,
                LocalDate.of(2027, 3, 1),
                6000,
                8,
                null,
                11,
                "Dieter Adult",
                "Beitrag 2027",
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
    }

    /** A member sets their own dues through the dues of the path, checked first, with the amount in cents. */
    @Test
    void ownDuesAreSetThroughTheCheckedDues() {
        var entry = entry();
        when(guards.requireEntry(any(), eq(5))).thenReturn(entry);
        when(dues.setOwnAmount(any(), eq(entry), eq(3000L)))
                .thenReturn(new FinanceOwnDues(entry, "Verein", null, null, "Beitrag", 2400L, true, false, null));
        var session = harness.as(TestSessions.member(STATION));

        var set = harness.request(client -> client.put(
                PREFIX + "/finance/dues/mine/5/amount", RouteHarness.body("{\"amountCents\":3000}"), session));

        assertEquals(200, set.code());
        verify(dues).setOwnAmount(any(), eq(entry), eq(3000L));
    }

    /** A fee for an appointment is asked with its account, appointment and date; a request without a date is refused. */
    @Test
    void aFeeForAnAppointmentTakesItsDate() {
        when(eventDues.createFor(
                        any(),
                        eq(FinanceDuesService.DuesTarget.own(3)),
                        any(),
                        eq(17),
                        eq(LocalDate.of(2027, 7, 10)),
                        isNull()))
                .thenReturn(new FinanceDuesPlan(
                        8,
                        STATION,
                        3,
                        null,
                        5,
                        "Zeltlager",
                        2027,
                        4000,
                        LocalDate.of(2027, 6, 30),
                        false,
                        17,
                        LocalDate.of(2027, 7, 10),
                        List.of(),
                        0,
                        0,
                        0,
                        0,
                        0,
                        Instant.EPOCH,
                        Instant.EPOCH,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null));
        var session = harness.as(TestSessions.member(STATION));

        var asked = harness.request(
                client -> client.post(PREFIX + "/finance/dues/plans/event", RouteHarness.body("""
                        {"accountId":3,"eventId":17,"eventDate":"2027-07-10","categoryId":5,"name":"Zeltlager",
                         "year":2027,"amountCents":4000,"dueOn":"2027-06-30"}"""), session));
        var undated = harness.request(client -> client.post(
                PREFIX + "/finance/dues/plans/event",
                RouteHarness.body("{\"accountId\":3,\"eventId\":17,\"year\":2027,\"amountCents\":4000}"),
                session));

        assertEquals(201, asked.code());
        verify(eventDues)
                .createFor(
                        any(),
                        eq(FinanceDuesService.DuesTarget.own(3)),
                        any(),
                        eq(17),
                        eq(LocalDate.of(2027, 7, 10)),
                        isNull());
        assertEquals(FinanceRefusal.DUES_EVENT_DATE_INVALID, RouteHarness.refusalOf(undated));
    }

    private static FinanceDuesEntry entry() {
        return new FinanceDuesEntry(
                5,
                2,
                STATION,
                11,
                "Dieter Adult",
                6000,
                6000,
                "B7K3F9Q",
                0,
                DuesStatus.OPEN,
                "",
                false,
                false,
                "Beitrag 2027",
                2027,
                LocalDate.of(2027, 3, 31),
                3,
                null,
                null,
                null,
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                1,
                List.of(),
                null,
                null,
                null);
    }
}

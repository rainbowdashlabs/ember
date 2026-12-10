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
import dev.chojo.ember.feature.finance.entity.DuesFeeDraft;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.service.FinanceDuesFeeGuards;
import dev.chojo.ember.feature.finance.service.FinanceDuesFeeService;
import dev.chojo.ember.feature.finance.service.FinanceDuesService.DuesTarget;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Standing fee routes: open to every member of a station keeping finances, with the fee of the path checked first
 * and the rest left to the service; a station without finances or a caller without a station reaches none of them.
 */
class FinanceDuesFeeRoutesTest {
    private static final int STATION = 23;
    private static final String FEES = PREFIX + "/finance/dues/fees";

    private final FinanceDuesFeeService fees = mock(FinanceDuesFeeService.class);
    private final FinanceDuesFeeGuards guards = mock(FinanceDuesFeeGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceDuesFeeRoutes(fees, guards));

    /** A member lists the fees and sets one up with its target, fund and terms as entered. */
    @Test
    void aMemberListsAndSetsUpFees() {
        when(fees.fees(any())).thenReturn(List.of(fee()));
        when(fees.create(any(), any(), any(), any())).thenReturn(fee());
        var session = harness.as(TestSessions.member(STATION));

        var listed = harness.request(client -> client.get(FEES, session));
        var created = harness.request(client -> client.post(FEES, RouteHarness.body("""
                {"accountId":3,"fundId":4,"categoryId":5,"name":"Mitgliedsbeitrag","amountCents":6000,
                 "requestMonth":1,"requestDay":15,"dueMonth":3,"dueDay":31,"joinRule":"JOINING_YEAR",
                 "rates":[{"tagId":9,"amountCents":2400}],"membersRaise":true}"""), session));

        assertEquals(200, listed.code());
        assertEquals(201, created.code());
        var draft = ArgumentCaptor.forClass(DuesFeeDraft.class);
        verify(fees).create(any(), eq(DuesTarget.own(3)), eq(4), draft.capture());
        assertEquals(DuesJoinRule.JOINING_YEAR, draft.getValue().joinRule());
        assertEquals(List.of(FinanceDuesRate.tag(9, 2400)), draft.getValue().rates());
        assertEquals(31, draft.getValue().dueDay());
    }

    /** Reading, changing, archiving, taking back and removing a fee all go through the fee of the path, checked first. */
    @Test
    void actionsCheckTheFeeFirst() {
        var fee = fee();
        when(guards.requireFee(any(), eq(7))).thenReturn(fee);
        when(guards.requireFee(any(), eq(8))).thenThrow(FinanceRefusal.DUES_FEE_NOT_HERE.raise());
        when(fees.details(fee)).thenReturn(fee);
        when(fees.update(any(), eq(fee), any())).thenReturn(fee);
        when(fees.archive(any(), eq(fee))).thenReturn(fee);
        when(fees.reactivate(any(), eq(fee))).thenReturn(fee);
        var session = harness.as(TestSessions.member(STATION));

        var read = harness.request(client -> client.get(FEES + "/7", session));
        var changed = harness.request(client -> client.put(FEES + "/7", RouteHarness.body("""
                {"categoryId":5,"name":"Beitrag","amountCents":7000,"requestMonth":1,"requestDay":1,
                 "dueMonth":2,"dueDay":1}"""), session));
        var archived = harness.request(client -> client.post(FEES + "/7/archive", RouteHarness.body("{}"), session));
        var back = harness.request(client -> client.delete(FEES + "/7/archive", null, session));
        var removed = harness.request(client -> client.delete(FEES + "/7", null, session));
        var notRemoved = harness.request(client -> client.delete(FEES + "/8", null, session));
        var elsewhere = harness.request(client -> client.post(FEES + "/8/archive", RouteHarness.body("{}"), session));

        assertEquals(200, read.code());
        assertEquals(200, changed.code());
        assertEquals(200, archived.code());
        assertEquals(200, back.code());
        assertEquals(204, removed.code());
        assertEquals(FinanceRefusal.DUES_FEE_NOT_HERE, refusalOf(notRemoved));
        verify(fees).delete(any(), eq(fee));
        assertEquals(FinanceRefusal.DUES_FEE_NOT_HERE, refusalOf(elsewhere));
        verify(fees).update(any(), eq(fee), any());
        verify(fees).archive(any(), eq(fee));
        verify(fees).reactivate(any(), eq(fee));
        verify(fees, never()).archive(any(), eq(null));
    }

    /** A station that does not keep finances reaches no fee route, and neither does a caller without a station. */
    @Test
    void feesNeedAStationKeepingFinances() {
        var off = harness.withModulesOff(StationModule.FINANCE);
        var session = off.as(TestSessions.member(STATION));

        var closed = off.request(client -> client.get(FEES, session));

        assertEquals(404, closed.code());
        var stationless = RouteHarness.serving(new FinanceDuesFeeRoutes(fees, guards));
        var admin = stationless.as(TestSessions.administrator());
        assertEquals(
                GeneralRefusal.NO_STATION_CHOSEN, refusalOf(stationless.request(client -> client.get(FEES, admin))));
        verifyNoInteractions(fees);
        verify(guards, never()).requireFee(any(), anyInt());
    }

    private static FinanceDuesFee fee() {
        return new FinanceDuesFee(
                7,
                STATION,
                3,
                4,
                5,
                null,
                null,
                "Mitgliedsbeitrag",
                6000,
                1,
                15,
                3,
                31,
                2027,
                DuesJoinRule.DUE_DATE_CUTS_OFF,
                false,
                true,
                null,
                List.of(),
                RestrictionAudience.empty(),
                List.of(),
                Instant.EPOCH,
                Instant.EPOCH);
    }
}

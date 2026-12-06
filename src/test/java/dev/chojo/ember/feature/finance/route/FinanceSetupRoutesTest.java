/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceTemplateChoice;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.HttpStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Setting up finances takes the finance permission and a station that keeps finances. */
class FinanceSetupRoutesTest {
    private static final int STATION = 7;

    private final FinanceSetupService setup = mock(FinanceSetupService.class);
    private final FinanceAccessService access = mock(FinanceAccessService.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FinanceSetupRoutes(setup), new FinanceAccountRoutes(access));

    /** The finance permission lists the holders. */
    @Test
    void theFinancePermissionListsHolders() {
        when(setup.holders(STATION)).thenReturn(List.of(holder(1, STATION)));
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var listed = json(harness.request(client -> client.get(PREFIX + "/finance/holders", session)));

        assertEquals(1, listed.size());
    }

    /**
     * The finance permission lists the station's own collective receipt templates for a holder, without keeping
     * any books; without the permission, or with the finances switched off, they are refused.
     */
    @Test
    void theFinancePermissionListsTheReceiptTemplatesOfItsStation() {
        when(setup.receiptTemplates(STATION))
                .thenReturn(List.of(
                        new FinanceTemplateChoice(5, "Sammelbestätigung", FinanceDocumentKind.COLLECTIVE_RECEIPT)));
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));
        var member = harness.as(TestSessions.member(STATION));

        var listed = json(harness.request(client -> client.get(PREFIX + "/finance/setup/receipt-templates", manager)));
        var refused = harness.request(client -> client.get(PREFIX + "/finance/setup/receipt-templates", member));

        assertEquals(1, listed.size());
        assertEquals("Sammelbestätigung", listed.get(0).get("name").asText());
        assertEquals(HttpStatus.FORBIDDEN.getCode(), refused.code());
        verify(setup).receiptTemplates(STATION);
        harness.withModulesOff(StationModule.FINANCE);
        var switchedOff = harness.request(client -> client.get(PREFIX + "/finance/setup/receipt-templates", manager));
        assertEquals(GeneralRefusal.MODULE_SWITCHED_OFF, refusalOf(switchedOff));
    }

    /** Without the permission, setting up is refused. */
    @Test
    void withoutThePermissionSetupIsRefused() {
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(client -> client.get(PREFIX + "/finance/setup/accounts", session));

        assertEquals(HttpStatus.FORBIDDEN.getCode(), refused.code());
    }

    /** A holder of another station answers as not being there, and nothing is changed. */
    @Test
    void aHolderOfAnotherStationIsNotHere() {
        when(setup.findHolder(3)).thenReturn(Optional.of(holder(3, STATION + 1)));
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var refused = harness.request(
                client -> client.put(PREFIX + "/finance/holders/3", RouteHarness.body("{\"name\":\"x\"}"), session));

        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(refused));
        verify(setup, never()).updateHolder(anyInt(), any());
    }

    /** An account of another station is neither changed, archived nor removed. */
    @Test
    void anAccountOfAnotherStationIsNotHere() {
        when(setup.findAccount(6)).thenReturn(Optional.of(account(6, STATION + 1)));
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));
        String body = "{\"holderId\":1,\"name\":\"x\",\"kind\":\"CASH\"}";

        var changed = harness.request(
                client -> client.put(PREFIX + "/finance/setup/accounts/6", RouteHarness.body(body), session));
        var archived = harness.request(client -> client.put(
                PREFIX + "/finance/setup/accounts/6/archived", RouteHarness.body("{\"archived\":true}"), session));
        var removed = harness.request(client -> client.delete(PREFIX + "/finance/setup/accounts/6", null, session));

        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(changed));
        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(archived));
        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(removed));
        verify(setup, never()).updateAccount(anyInt(), anyInt(), any(), any(), any());
        verify(setup, never()).setArchived(anyInt(), anyBoolean());
        verify(setup, never()).deleteAccount(anyInt());
    }

    /** One account is read through the access check, which answers for the caller. */
    @Test
    void oneAccountIsReadThroughTheAccessCheck() {
        when(access.requireReadable(any(), eq(6)))
                .thenReturn(new ReadableAccount(account(6, STATION), AccountAccess.VIEWER));
        when(access.requireReadable(any(), eq(8))).thenThrow(FinanceRefusal.ACCOUNT_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var read = json(harness.request(client -> client.get(PREFIX + "/finance/accounts/6", session)));
        var refused = harness.request(client -> client.get(PREFIX + "/finance/accounts/8", session));

        assertEquals("VIEWER", read.get("access").asText());
        assertEquals(FinanceRefusal.ACCOUNT_NOT_HERE, refusalOf(refused));
    }

    /** A station whose finances are switched off answers as if they were not there. */
    @Test
    void aStationWithoutFinancesHasNone() {
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));
        harness.withModulesOff(StationModule.FINANCE);

        var refused = harness.request(client -> client.get(PREFIX + "/finance/accounts", session));

        assertEquals(GeneralRefusal.MODULE_SWITCHED_OFF, refusalOf(refused));
    }

    /** Every member asks for the accounts they read, without any permission. */
    @Test
    void everyMemberListsTheAccountsTheyRead() {
        when(access.readable(any())).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));

        var listed = json(harness.request(client -> client.get(PREFIX + "/finance/accounts", session)));

        assertEquals(0, listed.size());
    }

    private static FinanceAccount account(int id, int stationId) {
        return new FinanceAccount(
                id, stationId, 1, "Kasse", AccountKind.CASH, null, null, null, false, false, Instant.EPOCH);
    }

    private static FinanceHolder holder(int id, int stationId) {
        return new FinanceHolder(
                id, stationId, "Verein", "", null, null, null, null, null, null, null, null, null, null, Instant.EPOCH);
    }
}

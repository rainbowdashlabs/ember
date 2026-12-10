/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceOwnIssuedInvoice;
import dev.chojo.ember.feature.finance.service.FinanceOwnDonationGuards;
import dev.chojo.ember.feature.finance.service.FinanceOwnInvoiceService;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** A member reads the invoices issued to them under their own finances, and a payment code only for their own. */
class FinanceOwnInvoiceRoutesTest {

    @Test
    void aMemberReadsTheirOwnInvoicesAndPaysOnlyThose() {
        var invoices = mock(FinanceOwnInvoiceService.class);
        when(invoices.own(any(StationSession.class)))
                .thenReturn(List.of(new FinanceOwnIssuedInvoice(
                        21,
                        "RE-2026-0012",
                        LocalDate.of(2026, 10, 1),
                        LocalDate.of(2026, 10, 15),
                        "Miete",
                        "Mara Nager",
                        false,
                        4200,
                        4200,
                        ClaimState.OPEN,
                        true)));
        var guards = mock(FinanceOwnDonationGuards.class);
        var own = mock(FinanceDocument.class);
        when(guards.requireOwnDocument(any(StationSession.class), eq(21))).thenReturn(own);
        when(guards.requireOwnDocument(any(StationSession.class), eq(22)))
                .thenThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE.raise());
        when(invoices.paymentCode(any(StationSession.class), eq(own))).thenReturn(new byte[] {1, 2});
        var harness = RouteHarness.serving(new FinanceOwnInvoiceRoutes(invoices, guards));
        var member = harness.as(TestSessions.member(3, StationPermission.LOGIN));

        harness.run((server, client) -> {
            var list = client.get(PREFIX + "/finance/me/invoices", member);
            assertEquals(200, list.code());
            assertEquals("RE-2026-0012", json(list).get(0).path("reference").asString());
            var code = client.get(PREFIX + "/finance/me/invoices/21/payment-code", member);
            assertEquals(200, code.code());
            assertTrue(String.valueOf(code.headers().get("Content-Type")).contains("image/png"));
            var foreign = client.get(PREFIX + "/finance/me/invoices/22/payment-code", member);
            assertEquals(404, foreign.code());
            assertEquals(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, refusalOf(foreign));
        });
    }

    @Test
    void nothingIsReadWithoutTheFinances() {
        var invoices = mock(FinanceOwnInvoiceService.class);
        var harness = RouteHarness.serving(new FinanceOwnInvoiceRoutes(invoices, mock(FinanceOwnDonationGuards.class)))
                .withModulesOff(StationModule.FINANCE);
        var member = harness.as(TestSessions.member(3, StationPermission.LOGIN));

        assertEquals(
                404,
                harness.request(client -> client.get(PREFIX + "/finance/me/invoices", member))
                        .code());
        verifyNoInteractions(invoices);
    }
}

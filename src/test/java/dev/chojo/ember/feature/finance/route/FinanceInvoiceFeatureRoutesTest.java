/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.feature.finance.entity.InvoiceFeatureMark;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceFeatureMarks;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The marks of invoices other features issued are served to the station's own readers only, with finance on. */
class FinanceInvoiceFeatureRoutesTest {
    private static final int STATION = 15;

    private final FinanceInvoiceFeatureMarks marks = mock(FinanceInvoiceFeatureMarks.class);

    /** A signed-in member gets the marks of the invoices they read, each with its label and link. */
    @Test
    void theMarksAreServedForTheReader() {
        when(marks.marks(any(StationSession.class)))
                .thenReturn(List.of(new InvoiceFeatureMark(4, "lending", "Vermietung", "/lending/requests/9")));
        var harness = RouteHarness.serving(new FinanceInvoiceFeatureRoutes(marks));

        var response = harness.request(client ->
                client.get(PREFIX + "/finance/invoice-feature-marks", harness.as(TestSessions.member(STATION))));

        assertEquals(200, response.code());
        var first = json(response).get(0);
        assertEquals(4, first.get("invoiceId").asInt());
        assertEquals("Vermietung", first.get("label").asString());
        assertEquals("/lending/requests/9", first.get("link").asString());
    }

    /** With finance switched off the route answers nothing and reads no mark. */
    @Test
    void financeSwitchedOffServesNoMarks() {
        var harness =
                RouteHarness.serving(new FinanceInvoiceFeatureRoutes(marks)).withModulesOff(StationModule.FINANCE);

        var response = harness.request(client ->
                client.get(PREFIX + "/finance/invoice-feature-marks", harness.as(TestSessions.member(STATION))));

        assertEquals(404, response.code());
        verify(marks, never()).marks(any());
    }
}

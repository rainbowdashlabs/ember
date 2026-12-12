/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.feature.finance.entity.FinanceSearchHit;
import dev.chojo.ember.feature.finance.entity.FinanceSearchKind;
import dev.chojo.ember.feature.finance.service.FinanceSearchService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The finances' part of the quick search hands what was typed to its service and answers its hits. */
class FinanceSearchRoutesTest {
    private static final int STATION = 33;

    private final FinanceSearchService search = mock(FinanceSearchService.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceSearchRoutes(search));

    /** A signed-in member asks with what they typed and gets the hits as the service found them. */
    @Test
    void aMemberSearchesTheFinances() {
        when(search.search(any(), eq("RE-47")))
                .thenReturn(List.of(
                        new FinanceSearchHit(FinanceSearchKind.INVOICE, 7, "RE-4711", "Lieferant", 3, 4, null)));
        var session = harness.as(TestSessions.member(STATION));

        var answer = harness.request(client -> client.get(PREFIX + "/finance/search?q=RE-47", session));

        assertEquals(200, answer.code());
        var hit = json(answer).get(0);
        assertEquals("INVOICE", hit.get("kind").asString());
        assertEquals("RE-4711", hit.get("reference").asString());
        verify(search).search(any(), eq("RE-47"));
    }
}

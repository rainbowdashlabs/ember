/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.lending.entity.DocumentFile;
import dev.chojo.ember.feature.lending.service.LoanPaperwork;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The paperwork of a loan is read by the station's lending managers only, while the station lends gear. */
class LoanPaperworkRoutesTest {

    /** A member without the lending manager's rights reads nothing, and the service is never asked. */
    @Test
    void onlyALendingManagerReadsThePaperwork() {
        var paperwork = mock(LoanPaperwork.class);
        var harness = RouteHarness.serving(new LoanPaperworkRoutes(paperwork));

        var list = harness.request(client -> client.get(
                PREFIX + "/lending/requests/7/paperwork",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        var file = harness.request(client -> client.get(
                PREFIX + "/lending/requests/7/paperwork/9/file",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));

        assertEquals(403, list.code());
        assertEquals(403, file.code());
        verifyNoInteractions(paperwork);
    }

    /** With the lending switched off, even a lending manager reads nothing. */
    @Test
    void nothingIsReadWhileTheLendingIsOff() {
        var paperwork = mock(LoanPaperwork.class);
        var harness = RouteHarness.serving(new LoanPaperworkRoutes(paperwork))
                .withModulesOff(StationModule.INVENTORY_LENDING);

        var list = harness.request(client -> client.get(
                PREFIX + "/lending/requests/7/paperwork",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER))));

        assertEquals(404, list.code());
        verifyNoInteractions(paperwork);
    }

    /** A lending manager reads the paperwork of the station's loan; another station's loan reads as not found. */
    @Test
    void aLendingManagerReadsThePaperworkOfTheStationsLoan() {
        var paperwork = mock(LoanPaperwork.class);
        var harness = RouteHarness.serving(new LoanPaperworkRoutes(paperwork));
        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);
        when(paperwork.documentsOf(3, 7)).thenReturn(List.of());
        when(paperwork.fileOf(3, 7, 9))
                .thenReturn(new DocumentFile(new MediaContent(new byte[] {1, 2}, "application/pdf"), "vertrag.pdf"));
        when(paperwork.documentsOf(3, 8)).thenThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS.raise());

        var list = harness.request(client -> client.get(PREFIX + "/lending/requests/7/paperwork", harness.as(manager)));
        var file = harness.request(
                client -> client.get(PREFIX + "/lending/requests/7/paperwork/9/file", harness.as(manager)));
        var foreign =
                harness.request(client -> client.get(PREFIX + "/lending/requests/8/paperwork", harness.as(manager)));

        assertEquals(200, list.code());
        assertEquals(200, file.code());
        verify(paperwork).documentsOf(3, 7);
        verify(paperwork).fileOf(3, 7, 9);
        assertEquals(404, foreign.code());
        assertEquals(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS, refusalOf(foreign));
    }
}

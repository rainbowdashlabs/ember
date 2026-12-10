/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.entity.LoanDocument;
import dev.chojo.ember.feature.lending.entity.LoanDocumentKind;
import dev.chojo.ember.feature.lending.service.RentalAgreements;
import dev.chojo.ember.feature.lending.service.RentalAgreements.AgreementSettingsChange;
import dev.chojo.ember.feature.lending.service.RentalAgreements.AgreementSettingsView;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The rental agreement setting and a loan's agreement are the station's lending managers' while it rents out. */
class LendingAgreementRoutesTest {

    /** A lending manager reads and sets the setting, reads a loan's agreement and draws it again for the station. */
    @Test
    void aLendingManagerSetsUpAndDrawsTheAgreement() {
        var agreements = mock(RentalAgreements.class);
        var view = new AgreementSettingsView(4, true, List.of());
        when(agreements.settings(any(StationSession.class))).thenReturn(view);
        when(agreements.set(any(StationSession.class), any(AgreementSettingsChange.class)))
                .thenReturn(view);
        when(agreements.redraw(eq(3), eq(7), anyInt()))
                .thenReturn(new LoanDocument(
                        12, LoanDocumentKind.RENTAL_AGREEMENT, "Mietvertrag", "vertrag.pdf", Instant.EPOCH));
        var harness = RouteHarness.serving(new LendingAgreementRoutes(agreements));
        var manager = harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER));

        assertEquals(
                200,
                harness.request(client -> client.get(PREFIX + "/lending/rental/agreement", manager))
                        .code());
        assertEquals(
                200,
                harness.request(client -> client.put(
                                PREFIX + "/lending/rental/agreement",
                                body("{\"templateId\": 4, \"signedBeforeHandout\": true}"),
                                manager))
                        .code());
        assertEquals(
                200,
                harness.request(client -> client.get(PREFIX + "/lending/requests/7/agreement", manager))
                        .code());
        var drawn =
                harness.request(client -> client.post(PREFIX + "/lending/requests/7/agreement", body("{}"), manager));
        assertEquals(201, drawn.code(), drawn.body().string());

        verify(agreements).set(any(StationSession.class), eq(new AgreementSettingsChange(4, true)));
        verify(agreements).ofLoan(3, 7);
        verify(agreements).redraw(eq(3), eq(7), anyInt());
    }

    /** Without the lending manager's rights, or with the public rental switched off, nothing is read or set. */
    @Test
    void othersAndStationsWithoutTheRentalReachNothing() {
        var agreements = mock(RentalAgreements.class);
        var harness = RouteHarness.serving(new LendingAgreementRoutes(agreements));
        var requester = harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST));
        assertEquals(
                403,
                harness.request(client -> client.get(PREFIX + "/lending/rental/agreement", requester))
                        .code());

        var closed = RouteHarness.serving(new LendingAgreementRoutes(agreements))
                .withModulesOff(StationModule.INVENTORY_RENTAL);
        var manager = closed.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER));
        assertEquals(
                404,
                closed.request(client -> client.get(PREFIX + "/lending/requests/7/agreement", manager))
                        .code());
        verifyNoInteractions(agreements);
    }
}

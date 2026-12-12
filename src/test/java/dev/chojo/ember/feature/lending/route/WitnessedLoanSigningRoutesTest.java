/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StepUpRequiredException;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StepUpCategory;
import dev.chojo.ember.api.auth.StepUpGuard;
import dev.chojo.ember.feature.lending.entity.AgreementSignature;
import dev.chojo.ember.feature.lending.entity.AgreementSigningWay;
import dev.chojo.ember.feature.lending.service.WitnessedAgreements;
import dev.chojo.ember.feature.lending.service.WitnessedAgreements.WitnessedLoan;
import dev.chojo.ember.feature.lending.service.WitnessedAgreements.WitnessedSigning;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A guest signs the rental agreement on the device of a lending manager or of a member who collects signatures in
 * person, and the witness confirms with a fresh step-up before the signature is recorded.
 */
class WitnessedLoanSigningRoutesTest {
    private static final String SIGNING =
            "{\"documentId\": 12, \"signerName\": \"Erika\", \"confirmed\": true, \"picture\": \"aGFsbG8=\"}";

    /** A lending manager and a member who collects signatures in person both reach the loan; nobody else does. */
    @Test
    void witnessesReachTheLoanAndOthersDoNot() {
        var agreements = mock(WitnessedAgreements.class);
        when(agreements.loan(3, 7))
                .thenReturn(new WitnessedLoan(7, "Erika Gast", LocalDate.EPOCH, LocalDate.EPOCH, null, false));
        var harness = RouteHarness.serving(new WitnessedLoanSigningRoutes(agreements, mock(StepUpGuard.class)));

        for (var permission :
                Set.of(StationPermission.INVENTORY_LENDING_MANAGER, StationPermission.DOCUMENT_SIGN_OTHERS)) {
            var reader = harness.as(TestSessions.member(3, permission));
            assertEquals(
                    200,
                    harness.request(client -> client.get(PREFIX + "/signing/witness/loans/7", reader))
                            .code());
        }
        var other = harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST));
        assertEquals(
                403,
                harness.request(client ->
                                client.post(PREFIX + "/signing/witness/loans/7/signature", body(SIGNING), other))
                        .code());
        verify(agreements, never()).sign(anyInt(), anyInt(), anyInt(), anyString(), any());
    }

    /**
     * The signature is recorded only after the witness proved themselves just now, and every signature spends a proof
     * of its own, with the witness's own membership.
     */
    @Test
    void theWitnessConfirmsBeforeTheSignatureIsRecorded() {
        var agreements = mock(WitnessedAgreements.class);
        when(agreements.sign(eq(3), eq(7), anyInt(), anyString(), any()))
                .thenReturn(new AgreementSignature(
                        7, 12, AgreementSigningWay.WITNESSED, Instant.EPOCH, "Erika", "Ja", null, 1, "a".repeat(64)));
        var stepUp = mock(StepUpGuard.class);
        var harness = RouteHarness.serving(new WitnessedLoanSigningRoutes(agreements, stepUp));
        var witness = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_SIGN_OTHERS));

        doThrow(new StepUpRequiredException(StepUpCategory.WITNESS_SIGNING, Set.of()))
                .when(stepUp)
                .spendLocalProof(any(), eq(StepUpCategory.WITNESS_SIGNING));
        assertEquals(
                401,
                harness.request(client ->
                                client.post(PREFIX + "/signing/witness/loans/7/signature", body(SIGNING), witness))
                        .code());
        verify(agreements, never()).sign(anyInt(), anyInt(), anyInt(), anyString(), any());

        reset(stepUp);
        assertEquals(
                200,
                harness.request(client ->
                                client.post(PREFIX + "/signing/witness/loans/7/signature", body(SIGNING), witness))
                        .code());
        harness.request(client -> client.post(PREFIX + "/signing/witness/loans/7/signature", body(SIGNING), witness));
        verify(stepUp, times(2)).spendLocalProof(any(), eq(StepUpCategory.WITNESS_SIGNING));
        verify(agreements, times(2))
                .sign(eq(3), eq(7), anyInt(), anyString(), eq(new WitnessedSigning(12, "Erika", true, "aGFsbG8=")));
    }

    /** Without the public rental nothing of it is reached. */
    @Test
    void nothingIsReachedWithoutThePublicRental() {
        var agreements = mock(WitnessedAgreements.class);
        var harness = RouteHarness.serving(new WitnessedLoanSigningRoutes(agreements, mock(StepUpGuard.class)))
                .withModulesOff(StationModule.INVENTORY_RENTAL);
        var manager = harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER));

        assertEquals(
                404,
                harness.request(client -> client.get(PREFIX + "/signing/witness/loans/7", manager))
                        .code());
        verifyNoInteractions(agreements);
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingPiece;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Carries what happens to a loan to the other station of a request, which may live on another
 * instance. The loan itself is changed by {@link LoanService} before the relay hears of it.
 */
public interface LoanRelay {

    /**
     * Has the other station agree to a step before it stands, where that station has to.
     *
     * @param stationId the station taking the step
     * @param before    the request as it was before the step
     * @param status    the step
     * @param reason    why, or {@code null}
     * @param lender    whether the acting station is the lending one
     * @return {@code true} when the other station was asked and agreed, which also hands it the step
     * @throws RuntimeException the other station's refusal, or that it could not be reached; the step is
     *                          then taken back
     */
    boolean confirmStep(
            int stationId, LendingRequest before, LendingStatus status, @Nullable String reason, boolean lender);

    /**
     * Hands a step taken here to the other station of the request.
     *
     * @param stationId  the station that took the step
     * @param request    the request after the step
     * @param status     the step
     * @param reason     why, or {@code null}
     * @param handedOver the pieces handed over with the step, empty unless the gear left here
     */
    void announceStep(
            int stationId,
            LendingRequest request,
            LendingStatus status,
            @Nullable String reason,
            List<RemoteLendingPiece> handedOver);

    /**
     * Lets the other station of the request know that somebody wrote on it.
     *
     * @param senderStationId the station of the writer
     * @param request         the request
     * @param senderName      who wrote
     */
    void announceMessage(int senderStationId, LendingRequest request, String senderName);

    /**
     * The name a station knows a partner station by.
     *
     * @param viewingStationId the station asking
     * @param stationUid       the other station
     * @return the name, or {@code null} where the two are not partners
     */
    @Nullable
    String partnerStationName(int viewingStationId, UUID stationUid);

    /**
     * The messages the other station of a request wrote on it.
     *
     * @param localStationId the station reading
     * @param request        the request
     * @return the other station's messages, empty where it cannot be asked
     */
    List<LendingMessage> partnerMessages(int localStationId, LendingRequest request);
}

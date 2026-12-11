/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The sign-ups of one partner station's members under one fee of an appointment date, billed to the partner station
 * with collective invoices.
 *
 * @param planId      the fee
 * @param planName    the fee's name
 * @param partnerId   the partner station, or null once the partnership ended
 * @param partnerName the partner station's name
 * @param keepsBooks  whether the reader keeps the books of the fee's fund, who opens its invoices
 * @param mayBill     whether the reader may bill the sign-ups still unbilled: a bookkeeper of the fee's fund
 * @param signUps     the sign-ups, the billed ones first
 */
public record PartnerBilling(
        int planId,
        String planName,
        @Nullable Integer partnerId,
        String partnerName,
        boolean keepsBooks,
        boolean mayBill,
        List<PartnerSignUp> signUps) {}

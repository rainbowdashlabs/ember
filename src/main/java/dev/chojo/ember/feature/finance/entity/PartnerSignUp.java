/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * One sign-up of a partner station's member to an appointment date with a fee, as the fee panel lists it.
 *
 * @param registrationId the sign-up, or null once it is gone with the partnership
 * @param name           the participant's name, or a placeholder naming the partner station
 * @param state          where its fee stands
 * @param invoiceId      the collective invoice it is on, or null while it is on none
 */
public record PartnerSignUp(
        @Nullable Integer registrationId,
        String name,
        PartnerSignUpState state,
        @Nullable Integer invoiceId) {}

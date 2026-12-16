/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * Whether one sign-up of a partner station's member to an appointment date is paid, for the organisers: the state of
 * its collective invoice over every fee of the date, never an amount.
 *
 * @param registrationId the sign-up
 * @param state          where it stands, the least settled over the fees
 */
public record PartnerSignUpPayment(int registrationId, PartnerSignUpState state) {}

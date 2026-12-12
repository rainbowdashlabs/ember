/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * Whether one sign-up of an appointment date paid its fees, for the organisers: a state, never an amount.
 *
 * @param memberId the member signed up
 * @param state    how far they paid
 */
public record SignUpPayment(int memberId, SignUpPaymentState state) {}

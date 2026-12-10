/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.List;

/**
 * How far the sign-ups of one appointment date paid their fees, for the organisers, without amounts.
 *
 * @param members  the station's own members
 * @param partners the members of partner stations, billed with collective invoices
 */
public record SignUpPayments(List<SignUpPayment> members, List<PartnerSignUpPayment> partners) {}

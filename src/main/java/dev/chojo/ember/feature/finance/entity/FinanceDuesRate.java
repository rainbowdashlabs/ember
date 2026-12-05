/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * A lower amount a dues plan sets for the members of a group.
 *
 * @param groupId     the group
 * @param amountCents what its members owe, in euro cents
 */
public record FinanceDuesRate(int groupId, long amountCents) {}

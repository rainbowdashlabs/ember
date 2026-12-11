/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * A fund a member reads or keeps the books of without reading the whole account it is part of.
 *
 * @param account the account the fund is part of
 * @param fund    the fund
 * @param access  what the member may do with the fund
 */
public record ReadableFund(FinanceAccount account, FinanceFund fund, AccountAccess access) {}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * What a station still has to set up before its finances can be used, one mark per step.
 *
 * @param holder      a holder has an address and the data of its tax exemption, or the station has no account of
 *                    its own and a partner shares one with it
 * @param account     the station keeps an account that is not archived, or a partner shares one with it
 * @param bookkeepers there is an account, and every own account that is not archived and every shared account the
 *                    station may keep the books of has a current member keeping them
 * @param reimburse   a user type, a group or a member was granted to request reimbursements, beyond the finance
 *                    managers who hold it anyway
 */
public record FinanceChecklist(boolean holder, boolean account, boolean bookkeepers, boolean reimburse) {}

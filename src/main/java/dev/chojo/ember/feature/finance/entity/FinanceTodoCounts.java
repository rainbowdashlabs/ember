/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * What waits for a member in the finances, as the sidebar and the dashboard count it.
 *
 * @param invoices       the invoices in the inbox for a sorter, and the open incoming invoices due within three days
 *                       or overdue on the accounts and funds whose books they keep
 * @param reimbursements the reimbursements waiting for them to sort, approve or pay
 * @param own            the open amounts they and the members in their care owe
 */
public record FinanceTodoCounts(int invoices, int reimbursements, int own) {
    /** Nothing waits, as for a station whose finances are switched off. */
    public static final FinanceTodoCounts NONE = new FinanceTodoCounts(0, 0, 0);
}

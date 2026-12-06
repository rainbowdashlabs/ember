/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What the people of a partner station can change on a shared account, as the record of it names it. */
public enum FinancePartnerAction {
    BOOKING_CREATED,
    BOOKING_CHANGED,
    BOOKING_REMOVED,
    OPENING_SET,
    INVOICE_UPLOADED,
    INVOICE_CHANGED,
    INVOICE_APPROVED,
    INVOICE_CANCELLED,
    INVOICE_REOPENED,
    INVOICE_REMOVED,
    INVOICE_PAID,
    INVOICE_PAYMENT_UNDONE,
    BUDGET_PART_CREATED,
    BUDGET_PART_CHANGED,
    BUDGET_PART_REMOVED,
    DUES_PAID,
    DUES_PAYMENT_UNDONE,
    STATEMENT_READ,
    STATEMENT_CONFIRMED,
    STATEMENT_DISCARDED
}

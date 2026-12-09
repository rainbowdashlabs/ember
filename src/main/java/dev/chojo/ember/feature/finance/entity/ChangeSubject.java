/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** The kind of thing a change to a station's finances was made on. */
public enum ChangeSubject {
    /** A bank statement read in for an account. */
    STATEMENT,
    /** One line of a bank statement. */
    STATEMENT_LINE,
    /** A booking. */
    BOOKING,
    /** An open or settled claim. */
    CLAIM,
    /** An invoice. */
    INVOICE,
    /** A reimbursement a member asked for. */
    REIMBURSEMENT,
    /** An address book entry. */
    COUNTERPARTY,
    /** The bank details of a member. */
    MEMBER_BANK,
    /** A budget. */
    BUDGET,
    /** A fund of an account. */
    FUND,
    /** An account, its settings and its opening. */
    ACCOUNT,
    /** A holder of accounts. */
    HOLDER,
    /** A share of an account, a fund or a budget with a partner station. */
    SHARE,
    /** A category. */
    CATEGORY,
    /** A financial year of an account, closed or reopened; shown from the year's own records, never stored. */
    YEAR,
    /** A document the station issued; shown from the document's own records, never stored. */
    DOCUMENT
}

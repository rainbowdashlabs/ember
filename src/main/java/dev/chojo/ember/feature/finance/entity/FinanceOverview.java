/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * A station's finances at a glance, as far as one member reads them.
 *
 * @param year         the financial year the sums run over, named after the calendar year it starts in
 * @param yearStart    its first day
 * @param yearEnd      the first day after it
 * @param accounts     the accounts the member reads
 * @param openInvoices the invoices still waiting for somebody, as far as the member reads them
 * @param openReimbursements the reimbursements waiting to be approved or paid that the member handles
 * @param missingDues  the dues not yet paid under the plans whose accounts the member reads
 * @param categories   income and spending per category in the year, over the accounts the member reads
 * @param budgets      the budgets running today that are no part of another, as far as the member sees them, and
 *                     the top-most ones the member owns below a budget they do not see
 * @param ownBank      whether the member gave their own bank details
 */
public record FinanceOverview(
        int year,
        LocalDate yearStart,
        LocalDate yearEnd,
        List<FinanceOverviewAccount> accounts,
        FinanceOverviewInvoices openInvoices,
        FinanceOverviewReimbursements openReimbursements,
        FinanceOverviewDues missingDues,
        List<FinanceOverviewCategory> categories,
        List<FinanceOverviewBudget> budgets,
        boolean ownBank) {

    /**
     * An account the member reads.
     *
     * @param balanceCents what it holds today
     * @param incomeCents  the money that came in during the year, transfers left out
     * @param expenseCents the money that went out during the year, as a positive sum, transfers left out
     * @param access       what the member may do on it
     */
    public record FinanceOverviewAccount(
            int id,
            String name,
            AccountKind kind,
            boolean archived,
            AccountAccess access,
            long balanceCents,
            long incomeCents,
            long expenseCents) {}

    /**
     * The invoices still waiting for somebody.
     *
     * @param count           how many there are
     * @param payableCents    what the station still has to pay on them
     * @param receivableCents what the station is still owed on them
     * @param next            the first few by due date, those without one last
     */
    public record FinanceOverviewInvoices(
            int count, long payableCents, long receivableCents, List<FinanceOverviewInvoice> next) {}

    /**
     * The reimbursements waiting to be approved or paid.
     *
     * @param count      how many there are
     * @param totalCents what they ask back together
     * @param first      the ones filed first, up to five
     */
    public record FinanceOverviewReimbursements(int count, long totalCents, List<FinanceReimbursement> first) {}

    /**
     * The dues not yet paid.
     *
     * @param count     how many there are
     * @param leftCents what is still owed on them together
     * @param first     the ones due first, up to five
     */
    public record FinanceOverviewDues(int count, long leftCents, List<FinanceDuesEntry> first) {}

    /**
     * An invoice waiting for somebody.
     *
     * @param accountId   the account it is paid from or into, null while it is in the inbox without one
     * @param amountCents the gross amount, null while it is in the inbox without one
     */
    public record FinanceOverviewInvoice(
            int id,
            InvoiceDirection direction,
            InvoiceStatus status,
            String counterpartyName,
            @Nullable LocalDate dueDate,
            @Nullable Long amountCents,
            @Nullable Integer accountId) {}

    /**
     * What came in and went out on one category.
     *
     * @param parentId     the category it sits below, null for a top-level one
     * @param incomeCents  the money that came in
     * @param expenseCents the money that went out, as a positive sum
     */
    public record FinanceOverviewCategory(
            int categoryId, @Nullable Integer parentId, String name, long incomeCents, long expenseCents) {}

    /**
     * A budget running today.
     *
     * @param name        what it is for beyond its category, empty when nothing is added
     * @param accountName the account it is for, null for the whole station
     * @param takesIncome whether it plans income, so its use is what came in, rather than spending
     * @param usedCents   what the bookings counted against it took in its period, net of what went the other
     *                    way; null when the member may not see it, as on the budget plan
     * @param leftCents   its amount less what its parts set aside and what it used, below zero when used beyond it;
     *                    null whenever the use is withheld
     * @param periodStart the first day of its period running today
     * @param periodEnd   the first day after that period
     */
    public record FinanceOverviewBudget(
            int id,
            int categoryId,
            String categoryName,
            String name,
            @Nullable String accountName,
            boolean takesIncome,
            long amountCents,
            @Nullable Long usedCents,
            @Nullable Long leftCents,
            LocalDate periodStart,
            LocalDate periodEnd) {}

    /**
     * A budget a station shows on its public pages: amounts and period only.
     *
     * @param name        what it is for beyond its category, empty when nothing is added
     * @param takesIncome whether it plans income, so its use is what came in, rather than spending
     * @param usedCents   what the bookings counted against it took in its period, net of what went the other way
     * @param leftCents   its amount less what its parts set aside and what it used, below zero when used beyond it
     * @param periodStart the first day of its period running today
     * @param periodEnd   the first day after that period
     */
    public record FinancePublicBudget(
            String categoryName,
            String name,
            boolean takesIncome,
            long amountCents,
            long usedCents,
            long leftCents,
            LocalDate periodStart,
            LocalDate periodEnd) {}
}

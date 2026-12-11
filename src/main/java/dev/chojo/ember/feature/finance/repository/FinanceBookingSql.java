/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

/**
 * The SQL that reads what a booking's reference is printed from and what a booking paid, shared by the finance
 * repositories.
 */
public final class FinanceBookingSql {

    /**
     * The column {@code year_start_month}: the month the financial years start in at the station of a row, for the row
     * mappers that print a booking's reference.
     *
     * @param alias the alias of a table with a {@code station_id} column
     * @return the column expression
     */
    public static String startMonthOf(String alias) {
        return """
                COALESCE((SELECT fs.year_start_month FROM finance_settings fs WHERE fs.station_id = %s.station_id), 1)
                    AS year_start_month""".formatted(alias);
    }

    /**
     * The dues plan whose entry a claim belongs to, null for a claim of anything else, as a scalar subquery.
     *
     * @param claimId the expression naming the claim
     * @return the subquery
     */
    public static String duesPlanOf(String claimId) {
        return """
                (SELECT e.plan_id FROM finance_claim dc JOIN finance_dues_entry e ON e.id = dc.dues_entry_id
                 WHERE dc.id = %s)""".formatted(claimId);
    }

    /**
     * The column {@code confirmed}: whether a donation receipt confirms the booking of a row, which then stays.
     *
     * @param alias the alias of the booking table
     * @return the column expression
     */
    public static String confirmedOf(String alias) {
        return "EXISTS (SELECT 1 FROM finance_document_booking fdb WHERE fdb.booking_id = %s.id) AS confirmed"
                .formatted(alias);
    }

    private FinanceBookingSql() {}
}

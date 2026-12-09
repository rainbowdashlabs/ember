/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

/** The SQL that reads what a booking's reference is printed from, shared by the finance repositories. */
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

    private FinanceBookingSql() {}
}

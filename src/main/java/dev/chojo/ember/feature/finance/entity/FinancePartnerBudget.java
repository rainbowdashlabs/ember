/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

/**
 * A budget a partner station gives to this one, as last seen.
 *
 * @param partnerId      this station's partner row of the station keeping the budget
 * @param remoteBudgetId the id of the budget at the keeping station
 * @param name           the category and name of the budget as last named
 */
public record FinancePartnerBudget(int id, int stationId, int partnerId, int remoteBudgetId, String name) {

    /** Reads a given budget row. */
    public static RowMapping<FinancePartnerBudget> map() {
        return row -> new FinancePartnerBudget(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("partner_id"),
                row.getInt("remote_budget_id"),
                row.getString("name"));
    }
}

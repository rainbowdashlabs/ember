/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.lending.entity.LendingInvoicing;
import jakarta.inject.Singleton;

import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Data access for where a station books the invoices of its loans. */
@Singleton
public class LendingInvoicingRepository {

    /**
     * Where a station books the invoices of its loans, if it invoices them at all.
     *
     * @param stationId the station
     * @return the setting
     */
    public Optional<LendingInvoicing> find(int stationId) {
        return query("SELECT %s FROM lending_invoicing WHERE station_id = :station_id;", LendingInvoicing.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(LendingInvoicing.map())
                .first();
    }

    /**
     * Writes where a station books the invoices of its loans, replacing what was there.
     *
     * @param invoicing the setting
     */
    public void save(LendingInvoicing invoicing) {
        query("""
                INSERT INTO lending_invoicing(station_id, account_id, fund_id, category_id)
                VALUES (:station_id, :account_id, :fund_id, :category_id)
                ON CONFLICT (station_id) DO UPDATE SET account_id = :account_id, fund_id = :fund_id,
                    category_id = :category_id, updated_at = now();""")
                .single(call().bind("station_id", invoicing.stationId())
                        .bind("account_id", invoicing.accountId())
                        .bind("fund_id", invoicing.fundId())
                        .bind("category_id", invoicing.categoryId()))
                .insert();
    }

    /**
     * Stops invoicing a station's loans.
     *
     * @param stationId the station
     */
    public void clear(int stationId) {
        query("DELETE FROM lending_invoicing WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .delete();
    }
}

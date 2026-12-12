/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.lending.entity.LoanCharge;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Singleton;

import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Data access for the charges of loans to guests and members. */
@Singleton
public class LoanChargeRepository {

    /**
     * The charges of a loan, in their order.
     *
     * @param requestId the loan
     * @return the charges
     */
    public List<LoanCharge> find(int requestId) {
        return query(
                        "SELECT %s FROM lending_charge WHERE request_id = :request_id ORDER BY position;",
                        LoanCharge.COLUMNS)
                .single(call().bind("request_id", requestId))
                .map(LoanCharge.map())
                .all();
    }

    /**
     * Replaces the charges of a loan with the ones given, in their order.
     *
     * @param requestId the loan
     * @param charges   the charges
     */
    public void replace(int requestId, List<LoanCharge> charges) {
        Transactions.run(() -> {
            lock(requestId);
            query("DELETE FROM lending_charge WHERE request_id = :request_id;")
                    .single(call().bind("request_id", requestId))
                    .delete();
            int position = 1;
            for (var charge : charges) {
                query("""
                        INSERT INTO lending_charge(request_id, position, text, quantity, unit, unit_price_cents, vat_rate)
                        VALUES (:request_id, :position, :text, :quantity, :unit, :price, :vat_rate);""")
                        .single(call().bind("request_id", requestId)
                                .bind("position", position++)
                                .bind("text", charge.text())
                                .bind("quantity", charge.quantity())
                                .bind("unit", charge.unit())
                                .bind("price", charge.unitPriceCents())
                                .bind("vat_rate", charge.vatRate()))
                        .insert();
            }
        });
    }

    /**
     * Seeds the charges of a loan where it has none yet, so a loan approved again keeps what the managers made of
     * them.
     *
     * @param requestId the loan
     * @param charges   the first charges
     * @return whether they were written
     */
    public boolean seed(int requestId, List<LoanCharge> charges) {
        return Transactions.call(() -> {
            lock(requestId);
            boolean any = query("SELECT 1 FROM lending_charge WHERE request_id = :request_id LIMIT 1;")
                    .single(call().bind("request_id", requestId))
                    .map(row -> true)
                    .first()
                    .isPresent();
            if (any) return false;
            replace(requestId, charges);
            return true;
        });
    }

    private static void lock(int requestId) {
        query("SELECT pg_advisory_xact_lock(hashtext('lending_charge:' || :request_id));")
                .single(call().bind("request_id", requestId))
                .map(row -> 0)
                .first();
    }
}

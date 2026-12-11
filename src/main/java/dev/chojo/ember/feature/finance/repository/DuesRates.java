/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * The SQL that stores and reads the rates of a dues plan or a standing fee, one rate per group or tag. Both keep their
 * rates in a table of the same shape, keyed by the column naming their owner.
 */
public final class DuesRates {
    /** The rates of a dues plan. */
    public static final DuesRates PLAN = new DuesRates("finance_dues_rate", "plan_id");

    /** The rates of a standing fee. */
    public static final DuesRates FEE = new DuesRates("finance_dues_fee_rate", "fee_id");

    private final String table;
    private final String ownerColumn;

    private DuesRates(String table, String ownerColumn) {
        this.table = table;
        this.ownerColumn = ownerColumn;
    }

    /**
     * Replaces the rates of one owner.
     *
     * @param ownerId the plan or fee
     * @param rates   the rates, one per group or tag
     */
    public void replace(int ownerId, List<FinanceDuesRate> rates) {
        query("DELETE FROM %s WHERE %s = :owner_id;", table, ownerColumn)
                .single(call().bind("owner_id", ownerId))
                .delete();
        for (var rate : rates) {
            query("""
                    INSERT INTO %s(%s, group_id, tag_id, amount_cents)
                    VALUES (:owner_id, :group_id, :tag_id, :amount_cents);""", table, ownerColumn)
                    .single(call().bind("owner_id", ownerId)
                            .bind("group_id", rate.groupId())
                            .bind("tag_id", rate.tagId())
                            .bind("amount_cents", rate.amountCents()))
                    .insert();
        }
    }

    /**
     * Gives each owner its rates, the lowest amount first.
     *
     * @param owners    the plans or fees
     * @param idOf      the id of an owner
     * @param withRates the owner carrying the given rates
     * @param <T>       the kind of owner
     * @return the owners in their order, each with its rates
     */
    public <T> List<T> attach(
            List<T> owners, ToIntFunction<T> idOf, BiFunction<T, List<FinanceDuesRate>, T> withRates) {
        if (owners.isEmpty()) return owners;
        var ids = owners.stream().map(idOf::applyAsInt).toList();
        Map<Integer, List<FinanceDuesRate>> rates = new HashMap<>();
        query("""
                SELECT %s AS owner_id, group_id, tag_id, amount_cents
                FROM %s
                WHERE %s = ANY(:ids)
                ORDER BY amount_cents, group_id, tag_id;""", ownerColumn, table, ownerColumn)
                .single(call().bind("ids", ids, PostgreSqlTypes.INTEGER))
                .map(row ->
                        Map.entry(row.getInt("owner_id"), FinanceDuesRate.map().map(row)))
                .all()
                .forEach(row -> rates.computeIfAbsent(row.getKey(), key -> new ArrayList<>())
                        .add(row.getValue()));
        return owners.stream()
                .map(owner -> withRates.apply(owner, rates.getOrDefault(idOf.applyAsInt(owner), List.of())))
                .toList();
    }
}

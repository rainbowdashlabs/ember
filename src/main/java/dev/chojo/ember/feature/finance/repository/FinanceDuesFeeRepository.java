/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Stores standing fees with their rates. Who pays a fee is kept as a restriction of
 * {@code RestrictionType.FINANCE_DUES_FEE_PAYERS}, and the periods a fee opened are dues plans naming it.
 */
@Singleton
public class FinanceDuesFeeRepository {
    private static final String FEE_COLUMNS = """
            f.id, f.station_id, f.account_id, f.fund_id, f.category_id, f.partner_account_id, f.partner_category_id,
            f.name, f.amount_cents, f.request_month, f.request_day, f.due_month, f.due_day, f.first_year, f.join_rule,
            f.members_raise, f.active, f.reactivated_on, f.created_at, f.updated_at""";

    /**
     * What a fee asks of its members and when, as it is set up or changed.
     *
     * @param name         what the fee is called
     * @param amountCents  the full amount a member owes
     * @param requestMonth the month of the day each year the period opens
     * @param requestDay   that day of the month
     * @param dueMonth     the month of the day each year the fee is due
     * @param dueDay       that day of the month
     * @param joinRule     whether a member joining after the due date pays in the year of joining
     * @param membersRaise whether a member may set their own open dues higher
     * @param firstYear    the first year the fee opens a period for
     */
    public record Terms(
            String name,
            long amountCents,
            int requestMonth,
            int requestDay,
            int dueMonth,
            int dueDay,
            DuesJoinRule joinRule,
            boolean membersRaise,
            int firstYear) {}

    /**
     * Where a fee's dues are paid and booked: an own account, fund and category, or a partner's account and category.
     *
     * @param accountId         the own account, or null
     * @param fundId            the fund of the own account, or null
     * @param categoryId        the own category, or null
     * @param partnerAccountId  the partner's account as this station knows it, or null
     * @param partnerCategoryId the partner's category, or null
     */
    public record Target(
            @Nullable Integer accountId,
            @Nullable Integer fundId,
            @Nullable Integer categoryId,
            @Nullable Integer partnerAccountId,
            @Nullable Integer partnerCategoryId) {}

    /**
     * Records a fee.
     *
     * @param stationId the station
     * @param target    where its dues are paid
     * @param terms     what it asks and when
     * @param createdBy the member who set it up
     * @return the new fee's id
     */
    public int create(int stationId, Target target, Terms terms, int createdBy) {
        return query("""
                INSERT
                INTO
                    finance_dues_fee(station_id, account_id, fund_id, category_id, partner_account_id,
                                     partner_category_id, name, amount_cents, request_month, request_day, due_month,
                                     due_day, first_year, join_rule, members_raise, created_by)
                VALUES
                    (:station_id, :account_id, :fund_id, :category_id, :partner_account_id, :partner_category_id,
                     :name, :amount_cents, :request_month, :request_day, :due_month, :due_day, :first_year, :join_rule,
                     :members_raise, :created_by)
                RETURNING id;""")
                .single(withTerms(
                        call().bind("station_id", stationId)
                                .bind("account_id", target.accountId())
                                .bind("fund_id", target.fundId())
                                .bind("category_id", target.categoryId())
                                .bind("partner_account_id", target.partnerAccountId())
                                .bind("partner_category_id", target.partnerCategoryId())
                                .bind("created_by", createdBy),
                        terms))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    /**
     * Changes what a fee asks and when, and the category its payments are booked on. The account stays.
     *
     * @param id         the fee
     * @param categoryId the category: an own one for a fee paid into an own account, the partner's otherwise
     * @param terms      what it asks and when
     */
    public void update(int id, int categoryId, Terms terms) {
        query("""
                UPDATE finance_dues_fee
                SET category_id = CASE WHEN account_id IS NULL THEN NULL ELSE :category_id END,
                    partner_category_id = CASE WHEN account_id IS NULL THEN :category_id ELSE NULL END,
                    name = :name, amount_cents = :amount_cents, request_month = :request_month,
                    request_day = :request_day, due_month = :due_month, due_day = :due_day, first_year = :first_year,
                    join_rule = :join_rule,
                    members_raise = :members_raise, updated_at = now()
                WHERE id = :id;""")
                .single(withTerms(call().bind("id", id).bind("category_id", categoryId), terms))
                .update();
    }

    private static Call withTerms(Call call, Terms terms) {
        return call.bind("name", terms.name())
                .bind("amount_cents", terms.amountCents())
                .bind("request_month", terms.requestMonth())
                .bind("request_day", terms.requestDay())
                .bind("due_month", terms.dueMonth())
                .bind("due_day", terms.dueDay())
                .bind("first_year", terms.firstYear())
                .bind("join_rule", terms.joinRule())
                .bind("members_raise", terms.membersRaise());
    }

    /**
     * Archives a fee, so it opens no more periods.
     *
     * @param id the fee
     */
    public void archive(int id) {
        query("UPDATE finance_dues_fee SET active = FALSE, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id))
                .update();
    }

    /**
     * Takes an archived fee back into use and records the day, so the years it was archived are not caught up. A fee
     * still in use is left as it is, keeping the day it was last taken back.
     *
     * @param id  the fee
     * @param day the day it is at the fee's station
     */
    public void reactivate(int id, LocalDate day) {
        query("""
                UPDATE finance_dues_fee
                SET active = TRUE, reactivated_on = :day, updated_at = now()
                WHERE id = :id AND NOT active;""").single(call().bind("id", id).bind("day", day)).update();
    }

    /**
     * Removes a fee with its rates and payers, as long as it opened no period.
     *
     * @param id the fee
     * @return whether it was removed; false where a period belongs to it
     */
    public boolean deleteWithoutPeriods(int id) {
        return query("""
                DELETE FROM finance_dues_fee f
                WHERE f.id = :id
                  AND NOT EXISTS (SELECT 1 FROM finance_dues_plan p WHERE p.fee_id = f.id);""").single(call().bind("id", id)).delete().changed();
    }

    /**
     * Replaces the rates of a fee.
     *
     * @param feeId the fee
     * @param rates the rates, one per group or tag
     */
    public void setRates(int feeId, List<FinanceDuesRate> rates) {
        query("DELETE FROM finance_dues_fee_rate WHERE fee_id = :fee_id;")
                .single(call().bind("fee_id", feeId))
                .delete();
        for (var rate : rates) {
            query("""
                    INSERT INTO finance_dues_fee_rate(fee_id, group_id, tag_id, amount_cents)
                    VALUES (:fee_id, :group_id, :tag_id, :amount_cents);""")
                    .single(call().bind("fee_id", feeId)
                            .bind("group_id", rate.groupId())
                            .bind("tag_id", rate.tagId())
                            .bind("amount_cents", rate.amountCents()))
                    .insert();
        }
    }

    /**
     * One fee of a station, with its rates.
     *
     * @param stationId the station
     * @param id        the fee
     * @return the fee, empty when the station has none of that id
     */
    public Optional<FinanceDuesFee> findFee(int stationId, int id) {
        return query("SELECT %s FROM finance_dues_fee f WHERE f.station_id = :station_id AND f.id = :id;", FEE_COLUMNS)
                .single(call().bind("station_id", stationId).bind("id", id))
                .map(FinanceDuesFee.map())
                .first()
                .map(fee -> withRates(List.of(fee)).getFirst());
    }

    /**
     * The fees of a station with their rates, the active ones first and each by name.
     *
     * @param stationId the station
     * @return the fees
     */
    public List<FinanceDuesFee> findFees(int stationId) {
        return withRates(query("""
                SELECT %s
                FROM finance_dues_fee f
                WHERE f.station_id = :station_id
                ORDER BY f.active DESC, lower(f.name), f.id;""", FEE_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FinanceDuesFee.map())
                .all());
    }

    /**
     * The active fees of every station with their rates, the ones that still open periods.
     *
     * @return the fees, by station and id
     */
    public List<FinanceDuesFee> findActive() {
        return withRates(
                query("SELECT %s FROM finance_dues_fee f WHERE f.active ORDER BY f.station_id, f.id;", FEE_COLUMNS)
                        .single(call())
                        .map(FinanceDuesFee.map())
                        .all());
    }

    private List<FinanceDuesFee> withRates(List<FinanceDuesFee> fees) {
        if (fees.isEmpty()) return fees;
        var ids = fees.stream().map(FinanceDuesFee::id).toList();
        Map<Integer, List<FinanceDuesRate>> rates = new HashMap<>();
        query("""
                SELECT fee_id, group_id, tag_id, amount_cents
                FROM finance_dues_fee_rate
                WHERE fee_id = ANY(:ids)
                ORDER BY amount_cents, group_id, tag_id;""")
                .single(call().bind("ids", ids, PostgreSqlTypes.INTEGER))
                .map(row ->
                        Map.entry(row.getInt("fee_id"), FinanceDuesRate.map().map(row)))
                .all()
                .forEach(row -> rates.computeIfAbsent(row.getKey(), key -> new ArrayList<>())
                        .add(row.getValue()));
        return fees.stream()
                .map(fee -> fee.with(rates.getOrDefault(fee.id(), List.of()), fee.payers(), fee.periods()))
                .toList();
    }
}

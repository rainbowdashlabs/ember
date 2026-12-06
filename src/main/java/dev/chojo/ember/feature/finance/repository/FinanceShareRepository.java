/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAccountShare;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAction;
import dev.chojo.ember.feature.finance.entity.FinancePartnerActivity;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * Stores what a station shares of its finances with its partner stations: accounts with a level, budgets given
 * to them, and the record of what the partners' people changed.
 */
@Singleton
public class FinanceShareRepository {
    private static final String ACCOUNT_COLUMNS = SqlSupport.alias("a", """
            id, station_id, holder_id, name, kind, iban, bic, bank_name, archived, open_to_members, created_at""");
    private static final String ACTIVITY_COLUMNS = """
            id, station_id, account_id, partner_station_uid, partner_name, actor_name, action, subject, happened_at""";

    /**
     * An account shared with a partner, or one fund of it, with how far.
     *
     * @param uid  the public identity of the account, or of the fund where only a fund is shared
     * @param fund the fund shared, or null where the whole account is
     */
    public record SharedAccount(
            FinanceAccount account,
            UUID uid,
            FinanceShareLevel level,
            @Nullable FinanceFund fund) {

        /**
         * A whole account shared.
         *
         * @param account the account
         * @param uid     its public identity
         * @param level   how far it is shared
         */
        public SharedAccount(FinanceAccount account, UUID uid, FinanceShareLevel level) {
            this(account, uid, level, null);
        }

        /**
         * The fund shared, if only a fund is.
         *
         * @return its id, or null for a whole account
         */
        public @Nullable Integer fundId() {
            return fund == null ? null : fund.id();
        }
    }

    private static final String FUND_COLUMNS = """
            f.id AS fund_id, f.account_id AS fund_account_id, f.holder_id AS fund_holder_id, f.name AS fund_name,
            f.opening_balance_cents, f.archived AS fund_archived, f.created_at AS fund_created_at, f.uid AS fund_uid""";

    /**
     * Shares a fund with a partner, or changes how far.
     *
     * @param fundId    the fund
     * @param partnerId the partner
     * @param level     how far
     */
    public void shareFund(int fundId, int partnerId, FinanceShareLevel level) {
        query("""
                INSERT INTO finance_fund_share(fund_id, partner_id, level)
                VALUES (:fund_id, :partner_id, :level)
                ON CONFLICT (fund_id, partner_id) DO UPDATE SET level = excluded.level;""")
                .single(call().bind("fund_id", fundId)
                        .bind("partner_id", partnerId)
                        .bind("level", level))
                .insert();
    }

    /**
     * Stops sharing a fund with a partner.
     *
     * @param fundId    the fund
     * @param partnerId the partner
     * @return whether it was shared
     */
    public boolean unshareFund(int fundId, int partnerId) {
        return query("DELETE FROM finance_fund_share WHERE fund_id = :fund_id AND partner_id = :partner_id;")
                .single(call().bind("fund_id", fundId).bind("partner_id", partnerId))
                .delete()
                .changed();
    }

    /**
     * Takes the share of a fund with a partner for the running transaction, as for a whole account.
     *
     * @param fundId    the fund
     * @param partnerId the partner
     * @return how far it is shared, empty when it is not
     */
    public Optional<FinanceShareLevel> lockFundShare(int fundId, int partnerId) {
        return query("""
                        SELECT level FROM finance_fund_share
                        WHERE fund_id = :fund_id AND partner_id = :partner_id
                        FOR SHARE;""")
                .single(call().bind("fund_id", fundId).bind("partner_id", partnerId))
                .map(row -> FinanceShareLevel.valueOf(row.getString("level")))
                .first();
    }

    /**
     * The partners a fund is shared with.
     *
     * @param fundId the fund
     * @return the shares, by the partner's name
     */
    public List<FinanceAccountShare> sharesOfFund(int fundId) {
        return query("""
                SELECT f.account_id, s.partner_id, s.level, p.partner_station_id, p.partner_station_name
                FROM finance_fund_share s
                JOIN finance_fund f ON f.id = s.fund_id
                JOIN federation_partner p ON p.id = s.partner_id
                WHERE s.fund_id = :fund_id
                ORDER BY lower(coalesce(p.partner_station_name, '')), s.partner_id;""")
                .single(call().bind("fund_id", fundId))
                .map(row -> new FinanceAccountShare(
                        row.getInt("account_id"),
                        row.getInt("partner_id"),
                        row.get("partner_station_id", UUID_STRING),
                        row.getString("partner_station_name"),
                        row.getEnum("level", FinanceShareLevel.class)))
                .all();
    }

    private List<SharedAccount> sharedFunds(int partnerId, @Nullable UUID uid) {
        return query("""
                SELECT %s, %s, s.level
                FROM finance_fund_share s
                JOIN finance_fund f ON f.id = s.fund_id
                JOIN finance_account a ON a.id = f.account_id
                WHERE s.partner_id = :partner_id
                  AND (CAST(:uid AS UUID) IS NULL OR f.uid = CAST(:uid AS UUID))
                ORDER BY a.archived, lower(a.name), f.id;""", ACCOUNT_COLUMNS, FUND_COLUMNS)
                .single(call().bind("partner_id", partnerId).bind("uid", uid, UUID_STRING))
                .map(row -> new SharedAccount(
                        FinanceAccount.map().map(row),
                        row.get("fund_uid", UUID_STRING),
                        row.getEnum("level", FinanceShareLevel.class),
                        new FinanceFund(
                                row.getInt("fund_id"),
                                row.getInt("fund_account_id"),
                                row.getInt("fund_holder_id"),
                                row.getString("fund_name"),
                                row.getLong("opening_balance_cents"),
                                row.getBoolean("fund_archived"),
                                row.get("fund_created_at", INSTANT_TIMESTAMP))))
                .all();
    }

    /**
     * The public identity of an account.
     *
     * @param accountId the account
     * @return its uid, empty when there is no such account
     */
    public Optional<UUID> uidOf(int accountId) {
        return query("SELECT uid FROM finance_account WHERE id = :id;")
                .single(call().bind("id", accountId))
                .map(row -> row.get("uid", UUID_STRING))
                .first();
    }

    /**
     * Shares an account with a partner, or changes how far.
     *
     * @param accountId the account
     * @param partnerId the keeping station's partner row
     * @param level     how far
     */
    public void share(int accountId, int partnerId, FinanceShareLevel level) {
        query("""
                INSERT INTO finance_account_share(account_id, partner_id, level)
                VALUES (:account_id, :partner_id, :level)
                ON CONFLICT (account_id, partner_id) DO UPDATE SET level = excluded.level;""")
                .single(call().bind("account_id", accountId)
                        .bind("partner_id", partnerId)
                        .bind("level", level))
                .insert();
    }

    /**
     * Locks the share of an account with a partner for the running transaction and reads how far it goes, so a write
     * of the partner's people and the share's removal or lowering never pass each other.
     *
     * @param accountId the account
     * @param partnerId the station's partner row
     * @return how far the account is shared, empty when it is not
     */
    public Optional<FinanceShareLevel> lockShare(int accountId, int partnerId) {
        return query("""
                        SELECT level FROM finance_account_share
                        WHERE account_id = :account_id AND partner_id = :partner_id
                        FOR SHARE;""")
                .single(call().bind("account_id", accountId).bind("partner_id", partnerId))
                .map(row -> FinanceShareLevel.valueOf(row.getString("level")))
                .first();
    }

    /**
     * Stops sharing an account with a partner.
     *
     * @param accountId the account
     * @param partnerId the keeping station's partner row
     * @return whether it was shared
     */
    public boolean unshare(int accountId, int partnerId) {
        return query("DELETE FROM finance_account_share WHERE account_id = :account_id AND partner_id = :partner_id;")
                .single(call().bind("account_id", accountId).bind("partner_id", partnerId))
                .delete()
                .changed();
    }

    /**
     * Who an account is shared with.
     *
     * @param accountId the account
     * @return the shares, by partner name
     */
    public List<FinanceAccountShare> sharesOf(int accountId) {
        return query("""
                SELECT s.account_id, s.partner_id, s.level, p.partner_station_id, p.partner_station_name
                FROM finance_account_share s
                JOIN federation_partner p ON p.id = s.partner_id
                WHERE s.account_id = :account_id
                ORDER BY lower(coalesce(p.partner_station_name, '')), s.partner_id;""")
                .single(call().bind("account_id", accountId))
                .map(row -> new FinanceAccountShare(
                        row.getInt("account_id"),
                        row.getInt("partner_id"),
                        row.get("partner_station_id", UUID_STRING),
                        row.getString("partner_station_name"),
                        row.getEnum("level", FinanceShareLevel.class)))
                .all();
    }

    /**
     * The accounts shared with a partner.
     *
     * @param partnerId the keeping station's partner row
     * @return the accounts, by name
     */
    public List<SharedAccount> sharedWith(int partnerId) {
        var whole = query("""
                SELECT %s, a.uid, s.level
                FROM finance_account_share s
                JOIN finance_account a ON a.id = s.account_id
                WHERE s.partner_id = :partner_id
                ORDER BY a.archived, lower(a.name), a.id;""", ACCOUNT_COLUMNS)
                .single(call().bind("partner_id", partnerId))
                .map(row -> new SharedAccount(
                        FinanceAccount.map().map(row),
                        row.get("uid", UUID_STRING),
                        row.getEnum("level", FinanceShareLevel.class)))
                .all();
        var all = new ArrayList<>(whole);
        all.addAll(sharedFunds(partnerId, null));
        all.sort(Comparator.comparing((SharedAccount shared) -> shared.account().archived())
                .thenComparing(shared -> shared.account().name().toLowerCase(Locale.ROOT))
                .thenComparing(shared -> {
                    var fund = shared.fund();
                    return fund == null ? "" : fund.name().toLowerCase(Locale.ROOT);
                }));
        return all;
    }

    /**
     * One account shared with a partner.
     *
     * @param partnerId the keeping station's partner row
     * @param uid       the public identity of the account
     * @return the account with its level, empty when it is not shared with the partner
     */
    public Optional<SharedAccount> sharedAccount(int partnerId, UUID uid) {
        return query("""
                SELECT %s, a.uid, s.level
                FROM finance_account_share s
                JOIN finance_account a ON a.id = s.account_id
                WHERE s.partner_id = :partner_id AND a.uid = :uid::UUID;""", ACCOUNT_COLUMNS)
                .single(call().bind("partner_id", partnerId).bind("uid", uid, UUID_STRING))
                .map(row -> new SharedAccount(
                        FinanceAccount.map().map(row),
                        row.get("uid", UUID_STRING),
                        row.getEnum("level", FinanceShareLevel.class)))
                .first()
                .or(() -> sharedFunds(partnerId, uid).stream().findFirst());
    }

    /**
     * Gives a budget to the partners named and takes it from every other.
     *
     * @param budgetId   the budget
     * @param partnerIds the keeping station's partner rows of the stations it is given to
     */
    public void setGiven(int budgetId, List<Integer> partnerIds) {
        query("DELETE FROM finance_budget_partner WHERE budget_id = :budget_id;")
                .single(call().bind("budget_id", budgetId))
                .delete();
        for (int partnerId : partnerIds) {
            query("""
                    INSERT INTO finance_budget_partner(budget_id, partner_id)
                    VALUES (:budget_id, :partner_id)
                    ON CONFLICT DO NOTHING;""")
                    .single(call().bind("budget_id", budgetId).bind("partner_id", partnerId))
                    .insert();
        }
    }

    /**
     * Which partners a budget is given to.
     *
     * @param budgetId the budget
     * @return the keeping station's partner rows
     */
    public List<Integer> givenTo(int budgetId) {
        return query("SELECT partner_id FROM finance_budget_partner WHERE budget_id = :budget_id ORDER BY partner_id;")
                .single(call().bind("budget_id", budgetId))
                .map(row -> row.getInt("partner_id"))
                .all();
    }

    /**
     * The budgets of a station given to a partner.
     *
     * @param partnerId the keeping station's partner row
     * @return the budget ids
     */
    public List<Integer> givenBudgets(int partnerId) {
        return query("SELECT budget_id FROM finance_budget_partner WHERE partner_id = :partner_id ORDER BY budget_id;")
                .single(call().bind("partner_id", partnerId))
                .map(row -> row.getInt("budget_id"))
                .all();
    }

    /**
     * Records a change a partner's person made.
     *
     * @param stationId         the station whose finances were changed
     * @param accountId         the shared account changed, or null for a budget
     * @param partnerStationUid the partner station
     * @param partnerName       its name now
     * @param actorName         the person as the partner reported them
     * @param action            what was done
     * @param subject           what it was done to
     */
    public void record(
            int stationId,
            @Nullable Integer accountId,
            UUID partnerStationUid,
            String partnerName,
            String actorName,
            FinancePartnerAction action,
            String subject) {
        query("""
                INSERT INTO finance_partner_activity(station_id, account_id, partner_station_uid, partner_name,
                                                     actor_name, action, subject)
                VALUES (:station_id, :account_id, :partner_station_uid::UUID, :partner_name, :actor_name, :action,
                        :subject);""")
                .single(call().bind("station_id", stationId)
                        .bind("account_id", accountId)
                        .bind("partner_station_uid", partnerStationUid, UUID_STRING)
                        .bind("partner_name", partnerName)
                        .bind("actor_name", actorName)
                        .bind("action", action)
                        .bind("subject", subject))
                .insert();
    }

    /**
     * What partners' people changed on an account, the latest first.
     *
     * @param accountId the account
     * @param limit     the most entries read
     * @return the changes
     */
    public List<FinancePartnerActivity> activityOf(int accountId, int limit) {
        return query("""
                SELECT %s FROM finance_partner_activity
                WHERE account_id = :account_id
                ORDER BY happened_at DESC, id DESC
                LIMIT :limit;""", ACTIVITY_COLUMNS)
                .single(call().bind("account_id", accountId).bind("limit", limit))
                .map(FinancePartnerActivity.map())
                .all();
    }

    /**
     * What partners' people changed on the budgets of a station, the latest first.
     *
     * @param stationId the station
     * @param limit     the most entries read
     * @return the changes
     */
    public List<FinancePartnerActivity> budgetActivity(int stationId, int limit) {
        return query("""
                SELECT %s FROM finance_partner_activity
                WHERE station_id = :station_id AND account_id IS NULL
                ORDER BY happened_at DESC, id DESC
                LIMIT :limit;""", ACTIVITY_COLUMNS)
                .single(call().bind("station_id", stationId).bind("limit", limit))
                .map(FinancePartnerActivity.map())
                .all();
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAccount;
import dev.chojo.ember.feature.finance.entity.FinancePartnerBudget;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.restriction.RestrictionSql;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * Stores, at the station something is shared with, the accounts partner stations share with it and the budgets
 * they give to it, as last seen, so the station can name its own people for them.
 */
@Singleton
public class FinancePartnerRepository {
    private static final String ACCOUNT_COLUMNS =
            "id, station_id, partner_id, remote_uid, name, level, seen_at, iban, bic, holder_name";
    private static final String BUDGET_COLUMNS = "id, station_id, partner_id, remote_budget_id, name";

    /**
     * A shared account a member of this station reaches, with what they may do on it.
     *
     * @param access never {@link AccountAccess#NONE}; a bookkeeper only where the account is shared as manager
     */
    public record ReachedAccount(FinancePartnerAccount account, AccountAccess access) {}

    /**
     * Notes an account a partner lists as shared, adding it or bringing its name and level up to date.
     *
     * @param stationId the station it is shared with
     * @param partnerId that station's partner row
     * @param remoteUid the account's public identity
     * @param name      its name
     * @param level     how far it is shared
     * @return the account as stored
     */
    public FinancePartnerAccount noteAccount(
            int stationId, int partnerId, UUID remoteUid, String name, FinanceShareLevel level) {
        return noteAccount(stationId, partnerId, remoteUid, name, level, null, null, "");
    }

    /**
     * Notes an account a partner lists as shared with where its money is paid to, adding it or bringing it up to date.
     *
     * @param stationId  the station it is shared with
     * @param partnerId  that station's partner row
     * @param remoteUid  the account's public identity
     * @param name       its name
     * @param level      how far it is shared
     * @param iban       its IBAN, or null
     * @param bic        its BIC, or null
     * @param holderName who the money on it belongs to
     * @return the account as stored
     */
    public FinancePartnerAccount noteAccount(
            int stationId,
            int partnerId,
            UUID remoteUid,
            String name,
            FinanceShareLevel level,
            @Nullable String iban,
            @Nullable String bic,
            String holderName) {
        return query("""
                INSERT INTO finance_partner_account(station_id, partner_id, remote_uid, name, level, iban, bic, holder_name)
                VALUES (:station_id, :partner_id, :remote_uid::UUID, :name, :level, :iban, :bic, :holder_name)
                ON CONFLICT (partner_id, remote_uid) DO UPDATE
                    SET name = excluded.name, level = excluded.level, iban = excluded.iban, bic = excluded.bic,
                        holder_name = excluded.holder_name, seen_at = now()
                RETURNING %s;""", ACCOUNT_COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("partner_id", partnerId)
                        .bind("remote_uid", remoteUid, UUID_STRING)
                        .bind("name", name)
                        .bind("level", level)
                        .bind("iban", iban)
                        .bind("bic", bic)
                        .bind("holder_name", holderName))
                .map(FinancePartnerAccount.map())
                .first()
                .orElseThrow();
    }

    /**
     * Forgets the accounts of a partner it no longer lists as shared, with the people named for them. An account dues
     * plans or standing fees are collected on stays, so they keep their target and find it again should it be shared
     * anew.
     *
     * @param partnerId the partner row
     * @param kept      the accounts it still lists
     */
    public void forgetAccountsBut(int partnerId, Collection<UUID> kept) {
        query("""
                DELETE FROM finance_partner_account a
                WHERE partner_id = :partner_id AND NOT (remote_uid = ANY(:kept::UUID[]))
                  AND NOT EXISTS (SELECT 1 FROM finance_dues_plan p WHERE p.partner_account_id = a.id)
                  AND NOT EXISTS (SELECT 1 FROM finance_dues_fee d WHERE d.partner_account_id = a.id);""")
                .single(call().bind("partner_id", partnerId)
                        .bind("kept", kept.stream().map(UUID::toString).toList(), PostgreSqlTypes.TEXT))
                .delete();
    }

    /**
     * The shared accounts of a station.
     *
     * @param stationId the station
     * @return the accounts, by name
     */
    public List<FinancePartnerAccount> accountsOf(int stationId) {
        return query("""
                SELECT %s FROM finance_partner_account
                WHERE station_id = :station_id
                ORDER BY lower(name), id;""", ACCOUNT_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FinancePartnerAccount.map())
                .all();
    }

    /**
     * One shared account.
     *
     * @param id the account at this station
     * @return the account, empty when there is none of that id
     */
    public Optional<FinancePartnerAccount> findAccount(int id) {
        return SqlSupport.findById("finance_partner_account", ACCOUNT_COLUMNS, id, FinancePartnerAccount.map());
    }

    /**
     * The shared accounts of a station a member reaches, as a bookkeeper or a viewer. Bookkeeping is reached
     * only on an account shared as manager; a bookkeeper of one shared as viewer reads it.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the accounts with the access, by name
     */
    public List<ReachedAccount> reachedBy(int stationId, int memberId) {
        return reached(stationId, memberId, null, null);
    }

    /**
     * One shared account of a station a member reaches, asked by its partner and its identity there.
     *
     * @param stationId the station
     * @param memberId  the member
     * @param partnerId the station's partner row of the station keeping it
     * @param remoteUid the account's identity at that station
     * @return the account with the access, empty when the member does not reach it
     */
    public Optional<ReachedAccount> reachedBy(int stationId, int memberId, int partnerId, UUID remoteUid) {
        return reached(stationId, memberId, partnerId, remoteUid).stream().findFirst();
    }

    private List<ReachedAccount> reached(
            int stationId, int memberId, @Nullable Integer partnerId, @Nullable UUID remoteUid) {
        return query(
                        """
                SELECT %s, access
                FROM (SELECT a.*,
                             CASE
                                 WHEN a.level = 'MANAGER' AND %s AND %s THEN 'BOOKKEEPER'
                                 WHEN (%s AND %s) OR (%s AND %s) THEN 'VIEWER'
                                 ELSE 'NONE'
                             END AS access
                      FROM finance_partner_account a
                      WHERE a.station_id = :station_id
                        AND (:partner_id::INT IS NULL OR a.partner_id = :partner_id::INT)
                        AND (:remote_uid::UUID IS NULL OR a.remote_uid = :remote_uid::UUID)) a
                WHERE access <> 'NONE'
                ORDER BY lower(a.name), a.id;""",
                        SqlSupport.alias("a", ACCOUNT_COLUMNS),
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS, "a.id"),
                        RestrictionSql.admits(
                                RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS, "a.id", ":member_id"),
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS, "a.id"),
                        RestrictionSql.admits(
                                RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS, "a.id", ":member_id"),
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_PARTNER_ACCOUNT_VIEWERS, "a.id"),
                        RestrictionSql.admits(RestrictionType.FINANCE_PARTNER_ACCOUNT_VIEWERS, "a.id", ":member_id"))
                .single(call().bind("station_id", stationId)
                        .bind("member_id", memberId)
                        .bind("partner_id", partnerId)
                        .bind("remote_uid", remoteUid, UUID_STRING))
                .map(row -> new ReachedAccount(
                        FinancePartnerAccount.map().map(row), row.getEnum("access", AccountAccess.class)))
                .all();
    }

    /**
     * Notes a budget a partner lists as given to this station.
     *
     * @param stationId      the station it is given to
     * @param partnerId      that station's partner row
     * @param remoteBudgetId the budget's id at the partner
     * @param name           its category and name
     * @return the budget as stored
     */
    public FinancePartnerBudget noteBudget(int stationId, int partnerId, int remoteBudgetId, String name) {
        return query("""
                INSERT INTO finance_partner_budget(station_id, partner_id, remote_budget_id, name)
                VALUES (:station_id, :partner_id, :remote_budget_id, :name)
                ON CONFLICT (partner_id, remote_budget_id) DO UPDATE SET name = excluded.name, seen_at = now()
                RETURNING %s;""", BUDGET_COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("partner_id", partnerId)
                        .bind("remote_budget_id", remoteBudgetId)
                        .bind("name", name))
                .map(FinancePartnerBudget.map())
                .first()
                .orElseThrow();
    }

    /**
     * Forgets the budgets of a partner it no longer lists as given, with the owners named for them.
     *
     * @param partnerId the partner row
     * @param kept      the budget ids it still lists
     */
    public void forgetBudgetsBut(int partnerId, Collection<Integer> kept) {
        query("""
                DELETE FROM finance_partner_budget
                WHERE partner_id = :partner_id AND NOT (remote_budget_id = ANY(:kept::INT[]));""")
                .single(call().bind("partner_id", partnerId).bind("kept", List.copyOf(kept), PostgreSqlTypes.INTEGER))
                .delete();
    }

    /**
     * The given budgets of a station.
     *
     * @param stationId the station
     * @return the budgets, by name
     */
    public List<FinancePartnerBudget> budgetsOf(int stationId) {
        return query("""
                SELECT %s FROM finance_partner_budget
                WHERE station_id = :station_id
                ORDER BY lower(name), id;""", BUDGET_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FinancePartnerBudget.map())
                .all();
    }

    /**
     * One given budget.
     *
     * @param id the budget at this station
     * @return the budget, empty when there is none of that id
     */
    public Optional<FinancePartnerBudget> findBudget(int id) {
        return SqlSupport.findById("finance_partner_budget", BUDGET_COLUMNS, id, FinancePartnerBudget.map());
    }

    /**
     * The given budgets of a partner a member owns.
     *
     * @param partnerId the partner row
     * @param memberId  the member
     * @return the budgets' ids at the partner
     */
    public List<Integer> ownedRemoteBudgets(int partnerId, int memberId) {
        return query(
                        """
                SELECT b.remote_budget_id
                FROM finance_partner_budget b
                WHERE b.partner_id = :partner_id AND %s AND %s
                ORDER BY b.remote_budget_id;""",
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_PARTNER_BUDGET_OWNERS, "b.id"),
                        RestrictionSql.admits(RestrictionType.FINANCE_PARTNER_BUDGET_OWNERS, "b.id", ":member_id"))
                .single(call().bind("partner_id", partnerId).bind("member_id", memberId))
                .map(row -> row.getInt("remote_budget_id"))
                .all();
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountOpening;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.restriction.RestrictionSql;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.count;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Stores the accounts a station's money sits in. */
@Singleton
public class FinanceAccountRepository {
    private static final String COLUMNS = """
            id, station_id, holder_id, name, kind, iban, bic, bank_name, archived, open_to_members, created_at""";
    private static final String QUALIFIED_COLUMNS = SqlSupport.alias("a", COLUMNS);

    /**
     * Every account of a station, archived ones last.
     *
     * @param stationId the station
     * @return the accounts
     */
    public List<FinanceAccount> findByStation(int stationId) {
        return query("""
                SELECT
                    %s
                FROM
                    finance_account
                WHERE station_id = :station_id
                ORDER BY archived, lower(name), id;""", COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FinanceAccount.map())
                .all();
    }

    /**
     * The accounts of a station a member reads, as a bookkeeper or as a viewer, each with that access.
     * An account open to every member is read by every member as a viewer; one whose audiences name nobody
     * and that is not open is read by nobody.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the accounts, archived ones last
     */
    public List<ReadableAccount> findReadableBy(int stationId, int memberId) {
        return query(
                        """
                SELECT
                    %s,
                    access
                FROM
                    (SELECT
                         a.*,
                         CASE
                             WHEN %s AND %s THEN 'BOOKKEEPER'
                             WHEN a.open_to_members OR (%s AND %s) THEN 'VIEWER'
                             ELSE 'NONE'
                         END AS access
                     FROM finance_account a
                     WHERE a.station_id = :station_id) a
                WHERE access <> 'NONE'
                ORDER BY a.archived, lower(a.name), a.id;""",
                        QUALIFIED_COLUMNS,
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, "a.id"),
                        RestrictionSql.admits(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, "a.id", ":member_id"),
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_ACCOUNT_VIEWERS, "a.id"),
                        RestrictionSql.admits(RestrictionType.FINANCE_ACCOUNT_VIEWERS, "a.id", ":member_id"))
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(row ->
                        new ReadableAccount(FinanceAccount.map().map(row), row.getEnum("access", AccountAccess.class)))
                .all();
    }

    /**
     * One account.
     *
     * @param id the account
     * @return the account, empty when there is none of that id
     */
    public Optional<FinanceAccount> findById(int id) {
        return SqlSupport.findById("finance_account", COLUMNS, id, FinanceAccount.map());
    }

    /**
     * Adds an account with its first fund, which is named after it and held by its holder.
     *
     * @param stationId the station keeping it
     * @param draft     its checked values, the IBAN already in its electronic form
     * @return the stored account
     */
    public FinanceAccount create(int stationId, AccountDraft draft) {
        return insertReturning(
                """
                WITH account AS (
                    INSERT
                    INTO
                        finance_account(station_id, holder_id, name, kind, iban, bic, bank_name, open_to_members)
                    VALUES
                        (:station_id, :holder_id, :name, :kind, :iban, :bic, :bank_name, :open_to_members)
                    RETURNING *),
                     first_fund AS (
                         INSERT INTO finance_fund(account_id, holder_id, name)
                         SELECT id, holder_id, name FROM account)
                SELECT %s FROM account;""",
                call().bind("station_id", stationId)
                        .bind("holder_id", draft.holderId())
                        .bind("name", draft.name())
                        .bind("kind", draft.kind())
                        .bind("iban", draft.iban())
                        .bind("bic", draft.bic())
                        .bind("bank_name", draft.bankName())
                        .bind("open_to_members", draft.openToMembers()),
                FinanceAccount.map(),
                COLUMNS);
    }

    /**
     * Replaces the values of an account. The only fund of an account follows its name and holder, so the money of an
     * account with one fund keeps belonging to the account's holder.
     *
     * @param id    the account
     * @param draft its checked values
     * @return the stored account, empty when there is none of that id
     */
    public Optional<FinanceAccount> update(int id, AccountDraft draft) {
        return query("""
                WITH account AS (
                    UPDATE finance_account
                    SET holder_id = :holder_id,
                        name = :name,
                        kind = :kind,
                        iban = :iban,
                        bic = :bic,
                        bank_name = :bank_name,
                        open_to_members = :open_to_members
                    WHERE id = :id
                    RETURNING *),
                     only_fund AS (
                         UPDATE finance_fund f
                         SET holder_id = a.holder_id, name = a.name
                         FROM account a
                         WHERE f.account_id = a.id
                           AND (SELECT count(*) FROM finance_fund o WHERE o.account_id = a.id) = 1)
                SELECT %s FROM account;""", COLUMNS)
                .single(call().bind("id", id)
                        .bind("holder_id", draft.holderId())
                        .bind("name", draft.name())
                        .bind("kind", draft.kind())
                        .bind("iban", draft.iban())
                        .bind("bic", draft.bic())
                        .bind("bank_name", draft.bankName())
                        .bind("open_to_members", draft.openToMembers()))
                .map(FinanceAccount.map())
                .first();
    }

    /**
     * Where an account's books start.
     *
     * @param id the account
     * @return the start, {@link AccountOpening#NONE} when there is no such account
     */
    public AccountOpening openingOf(int id) {
        return query("SELECT opening_on, opening_balance_cents FROM finance_account WHERE id = :id;")
                .single(call().bind("id", id))
                .map(row -> new AccountOpening(
                        row.getObject("opening_on", LocalDate.class), row.getLong("opening_balance_cents")))
                .first()
                .orElse(AccountOpening.NONE);
    }

    /**
     * Sets the day an account's books start and what it held then.
     *
     * @param id           the account
     * @param openingOn    the day, or null for none
     * @param balanceCents what it held on that day
     * @return whether an account was changed
     */
    public boolean setOpening(int id, @Nullable LocalDate openingOn, long balanceCents) {
        return query(
                        "UPDATE finance_account SET opening_on = :opening_on, opening_balance_cents = :balance WHERE id = :id;")
                .single(call().bind("id", id).bind("opening_on", openingOn).bind("balance", balanceCents))
                .update()
                .changed();
    }

    /**
     * Sets whether an account is archived.
     *
     * @param id       the account
     * @param archived the new state
     * @return whether an account was changed
     */
    public boolean setArchived(int id, boolean archived) {
        return query("UPDATE finance_account SET archived = :archived WHERE id = :id;")
                .single(call().bind("id", id).bind("archived", archived))
                .update()
                .changed();
    }

    /**
     * Removes an account. The schema refuses while bookings or a closed year are recorded on it.
     *
     * @param id        the account
     * @param stationId the station it belongs to; one of another station is left as it is
     * @return whether an account was removed
     */
    public boolean delete(int id, int stationId) {
        return SqlSupport.deleteByIdInStation("finance_account", id, stationId);
    }

    /**
     * How many accounts and funds belong to a holder.
     *
     * @param holderId the holder
     * @return the number of accounts and funds, archived ones included
     */
    public int countByHolder(int holderId) {
        return count("""
                SELECT (SELECT count(*) FROM finance_account WHERE holder_id = :holder_id)
                     + (SELECT count(*) FROM finance_fund WHERE holder_id = :holder_id) AS cnt;""", call().bind("holder_id", holderId));
    }
}

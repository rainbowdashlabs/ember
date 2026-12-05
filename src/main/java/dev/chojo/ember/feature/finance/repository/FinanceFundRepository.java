/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.restriction.RestrictionSql;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** The funds a split account is divided into, and which booking belongs to which. */
@Singleton
public class FinanceFundRepository {
    private static final String COLUMNS =
            "id, account_id, holder_id, name, opening_balance_cents, archived, created_at";

    /**
     * The funds of an account, the first one first. An account without funds is not split.
     *
     * @param accountId the account
     * @return the funds
     */
    public List<FinanceFund> findByAccount(int accountId) {
        return query("SELECT %s FROM finance_fund WHERE account_id = :account_id ORDER BY id;", COLUMNS)
                .single(call().bind("account_id", accountId))
                .map(FinanceFund.map())
                .all();
    }

    /**
     * Every fund of a station's accounts.
     *
     * @param stationId the station
     * @return the funds
     */
    public List<FinanceFund> findByStation(int stationId) {
        return query("""
                        SELECT %s
                        FROM finance_fund
                        WHERE account_id IN (SELECT id FROM finance_account WHERE station_id = :station_id)
                        ORDER BY id;""", COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FinanceFund.map())
                .all();
    }

    /**
     * One fund.
     *
     * @param id the fund
     * @return the fund, empty when there is none of that id
     */
    public Optional<FinanceFund> findById(int id) {
        return SqlSupport.findById("finance_fund", COLUMNS, id, FinanceFund.map());
    }

    /**
     * Adds a fund to an account.
     *
     * @param accountId           the account
     * @param holderId            the holder its money belongs to
     * @param name                its name
     * @param openingBalanceCents its share of the account's opening balance
     * @return the stored fund
     */
    public FinanceFund create(int accountId, int holderId, String name, long openingBalanceCents) {
        return insertReturning(
                """
                INSERT INTO finance_fund(account_id, holder_id, name, opening_balance_cents)
                VALUES (:account_id, :holder_id, :name, :opening)
                RETURNING %s;""",
                call().bind("account_id", accountId)
                        .bind("holder_id", holderId)
                        .bind("name", name)
                        .bind("opening", openingBalanceCents),
                FinanceFund.map(),
                COLUMNS);
    }

    /**
     * Replaces the name, holder and opening share of a fund.
     *
     * @param id                  the fund
     * @param holderId            the holder
     * @param name                the name
     * @param openingBalanceCents the opening share
     */
    public void update(int id, int holderId, String name, long openingBalanceCents) {
        query("""
                UPDATE finance_fund
                SET holder_id = :holder_id, name = :name, opening_balance_cents = :opening
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("holder_id", holderId)
                        .bind("name", name)
                        .bind("opening", openingBalanceCents))
                .update();
    }

    /**
     * Archives a fund or takes it back into use.
     *
     * @param id       the fund
     * @param archived whether it takes no new bookings
     */
    public void setArchived(int id, boolean archived) {
        query("UPDATE finance_fund SET archived = :archived WHERE id = :id;")
                .single(call().bind("id", id).bind("archived", archived))
                .update();
    }

    /**
     * Removes a fund no booking belongs to.
     *
     * @param id the fund
     * @return whether it was removed
     */
    public boolean delete(int id) {
        return query(
                        "DELETE FROM finance_fund f WHERE id = :id AND NOT EXISTS(SELECT 1 FROM finance_booking b WHERE b.fund_id = f.id);")
                .single(call().bind("id", id))
                .delete()
                .changed();
    }

    /**
     * Puts every booking, dues plan and invoice of an account that names no fund into one fund, as splitting the
     * account does, so nothing on a split account is left without a fund.
     *
     * @param accountId the account
     * @param fundId    its first fund
     * @return how many records it took
     */
    public int assignUnassigned(int accountId, int fundId) {
        int moved = 0;
        for (String table : List.of("finance_booking", "finance_dues_plan", "finance_invoice")) {
            moved += query(
                            "UPDATE %s SET fund_id = :fund_id WHERE account_id = :account_id AND fund_id IS NULL;",
                            table)
                    .single(call().bind("account_id", accountId).bind("fund_id", fundId))
                    .update()
                    .rows();
        }
        return moved;
    }

    /**
     * Moves bookings of an account to another of its funds.
     *
     * @param accountId  the account
     * @param bookingIds the bookings
     * @param fundId     the fund they move to
     * @return how many moved
     */
    public int moveBookings(int accountId, Collection<Integer> bookingIds, int fundId) {
        if (bookingIds.isEmpty()) return 0;
        return query("""
                UPDATE finance_booking
                SET fund_id = :fund_id, updated_at = now()
                WHERE account_id = :account_id AND id = ANY(:ids) AND fund_id IS DISTINCT FROM :fund_id;""")
                .single(call().bind("account_id", accountId)
                        .bind("fund_id", fundId)
                        .bind("ids", List.copyOf(bookingIds), PostgreSqlTypes.INTEGER))
                .update()
                .rows();
    }

    /**
     * The funds of a station a member reads or keeps the books of through the fund's own people, each with that
     * access. Whoever reads the whole account reads every fund of it anyway, which this does not look at.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the funds with the member's access
     */
    public List<FundAccess> findAccessBy(int stationId, int memberId) {
        return query(
                        """
                SELECT %s, access
                FROM (SELECT f.*,
                             CASE
                                 WHEN %s AND %s THEN 'BOOKKEEPER'
                                 WHEN %s AND %s THEN 'VIEWER'
                                 ELSE 'NONE'
                             END AS access
                      FROM finance_fund f
                               JOIN finance_account a ON a.id = f.account_id
                      WHERE a.station_id = :station_id) f
                WHERE access <> 'NONE'
                ORDER BY f.account_id, f.id;""",
                        SqlSupport.alias("f", COLUMNS),
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_FUND_BOOKKEEPERS, "f.id"),
                        RestrictionSql.admits(RestrictionType.FINANCE_FUND_BOOKKEEPERS, "f.id", ":member_id"),
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_FUND_VIEWERS, "f.id"),
                        RestrictionSql.admits(RestrictionType.FINANCE_FUND_VIEWERS, "f.id", ":member_id"))
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(row -> new FundAccess(FinanceFund.map().map(row), row.getEnum("access", AccountAccess.class)))
                .all();
    }

    /**
     * A fund with what one member may do with it through the fund's own people.
     *
     * @param fund   the fund
     * @param access the member's access
     */
    public record FundAccess(FinanceFund fund, AccountAccess access) {}
}

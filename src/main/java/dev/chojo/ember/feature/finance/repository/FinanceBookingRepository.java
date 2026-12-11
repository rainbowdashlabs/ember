/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.CategoryTotal;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.entity.FinancePartyBooking;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;
import static dev.chojo.ember.util.sql.SqlSupport.exists;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Stores what is booked on a station's accounts and which financial years of an account are closed. */
@Singleton
public class FinanceBookingRepository {
    private static final String COLUMNS = """
            id, station_id, account_id, fund_id, year, number, booked_on, amount_cents, category_id, counterparty_id,
            member_id, counterparty_name, purpose, transfer_id, created_by, created_at, updated_at""";
    private static final String QUALIFIED = SqlSupport.alias("b", COLUMNS);

    /**
     * The bookings of an account in one financial year, or of one fund of it, with the other side of each transfer.
     *
     * @param accountId the account
     * @param year      the financial year
     * @param fundId    the one fund whose bookings are wanted, or null for the whole account
     * @return the bookings, the earliest first
     */
    public List<BookingLine> findByAccountAndYear(int accountId, int year, @Nullable Integer fundId) {
        return query("""
                SELECT
                    %s,
                    %s,
                    o.account_id AS other_account_id,
                    oa.name AS other_account_name,
                    o.fund_id AS other_fund_id,
                    fi.id AS invoice_id,
                    fd.reference AS confirmed_by,
                    pc.claim_id,
                    %s AS dues_plan_id,
                    sl.statement_id,
                    sl.id AS statement_line_id,
                    COALESCE(st.completed_at, st.created_at) AS statement_at
                FROM
                    finance_booking b
                    LEFT JOIN finance_booking o
                        ON o.transfer_id = b.transfer_id AND o.station_id = b.station_id AND o.id <> b.id
                    LEFT JOIN finance_account oa ON oa.id = o.account_id
                    LEFT JOIN LATERAL (SELECT i.id
                                       FROM finance_claim_payment cp
                                            JOIN finance_invoice i
                                                ON i.id = (SELECT c.invoice_id FROM finance_claim c WHERE c.id = cp.claim_id)
                                                OR i.bills_claim_id = cp.claim_id
                                       WHERE cp.booking_id = b.id
                                       ORDER BY i.cancelled, i.id DESC
                                       LIMIT 1) fi ON TRUE
                    LEFT JOIN finance_claim_payment pc ON pc.booking_id = b.id
                    LEFT JOIN finance_document_booking fdb ON fdb.booking_id = b.id
                    LEFT JOIN finance_document fd ON fd.id = fdb.document_id
                    LEFT JOIN finance_statement_line sl ON sl.booking_id = b.id
                    LEFT JOIN finance_statement st ON st.id = sl.statement_id
                WHERE b.account_id = :account_id
                  AND b.year = :year
                  AND (CAST(:fund_id AS INTEGER) IS NULL OR b.fund_id = :fund_id)
                ORDER BY b.booked_on, b.number;""", QUALIFIED, FinanceBookingSql.startMonthOf("b"), FinanceBookingSql.duesPlanOf("pc.claim_id"))
                .single(call().bind("account_id", accountId).bind("year", year).bind("fund_id", fundId))
                .map(row -> {
                    var booking = FinanceBooking.map().map(row);
                    return new BookingLine(
                            booking,
                            booking.reference(row.getInt("year_start_month")),
                            row.getObject("other_account_id", Integer.class),
                            row.getString("other_account_name"),
                            row.getObject("other_fund_id", Integer.class),
                            row.getObject("invoice_id", Integer.class),
                            row.getString("confirmed_by"),
                            row.getObject("claim_id", Integer.class),
                            row.getObject("dues_plan_id", Integer.class),
                            row.getObject("statement_id", Integer.class),
                            row.getObject("statement_line_id", Integer.class),
                            row.get("statement_at", INSTANT_TIMESTAMP),
                            List.of());
                })
                .all();
    }

    /**
     * The latest bookings of a station naming a member or an address book entry, on the accounts and funds a reader
     * reaches: an account they reach as a whole, or a fund they reach on its own.
     *
     * @param stationId  the station
     * @param party      the member or the address book entry
     * @param accountIds the accounts reached as a whole
     * @param fundIds    the funds reached on their own
     * @param limit      how many at most
     * @return the bookings, the latest first
     */
    public List<FinancePartyBooking> namingParty(
            int stationId, FinanceParty party, Collection<Integer> accountIds, Collection<Integer> fundIds, int limit) {
        if (accountIds.isEmpty() && fundIds.isEmpty()) return List.of();
        return query("""
                SELECT b.id, b.account_id, b.fund_id, a.name AS account_name, b.year, b.number, b.booked_on,
                       b.amount_cents, b.purpose, %s
                FROM finance_booking b JOIN finance_account a ON a.id = b.account_id
                WHERE b.station_id = :station_id
                  AND (b.member_id = :member_id OR b.counterparty_id = :counterparty_id)
                  AND (b.account_id = ANY(:account_ids::INT[]) OR b.fund_id = ANY(:fund_ids::INT[]))
                ORDER BY b.booked_on DESC, b.id DESC
                LIMIT :limit;""", FinanceBookingSql.startMonthOf("b"))
                .single(call().bind("station_id", stationId)
                        .bind("member_id", party.memberId())
                        .bind("counterparty_id", party.counterpartyId())
                        .bind("account_ids", List.copyOf(accountIds), PostgreSqlTypes.INTEGER)
                        .bind("fund_ids", List.copyOf(fundIds), PostgreSqlTypes.INTEGER)
                        .bind("limit", limit))
                .map(FinancePartyBooking.map())
                .all();
    }

    /**
     * Whether a bank statement line is matched to a booking: booked as it, linked to it or paid with it.
     *
     * @param bookingId the booking
     * @return true where a line names it
     */
    public boolean matchedToStatement(int bookingId) {
        return query("SELECT EXISTS(SELECT 1 FROM finance_statement_line WHERE booking_id = :id) AS matched;")
                .single(call().bind("id", bookingId))
                .map(row -> row.getBoolean("matched"))
                .first()
                .orElse(false);
    }

    /**
     * One booking.
     *
     * @param id the booking
     * @return the booking, empty when there is none of that id
     */
    public Optional<FinanceBooking> findById(int id) {
        return SqlSupport.findById("finance_booking", COLUMNS, id, FinanceBooking.map());
    }

    /**
     * Both bookings of a transfer at a station. The id is kept when a station moves, so a station that arrived
     * on the instance it left shares its transfer ids with the station left behind, and only its station keeps them apart.
     *
     * @param stationId  the station
     * @param transferId the id they share
     * @return the bookings, the one taking the money out first
     */
    public List<FinanceBooking> findTransfer(int stationId, UUID transferId) {
        return query("""
                        SELECT %s FROM finance_booking
                        WHERE station_id = :station_id AND transfer_id = :transfer_id::UUID
                        ORDER BY amount_cents, id;""", COLUMNS)
                .single(call().bind("station_id", stationId).bind("transfer_id", transferId, UUID_STRING))
                .map(FinanceBooking.map())
                .all();
    }

    /**
     * Takes the lock on an account's bookings for the running transaction, so numbers are handed out once and
     * the checks on closed years see no change made in between.
     *
     * @param accountId the account
     */
    public void lockAccount(int accountId) {
        query("SELECT pg_advisory_xact_lock(hashtext('finance_booking'), :account_id);")
                .single(call().bind("account_id", accountId))
                .map(row -> 1)
                .first();
    }

    /**
     * Hands out the next number of an account's financial year. A number handed out stays used, even when its
     * booking is removed or moved to another year.
     *
     * @param accountId the account
     * @param year      the financial year
     * @return one above the highest number handed out so far, 1 for the first booking
     */
    public int nextNumber(int accountId, int year) {
        return query("""
                INSERT INTO finance_booking_counter(account_id, year, last_number)
                VALUES (:account_id, :year, 1)
                ON CONFLICT (account_id, year) DO UPDATE SET last_number = finance_booking_counter.last_number + 1
                RETURNING last_number;""")
                .single(call().bind("account_id", accountId).bind("year", year))
                .map(row -> row.getInt("last_number"))
                .first()
                .orElseThrow();
    }

    /**
     * Books money on an account.
     *
     * @param booking the booking; its id and times are ignored
     * @return the stored booking
     */
    public FinanceBooking create(FinanceBooking booking) {
        return insertReturning(
                """
                INSERT
                INTO
                    finance_booking(station_id, account_id, fund_id, year, number, booked_on, amount_cents, category_id,
                                    counterparty_id, member_id, counterparty_name, purpose, transfer_id, created_by)
                VALUES
                    (:station_id, :account_id,
                     COALESCE(CAST(:fund_id AS INTEGER), (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = :account_id)),
                     :year, :number, :booked_on, :amount_cents, :category_id,
                     :counterparty_id, :member_id, :counterparty_name, :purpose, :transfer_id::UUID, :created_by)
                RETURNING %s;""",
                bind(
                        call().bind("station_id", booking.stationId())
                                .bind("account_id", booking.accountId())
                                .bind("created_by", booking.createdBy())
                                .bind("transfer_id", booking.transferId(), UUID_STRING),
                        booking),
                FinanceBooking.map(),
                COLUMNS);
    }

    /**
     * Replaces the values of a booking. Its account, transfer id and author stay.
     *
     * @param booking the booking with its new values
     * @return the stored booking, empty when there is none of that id
     */
    public Optional<FinanceBooking> update(FinanceBooking booking) {
        return query("""
                UPDATE finance_booking
                SET year = :year,
                    number = :number,
                    booked_on = :booked_on,
                    amount_cents = :amount_cents,
                    category_id = :category_id,
                    counterparty_id = :counterparty_id,
                    member_id = :member_id,
                    counterparty_name = :counterparty_name,
                    purpose = :purpose,
                    fund_id = COALESCE(CAST(:fund_id AS INTEGER), fund_id),
                    updated_at = now()
                WHERE id = :id
                RETURNING %s;""", COLUMNS)
                .single(bind(call().bind("id", booking.id()), booking))
                .map(FinanceBooking.map())
                .first();
    }

    /**
     * Removes a booking.
     *
     * @param id        the booking
     * @param stationId the station it belongs to; one of another station is left as it is
     * @return whether a booking was removed
     */
    public boolean delete(int id, int stationId) {
        return SqlSupport.deleteByIdInStation("finance_booking", id, stationId);
    }

    /**
     * What an account's bookings, or those of one fund of it, add up to before a day.
     *
     * @param accountId the account
     * @param fundId    the one fund counted, or null for the whole account
     * @param day       the day, not counted
     * @return the sum in cents, transfers included
     */
    public long sumBefore(int accountId, @Nullable Integer fundId, LocalDate day) {
        return query("""
                        SELECT coalesce(sum(amount_cents), 0) AS total
                        FROM finance_booking
                        WHERE account_id = :account_id
                          AND booked_on < :day
                          AND (CAST(:fund_id AS INTEGER) IS NULL OR fund_id = :fund_id);""")
                .single(call().bind("account_id", accountId).bind("day", day).bind("fund_id", fundId))
                .map(row -> row.getLong("total"))
                .first()
                .orElse(0L);
    }

    /**
     * What came in, went out and was transferred on an account, or on one fund of it, within a span of days.
     *
     * @param accountId the account
     * @param fundId    the one fund counted, or null for the whole account
     * @param from      the first day
     * @param until     the first day after the span
     * @return income, spending as a positive sum, and transfers in minus out
     */
    public long[] movements(int accountId, @Nullable Integer fundId, LocalDate from, LocalDate until) {
        return query("""
                SELECT
                    coalesce(sum(amount_cents) FILTER (WHERE transfer_id IS NULL AND amount_cents > 0), 0) AS income,
                    coalesce(-sum(amount_cents) FILTER (WHERE transfer_id IS NULL AND amount_cents < 0), 0) AS expense,
                    coalesce(sum(amount_cents) FILTER (WHERE transfer_id IS NOT NULL), 0) AS transfers
                FROM finance_booking
                WHERE account_id = :account_id
                  AND booked_on >= :from
                  AND booked_on < :until
                  AND (CAST(:fund_id AS INTEGER) IS NULL OR fund_id = :fund_id);""")
                .single(call().bind("account_id", accountId)
                        .bind("from", from)
                        .bind("until", until)
                        .bind("fund_id", fundId))
                .map(row -> new long[] {row.getLong("income"), row.getLong("expense"), row.getLong("transfers")})
                .first()
                .orElse(new long[] {0, 0, 0});
    }

    /**
     * The bookings of a station within a span of days that budgets can count: those with a category, transfers
     * left out.
     *
     * @param stationId the station
     * @param from      the first day
     * @param until     the first day after the span
     * @return the bookings, the earliest first
     */
    public List<FinanceBooking> findCountable(int stationId, LocalDate from, LocalDate until) {
        return query("""
                SELECT %s
                FROM finance_booking
                WHERE station_id = :station_id
                  AND transfer_id IS NULL
                  AND category_id IS NOT NULL
                  AND booked_on >= :from
                  AND booked_on < :until
                ORDER BY booked_on, id;""", COLUMNS)
                .single(call().bind("station_id", stationId).bind("from", from).bind("until", until))
                .map(FinanceBooking.map())
                .all();
    }

    /**
     * What came in and went out per category on some accounts within a span of days, transfers left out.
     *
     * @param accountIds the accounts
     * @param from       the first day
     * @param until      the first day after the span
     * @return one total per category booked on, ordered by category
     */
    public List<CategoryTotal> totalsByCategory(List<Integer> accountIds, LocalDate from, LocalDate until) {
        return totalsByCategory(accountIds, null, from, until);
    }

    /**
     * What came in and went out per category on some accounts, or on one fund of them, within a span of days,
     * transfers left out.
     *
     * @param accountIds the accounts
     * @param fundId     the one fund counted, or null for the whole accounts
     * @param from       the first day
     * @param until      the first day after the span
     * @return the totals per category
     */
    public List<CategoryTotal> totalsByCategory(
            List<Integer> accountIds, @Nullable Integer fundId, LocalDate from, LocalDate until) {
        if (accountIds.isEmpty()) return List.of();
        return query("""
                SELECT
                    category_id,
                    coalesce(sum(amount_cents) FILTER (WHERE amount_cents > 0), 0) AS income,
                    coalesce(-sum(amount_cents) FILTER (WHERE amount_cents < 0), 0) AS expense
                FROM finance_booking
                WHERE account_id = ANY(:account_ids::INT[])
                  AND (CAST(:fund_id AS INTEGER) IS NULL OR fund_id = :fund_id)
                  AND transfer_id IS NULL
                  AND category_id IS NOT NULL
                  AND booked_on >= :from
                  AND booked_on < :until
                GROUP BY category_id
                ORDER BY category_id;""")
                .single(call().bind("account_ids", accountIds, PostgreSqlTypes.INTEGER)
                        .bind("fund_id", fundId)
                        .bind("from", from)
                        .bind("until", until))
                .map(row -> new CategoryTotal(row.getInt("category_id"), row.getLong("income"), row.getLong("expense")))
                .all();
    }

    /**
     * Whether an account has a booking before a day.
     *
     * @param accountId the account
     * @param day       the day, not counted
     * @return true when at least one booking lies before it
     */
    public boolean bookedBefore(int accountId, LocalDate day) {
        return exists(
                "SELECT 1 FROM finance_booking WHERE account_id = :account_id AND booked_on < :day;",
                call().bind("account_id", accountId).bind("day", day));
    }

    /**
     * Whether a category is used by a booking.
     *
     * @param categoryId the category
     * @return true when at least one booking names it
     */
    public boolean categoryUsed(int categoryId) {
        return exists("SELECT 1 FROM finance_booking WHERE category_id = :id;", call().bind("id", categoryId));
    }

    /**
     * Whether a donation receipt confirms a booking, which then stays as it is.
     *
     * @param bookingId the booking
     * @return true when a receipt confirms it
     */
    public boolean confirmedByReceipt(int bookingId) {
        return exists(
                "SELECT 1 FROM finance_document_booking WHERE booking_id = :booking_id;",
                call().bind("booking_id", bookingId));
    }

    /**
     * Whether an account has a booking, a closed year, an invoice, a dues plan or a standing fee.
     *
     * @param accountId the account
     * @return true when anything is recorded on it
     */
    public boolean accountHasRecords(int accountId) {
        return exists("""
                SELECT 1 FROM finance_booking WHERE account_id = :account_id
                UNION ALL
                SELECT 1 FROM finance_closed_year WHERE account_id = :account_id
                UNION ALL
                SELECT 1 FROM finance_claim WHERE account_id = :account_id
                UNION ALL
                SELECT 1 FROM finance_dues_plan WHERE account_id = :account_id
                UNION ALL
                SELECT 1 FROM finance_dues_fee WHERE account_id = :account_id;""", call().bind("account_id", accountId));
    }

    /**
     * Whether a station has any booking or closed year at all.
     *
     * @param stationId the station
     * @return true when at least one of its accounts has a booking or a closed year
     */
    public boolean stationHasBookings(int stationId) {
        return exists("""
                SELECT 1 FROM finance_booking WHERE station_id = :id
                UNION ALL
                SELECT 1 FROM finance_closed_year c JOIN finance_account a ON a.id = c.account_id WHERE a.station_id = :id;""", call().bind("id", stationId));
    }

    /**
     * Whether a financial year of an account takes no more bookings: it is closed, or a later year is, since every
     * booking before a closed year would change where that year started.
     *
     * @param accountId the account
     * @param year      the financial year
     * @return true when the year or a later one is closed
     */
    public boolean isLocked(int accountId, int year) {
        return exists(
                "SELECT 1 FROM finance_closed_year WHERE account_id = :account_id AND year >= :year;",
                call().bind("account_id", accountId).bind("year", year));
    }

    /**
     * The latest closed financial year of an account, before and in which no booking changes any more.
     *
     * @param accountId the account
     * @return the year, empty while none is closed
     */
    public Optional<Integer> lastClosedYear(int accountId) {
        return query("SELECT max(year) AS year FROM finance_closed_year WHERE account_id = :account_id;")
                .single(call().bind("account_id", accountId))
                .map(row -> row.getObject("year", Integer.class))
                .first();
    }

    /**
     * Whether any financial year of an account is closed.
     *
     * @param accountId the account
     * @return true when at least one year is closed
     */
    public boolean anyClosed(int accountId) {
        return exists(
                "SELECT 1 FROM finance_closed_year WHERE account_id = :account_id;",
                call().bind("account_id", accountId));
    }

    /**
     * Closes a financial year of an account.
     *
     * @param accountId the account
     * @param year      the financial year
     * @param closedBy  the member closing it, or null
     */
    public void close(int accountId, int year, @Nullable Integer closedBy) {
        query("""
                INSERT INTO finance_closed_year(account_id, year, closed_by)
                VALUES (:account_id, :year, :closed_by)
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("account_id", accountId).bind("year", year).bind("closed_by", closedBy))
                .insert();
    }

    private static Call bind(Call call, FinanceBooking booking) {
        return call.bind("year", booking.year())
                .bind("number", booking.number())
                .bind("booked_on", booking.bookedOn())
                .bind("amount_cents", booking.amountCents())
                .bind("category_id", booking.categoryId())
                .bind("counterparty_id", booking.counterpartyId())
                .bind("member_id", booking.memberId())
                .bind("counterparty_name", booking.counterpartyName())
                .bind("purpose", booking.purpose())
                .bind("fund_id", booking.fundId());
    }

    /**
     * Whether a booking pays a claim, an invoice or dues.
     *
     * @param bookingId the booking
     * @return true when it does
     */
    public boolean paysClaim(int bookingId) {
        return SqlSupport.exists(
                "SELECT 1 FROM finance_claim_payment WHERE booking_id = :booking_id;",
                call().bind("booking_id", bookingId));
    }
}

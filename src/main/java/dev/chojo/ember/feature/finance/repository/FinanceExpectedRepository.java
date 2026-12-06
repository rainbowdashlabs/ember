/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.FinanceExpectedPayment;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.exists;

/**
 * The payments partner stations expect on accounts of this station, the bookings that took them, and what still has
 * to be reported back to the partner.
 */
@Singleton
public class FinanceExpectedRepository {
    private static final String SELECT = """
            SELECT x.id, x.partner_id, p.partner_station_id, p.partner_station_name, x.account_id, x.fund_id,
                   x.category_id, x.remote_plan_id, x.remote_entry_id, x.plan_name, x.reference, x.amount_cents,
                   x.purpose, x.open,
                   COALESCE((SELECT sum(b.amount_cents)
                             FROM finance_expected_booking xb JOIN finance_booking b ON b.id = xb.booking_id
                             WHERE xb.expected_id = x.id), 0) AS paid_cents,
                   ARRAY(SELECT xb.booking_id FROM finance_expected_booking xb
                         WHERE xb.expected_id = x.id ORDER BY xb.booking_id) AS booking_ids
            FROM finance_expected_payment x
            JOIN federation_partner p ON p.id = x.partner_id""";

    /**
     * One payment a partner expects, the booking that took it and whether the partner has been told.
     *
     * @param bookingId   the booking
     * @param expected    the payment it took
     * @param amountCents what it took
     * @param bookedOn    the day it was booked on
     */
    public record ExpectedBooking(
            int bookingId, FinanceExpectedPayment expected, long amountCents, LocalDate bookedOn) {}

    /**
     * A booking taken back whose partner has still to be told.
     *
     * @param id            the record
     * @param partnerId     the partner to tell
     * @param remoteEntryId the dues entry at the partner
     * @param bookingId     the booking as it was reported
     */
    public record PendingUndo(int id, int partnerId, int remoteEntryId, int bookingId) {}

    /**
     * Whether a reference already belongs to other dues paid into an account: open dues of this station, or a payment
     * another partner, or another dues entry of the same partner, expects.
     *
     * @param accountId     the account
     * @param reference     the reference
     * @param partnerId     the partner asking
     * @param remoteEntryId the partner's entry the reference is for
     * @return true when it is taken
     */
    public boolean referenceTaken(int accountId, String reference, int partnerId, int remoteEntryId) {
        return exists(
                """
                SELECT 1
                FROM finance_dues_entry e JOIN finance_dues_plan p ON p.id = e.plan_id
                WHERE p.account_id = :account_id AND e.reference = :reference
                UNION ALL
                SELECT 1
                FROM finance_expected_payment x
                WHERE x.account_id = :account_id AND x.reference = :reference
                  AND NOT (x.partner_id = :partner_id AND x.remote_entry_id = :entry_id);""",
                call().bind("account_id", accountId)
                        .bind("reference", reference)
                        .bind("partner_id", partnerId)
                        .bind("entry_id", remoteEntryId));
    }

    /**
     * Stores or replaces one expected payment and opens it.
     *
     * @param partnerId     the collecting partner
     * @param accountId     the account
     * @param fundId        the fund, or null
     * @param categoryId    the category
     * @param remotePlanId  the partner's plan
     * @param remoteEntryId the partner's entry
     * @param planName      the plan's name
     * @param reference     the reference
     * @param amountCents   the amount owed
     * @param purpose       the purpose
     */
    public void upsert(
            int partnerId,
            int accountId,
            @Nullable Integer fundId,
            int categoryId,
            int remotePlanId,
            int remoteEntryId,
            String planName,
            String reference,
            long amountCents,
            String purpose) {
        query("""
                INSERT INTO finance_expected_payment(partner_id, account_id, fund_id, category_id, remote_plan_id,
                                                     remote_entry_id, plan_name, reference, amount_cents, purpose)
                VALUES (:partner_id, :account_id,
                        COALESCE(CAST(:fund_id AS INTEGER), (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = :account_id)),
                        :category_id, :plan_id, :entry_id, :plan_name,
                        :reference, :amount, :purpose)
                ON CONFLICT (partner_id, remote_entry_id) DO UPDATE
                    SET account_id = excluded.account_id, fund_id = excluded.fund_id,
                        category_id = excluded.category_id, remote_plan_id = excluded.remote_plan_id,
                        plan_name = excluded.plan_name, reference = excluded.reference,
                        amount_cents = excluded.amount_cents, purpose = excluded.purpose, open = TRUE,
                        updated_at = now();""")
                .single(call().bind("partner_id", partnerId)
                        .bind("account_id", accountId)
                        .bind("fund_id", fundId)
                        .bind("category_id", categoryId)
                        .bind("plan_id", remotePlanId)
                        .bind("entry_id", remoteEntryId)
                        .bind("plan_name", planName)
                        .bind("reference", reference)
                        .bind("amount", amountCents)
                        .bind("purpose", purpose))
                .insert();
    }

    /**
     * Lets go of the expected payments of a partner's plan that the partner no longer lists: one already paid on is
     * kept closed, every other one is removed.
     *
     * @param partnerId    the partner
     * @param remotePlanId the partner's plan
     * @param listed       the partner's entries still listed
     */
    public void dropAllBut(int partnerId, int remotePlanId, Collection<Integer> listed) {
        var kept = List.copyOf(listed);
        query("""
                UPDATE finance_expected_payment x SET open = FALSE, updated_at = now()
                WHERE x.partner_id = :partner_id AND x.remote_plan_id = :plan_id AND x.open
                  AND NOT (x.remote_entry_id = ANY(:kept::INT[]))
                  AND EXISTS (SELECT 1 FROM finance_expected_booking xb WHERE xb.expected_id = x.id);""")
                .single(call().bind("partner_id", partnerId)
                        .bind("plan_id", remotePlanId)
                        .bind("kept", kept, PostgreSqlTypes.INTEGER))
                .update();
        query("""
                DELETE FROM finance_expected_payment x
                WHERE x.partner_id = :partner_id AND x.remote_plan_id = :plan_id
                  AND NOT (x.remote_entry_id = ANY(:kept::INT[]))
                  AND NOT EXISTS (SELECT 1 FROM finance_expected_booking xb WHERE xb.expected_id = x.id);""")
                .single(call().bind("partner_id", partnerId)
                        .bind("plan_id", remotePlanId)
                        .bind("kept", kept, PostgreSqlTypes.INTEGER))
                .delete();
    }

    /**
     * The payments partners expect on an account, open ones first.
     *
     * @param accountId the account
     * @return the expected payments
     */
    public List<FinanceExpectedPayment> findOn(int accountId) {
        return query(SELECT + """

                WHERE x.account_id = :account_id
                ORDER BY NOT x.open, lower(coalesce(p.partner_station_name, '')), lower(x.plan_name), x.reference;""")
                .single(call().bind("account_id", accountId))
                .map(FinanceExpectedPayment.map())
                .all();
    }

    /**
     * The open payments partners expect on an account whose references a statement line carries.
     *
     * @param accountId  the account
     * @param references the references found in the line
     * @return the expected payments
     */
    public List<FinanceExpectedPayment> findOpenByReferences(int accountId, Collection<String> references) {
        if (references.isEmpty()) return List.of();
        return query(SELECT + """

                WHERE x.account_id = :account_id AND x.open AND x.reference = ANY(:references::TEXT[]);""")
                .single(call().bind("account_id", accountId)
                        .bind("references", List.copyOf(references), PostgreSqlTypes.TEXT))
                .map(FinanceExpectedPayment.map())
                .all();
    }

    /**
     * One expected payment.
     *
     * @param id the expected payment
     * @return it, empty when there is none of that id
     */
    public Optional<FinanceExpectedPayment> findById(int id) {
        return query(SELECT + "\nWHERE x.id = :id;")
                .single(call().bind("id", id))
                .map(FinanceExpectedPayment.map())
                .first();
    }

    /**
     * The payment a partner expects for one of its dues entries.
     *
     * @param partnerId     the partner
     * @param remoteEntryId the partner's entry
     * @return it, empty when the partner never listed the entry
     */
    public Optional<FinanceExpectedPayment> findByEntry(int partnerId, int remoteEntryId) {
        return query(SELECT + "\nWHERE x.partner_id = :partner_id AND x.remote_entry_id = :entry_id;")
                .single(call().bind("partner_id", partnerId).bind("entry_id", remoteEntryId))
                .map(FinanceExpectedPayment.map())
                .first();
    }

    /**
     * Records that a booking took an expected payment, not yet reported.
     *
     * @param bookingId  the booking
     * @param expectedId the expected payment
     */
    public void addBooking(int bookingId, int expectedId) {
        query("INSERT INTO finance_expected_booking(booking_id, expected_id) VALUES (:booking_id, :expected_id);")
                .single(call().bind("booking_id", bookingId).bind("expected_id", expectedId))
                .insert();
    }

    /**
     * The expected payment a booking took.
     *
     * @param bookingId the booking
     * @return its id, empty when the booking took none
     */
    public Optional<Integer> expectedPaidBy(int bookingId) {
        return query("SELECT expected_id FROM finance_expected_booking WHERE booking_id = :booking_id;")
                .single(call().bind("booking_id", bookingId))
                .map(row -> row.getInt("expected_id"))
                .first();
    }

    /**
     * The expected payments several bookings took, read at once.
     *
     * @param bookingIds the bookings
     * @return the expected payment each booking took, by booking; bookings that took none are left out
     */
    public Map<Integer, Integer> expectedPaidBy(Collection<Integer> bookingIds) {
        if (bookingIds.isEmpty()) return Map.of();
        var paid = new HashMap<Integer, Integer>();
        query("SELECT booking_id, expected_id FROM finance_expected_booking WHERE booking_id = ANY(:ids::INT[]);")
                .single(call().bind("ids", List.copyOf(bookingIds), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("booking_id"), row.getInt("expected_id")))
                .all()
                .forEach(entry -> paid.put(entry.getKey(), entry.getValue()));
        return paid;
    }

    /**
     * The bookings that took expected payments and whose partner has not been told yet.
     *
     * @return the bookings, the oldest first
     */
    public List<ExpectedBooking> unreported() {
        return bookingsWhere("NOT xb.reported");
    }

    /**
     * A booking that took an expected payment.
     *
     * @param bookingId the booking
     * @return it, empty when the booking took none
     */
    public Optional<ExpectedBooking> booking(int bookingId) {
        return query(bookingSelect("xb.booking_id = :booking_id"))
                .single(call().bind("booking_id", bookingId))
                .map(row -> new ExpectedBooking(
                        row.getInt("booking_id"),
                        FinanceExpectedPayment.map().map(row),
                        row.getLong("booking_cents"),
                        row.getObject("booked_on", LocalDate.class)))
                .first();
    }

    private List<ExpectedBooking> bookingsWhere(String condition) {
        return query(bookingSelect(condition))
                .single(call())
                .map(row -> new ExpectedBooking(
                        row.getInt("booking_id"),
                        FinanceExpectedPayment.map().map(row),
                        row.getLong("booking_cents"),
                        row.getObject("booked_on", LocalDate.class)))
                .all();
    }

    private static String bookingSelect(String condition) {
        return """
                SELECT xb.booking_id, b.amount_cents AS booking_cents, b.booked_on, ex.*
                FROM finance_expected_booking xb
                JOIN finance_booking b ON b.id = xb.booking_id
                JOIN (%s) ex ON ex.id = xb.expected_id
                WHERE %s
                ORDER BY xb.booking_id;""".formatted(SELECT, condition);
    }

    /**
     * Notes that a partner has been told of a booking.
     *
     * @param bookingId the booking
     */
    public void markReported(int bookingId) {
        query("UPDATE finance_expected_booking SET reported = TRUE WHERE booking_id = :booking_id;")
                .single(call().bind("booking_id", bookingId))
                .update();
    }

    /**
     * Notes a booking taken back that its partner has to be told of.
     *
     * @param partnerId     the partner
     * @param remoteEntryId the partner's entry
     * @param bookingId     the booking
     * @return the record's id
     */
    public int recordUndo(int partnerId, int remoteEntryId, int bookingId) {
        return query("""
                INSERT INTO finance_expected_undo(partner_id, remote_entry_id, booking_id)
                VALUES (:partner_id, :entry_id, :booking_id)
                RETURNING id;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("entry_id", remoteEntryId)
                        .bind("booking_id", bookingId))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    /**
     * The undos whose partner has still to be told.
     *
     * @return them, the oldest first
     */
    public List<PendingUndo> pendingUndos() {
        return query("SELECT id, partner_id, remote_entry_id, booking_id FROM finance_expected_undo ORDER BY id;")
                .single(call())
                .map(row -> new PendingUndo(
                        row.getInt("id"),
                        row.getInt("partner_id"),
                        row.getInt("remote_entry_id"),
                        row.getInt("booking_id")))
                .all();
    }

    /**
     * Forgets an undo once its partner has been told.
     *
     * @param id the record
     */
    public void forgetUndo(int id) {
        query("DELETE FROM finance_expected_undo WHERE id = :id;")
                .single(call().bind("id", id))
                .delete();
    }
}

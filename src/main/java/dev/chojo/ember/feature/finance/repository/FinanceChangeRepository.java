/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.util.Json;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/** Stores the log of what was changed on a station's finances, by whom and when. */
@Singleton
public class FinanceChangeRepository {
    private static final String COLUMNS = """
            c.id, c.account_id, c.fund_id, c.budget_id, c.subject, c.subject_id, c.subject_member_id, c.booking_year,
            c.booking_number, c.action, c.actor_kind, c.actor_name, c.partner_name, c.label, c.before::TEXT AS before,
            c.after::TEXT AS after, c.happened_at, %s""".formatted(FinanceBookingSql.startMonthOf("c"));
    private static final TypeReference<LinkedHashMap<String, Object>> FIELDS = new TypeReference<>() {};

    /**
     * Records one change.
     *
     * @param actor who made it
     * @param entry what was changed
     */
    public void record(ChangeActor actor, ChangeEntry entry) {
        query("""
                INSERT INTO finance_change(station_id, account_id, fund_id, budget_id, subject, subject_id,
                                           subject_member_id, booking_year, booking_number, action, actor_kind,
                                           actor_member_id, actor_name, partner_station_uid, partner_name, label,
                                           before, after)
                VALUES (:station_id, :account_id, :fund_id, :budget_id, :subject, :subject_id, :subject_member_id,
                        :booking_year, :booking_number, :action, :actor_kind, :actor_member_id, :actor_name,
                        :partner_station_uid::UUID, :partner_name, :label, :before::JSONB, :after::JSONB);""")
                .single(call().bind("station_id", entry.stationId())
                        .bind("account_id", entry.accountId())
                        .bind("fund_id", entry.fundId())
                        .bind("budget_id", entry.budgetId())
                        .bind("subject", entry.subject())
                        .bind("subject_id", entry.subjectId())
                        .bind("subject_member_id", entry.subjectMemberId())
                        .bind("booking_year", entry.bookingYear())
                        .bind("booking_number", entry.bookingNumber())
                        .bind("action", entry.action())
                        .bind("actor_kind", actor.kind())
                        .bind("actor_member_id", actor.memberId())
                        .bind("actor_name", nameOf(actor))
                        .bind("partner_station_uid", partnerOf(actor), UUID_STRING)
                        .bind("partner_name", partnerNameOf(actor))
                        .bind("label", entry.label())
                        .bind("before", json(entry.before()))
                        .bind("after", json(entry.after())))
                .insert();
    }

    /**
     * What was changed on an account and on its holders, the latest first.
     *
     * @param accountId the account
     * @param holderIds the holders of its funds
     * @param limit     the most entries read
     * @return the entries
     */
    public List<FinanceChange> ofAccount(int accountId, Collection<Integer> holderIds, int limit) {
        return query("""
                SELECT %s FROM finance_change c
                WHERE (c.account_id = :account_id OR (c.subject = 'HOLDER' AND c.subject_id = ANY(:holder_ids::INT[])))
                  AND c.action <> 'VIEWED'
                ORDER BY c.happened_at DESC, c.id DESC
                LIMIT :limit;""", COLUMNS)
                .single(call().bind("account_id", accountId)
                        .bind("holder_ids", List.copyOf(holderIds), PostgreSqlTypes.INTEGER)
                        .bind("limit", limit))
                .map(map())
                .all();
    }

    /**
     * What was changed on one fund of an account, the latest first.
     *
     * @param accountId the account
     * @param fundId    the fund
     * @param limit     the most entries read
     * @return the entries
     */
    public List<FinanceChange> ofFund(int accountId, int fundId, int limit) {
        return query("""
                SELECT %s FROM finance_change c
                WHERE c.account_id = :account_id AND c.fund_id = :fund_id AND c.action <> 'VIEWED'
                ORDER BY c.happened_at DESC, c.id DESC
                LIMIT :limit;""", COLUMNS)
                .single(call().bind("account_id", accountId)
                        .bind("fund_id", fundId)
                        .bind("limit", limit))
                .map(map())
                .all();
    }

    /**
     * What was changed on one thing, the latest first.
     *
     * @param stationId the station the thing belongs to
     * @param subject   the kind of thing
     * @param subjectId the thing
     * @return the entries
     */
    public List<FinanceChange> ofSubject(int stationId, ChangeSubject subject, int subjectId) {
        return query("""
                SELECT %s FROM finance_change c
                WHERE c.station_id = :station_id AND c.subject = :subject AND c.subject_id = :subject_id
                ORDER BY c.happened_at DESC, c.id DESC;""", COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("subject", subject)
                        .bind("subject_id", subjectId))
                .map(map())
                .all();
    }

    /**
     * The bookings of an account removed in a financial year, each with its last content, by number.
     *
     * @param accountId the account
     * @param fundId    one fund of it, or null for all of them
     * @param year      the financial year
     * @return the removals
     */
    public List<FinanceChange> deletedBookings(int accountId, @Nullable Integer fundId, int year) {
        return query("""
                SELECT %s FROM finance_change c
                WHERE c.account_id = :account_id
                  AND (CAST(:fund_id AS INTEGER) IS NULL OR c.fund_id = :fund_id)
                  AND c.subject = 'BOOKING' AND c.action = 'DELETED' AND c.booking_year = :year
                ORDER BY c.booking_number, c.happened_at;""", COLUMNS)
                .single(call().bind("account_id", accountId)
                        .bind("fund_id", fundId)
                        .bind("year", year))
                .map(map())
                .all();
    }

    /**
     * A booking of a financial year removed or changed after the day it was booked on.
     *
     * @param change   the removal or change
     * @param bookedOn the day the booking was booked on when it was changed: the earlier of the days a change moved it
     *                 between, else its day now, else the day its removed copy holds
     */
    public record LateChange(FinanceChange change, LocalDate bookedOn) {}

    /**
     * The bookings of an account's financial year removed or changed after the day they were booked on, by number,
     * for the year report.
     *
     * @param accountId the account
     * @param fundId    one fund of it, or null for all of them
     * @param year      the financial year
     * @param zone      the station's time zone, which decides the day a change happened on
     * @return the changes
     */
    public List<LateChange> lateBookingChanges(int accountId, @Nullable Integer fundId, int year, ZoneId zone) {
        return query("""
                SELECT %s, l.booked_on
                FROM finance_change c
                    LEFT JOIN finance_booking b ON b.id = c.subject_id
                    CROSS JOIN LATERAL (
                        SELECT COALESCE(
                                LEAST(CAST(c.before ->> 'bookedOn' AS DATE), CAST(c.after ->> 'bookedOn' AS DATE)),
                                b.booked_on,
                                (SELECT CAST(d.before ->> 'bookedOn' AS DATE)
                                 FROM finance_change d
                                 WHERE d.station_id = c.station_id AND d.subject = 'BOOKING'
                                   AND d.subject_id = c.subject_id AND d.action = 'DELETED'
                                 LIMIT 1)) AS booked_on) l
                WHERE c.account_id = :account_id
                  AND (CAST(:fund_id AS INTEGER) IS NULL OR c.fund_id = :fund_id)
                  AND c.subject = 'BOOKING' AND c.action IN ('DELETED', 'CHANGED') AND c.booking_year = :year
                  AND l.booked_on IS NOT NULL
                  AND CAST(c.happened_at AT TIME ZONE :zone AS DATE) > l.booked_on
                ORDER BY c.booking_number, c.happened_at;""", COLUMNS)
                .single(call().bind("account_id", accountId)
                        .bind("fund_id", fundId)
                        .bind("year", year)
                        .bind("zone", zone.getId()))
                .map(row ->
                        new LateChange(map().map(row), row.getDate("booked_on").toLocalDate()))
                .all();
    }

    /**
     * What an account's own records hold beside the change log, as entries of the same shape: its financial years
     * closed and reopened, and the documents issued and mailed for its bookings and invoices. The actor's name is left
     * empty; the caller names the member.
     *
     * @param stationId the station of the account
     * @param accountId the account
     * @param limit     the most entries read
     * @return the entries with the member who acted and, for documents, every account the document concerns, the
     *     latest first
     */
    public List<KeptEntry> keptOn(int stationId, int accountId, int limit) {
        return query("""
                WITH concerned AS (
                    SELECT db.document_id, b.account_id
                    FROM finance_document_booking db JOIN finance_booking b ON b.id = db.booking_id
                    WHERE b.station_id = :station_id
                    UNION
                    SELECT d.id, i.account_id
                    FROM finance_document d JOIN """ + FinanceInvoiceSql.INVOICES + """
                     i ON i.id = d.invoice_id
                    WHERE d.station_id = :station_id AND i.account_id IS NOT NULL),
                documents AS (
                    SELECT document_id, array_agg(account_id) AS accounts
                    FROM concerned
                    GROUP BY document_id
                    HAVING bool_or(account_id = :account_id))
                SELECT * FROM (
                    SELECT y.year AS id, 'YEAR' AS subject, y.year AS subject_id, 'CLOSED' AS action,
                           y.closed_by AS actor_member_id, CAST(y.year AS TEXT) AS label, y.closed_at AS happened_at,
                           CAST(ARRAY[] AS INT[]) AS accounts
                    FROM finance_closed_year y WHERE y.account_id = :account_id
                    UNION ALL
                    SELECT -r.id, 'YEAR', r.year, 'CLOSED', r.closed_by, CAST(r.year AS TEXT), r.closed_at,
                           CAST(ARRAY[] AS INT[])
                    FROM finance_year_reopening r WHERE r.account_id = :account_id
                    UNION ALL
                    SELECT r.id, 'YEAR', r.year, 'REOPENED', r.reopened_by, CAST(r.year AS TEXT) || ': ' || r.reason,
                           r.reopened_at, CAST(ARRAY[] AS INT[])
                    FROM finance_year_reopening r WHERE r.account_id = :account_id
                    UNION ALL
                    SELECT d.id, 'DOCUMENT', d.id, 'ISSUED', d.created_by, d.reference || ', ' || d.recipient_name,
                           d.created_at, c.accounts
                    FROM finance_document d JOIN documents c ON c.document_id = d.id
                    UNION ALL
                    SELECT m.id, 'DOCUMENT', d.id, 'MAILED', m.sent_by, d.reference || ', ' || d.recipient_name,
                           m.sent_at, c.accounts
                    FROM finance_document_mail m
                         JOIN finance_document d ON d.id = m.document_id
                         JOIN documents c ON c.document_id = d.id
                ) kept
                ORDER BY happened_at DESC, id DESC
                LIMIT :limit;""")
                .single(call().bind("station_id", stationId)
                        .bind("account_id", accountId)
                        .bind("limit", limit))
                .map(row -> new KeptEntry(
                        new FinanceChange(
                                row.getInt("id"),
                                accountId,
                                null,
                                null,
                                row.getEnum("subject", ChangeSubject.class),
                                row.getInt("subject_id"),
                                null,
                                null,
                                null,
                                null,
                                row.getEnum("action", ChangeAction.class),
                                ChangeActorKind.MEMBER,
                                "",
                                "",
                                row.getString("label"),
                                null,
                                null,
                                row.get("happened_at", INSTANT_TIMESTAMP)),
                        row.getObject("actor_member_id", Integer.class),
                        Set.of((Integer[]) row.getArray("accounts").getArray())))
                .all();
    }

    /**
     * An entry built from an account's own records, with the member who acted.
     *
     * @param change        the entry, its actor's name left empty
     * @param actorMemberId the member who acted, or null where unknown
     * @param accounts      the accounts a document concerns, empty for a financial year
     */
    public record KeptEntry(FinanceChange change, @Nullable Integer actorMemberId, Set<Integer> accounts) {}

    /**
     * Removes the recorded reads of bank details made before a moment, which are kept for a while only.
     *
     * @param before the moment
     * @return how many were removed
     */
    public int forgetReadsBefore(Instant before) {
        return query("DELETE FROM finance_change WHERE action = 'VIEWED' AND happened_at < :before;")
                .single(call().bind("before", before, INSTANT_TIMESTAMP))
                .delete()
                .rows();
    }

    /**
     * Removes the entries on a member's bank details, as the member goes for good.
     *
     * @param memberId the member
     */
    public void forgetBankOf(int memberId) {
        query("DELETE FROM finance_change WHERE subject = 'MEMBER_BANK' AND subject_member_id = :member_id;")
                .single(call().bind("member_id", memberId))
                .delete();
    }

    private static RowMapping<FinanceChange> map() {
        return row -> new FinanceChange(
                row.getInt("id"),
                row.getObject("account_id", Integer.class),
                row.getObject("fund_id", Integer.class),
                row.getObject("budget_id", Integer.class),
                row.getEnum("subject", ChangeSubject.class),
                row.getObject("subject_id", Integer.class),
                row.getObject("subject_member_id", Integer.class),
                row.getObject("booking_year", Integer.class),
                row.getObject("booking_number", Integer.class),
                FinanceBooking.referenceIn(row),
                row.getEnum("action", ChangeAction.class),
                row.getEnum("actor_kind", ChangeActorKind.class),
                row.getString("actor_name"),
                row.getString("partner_name"),
                row.getString("label"),
                fields(row.getString("before")),
                fields(row.getString("after")),
                row.get("happened_at", INSTANT_TIMESTAMP));
    }

    private static @Nullable String json(@Nullable Map<String, Object> fields) {
        if (fields == null) return null;
        return Json.MAPPER.writeValueAsString(fields);
    }

    private static @Nullable Map<String, Object> fields(@Nullable String json) {
        if (json == null) return null;
        try {
            return Json.MAPPER.readValue(json, FIELDS);
        } catch (JacksonException unreadable) {
            return null;
        }
    }

    private static String nameOf(ChangeActor actor) {
        return switch (actor) {
            case ChangeActor.Member member -> member.name();
            case ChangeActor.Partner partner -> partner.reportedName();
            case ChangeActor.Automatic automatic -> automatic.reason();
        };
    }

    private static @Nullable UUID partnerOf(ChangeActor actor) {
        return actor instanceof ChangeActor.Partner partner ? partner.stationUid() : null;
    }

    private static String partnerNameOf(ChangeActor actor) {
        return actor instanceof ChangeActor.Partner partner ? partner.partnerName() : "";
    }
}

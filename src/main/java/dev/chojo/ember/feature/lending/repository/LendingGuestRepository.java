/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.lending.entity.LendingGuest;
import dev.chojo.ember.feature.lending.entity.PendingRental;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Data access for the guests of a station and the requests of guests waiting for their confirmation. */
@Singleton
public class LendingGuestRepository {

    /** Loans of a guest that still run: asked, agreed or handed out. */
    private static final String OPEN = "'REQUESTED', 'APPROVED', 'LENT'";

    /**
     * The guest of a station with a mail address, regardless of case.
     *
     * @param stationId the station
     * @param mail      the address
     * @return the guest, if there is one
     */
    public Optional<LendingGuest> findByMail(int stationId, String mail) {
        return query(
                        "SELECT %s FROM lending_guest WHERE station_id = :station_id AND lower(mail) = lower(:mail);",
                        LendingGuest.COLUMNS)
                .single(call().bind("station_id", stationId).bind("mail", mail.strip()))
                .map(LendingGuest.map())
                .first();
    }

    /**
     * One guest.
     *
     * @param id the guest
     * @return the guest, if there is one
     */
    public Optional<LendingGuest> findById(int id) {
        return query("SELECT %s FROM lending_guest WHERE id = :id;", LendingGuest.COLUMNS)
                .single(call().bind("id", id))
                .map(LendingGuest.map())
                .first();
    }

    /**
     * Writes a guest whose address is confirmed, the same guest when the address is known: a guest asking again
     * keeps their row, with the name given now. A phone number or answers left out (an empty list) keep what the guest gave before.
     *
     * @param stationId the station
     * @param name      the name given
     * @param mail      the address
     * @param phone     a phone number, or {@code null}
     * @param answers   the answers as a JSON list, empty to keep the earlier ones
     * @return the guest as written
     */
    public LendingGuest saveConfirmed(int stationId, String name, String mail, @Nullable String phone, String answers) {
        return insertReturning(
                """
                INSERT INTO lending_guest(station_id, name, mail, phone, answers, mail_confirmed_at)
                VALUES (:station_id, :name, :mail, :phone, CAST(:answers AS JSONB), now())
                ON CONFLICT (station_id, lower(mail))
                DO UPDATE SET name = :name, phone = COALESCE(:phone, lending_guest.phone),
                              answers = CASE WHEN CAST(:answers AS JSONB) = '[]'::JSONB THEN lending_guest.answers
                                             ELSE CAST(:answers AS JSONB) END,
                              last_used_at = now(),
                              mail_confirmed_at = COALESCE(lending_guest.mail_confirmed_at, now())
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("name", name.strip())
                        .bind("mail", mail.strip())
                        .bind("phone", phone)
                        .bind("answers", answers),
                LendingGuest.map(),
                LendingGuest.COLUMNS);
    }

    /**
     * Deletes the guests whose last loan ended longer ago than their station keeps them, together with their
     * answers, and first empties what their loans keep of them beyond the name: the link and the hashed address
     * the request came from, so both die with the guest. A guest with a loan that still runs is kept. The time
     * counts from the guest's last activity or the last change to any of their loans, which after a loan ended is
     * its end.
     *
     * @param defaultDays how many days after the last loan ended a guest is kept; a station's own shorter setting
     *                    wins
     * @return how many guests were deleted
     */
    public int deleteExpired(int defaultDays) {
        return Transactions.call(() -> {
            List<Integer> expired = query("""
                            SELECT g.id
                            FROM lending_guest g
                            WHERE NOT EXISTS (SELECT 1 FROM lending_request r
                                              WHERE r.borrower_guest_id = g.id AND r.status IN (%s))
                              AND greatest(g.last_used_at,
                                           coalesce((SELECT max(r.updated_at) FROM lending_request r
                                                     WHERE r.borrower_guest_id = g.id), g.last_used_at))
                                  < now() - make_interval(days => LEAST(:days, COALESCE(
                                        (SELECT s.guest_retention_days FROM lending_rental_settings s
                                         WHERE s.station_id = g.station_id), :days)))
                            FOR UPDATE;""", OPEN)
                    .single(call().bind("days", defaultDays))
                    .map(row -> row.getInt("id"))
                    .all();
            return deleteGuests(expired);
        });
    }

    /**
     * Deletes one guest at their own wish, the same way the retention deletes them and with their requests still
     * waiting for a confirmation, while none of their loans still runs.
     *
     * @param guestId the guest
     * @return whether the guest was deleted, false when a loan of theirs still runs or they are gone already
     */
    public boolean deleteNow(int guestId) {
        return Transactions.call(() -> {
            List<Integer> free = query("""
                            SELECT g.id FROM lending_guest g
                            WHERE g.id = :id
                              AND NOT EXISTS (SELECT 1 FROM lending_request r
                                              WHERE r.borrower_guest_id = g.id AND r.status IN (%s))
                            FOR UPDATE;""", OPEN)
                    .single(call().bind("id", guestId))
                    .map(row -> row.getInt("id"))
                    .all();
            if (free.isEmpty()) return false;
            query("""
                    DELETE FROM lending_guest_pending p
                    USING lending_guest g
                    WHERE g.id = :id AND p.station_id = g.station_id AND lower(p.mail) = lower(g.mail);""").single(call().bind("id", guestId)).delete();
            return deleteGuests(free) > 0;
        });
    }

    /**
     * Whether a loan of the guest still runs: asked for, agreed or handed out.
     *
     * @param guestId the guest
     * @return whether one does
     */
    public boolean hasRunningLoan(int guestId) {
        return query("""
                        SELECT EXISTS (SELECT 1 FROM lending_request
                                       WHERE borrower_guest_id = :id AND status IN (%s)) AS running;""", OPEN)
                .single(call().bind("id", guestId))
                .map(row -> row.getBoolean("running"))
                .first()
                .orElse(false);
    }

    /**
     * Forgets what the guests wrote and what identifies them, then deletes the guests with their answers: the text of
     * their own messages, the occasion and billing address they gave and their loans' link and hashed address. A loan
     * keeps the guest's name and what they agreed to. Requests waiting for a confirmation stay: a guest the retention
     * deletes may have just asked again, and waiting requests have a sweep of their own.
     */
    private int deleteGuests(List<Integer> ids) {
        if (ids.isEmpty()) return 0;
        query("""
                UPDATE lending_message SET message = ''
                WHERE sender_kind = 'GUEST'
                  AND request_id IN (SELECT id FROM lending_request WHERE borrower_guest_id = ANY(:ids));""").single(call().bind("ids", ids, PostgreSqlTypes.INTEGER)).update();
        query("""
                UPDATE lending_request SET guest_token_hash = NULL, submitter_hash = NULL, occasion = '', billing_address = NULL
                WHERE borrower_guest_id = ANY(:ids);""").single(call().bind("ids", ids, PostgreSqlTypes.INTEGER)).update();
        return query("DELETE FROM lending_guest WHERE id = ANY(:ids);")
                .single(call().bind("ids", ids, PostgreSqlTypes.INTEGER))
                .delete()
                .rows();
    }

    /**
     * Deletes the requests of guests that were never confirmed within the given hours.
     *
     * @param hours how long a request waits for its confirmation
     * @return how many were deleted
     */
    public int deleteUnconfirmed(int hours) {
        return query("DELETE FROM lending_guest_pending WHERE created_at < now() - make_interval(hours => :hours);")
                .single(call().bind("hours", hours))
                .delete()
                .rows();
    }

    /**
     * The guests of a station, for the management.
     *
     * @param stationId the station
     * @return the guests, by name
     */
    public List<LendingGuest> findByStation(int stationId) {
        return query(
                        "SELECT %s FROM lending_guest WHERE station_id = :station_id ORDER BY lower(name), id;",
                        LendingGuest.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(LendingGuest.map())
                .all();
    }

    /**
     * Keeps a guest's request until the guest confirms their mail address, unless the same address already has as
     * many requests waiting at the station as it may. The count and the write happen under one lock per station and
     * address, so requests sent at once cannot slip past it.
     *
     * @param request    the request; its id and time of creation are ignored
     * @param tokenHash  the SHA-256 of the link the guest confirms and later manages it with
     * @param maxWaiting how many requests of one address may wait at once
     * @param hours      how long a request waits for its confirmation; older ones no longer count
     * @return whether the request was kept
     */
    public boolean createPending(PendingRental request, String tokenHash, int maxWaiting, int hours) {
        return Transactions.call(() -> {
            query(
                            "SELECT pg_advisory_xact_lock(hashtext('lending_guest_pending:' || :station_id || ':' || lower(:mail)));")
                    .single(call().bind("station_id", request.stationId()).bind("mail", request.mail()))
                    .map(row -> 0)
                    .first();
            if (countPending(request.stationId(), request.mail(), hours) >= maxWaiting) return false;
            insertPending(request, tokenHash);
            return true;
        });
    }

    private void insertPending(PendingRental request, String tokenHash) {
        query("""
                INSERT INTO lending_guest_pending(station_id, name, mail, phone, answers, lines, date_from, date_to,
                                                  occasion, estimate_cents, consent_at, consent_terms_hash,
                                                  consent_privacy_link, submitter_hash, token_hash,
                                                  billing_address)
                VALUES (:station_id, :name, :mail, :phone, CAST(:answers AS JSONB), CAST(:lines AS JSONB), :date_from,
                        :date_to, :occasion, :estimate_cents, now(), :terms_hash, :privacy_link, :submitter_hash,
                        :token_hash, :billing_address);""")
                .single(call().bind("station_id", request.stationId())
                        .bind("name", request.name())
                        .bind("mail", request.mail())
                        .bind("phone", request.phone())
                        .bind("answers", request.answers())
                        .bind("lines", request.lines())
                        .bind("date_from", request.dateFrom())
                        .bind("date_to", request.dateTo())
                        .bind("occasion", request.occasion())
                        .bind("estimate_cents", request.estimateCents())
                        .bind("terms_hash", request.consentTermsHash())
                        .bind("privacy_link", request.consentPrivacyLink())
                        .bind("submitter_hash", request.submitterHash())
                        .bind("token_hash", tokenHash)
                        .bind("billing_address", request.billingAddress()))
                .insert();
    }

    /**
     * The waiting request a link belongs to, while it is younger than the given hours.
     *
     * @param tokenHash the SHA-256 of the link's token
     * @param hours     how long a request waits for its confirmation
     * @return the request, if the link still belongs to one
     */
    public Optional<PendingRental> findPending(String tokenHash, int hours) {
        return query("""
                SELECT %s FROM lending_guest_pending
                WHERE token_hash = :hash AND created_at >= now() - make_interval(hours => :hours);""", PendingRental.COLUMNS)
                .single(call().bind("hash", tokenHash).bind("hours", hours))
                .map(PendingRental.map())
                .first();
    }

    /**
     * How many requests of one mail address wait for their confirmation at a station and can still be confirmed.
     *
     * @param stationId the station
     * @param mail      the address, whatever its case
     * @param hours     how long a request waits for its confirmation
     * @return the count
     */
    public int countPending(int stationId, String mail, int hours) {
        return query("""
                SELECT count(*) AS count FROM lending_guest_pending
                WHERE station_id = :station_id AND lower(mail) = lower(:mail)
                  AND created_at >= now() - make_interval(hours => :hours);""")
                .single(call().bind("station_id", stationId)
                        .bind("mail", mail.strip())
                        .bind("hours", hours))
                .map(row -> row.getInt("count"))
                .first()
                .orElse(0);
    }

    /**
     * Removes a waiting request, once it became a loan.
     *
     * @param id the row
     * @return whether a row was removed, false when another call took it first
     */
    public boolean deletePending(int id) {
        return query("DELETE FROM lending_guest_pending WHERE id = :id;")
                .single(call().bind("id", id))
                .delete()
                .changed();
    }
}

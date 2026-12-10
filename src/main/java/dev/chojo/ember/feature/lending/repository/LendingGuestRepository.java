/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.lending.entity.LendingGuest;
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
            if (expired.isEmpty()) return 0;
            query("""
                    UPDATE lending_request SET guest_token_hash = NULL, submitter_hash = NULL
                    WHERE borrower_guest_id = ANY(:ids);""")
                    .single(call().bind("ids", expired, PostgreSqlTypes.INTEGER))
                    .update();
            return query("DELETE FROM lending_guest WHERE id = ANY(:ids);")
                    .single(call().bind("ids", expired, PostgreSqlTypes.INTEGER))
                    .delete()
                    .rows();
        });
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
}

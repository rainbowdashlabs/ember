/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.events.entity.EventRegistration;
import dev.chojo.ember.feature.events.entity.MemberRegistrationStats;
import dev.chojo.ember.feature.events.entity.RegistrationCount;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Repository for the {@code event_registration} table: who signed up for which occurrence of an
 * event, in which state, and the aggregates the registration screens and fairness ranking read.
 */
@Singleton
public class EventRegistrationRepository {
    /**
     * A registration row standing for an answer the member gave. Every status does except a
     * withdrawal, and a withdrawal only where it gave up a place, which its previous status shows: one
     * taking back a refusal leaves no answer, and one the system wrote because the date went away
     * ({@link #withdrawOnDates}) carries no previous status at all.
     */
    private static final String GIVEN_ANSWER =
            "(er.status <> 'WITHDRAWN' OR er.previous_status IN ('PENDING', 'ACCEPTED', 'QUEUED'))";

    private static final String COLUMNS =
            "id, event_id, member_id, event_date, status, created_at, created_by, status_changed_at, previous_status, from_field, "
                    + "agreement_withdrawn_at";

    /**
     * Ties a registration to the event group sign-up it was chosen with, or lets it go.
     *
     * @param id                       the registration
     * @param eventGroupRegistrationId the event group sign-up, or null to let it go
     */
    public void linkToEventGroup(int id, @Nullable Integer eventGroupRegistrationId) {
        query("UPDATE event_registration SET group_registration_id = :group_registration_id WHERE id = :id;")
                .single(call().bind("id", id).bind("group_registration_id", eventGroupRegistrationId))
                .update();
    }

    /**
     * The registrations chosen with an event group sign-up, one per chosen part.
     *
     * @param eventGroupRegistrationId the event group sign-up
     * @return its registrations, by appointment
     */
    public List<EventRegistration> findLinkedToEventGroup(int eventGroupRegistrationId) {
        return query("""
                SELECT %s
                FROM event_registration
                WHERE group_registration_id = :group_registration_id
                ORDER BY event_id;""", COLUMNS)
                .single(call().bind("group_registration_id", eventGroupRegistrationId))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Every registration tied to a sign-up for an event group, for the whole event group at once.
     *
     * @param eventGroupId the event group
     * @return the tied registrations, by member and appointment
     */
    public List<EventRegistration> findLinkedToEventGroupOf(int eventGroupId) {
        return query("""
                SELECT %s
                FROM event_registration
                WHERE group_registration_id IN (SELECT id FROM event_group_registration WHERE event_group_id = :event_group_id)
                ORDER BY member_id, event_id;""", COLUMNS)
                .single(call().bind("event_group_id", eventGroupId))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Retrieves all registrations for an event on a specific date, ordered by creation time.
     *
     * @param eventId   the event ID
     * @param eventDate the specific occurrence date
     * @return the list of registrations
     */
    public List<EventRegistration> findByEventAndDate(int eventId, LocalDate eventDate) {
        return query("""
                SELECT %s
                FROM event_registration
                WHERE event_id = :event_id
                  AND event_date = :event_date
                ORDER BY created_at;""", COLUMNS)
                .single(call().bind("event_id", eventId).bind("event_date", eventDate))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Retrieves all registrations for an event across all dates, ordered by date descending, then status and creation time.
     *
     * @param eventId the event ID
     * @return the list of registrations
     */
    public List<EventRegistration> findByEvent(int eventId) {
        return query("""
                SELECT %s
                FROM event_registration
                WHERE event_id = :event_id
                ORDER BY event_date DESC, status, created_at;""", COLUMNS)
                .single(call().bind("event_id", eventId))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Retrieves all pending registrations across a station's events, leaving out the parts of event
     * groups: those are decided as a whole on their event group.
     *
     * @param stationId the station ID
     * @return the list of pending registrations
     */
    public List<EventRegistration> findPendingByStation(int stationId) {
        return query("""
                SELECT %s
                FROM event_registration er
                    JOIN station_event se ON er.event_id = se.id
                WHERE se.station_id = :station_id AND er.status = 'PENDING' AND se.event_group_set_id IS NULL
                ORDER BY er.event_date, er.created_at;""", SqlSupport.alias("er", COLUMNS))
                .single(call().bind("station_id", stationId))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Retrieves the pending registrations of a station's events filed under some categories, leaving out the
     * parts of event groups as {@link #findPendingByStation} does.
     *
     * @param stationId   the station ID
     * @param categoryIds the categories
     * @return the list of pending registrations
     */
    public List<EventRegistration> findPendingByStationInCategories(int stationId, Collection<Integer> categoryIds) {
        if (categoryIds.isEmpty()) return List.of();
        return query("""
                SELECT %s
                FROM event_registration er
                    JOIN station_event se ON er.event_id = se.id
                WHERE se.station_id = :station_id
                  AND er.status = 'PENDING'
                  AND se.event_group_set_id IS NULL
                  AND se.category_id = ANY(:category_ids)
                ORDER BY er.event_date, er.created_at;""", SqlSupport.alias("er", COLUMNS))
                .single(call().bind("station_id", stationId)
                        .bind("category_ids", List.copyOf(categoryIds), PostgreSqlTypes.INTEGER))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Retrieves all upcoming registrations for a specific member, ordered by event date.
     *
     * @param memberId the member ID
     * @return the list of registrations
     */
    public List<EventRegistration> findByMember(int memberId) {
        return query("""
                SELECT %s
                FROM event_registration
                WHERE member_id = :member_id
                  AND ( event_date IS NULL OR event_date >= current_date )
                ORDER BY event_date;""", COLUMNS)
                .single(call().bind("member_id", memberId))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Retrieves upcoming registrations for any member in the given collection in a single query,
     * avoiding N+1 lookups when fanning out across a guardian and their managed members.
     *
     * @param memberIds the member IDs to fetch registrations for
     * @return the list of registrations, ordered by event date
     */
    public List<EventRegistration> findByMembers(Collection<Integer> memberIds) {
        if (memberIds.isEmpty()) return List.of();
        return query("""
                SELECT %s
                FROM event_registration
                WHERE member_id = ANY ( :member_ids )
                  AND ( event_date IS NULL OR event_date >= current_date )
                ORDER BY event_date;""", COLUMNS)
                .single(call().bind("member_ids", List.copyOf(memberIds), PostgreSqlTypes.INTEGER))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Returns the most recent {@code created_at} across the given members' registrations.
     * The registration upsert bumps {@code created_at} on every status change, so this acts as
     * a freshness signal for the iCal feed's per-member visibility filtering.
     */
    public Instant findMaxCreatedAt(Collection<Integer> memberIds) {
        if (memberIds.isEmpty()) return Instant.EPOCH;
        return query("SELECT max(created_at) AS m FROM event_registration WHERE member_id = ANY(:member_ids);")
                .single(call().bind("member_ids", List.copyOf(memberIds), PostgreSqlTypes.INTEGER))
                .map(row -> row.get("m", INSTANT_TIMESTAMP))
                .first()
                .orElse(Instant.EPOCH);
    }

    /**
     * Creates a registration with PENDING status and no creator.
     *
     * @param eventId   the event ID
     * @param memberId  the member ID
     * @param eventDate the event occurrence date
     * @return the created registration
     */
    public EventRegistration create(int eventId, int memberId, LocalDate eventDate) {
        return create(eventId, memberId, eventDate, RegistrationStatus.PENDING, null);
    }

    /**
     * Creates or upserts a registration with the specified status. On conflict (same event, member, and date),
     * the existing registration is updated with the new status and creator.
     *
     * @param eventId   the event ID
     * @param memberId  the member ID
     * @param eventDate the event occurrence date
     * @param status    the registration status
     * @param createdBy the member ID of the creator, or null if self-registered
     * @return the created or updated registration
     */
    public EventRegistration create(
            int eventId, int memberId, LocalDate eventDate, RegistrationStatus status, @Nullable Integer createdBy) {
        return SqlSupport.insertReturning(
                """
                INSERT
                INTO
                    event_registration(event_id, member_id, event_date, status, created_by)
                VALUES
                    (:event_id, :member_id, :event_date, :status, :created_by)
                ON CONFLICT (event_id, member_id, event_date)
                    DO UPDATE
                    SET
                        status            = :status,
                        created_at        = now(),
                        created_by        = :created_by,
                        previous_status   = event_registration.status,
                        status_changed_at = now(),
                        from_field        = FALSE
                RETURNING %s;""",
                call().bind("event_id", eventId)
                        .bind("member_id", memberId)
                        .bind("event_date", eventDate)
                        .bind("status", status)
                        .bind("created_by", createdBy),
                EventRegistration.map(),
                COLUMNS);
    }

    /**
     * Returns registration counts by status for all events of a station on their relevant dates, partner
     * stations' members included, so places read the same here as on the appointment.
     */
    public List<RegistrationCount> findCountsByStation(int stationId) {
        return query("""
                SELECT r.event_id, r.event_date, r.status, count(*) AS count
                FROM (SELECT er.event_id, er.event_date, er.status
                      FROM event_registration er
                      UNION ALL
                      SELECT fr.event_id, fr.event_date, fr.status
                      FROM event_federation_registration fr) r
                JOIN station_event se ON se.id = r.event_id
                WHERE se.station_id = :station_id
                GROUP BY r.event_id, r.event_date, r.status
                ORDER BY r.event_id, r.event_date;""")
                .single(call().bind("station_id", stationId))
                .map(row -> new RegistrationCount(
                        row.getInt("event_id"),
                        row.getObject("event_date", LocalDate.class),
                        row.getEnum("status", RegistrationStatus.class),
                        row.getInt("count")))
                .all();
    }

    /**
     * The members who will not be at a specific event occurrence.
     *
     * <p>Declining and taking a confirmed place back are different acts and are stored apart, but
     * both end with somebody not being there, so anything that acts on who is coming reads them
     * together: no reminder is sent, and the attendance sheet opens with them marked away. On an
     * appointment that expects everybody a withdrawal is a refusal taken back instead, and is not
     * read as one, see {@link RefusalSql#NOT_COMING}.
     */
    public List<Integer> findNotAttendingMemberIds(int eventId, LocalDate eventDate) {
        return query("""
                SELECT er.member_id
                FROM event_registration er
                    JOIN station_event se ON se.id = er.event_id
                WHERE er.event_id = :event_id AND er.event_date = :event_date
                  AND %s;""", RefusalSql.NOT_COMING)
                .single(call().bind("event_id", eventId).bind("event_date", eventDate))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * The accept/deny history of members at a station over the last {@code :months} months, optionally
     * narrowed to the category {@code :category_id}, one row per member the given condition picks.
     * Both the registration statistics and the order of waiting lists kept by fairness read it, so
     * the two never disagree about anybody's history.
     *
     * @param station the condition picking the station, over {@code se}
     * @param members the condition picking the members, over {@code er}
     * @return the query
     */
    private static String statsQuery(String station, String members) {
        return """
                SELECT
                    er.member_id,
                    count(*)                                               AS registered,
                    count(*) FILTER (WHERE er.status = 'ACCEPTED')         AS accepted,
                    count(*) FILTER (WHERE er.status = 'DENIED')           AS denied,
                    count(*) FILTER (WHERE %s)                             AS declined,
                    max(er.event_date) FILTER (WHERE er.status = 'DENIED') AS last_denied
                FROM
                    event_registration er
                        JOIN station_event se
                        ON se.id = er.event_id
                WHERE %s
                  AND ( :category_id IS NULL OR %s = :category_id )
                  AND er.event_date >= ( current_date - make_interval(months => :months) )
                  AND %s
                GROUP BY er.member_id;""".formatted(RefusalSql.NOT_COMING, station, EventGroupInheritance.category("se"), members);
    }

    /**
     * Aggregates one member's accept/deny history at a station over the last {@code months} months,
     * optionally narrowed to one category, the same way {@link #findStatsByEvent} does for everyone
     * registered for an event.
     *
     * @param stationId  the station whose appointments count
     * @param categoryId the category, or null for every appointment
     * @param memberId   the member
     * @param months     how many months back count
     * @return the history, all zero where there is none
     */
    public MemberRegistrationStats findStatsOfMember(
            int stationId, @Nullable Integer categoryId, int memberId, int months) {
        return query(statsQuery("se.station_id = :station_id", "er.member_id = :member_id"))
                .single(call().bind("station_id", stationId)
                        .bind("member_id", memberId)
                        .bind("category_id", categoryId)
                        .bind("months", months))
                .map(MemberRegistrationStats.map())
                .first()
                .orElseGet(() -> new MemberRegistrationStats(memberId, 0, 0, 0, 0, null));
    }

    /**
     * Aggregates the accept/deny history of everyone registered for an event, over the last
     * {@code months} months and optionally narrowed to one category, so the registration screen
     * can rank members by how often they were turned down.
     */
    public List<MemberRegistrationStats> findStatsByEvent(int eventId, @Nullable Integer categoryId, int months) {
        return query(statsQuery(
                        "se.station_id = (SELECT station_id FROM station_event WHERE id = :event_id)",
                        "er.member_id IN (SELECT member_id FROM event_registration WHERE event_id = :event_id)"))
                .single(call().bind("event_id", eventId)
                        .bind("category_id", categoryId)
                        .bind("months", months))
                .map(MemberRegistrationStats.map())
                .all();
    }

    /**
     * Updates the status of a registration.
     *
     * @param id     the registration ID
     * @param status the new status
     * @return true if a row was updated
     */
    public boolean updateStatus(int id, RegistrationStatus status) {
        return query("""
                UPDATE event_registration
                SET status = :status,
                    previous_status = CASE WHEN status = :status THEN previous_status ELSE status END,
                    status_changed_at = CASE WHEN status = :status THEN status_changed_at ELSE now() END
                WHERE id = :id;""")
                .single(call().bind("status", status).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Writes a status the member themselves chose, moving {@code created_at} with it.
     *
     * <p>The column carries when the member last spoke, which is what the registration lists show
     * beside them, so an answer given now has to move it the way the upsert does. A manager
     * accepting or denying goes through {@link #updateStatus(int, RegistrationStatus)} instead and
     * leaves the member's own timestamp where it is.
     *
     * <p>Answering the same thing twice records nothing. A member and whoever looks after them can
     * both sign the same place off, from two screens, and the second press must not write the first
     * one's withdrawal over its own memory: that would leave the first person an undo that puts back
     * a withdrawal, and a window that keeps sliding forward.
     *
     * @param id     the registration ID
     * @param status the status the member's answer leaves it in
     * @return true if a row was updated
     */
    public boolean recordAnswer(int id, RegistrationStatus status) {
        return query("""
                UPDATE event_registration
                SET status = :status, created_at = now(),
                    previous_status = CASE WHEN status = :status THEN previous_status ELSE status END,
                    status_changed_at = CASE WHEN status = :status THEN status_changed_at ELSE now() END
                WHERE id = :id;""")
                .single(call().bind("status", status).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Puts a withdrawal back under another status than the one given up, for as long as it may be put
     * back: a seat given up by mistake that somebody else took meanwhile comes back as a place on the
     * waiting list.
     *
     * @param id     the registration
     * @param status the status it comes back with
     * @param window how long a withdrawal can be put back
     * @return whether it was put back
     */
    public boolean restoreAs(int id, RegistrationStatus status, Duration window) {
        return query("""
                UPDATE event_registration
                SET status = :status, previous_status = NULL, status_changed_at = now()
                WHERE id = :id
                  AND status = 'WITHDRAWN'
                  AND previous_status IS NOT NULL
                  AND status_changed_at > now() - CAST(:window AS INTERVAL);""")
                .single(call().bind("id", id).bind("status", status).bind("window", window.toSeconds() + " seconds"))
                .update()
                .changed();
    }

    /**
     * Puts an answer back to what was held before it, for as long as it may still be taken back.
     *
     * <p>The window is in the statement rather than read first and checked after, so two presses
     * racing cannot both find it open. Only a withdrawal goes back: every status change stamps what
     * it wrote over, a manager's deny among them, and without this the member whose place was denied
     * could hand it back to themselves for as long as the window stood open.
     *
     * @param id     the registration to restore
     * @param window how long an answer may be taken back
     * @return {@code true} where the answer was restored, {@code false} where the window had closed
     */
    public boolean restorePreviousStatus(int id, Duration window) {
        return query("""
                UPDATE event_registration
                SET status = previous_status, previous_status = NULL, status_changed_at = now()
                WHERE id = :id
                  AND status = 'WITHDRAWN'
                  AND previous_status IS NOT NULL
                  AND status_changed_at > now() - CAST(:window AS INTERVAL);""")
                .single(call().bind("id", id).bind("window", window.toSeconds() + " seconds"))
                .update()
                .changed();
    }

    /**
     * The dates of an appointment, from one day on, that carry a registration of any kind.
     *
     * @param eventId the appointment
     * @param from    the first date asked about
     * @return the dates, in no particular order
     */
    public List<LocalDate> findDatesFrom(int eventId, LocalDate from) {
        return query("""
                SELECT DISTINCT event_date
                FROM event_registration
                WHERE event_id = :event_id
                  AND event_date >= :from;""")
                .single(call().bind("event_id", eventId).bind("from", from))
                .map(row -> row.getObject("event_date", LocalDate.class))
                .all();
    }

    /**
     * Withdraws every place still held on dates an appointment no longer falls on.
     *
     * <p>Pending, confirmed and waiting places are withdrawn, whoever gave them, a question of the
     * appointment included, and whoever waited leaves the waiting list with it, partners' members
     * waiting on it too; a refusal or a denial already
     * shows the member is not coming and stays as it is. The
     * rows are kept and marked rather than removed, so whoever runs the appointment can still see who
     * had been down for the day. Nothing is remembered to put back: the member did not give the place
     * up, the day went away, so there is no answer an undo could restore.
     *
     * @param eventId the appointment
     * @param dates   the dates it no longer falls on
     * @return the registrations withdrawn, as they now stand
     */
    public List<EventRegistration> withdrawOnDates(int eventId, Collection<LocalDate> dates) {
        if (dates.isEmpty()) return List.of();
        return query("""
                WITH partners_waiting AS (UPDATE event_federation_registration
                                          SET status = 'WITHDRAWN', previous_status = NULL, status_changed_at = now()
                                          WHERE event_id = :event_id
                                            AND event_date = ANY(:dates)
                                            AND status = 'QUEUED')
                UPDATE event_registration
                SET status            = 'WITHDRAWN',
                    previous_status   = NULL,
                    status_changed_at = now(),
                    from_field        = FALSE
                WHERE event_id = :event_id
                  AND event_date = ANY(:dates)
                  AND status IN ('PENDING', 'ACCEPTED', 'QUEUED')
                RETURNING %s;""", COLUMNS)
                .single(call().bind("event_id", eventId).bind("dates", List.copyOf(dates), PostgreSqlTypes.DATE))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Carries the registrations of a one-off appointment from the day it left to the day it now falls
     * on, since they are for the same occasion.
     *
     * <p>A member who already has a row on the new day keeps that one, and their row on the old day
     * stays behind. Whoever waited on the old day waits on the new one, behind those already waiting
     * there.
     *
     * @param eventId the appointment
     * @param from    the day it fell on
     * @param to      the day it falls on now
     * @return how many registrations moved
     */
    public int moveDate(int eventId, LocalDate from, LocalDate to) {
        return query("""
                WITH moved AS (UPDATE event_registration er
                               SET event_date = :to
                               WHERE er.event_id = :event_id
                                 AND er.event_date = :from
                                 AND NOT EXISTS (SELECT 1
                                                 FROM event_registration taken
                                                 WHERE taken.event_id = er.event_id
                                                   AND taken.member_id = er.member_id
                                                   AND taken.event_date = :to)
                               RETURNING er.id),
                     waiting AS (UPDATE registration_queue rq
                                 SET event_date = :to,
                                     position   = rq.position + (SELECT coalesce(max(t.position), 0)
                                                                 FROM registration_queue t
                                                                 WHERE t.event_id = :event_id
                                                                   AND t.event_date = :to)
                                 WHERE rq.registration_id IN (SELECT id FROM moved))
                SELECT count(*) AS moved FROM moved;""")
                .single(call().bind("event_id", eventId).bind("from", from).bind("to", to))
                .map(row -> row.getInt("moved"))
                .first()
                .orElse(0);
    }

    /**
     * Flags a member's standing registration for a date: a signed agreement the appointment asked for was
     * withdrawn.
     *
     * @param eventId   the appointment
     * @param eventDate the date
     * @param memberId  the member
     * @param at        when it was withdrawn
     * @return whether a standing registration was flagged
     */
    public boolean flagAgreementWithdrawn(int eventId, LocalDate eventDate, int memberId, Instant at) {
        return query("""
                        UPDATE event_registration
                        SET agreement_withdrawn_at = :at
                        WHERE event_id = :event_id
                          AND event_date = :event_date
                          AND member_id = :member_id
                          AND status IN ('PENDING', 'ACCEPTED', 'QUEUED');""")
                .single(call().bind("event_id", eventId)
                        .bind("event_date", eventDate)
                        .bind("member_id", memberId)
                        .bind("at", at, INSTANT_TIMESTAMP))
                .update()
                .changed();
    }

    /**
     * Takes the flag of a withdrawn agreement off a member's registration for a date, once it is signed anew.
     *
     * @param eventId   the appointment
     * @param eventDate the date
     * @param memberId  the member
     * @return whether a flag was taken off
     */
    public boolean clearAgreementWithdrawn(int eventId, LocalDate eventDate, int memberId) {
        return query("""
                        UPDATE event_registration
                        SET agreement_withdrawn_at = NULL
                        WHERE event_id = :event_id
                          AND event_date = :event_date
                          AND member_id = :member_id
                          AND agreement_withdrawn_at IS NOT NULL;""")
                .single(call().bind("event_id", eventId)
                        .bind("event_date", eventDate)
                        .bind("member_id", memberId))
                .update()
                .changed();
    }

    /**
     * Deletes a registration by ID.
     *
     * @param id the registration ID
     * @return true if a row was deleted
     */
    public boolean delete(int id) {
        return SqlSupport.deleteById("event_registration", id);
    }

    /**
     * A member's registration for one date of an appointment.
     *
     * @param eventId   the appointment
     * @param memberId  the member
     * @param eventDate the date
     * @return the registration, or empty where there is none
     */
    public Optional<EventRegistration> findOne(int eventId, int memberId, LocalDate eventDate) {
        return query("""
                        SELECT %s FROM event_registration
                        WHERE event_id = :event_id AND member_id = :member_id AND event_date = :event_date;""", COLUMNS)
                .single(call().bind("event_id", eventId)
                        .bind("member_id", memberId)
                        .bind("event_date", eventDate))
                .map(EventRegistration.map())
                .first();
    }

    /**
     * Makes a place a question of the appointment holds the member's own, keeping its status: they
     * signed up for it themselves, so the question letting go of them no longer takes it away.
     *
     * @param id the registration
     * @return whether a place held by a question was taken over
     */
    public boolean takeOverFromField(int id) {
        return query("UPDATE event_registration SET from_field = FALSE WHERE id = :id AND from_field;")
                .single(call().bind("id", id))
                .update()
                .changed();
    }

    /**
     * Finds a registration by its ID.
     *
     * @param id the registration ID
     * @return the registration, if found
     */
    public Optional<EventRegistration> findById(int id) {
        return SqlSupport.findById("event_registration", COLUMNS, id, EventRegistration.map());
    }

    /**
     * Counts the accepted registrations on one date of an event, the members of partner stations
     * included, since a visitor with a confirmed place is coming as much as anybody.
     *
     * @param eventId   the event ID
     * @param eventDate the date
     * @return the count of accepted registrations on that date
     */
    public int countAccepted(int eventId, LocalDate eventDate) {
        return SqlSupport.count("""
                SELECT
                    (SELECT count(*)
                     FROM event_registration
                     WHERE event_id = :id
                       AND event_date = :event_date
                       AND status = 'ACCEPTED')
                    + (SELECT count(*)
                       FROM event_federation_registration
                       WHERE event_id = :id
                         AND event_date = :event_date
                         AND status = 'ACCEPTED') AS cnt;""", call().bind("id", eventId).bind("event_date", eventDate));
    }

    /**
     * Finds the members holding a place, pending or accepted, on any date of an event from one day on.
     *
     * @param eventId the event ID
     * @param from    the first date that counts
     * @return the member IDs, each once
     */
    public List<Integer> findRegisteredMemberIdsFrom(int eventId, LocalDate from) {
        return query("""
                SELECT DISTINCT member_id
                FROM event_registration
                WHERE event_id = :id
                  AND event_date >= :from
                  AND status IN ('PENDING', 'ACCEPTED');""")
                .single(call().bind("id", eventId).bind("from", from))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * Finds the members holding a place, pending or accepted, on any of these dates of an event.
     *
     * @param eventId the event ID
     * @param dates   the dates the places are held for
     * @return the member IDs, each once, in the order of their first place
     */
    public List<Integer> findRegisteredMemberIdsOn(int eventId, Collection<LocalDate> dates) {
        if (dates.isEmpty()) return List.of();
        return query("""
                SELECT member_id
                FROM event_registration
                WHERE event_id = :id
                  AND event_date = ANY(:dates)
                  AND status IN ('PENDING', 'ACCEPTED')
                GROUP BY member_id
                ORDER BY min(event_date), member_id;""")
                .single(call().bind("id", eventId).bind("dates", List.copyOf(dates), PostgreSqlTypes.DATE))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * Finds the members with a standing sign-up, holding a place or waiting on the waiting list, on any
     * date of an event from one day on. They are the ones to notify when the event changes or is called
     * off, since whoever waits may still move up.
     *
     * @param eventId the event ID
     * @param from    the first date that counts
     * @return the member IDs, each once
     */
    public List<Integer> findConcernedMemberIdsFrom(int eventId, LocalDate from) {
        return query("""
                SELECT DISTINCT member_id
                FROM event_registration
                WHERE event_id = :id
                  AND event_date >= :from
                  AND status IN ('PENDING', 'ACCEPTED', 'QUEUED');""")
                .single(call().bind("id", eventId).bind("from", from))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * Finds the members with a standing sign-up, holding a place or waiting on the waiting list, on one
     * date of an event.
     *
     * @param eventId   the event ID
     * @param eventDate the date
     * @return the member IDs, each once
     */
    public List<Integer> findConcernedMemberIds(int eventId, LocalDate eventDate) {
        return query("""
                SELECT DISTINCT member_id
                FROM event_registration
                WHERE event_id = :id
                  AND event_date = :event_date
                  AND status IN ('PENDING', 'ACCEPTED', 'QUEUED');""")
                .single(call().bind("id", eventId).bind("event_date", eventDate))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * Every date from one day on each member holds or waits for a place on.
     *
     * @param eventId the event ID
     * @param from    the first date looked at
     * @return the held dates per member, earliest first, in the order of each member's first date
     */
    public Map<Integer, List<LocalDate>> findHeldDatesFrom(int eventId, LocalDate from) {
        var dates = new LinkedHashMap<Integer, List<LocalDate>>();
        query("""
                SELECT member_id, event_date
                FROM event_registration
                WHERE event_id = :id
                  AND event_date >= :from
                  AND status IN ('PENDING', 'ACCEPTED', 'QUEUED')
                ORDER BY event_date, member_id;""")
                .single(call().bind("id", eventId).bind("from", from))
                .map(row -> Map.entry(row.getInt("member_id"), row.getObject("event_date", LocalDate.class)))
                .all()
                .forEach(entry -> dates.computeIfAbsent(entry.getKey(), member -> new ArrayList<>())
                        .add(entry.getValue()));
        return dates;
    }

    /**
     * The first date from one day on each member holds or waits for a place on.
     *
     * @param eventId the event ID
     * @param from    the first date looked at
     * @return the first held date per member, in the order of those dates
     */
    public Map<Integer, LocalDate> findFirstHeldDatesFrom(int eventId, LocalDate from) {
        var dates = new LinkedHashMap<Integer, LocalDate>();
        query("""
                SELECT member_id, min(event_date) AS first_date
                FROM event_registration
                WHERE event_id = :id
                  AND event_date >= :from
                  AND status IN ('PENDING', 'ACCEPTED', 'QUEUED')
                GROUP BY member_id
                ORDER BY first_date, member_id;""")
                .single(call().bind("id", eventId).bind("from", from))
                .map(row -> Map.entry(row.getInt("member_id"), row.getObject("first_date", LocalDate.class)))
                .all()
                .forEach(entry -> dates.put(entry.getKey(), entry.getValue()));
        return dates;
    }

    /**
     * Finds the members holding a place, pending or accepted, on one date of an event.
     *
     * @param eventId   the event ID
     * @param eventDate the date the place is held for
     * @return the member IDs, each once
     */
    public List<Integer> findRegisteredMemberIds(int eventId, LocalDate eventDate) {
        return query("""
                SELECT DISTINCT member_id
                FROM event_registration
                WHERE event_id = :id
                  AND event_date = :event_date
                  AND status IN ('PENDING', 'ACCEPTED');""")
                .single(call().bind("id", eventId).bind("event_date", eventDate))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * The members of a station who have said nothing about an event.
     *
     * <p>Saying nothing means having no answer on record. A decline, a place given up and being turned
     * down all show where the member stands, so none of them is asked again. A refusal taken back leaves
     * no answer, and a place the system withdrew because its date went away is no answer of the
     * member's, so both are asked again.
     *
     * <p>Meant for appointments that have to be signed up for: on one that expects everybody, a
     * withdrawal is a refusal taken back.
     *
     * <p>Eligibility is not decided here. It depends on the reader's rights as well as the event's
     * restrictions, so the caller filters what this returns.
     *
     * @param eventId   the event
     * @param stationId the station whose members are candidates
     * @param date      the date the answer is owed for
     * @return the member ids still owing an answer
     */
    public List<Integer> findUnansweredMemberIds(int eventId, int stationId, LocalDate date) {
        return query("""
                SELECT sm.id AS member_id
                FROM station_member sm
                WHERE sm.station_id = :station_id
                  AND sm.former = FALSE
                  AND NOT EXISTS (SELECT 1
                                  FROM event_registration er
                                  WHERE er.event_id = :event_id
                                    AND er.member_id = sm.id
                                    AND er.event_date = :date
                                    AND %s);""", GIVEN_ANSWER)
                .single(call().bind("event_id", eventId)
                        .bind("station_id", stationId)
                        .bind("date", date))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * The stations of the given members who still belong to one, for the list of answers they owe.
     *
     * @param memberIds the reader and everyone they answer for
     * @return each current member's station, by member
     */
    public Map<Integer, Integer> findCurrentStationsOf(List<Integer> memberIds) {
        if (memberIds.isEmpty()) return Map.of();
        var stations = new HashMap<Integer, Integer>();
        query("""
                SELECT id, station_id
                FROM station_member
                WHERE id = ANY (:member_ids)
                  AND former = FALSE;""")
                .single(call().bind("member_ids", memberIds, PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("id"), row.getInt("station_id")))
                .all()
                .forEach(entry -> stations.put(entry.getKey(), entry.getValue()));
        return stations;
    }

    /**
     * The dates from a day on that the given members have answered, declining included: the answers
     * that leave nothing owed.
     *
     * @param memberIds the reader and everyone they answer for
     * @param from      the first date asked about
     * @return one entry per appointment, member and date answered
     */
    public Set<AnsweredDate> findAnsweredDates(List<Integer> memberIds, LocalDate from) {
        if (memberIds.isEmpty()) return Set.of();
        return new HashSet<>(query("""
                SELECT er.event_id, er.member_id, er.event_date
                FROM event_registration er
                WHERE er.member_id = ANY (:member_ids)
                  AND er.event_date >= :from
                  AND %s;""", GIVEN_ANSWER)
                .single(call().bind("member_ids", memberIds, PostgreSqlTypes.INTEGER)
                        .bind("from", from))
                .map(row -> new AnsweredDate(
                        row.getInt("event_id"), row.getInt("member_id"), row.getObject("event_date", LocalDate.class)))
                .all());
    }

    /**
     * A date of an appointment a member has answered.
     *
     * @param eventId  the appointment
     * @param memberId the member
     * @param date     the date
     */
    public record AnsweredDate(int eventId, int memberId, LocalDate date) {}

    /**
     * Counts the sign-ups waiting for a decision across a station's appointments and event groups.
     * An event group sign-up counts once, however many parts it chose, the way it is decided; one of a
     * cancelled event group waits for nothing and is not counted.
     *
     * @param stationId the station ID
     * @return the number of sign-ups waiting for a decision
     */
    public int countPendingByStation(int stationId) {
        return SqlSupport.count("""
                SELECT (SELECT count(*)
                        FROM event_registration er
                            JOIN station_event se ON er.event_id = se.id
                        WHERE se.station_id = :station_id
                          AND er.status = 'PENDING'
                          AND se.event_group_set_id IS NULL)
                     + (SELECT count(*)
                        FROM event_group_registration r
                            JOIN event_group g ON g.id = r.event_group_id
                        WHERE g.station_id = :station_id AND NOT g.cancelled AND r.status = 'PENDING')
                     + (SELECT count(*)
                        FROM event_group_partner_registration p
                            JOIN event_group g ON g.id = p.event_group_id
                        WHERE g.station_id = :station_id AND NOT g.cancelled AND p.status = 'PENDING') AS cnt;""", call().bind("station_id", stationId));
    }

    /**
     * Counts the sign-ups waiting for a decision across the appointments and event groups of a station filed
     * under some categories, counted as {@link #countPendingByStation} counts them.
     *
     * @param stationId   the station ID
     * @param categoryIds the categories
     * @return the number of sign-ups waiting for a decision
     */
    public int countPendingByStationInCategories(int stationId, Collection<Integer> categoryIds) {
        if (categoryIds.isEmpty()) return 0;
        return SqlSupport.count(
                """
                SELECT (SELECT count(*)
                        FROM event_registration er
                            JOIN station_event se ON er.event_id = se.id
                        WHERE se.station_id = :station_id
                          AND er.status = 'PENDING'
                          AND se.event_group_set_id IS NULL
                          AND se.category_id = ANY(:category_ids))
                     + (SELECT count(*)
                        FROM event_group_registration r
                            JOIN event_group g ON g.id = r.event_group_id
                        WHERE g.station_id = :station_id AND NOT g.cancelled AND r.status = 'PENDING'
                          AND g.category_id = ANY(:category_ids))
                     + (SELECT count(*)
                        FROM event_group_partner_registration p
                            JOIN event_group g ON g.id = p.event_group_id
                        WHERE g.station_id = :station_id AND NOT g.cancelled AND p.status = 'PENDING'
                          AND g.category_id = ANY(:category_ids)) AS cnt;""",
                call().bind("station_id", stationId)
                        .bind("category_ids", List.copyOf(categoryIds), PostgreSqlTypes.INTEGER));
    }

    /**
     * The registrations an appointment holds because a question of it names the member, on the
     * given dates.
     *
     * @param eventId the appointment
     * @param dates   the dates being reconciled, empty for none
     * @return the rows written by a question, in no particular order
     */
    /** The dates of an appointment that already carry a place given by one of its questions. */
    public List<LocalDate> findFromFieldDates(int eventId) {
        return query("""
                SELECT DISTINCT event_date
                FROM event_registration
                WHERE event_id = :event_id AND from_field;""")
                .single(call().bind("event_id", eventId))
                .map(row -> row.getObject("event_date", LocalDate.class))
                .all();
    }

    public List<EventRegistration> findFromFieldOn(int eventId, Collection<LocalDate> dates) {
        if (dates.isEmpty()) return List.of();
        return query("""
                SELECT %s
                FROM event_registration
                WHERE event_id = :event_id
                  AND from_field
                  AND event_date = ANY(:dates);""", COLUMNS)
                .single(call().bind("event_id", eventId).bind("dates", List.copyOf(dates), PostgreSqlTypes.DATE))
                .map(EventRegistration.map())
                .all();
    }

    /**
     * Gives everyone named by a question their confirmed place.
     *
     * <p>A place somebody already holds is left exactly as it is, which is what the condition on the
     * update enforces: a confirmed registration made by the member themselves stays theirs, so taking
     * them out of the question later cannot take away something they did not get from it. Everything
     * else, pending or refused, is overwritten, because being named means they are taking part.
     *
     * <p>A name that no longer belongs to anybody in the station is passed over rather than refused.
     * An answer keeps the ids it was written with, so a question can still name somebody who has
     * since left, and a whole appointment failing to save over one departed member would be worse
     * than a list one name shorter.
     *
     * @param eventId   the appointment
     * @param memberIds the members named, read in step with the dates
     * @param dates     the date each of those names falls on
     * @return how many rows were written
     */
    public int confirmFromField(int eventId, List<Integer> memberIds, List<LocalDate> dates) {
        if (memberIds.isEmpty()) return 0;
        return query("""
                INSERT INTO event_registration(event_id, member_id, event_date, status, from_field)
                SELECT se.id, named.member_id, named.event_date, 'ACCEPTED', TRUE
                FROM UNNEST(:member_ids::INTEGER[], :dates::DATE[]) AS named(member_id, event_date)
                JOIN station_event se ON se.id = :event_id
                JOIN station_member sm ON sm.id = named.member_id AND sm.station_id = se.station_id
                ON CONFLICT (event_id, member_id, event_date)
                    DO UPDATE
                    SET status            = 'ACCEPTED',
                        from_field        = TRUE,
                        previous_status   = event_registration.status,
                        status_changed_at = now()
                    WHERE event_registration.status <> 'ACCEPTED';""")
                .single(call().bind("event_id", eventId)
                        .bind("member_ids", memberIds, PostgreSqlTypes.INTEGER)
                        .bind("dates", dates, PostgreSqlTypes.DATE))
                .insert()
                .rows();
    }

    /**
     * Records that a place held through a question has been given up, for an appointment that has to
     * be signed up for.
     *
     * <p>The row stays and shows it. Somebody taking their own name out of a question of an
     * appointment they had to sign up for has given up a place, and whoever runs it has to see that
     * they did rather than find the list one shorter with nothing to show who is missing.
     */
    public int withdrawFromField(int eventId, List<Integer> memberIds, List<LocalDate> dates) {
        if (memberIds.isEmpty()) return 0;
        return query("""
                UPDATE event_registration er
                SET status            = 'WITHDRAWN',
                    previous_status   = er.status,
                    status_changed_at = now(),
                    from_field        = FALSE
                FROM UNNEST(:member_ids::INTEGER[], :dates::DATE[]) AS gone(member_id, event_date)
                WHERE er.event_id = :event_id
                  AND er.from_field
                  AND er.member_id = gone.member_id
                  AND er.event_date = gone.event_date;""")
                .single(call().bind("event_id", eventId)
                        .bind("member_ids", memberIds, PostgreSqlTypes.INTEGER)
                        .bind("dates", dates, PostgreSqlTypes.DATE))
                .update()
                .rows();
    }

    /**
     * Removes the places a question gave on an appointment that nobody has to sign up for. Nothing
     * was given up there, so nothing is worth recording.
     */
    public int deleteFromField(int eventId, List<Integer> memberIds, List<LocalDate> dates) {
        if (memberIds.isEmpty()) return 0;
        return query("""
                DELETE FROM event_registration er
                USING UNNEST(:member_ids::INTEGER[], :dates::DATE[]) AS gone(member_id, event_date)
                WHERE er.event_id = :event_id
                  AND er.from_field
                  AND er.member_id = gone.member_id
                  AND er.event_date = gone.event_date;""")
                .single(call().bind("event_id", eventId)
                        .bind("member_ids", memberIds, PostgreSqlTypes.INTEGER)
                        .bind("dates", dates, PostgreSqlTypes.DATE))
                .delete()
                .rows();
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.repository;

import de.chojo.sadu.mapper.wrapper.Row;
import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.events.entity.EventGroup;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.EventGroupPart;
import dev.chojo.ember.feature.events.entity.EventGroupPartSummary;
import dev.chojo.ember.feature.events.entity.EventGroupSet;
import dev.chojo.ember.feature.events.entity.EventGroupTally;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Event groups, their sets and which appointments are their parts.
 *
 * <p>A part is an ordinary appointment that names its set, so whatever reads appointments keeps
 * working; the event group only adds the grouping on top.
 */
@Singleton
public class EventGroupRepository {
    private static final String TALLY_SQL = """
            SELECT g.id,
                   (SELECT count(*)
                    FROM station_event e
                             JOIN event_group_set s ON s.id = e.event_group_set_id
                    WHERE s.event_group_id = g.id) AS part_count,
                   (SELECT count(*)
                    FROM event_group_registration r
                    WHERE r.event_group_id = g.id AND r.status = 'ACCEPTED')
                       + (SELECT count(*)
                          FROM event_group_partner_registration p
                          WHERE p.event_group_id = g.id AND p.status = 'ACCEPTED') AS holding,
                   (SELECT count(*) FROM event_group_queue q WHERE q.event_group_id = g.id) AS queued,
                   (SELECT count(*)
                    FROM event_group_registration r
                    WHERE r.event_group_id = g.id AND r.status = 'PENDING')
                       + (SELECT count(*)
                          FROM event_group_partner_registration p
                          WHERE p.event_group_id = g.id AND p.status = 'PENDING') AS pending,
                   (SELECT min(e.start_time)
                    FROM station_event e
                             JOIN event_group_set s ON s.id = e.event_group_set_id
                    WHERE s.event_group_id = g.id) AS first_start,
                   (SELECT max(e.end_time)
                    FROM station_event e
                             JOIN event_group_set s ON s.id = e.event_group_set_id
                    WHERE s.event_group_id = g.id) AS last_end
            FROM event_group g
            WHERE %s;""";

    private static final String PART_COLUMNS =
            "e.id AS event_id, s.id AS set_id, s.event_group_id, e.event_group_required";

    /**
     * Creates an event group.
     *
     * @param stationId the station
     * @param details   what the event group holds
     * @return the event group
     */
    public EventGroup create(int stationId, EventGroupDetails details) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO event_group(station_id, name, description, registration_limit, %s, requires_confirmation, color, min_registrations, threshold_days, part_registration_limit, queue_order)
                VALUES (:station_id, :name, :description, :registration_limit, %s, :requires_confirmation, :color, :min_registrations, :threshold_days, :part_registration_limit, :queue_order)
                RETURNING %s;""".formatted(RegistrationDeadlineSql.COLUMNS, RegistrationDeadlineSql.VALUES, "%s"),
                RegistrationDeadlineSql.bind(call(), details.registrationDeadline())
                        .bind("station_id", stationId)
                        .bind("name", details.name())
                        .bind("description", details.description())
                        .bind("registration_limit", details.registrationLimit())
                        .bind("requires_confirmation", details.requiresConfirmation())
                        .bind("color", details.color())
                        .bind("min_registrations", details.minRegistrations())
                        .bind("threshold_days", details.thresholdDays())
                        .bind("part_registration_limit", details.partRegistrationLimit())
                        .bind("queue_order", details.order()),
                EventGroup.map(),
                EventGroup.COLUMNS);
    }

    /**
     * Replaces what an event group holds besides its sets, parts and audiences. A changed deadline needs
     * no re-arming: the notices remember the instant they were about.
     *
     * @param id      the event group
     * @param details what it holds now
     * @return true where the event group exists
     */
    public boolean update(int id, EventGroupDetails details) {
        return query("""
                UPDATE event_group
                SET name                  = :name,
                    description           = :description,
                    registration_limit    = :registration_limit,
                    %s,
                    requires_confirmation = :requires_confirmation,
                    color                 = :color,
                    min_registrations     = :min_registrations,
                    threshold_days        = :threshold_days,
                    part_registration_limit = :part_registration_limit,
                    queue_order           = :queue_order
                WHERE id = :id;""", RegistrationDeadlineSql.SET)
                .single(RegistrationDeadlineSql.bind(call(), details.registrationDeadline())
                        .bind("id", id)
                        .bind("name", details.name())
                        .bind("description", details.description())
                        .bind("registration_limit", details.registrationLimit())
                        .bind("requires_confirmation", details.requiresConfirmation())
                        .bind("color", details.color())
                        .bind("min_registrations", details.minRegistrations())
                        .bind("threshold_days", details.thresholdDays())
                        .bind("part_registration_limit", details.partRegistrationLimit())
                        .bind("queue_order", details.order()))
                .update()
                .changed();
    }

    /**
     * The event groups that carry a minimum and are not called off, which the minimum check reads.
     *
     * @return those event groups
     */
    public List<EventGroup> findWithMinimum() {
        return query("""
                SELECT %s
                FROM event_group
                WHERE cancelled = FALSE
                  AND min_registrations IS NOT NULL
                  AND threshold_days IS NOT NULL;""", EventGroup.COLUMNS)
                .single(call())
                .map(EventGroup.map())
                .all();
    }

    /**
     * An event group by its id.
     *
     * @param id the event group
     * @return the event group, or empty where there is none
     */
    public Optional<EventGroup> findById(int id) {
        return SqlSupport.findById("event_group", EventGroup.COLUMNS, id, EventGroup.map());
    }

    /**
     * The event groups of a station, by name.
     *
     * @param stationId the station
     * @return its event groups
     */
    public List<EventGroup> findByStation(int stationId) {
        return query(
                        "SELECT %s FROM event_group WHERE station_id = :station_id ORDER BY lower(name), id;",
                        EventGroup.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(EventGroup.map())
                .all();
    }

    /**
     * Deletes an event group with its sets, sign-ups and audiences. Its parts have to be let go first.
     *
     * @param id the event group
     * @return true where it existed
     */
    public boolean delete(int id) {
        return SqlSupport.deleteById("event_group", id);
    }

    /**
     * The sets of an event group in their order.
     *
     * @param eventGroupId the event group
     * @return its sets
     */
    public List<EventGroupSet> findSets(int eventGroupId) {
        return query(
                        "SELECT %s FROM event_group_set WHERE event_group_id = :event_group_id ORDER BY position, id;",
                        EventGroupSet.COLUMNS)
                .single(call().bind("event_group_id", eventGroupId))
                .map(EventGroupSet.map())
                .all();
    }

    /**
     * Adds a set to an event group.
     *
     * @param eventGroupId the event group
     * @param name         its name
     * @param minimum      how many of its parts a sign-up has to choose
     * @param position     its place among the sets
     * @return the set
     */
    public EventGroupSet createSet(int eventGroupId, String name, int minimum, int position) {
        return createSet(eventGroupId, name, minimum, null, position);
    }

    /**
     * Adds a set to an event group.
     *
     * @param eventGroupId the event group
     * @param name         its name
     * @param minimum      how many of its parts a sign-up has to choose
     * @param maximum      how many of its parts a sign-up may choose at most, or null for no maximum
     * @param position     its place among the sets
     * @return the set
     */
    public EventGroupSet createSet(
            int eventGroupId, String name, int minimum, @Nullable Integer maximum, int position) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO event_group_set(event_group_id, name, minimum, maximum, position)
                VALUES (:event_group_id, :name, :minimum, :maximum, :position)
                RETURNING %s;""",
                call().bind("event_group_id", eventGroupId)
                        .bind("name", name)
                        .bind("minimum", minimum)
                        .bind("maximum", maximum)
                        .bind("position", position),
                EventGroupSet.map(),
                EventGroupSet.COLUMNS);
    }

    /**
     * Changes a set of an event group.
     *
     * @param setId    the set
     * @param name     its name
     * @param minimum  how many of its parts a sign-up has to choose
     * @param maximum  how many of its parts a sign-up may choose at most, or null for no maximum
     * @param position its place among the sets
     */
    public void updateSet(int setId, String name, int minimum, @Nullable Integer maximum, int position) {
        query("""
                        UPDATE event_group_set
                        SET name = :name, minimum = :minimum, maximum = :maximum, position = :position
                        WHERE id = :id;""")
                .single(call().bind("id", setId)
                        .bind("name", name)
                        .bind("minimum", minimum)
                        .bind("maximum", maximum)
                        .bind("position", position))
                .update();
    }

    /**
     * Removes a set that holds no parts.
     *
     * @param setId the set
     */
    public void deleteSet(int setId) {
        SqlSupport.deleteById("event_group_set", setId);
    }

    /**
     * The parts of an event group, in date order.
     *
     * @param eventGroupId the event group
     * @return its parts
     */
    public List<EventGroupPart> findParts(int eventGroupId) {
        return query("""
                SELECT %s
                FROM station_event e
                         JOIN event_group_set s ON s.id = e.event_group_set_id
                WHERE s.event_group_id = :event_group_id
                ORDER BY e.start_time, e.id;""", PART_COLUMNS)
                .single(call().bind("event_group_id", eventGroupId))
                .map(EventGroupPart.map())
                .all();
    }

    /**
     * How many parts and holding sign-ups every event group of a station has, in one read.
     *
     * @param stationId the station
     * @return the tally of each event group, by event group
     */
    public Map<Integer, EventGroupTally> findTallies(int stationId) {
        return query(TALLY_SQL, "g.station_id = :station_id")
                .single(call().bind("station_id", stationId))
                .map(row -> Map.entry(row.getInt("id"), tallyOf(row)))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * How many sign-ups of an event group, of this station and of partner stations together, are in
     * one of the given statuses.
     *
     * @param eventGroupId the event group
     * @param statuses     the statuses counted
     * @return the sign-ups in them
     */
    public int countSignUps(int eventGroupId, Collection<RegistrationStatus> statuses) {
        var names = statuses.stream().map(Enum::name).toList();
        return SqlSupport.count(
                """
                SELECT (SELECT count(*)
                        FROM event_group_registration
                        WHERE event_group_id = :event_group_id AND status = ANY(:statuses))
                     + (SELECT count(*)
                        FROM event_group_partner_registration
                        WHERE event_group_id = :event_group_id AND status = ANY(:statuses));""", call().bind("event_group_id", eventGroupId).bind("statuses", names, PostgreSqlTypes.TEXT));
    }

    /**
     * How many parts and holding sign-ups one event group has.
     *
     * @param eventGroupId the event group
     * @return its tally, none where there is no such event group
     */
    public EventGroupTally findTally(int eventGroupId) {
        return query(TALLY_SQL, "g.id = :event_group_id")
                .single(call().bind("event_group_id", eventGroupId))
                .map(EventGroupRepository::tallyOf)
                .first()
                .orElse(EventGroupTally.NONE);
    }

    private static EventGroupTally tallyOf(Row row) throws SQLException {
        return new EventGroupTally(
                row.getInt("part_count"),
                row.getInt("holding"),
                row.getInt("queued"),
                row.getInt("pending"),
                row.get("first_start", INSTANT_TIMESTAMP),
                row.get("last_end", INSTANT_TIMESTAMP));
    }

    /**
     * What every part of a station's event groups shows about its event group in a list, by appointment.
     *
     * @param stationId the station
     * @return the event group of each part, numbered in date order within its event group
     */
    public Map<Integer, EventGroupPartSummary> findPartSummaries(int stationId) {
        return query("""
                SELECT e.id AS event_id,
                       c.id AS event_group_id,
                       c.name AS group_name,
                       c.color AS group_color,
                       s.id AS set_id,
                       s.name AS set_name,
                       row_number() OVER (PARTITION BY c.id ORDER BY e.start_time, e.id) AS number,
                       count(*) OVER (PARTITION BY c.id) AS part_count,
                       min(e.start_time) OVER (PARTITION BY c.id) AS first_start,
                       max(e.end_time) OVER (PARTITION BY c.id) AS last_end
                FROM station_event e
                         JOIN event_group_set s ON s.id = e.event_group_set_id
                         JOIN event_group c ON c.id = s.event_group_id
                WHERE c.station_id = :station_id;""")
                .single(call().bind("station_id", stationId))
                .map(row -> Map.entry(
                        row.getInt("event_id"),
                        new EventGroupPartSummary(
                                row.getInt("event_group_id"),
                                row.getString("group_name"),
                                row.getInt("set_id"),
                                row.getString("set_name"),
                                row.getInt("number"),
                                row.getInt("part_count"),
                                row.getString("group_color"),
                                row.get("first_start", INSTANT_TIMESTAMP),
                                row.get("last_end", INSTANT_TIMESTAMP))))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * The event group an appointment is a part of.
     *
     * @param eventId the appointment
     * @return the part, or empty for an appointment of its own
     */
    public Optional<EventGroupPart> findPart(int eventId) {
        return query("""
                SELECT %s
                FROM station_event e
                         JOIN event_group_set s ON s.id = e.event_group_set_id
                WHERE e.id = :event_id;""", PART_COLUMNS)
                .single(call().bind("event_id", eventId))
                .map(EventGroupPart.map())
                .first();
    }

    /**
     * Locks an event group for the rest of the running transaction, so changes to its sets and parts
     * happen one after another.
     *
     * @param eventGroupId the event group
     */
    public void lockEventGroup(int eventGroupId) {
        SqlSupport.exists("SELECT 1 FROM event_group WHERE id = :id FOR UPDATE;", call().bind("id", eventGroupId));
    }

    /**
     * Puts an appointment that is a part of no event group into a set.
     *
     * @param eventId the appointment
     * @param setId   the set
     * @return false where the appointment already is a part of an event group
     */
    public boolean claimPart(int eventId, int setId) {
        return query("""
                UPDATE station_event
                SET event_group_set_id = :set_id,
                    updated_at    = now()
                WHERE id = :event_id
                  AND event_group_set_id IS NULL;""")
                .single(call().bind("event_id", eventId).bind("set_id", setId))
                .update()
                .changed();
    }

    /**
     * Whether an appointment is shared with partner stations on its own: shared, given places for
     * partners, or holding partner sign-ups that still stand.
     *
     * @param eventId the appointment
     * @return true where partners take part in it
     */
    public boolean isSharedWithPartners(int eventId) {
        return SqlSupport.exists("""
                SELECT 1 FROM event_federation_share WHERE event_id = :event_id
                UNION ALL
                SELECT 1 FROM event_partner_places WHERE event_id = :event_id
                UNION ALL
                SELECT 1 FROM event_federation_registration
                WHERE event_id = :event_id AND status IN ('PENDING', 'ACCEPTED', 'QUEUED')
                LIMIT 1;""", call().bind("event_id", eventId));
    }

    /**
     * Puts an appointment into a set, or takes it out of its event group.
     *
     * @param eventId the appointment
     * @param setId   the set, or null to make it an appointment of its own again
     */
    public void setPartSet(int eventId, @Nullable Integer setId) {
        if (setId == null) {
            query("""
                    UPDATE station_event
                    SET event_group_set_id   = NULL,
                        event_group_required = FALSE,
                        updated_at           = now()
                    WHERE id = :event_id;""").single(call().bind("event_id", eventId)).update();
            return;
        }
        query("UPDATE station_event SET event_group_set_id = :set_id, updated_at = now() WHERE id = :event_id;")
                .single(call().bind("event_id", eventId).bind("set_id", setId))
                .update();
    }

    /**
     * Marks a part as required by its set, or takes the mark off.
     *
     * @param eventId  the part
     * @param required whether every sign-up has to hold it
     */
    public void setPartRequired(int eventId, boolean required) {
        query("""
                UPDATE station_event
                SET event_group_required = :required,
                    updated_at           = now()
                WHERE id = :event_id
                  AND event_group_set_id IS NOT NULL;""")
                .single(call().bind("event_id", eventId).bind("required", required))
                .update();
    }

    /**
     * Raises a set's minimum to a number of parts where it asks for fewer, and its maximum with it where
     * that would fall below.
     *
     * @param setId   the set
     * @param minimum the least it may ask for
     * @return whether the minimum was raised
     */
    public boolean raiseMinimum(int setId, int minimum) {
        return query("""
                        UPDATE event_group_set
                        SET minimum = :minimum,
                            maximum = CASE WHEN maximum < :minimum THEN :minimum ELSE maximum END
                        WHERE id = :set_id AND minimum < :minimum;""")
                .single(call().bind("set_id", setId).bind("minimum", minimum))
                .update()
                .changed();
    }

    /**
     * Raises a set's maximum to a number of parts where it allows fewer. A set without a maximum keeps
     * none.
     *
     * @param setId   the set
     * @param maximum the least it may allow
     */
    public void raiseMaximum(int setId, int maximum) {
        query("UPDATE event_group_set SET maximum = :maximum WHERE id = :set_id AND maximum < :maximum;")
                .single(call().bind("set_id", setId).bind("maximum", maximum))
                .update();
    }

    /**
     * Unties the registrations of an appointment from the event group sign-ups they were chosen with, so
     * the appointment's sign-ups stand on their own once it is no part of an event group. A registration
     * that only waited with its event group sign-up ends: the appointment has no waiting list of its own
     * that it stood on, and its sign-up keeps waiting for the parts still in the event group. It ends the
     * way a date that went away ends a registration, as no answer of the member's.
     *
     * @param eventId the appointment
     */
    public void untieRegistrations(int eventId) {
        query("""
                UPDATE event_registration
                SET status            = CASE WHEN status = 'QUEUED' THEN 'WITHDRAWN' ELSE status END,
                    previous_status   = CASE WHEN status = 'QUEUED' THEN NULL ELSE previous_status END,
                    status_changed_at = CASE WHEN status = 'QUEUED' THEN now() ELSE status_changed_at END,
                    group_registration_id = NULL
                WHERE event_id = :event_id;""").single(call().bind("event_id", eventId)).update();
        query("""
                UPDATE event_federation_registration
                SET status            = CASE WHEN status = 'QUEUED' THEN 'WITHDRAWN' ELSE status END,
                    status_changed_at = CASE WHEN status = 'QUEUED' THEN now() ELSE status_changed_at END,
                    group_partner_registration_id = NULL
                WHERE event_id = :event_id;""").single(call().bind("event_id", eventId)).update();
    }

    /**
     * Who was marked present on the attendance sheets of an event group's parts, by member.
     *
     * @param eventGroupId the event group
     * @return the parts each member was present at
     */
    public Map<Integer, Set<Integer>> findPresent(int eventGroupId) {
        var present = new HashMap<Integer, Set<Integer>>();
        query("""
                SELECT DISTINCT s.event_id, e.member_id
                FROM attendance_session s
                    JOIN attendance_entry e ON e.session_id = s.id
                    JOIN station_event se ON se.id = s.event_id
                    JOIN event_group_set cs ON cs.id = se.event_group_set_id
                WHERE cs.event_group_id = :event_group_id
                  AND e.status = 'PRESENT';""")
                .single(call().bind("event_group_id", eventGroupId))
                .map(row -> new int[] {row.getInt("member_id"), row.getInt("event_id")})
                .all()
                .forEach(pair -> present.computeIfAbsent(pair[0], member -> new HashSet<>())
                        .add(pair[1]));
        return present;
    }

    /**
     * Gives a part the partner share of its event group, where the event group is shared, with the partners
     * and federation groups it targets.
     *
     * @param eventGroupId the event group
     * @param eventId      the part
     */
    public void handDownShare(int eventGroupId, int eventId) {
        query("""
                INSERT INTO event_federation_share(event_id, scope)
                SELECT :event_id, scope FROM event_group_share WHERE event_group_id = :event_group_id
                ON CONFLICT (event_id) DO UPDATE SET scope = EXCLUDED.scope;""")
                .single(call().bind("event_id", eventId).bind("event_group_id", eventGroupId))
                .insert();
        query("""
                INSERT INTO event_federation_share_target(share_id, partner_id)
                SELECT efs.id, t.partner_id
                FROM event_federation_share efs
                    JOIN event_group_share_target t ON t.event_group_id = :event_group_id
                WHERE efs.event_id = :event_id
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("event_id", eventId).bind("event_group_id", eventGroupId))
                .insert();
        query("""
                INSERT INTO event_federation_share_target_group(share_id, group_id)
                SELECT efs.id, t.group_id
                FROM event_federation_share efs
                    JOIN event_group_share_target_group t ON t.event_group_id = :event_group_id
                WHERE efs.event_id = :event_id
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("event_id", eventId).bind("event_group_id", eventGroupId))
                .insert();
    }

    /**
     * Makes every part of an event group an appointment of its own again, each keeping the event
     * group's close as its fixed deadline.
     *
     * @param eventGroupId the event group
     */
    public void releaseParts(int eventGroupId) {
        query("""
                UPDATE station_event
                SET event_group_set_id                   = NULL,
                    event_group_required                 = FALSE,
                    registration_deadline                = c.closes_at,
                    registration_deadline_kind           = CASE WHEN c.closes_at IS NULL THEN 'NONE' ELSE 'FIXED' END,
                    registration_deadline_offset_minutes = NULL,
                    registration_deadline_anchor         = NULL,
                    updated_at                           = now()
                FROM (SELECT event_group_closes_at(:event_group_id) AS closes_at) c
                WHERE event_group_set_id IN (SELECT id FROM event_group_set WHERE event_group_id = :event_group_id);""").single(call().bind("event_group_id", eventGroupId)).update();
    }

    /**
     * Lowers a set's minimum by one after it lost a part that it asked for every one of, so it asks for
     * all it still holds. A set still filling up, asking for more than it held already, keeps its
     * minimum, and so does a set left without parts.
     *
     * @param setId the set
     * @return whether the minimum was lowered
     */
    public boolean capMinimum(int setId) {
        return query("""
                UPDATE event_group_set s
                SET minimum = c.parts
                FROM (SELECT count(*) AS parts FROM station_event WHERE event_group_set_id = :set_id) c
                WHERE s.id = :set_id
                  AND c.parts > 0
                  AND s.minimum = c.parts + 1;""").single(call().bind("set_id", setId)).update().changed();
    }

    /**
     * How many parts a set holds.
     *
     * @param setId the set
     * @return its parts
     */
    public int countPartsInSet(int setId) {
        return SqlSupport.count(
                "SELECT count(*) AS count FROM station_event WHERE event_group_set_id = :set_id;",
                call().bind("set_id", setId));
    }

    /**
     * Gives every part of an event group the sign-up of the event group: parts take sign-ups, confirm them as
     * the event group does, and carry neither a deadline nor a minimum of their own. A part's deadline is
     * the event group's close, read when the part is read. A part's own participant
     * limit stays: it is the part's places, set on the part, which an event group saved again must not take
     * away.
     *
     * @param eventGroupId         the event group
     * @param requiresConfirmation whether the event group confirms sign-ups
     */
    public void alignParts(int eventGroupId, boolean requiresConfirmation) {
        query("""
                UPDATE station_event
                SET requires_registration   = TRUE,
                    requires_confirmation   = :requires_confirmation,
                    %s,
                    min_registrations       = NULL,
                    threshold_days          = NULL,
                    updated_at              = now()
                WHERE event_group_set_id IN (SELECT id FROM event_group_set WHERE event_group_id = :event_group_id);""", RegistrationDeadlineSql.SET)
                .single(RegistrationDeadlineSql.bind(call(), RegistrationDeadline.none())
                        .bind("event_group_id", eventGroupId)
                        .bind("requires_confirmation", requiresConfirmation))
                .update();
    }

    /**
     * Writes the participant limit a part takes from its event group into the part itself, so it keeps
     * its places once it leaves the event group.
     *
     * @param eventId the part leaving
     */
    public void keepLimit(int eventId) {
        query("UPDATE station_event SET registration_limit = %s WHERE id = :id;"
                        .formatted(EventGroupInheritance.registrationLimit("station_event")))
                .single(call().bind("id", eventId))
                .update();
    }

    /**
     * Writes the instant its event group closes into a part as its own fixed deadline, or no deadline
     * where the event group has none, so the part keeps the close it had once it leaves the event group.
     * Run before the part leaves, while the close still counts it.
     *
     * @param eventId the part leaving
     */
    public void keepDeadline(int eventId) {
        query("""
                UPDATE station_event
                SET registration_deadline                = c.closes_at,
                    registration_deadline_kind           = CASE WHEN c.closes_at IS NULL THEN 'NONE' ELSE 'FIXED' END,
                    registration_deadline_offset_minutes = NULL,
                    registration_deadline_anchor         = NULL
                FROM (SELECT %s AS closes_at FROM station_event WHERE id = :id) c
                WHERE station_event.id = :id;""".formatted(EventGroupInheritance.groupClosesAt("station_event")))
                .single(call().bind("id", eventId))
                .update();
    }

    /**
     * Drops the participant limit an appointment had of its own before it joined an event group, so it
     * takes the places per part of its event group until somebody gives it places of its own.
     *
     * @param eventId the appointment joining
     */
    public void clearOwnLimit(int eventId) {
        query("UPDATE station_event SET registration_limit = NULL WHERE id = :id;")
                .single(call().bind("id", eventId))
                .update();
    }

    /**
     * Whether an appointment holds sign-ups of its own that still stand: waiting for a decision,
     * accepted or on the waiting list, and not placed by an appointment field.
     *
     * @param eventId the appointment
     * @return true where somebody is signed up for it
     */
    public boolean hasOpenSignUps(int eventId) {
        return SqlSupport.exists("""
                SELECT 1
                FROM event_registration
                WHERE event_id = :event_id
                  AND status IN ('PENDING', 'ACCEPTED', 'QUEUED')
                  AND NOT from_field
                LIMIT 1;""", call().bind("event_id", eventId));
    }

    /**
     * Calls an event group off.
     *
     * @param eventGroupId the event group
     * @param reason       why, or null
     * @return false where it was called off already
     */
    public boolean cancel(int eventGroupId, @Nullable String reason) {
        return query("""
                UPDATE event_group
                SET cancelled     = TRUE,
                    cancelled_at  = now(),
                    cancel_reason = :reason
                WHERE id = :id
                  AND NOT cancelled;""")
                .single(call().bind("id", eventGroupId).bind("reason", reason))
                .update()
                .changed();
    }

    /**
     * Event groups whose sign-ups closed while some still wait for a decision, and whose managers were not
     * notified of the close as it stands: a notice about an earlier close does not count once the close
     * moved.
     *
     * @return those event groups
     */
    public List<ExpiredEventGroupDeadline> findExpiredDeadlines() {
        return query("""
                SELECT c.id AS event_group_id, c.station_id, c.name, x.closes_at, count(r.id) AS pending_count
                FROM event_group c
                         JOIN event_group_registration r ON r.event_group_id = c.id AND r.status = 'PENDING'
                         CROSS JOIN LATERAL (SELECT event_group_closes_at(c.id) AS closes_at) x
                WHERE x.closes_at <= now()
                  AND c.deadline_notified_for IS DISTINCT FROM x.closes_at
                  AND NOT c.cancelled
                GROUP BY c.id, c.station_id, c.name, x.closes_at;""")
                .single(call())
                .map(row -> new ExpiredEventGroupDeadline(
                        row.getInt("event_group_id"),
                        row.getInt("station_id"),
                        row.getString("name"),
                        row.get("closes_at", INSTANT_TIMESTAMP),
                        row.getInt("pending_count")))
                .all();
    }

    /**
     * The event groups of a station members can still answer before a deadline: not called off, a
     * deadline still ahead, and a part still to come.
     *
     * @param stationId the station
     * @return those event groups, soonest deadline first
     */
    public List<EventGroup> findOpenWithDeadline(int stationId) {
        return query("""
                SELECT %s
                FROM event_group c
                WHERE c.station_id = :station_id
                  AND NOT c.cancelled
                  AND event_group_closes_at(c.id) IS NOT NULL
                  AND event_group_closes_at(c.id) > now()
                  AND EXISTS (SELECT 1
                              FROM station_event e
                                       JOIN event_group_set cs ON cs.id = e.event_group_set_id
                              WHERE cs.event_group_id = c.id
                                AND e.start_time > now()
                                AND NOT e.cancelled
                                AND %s)
                ORDER BY event_group_closes_at(c.id), c.id;""", EventGroup.columns("c"), CancellationSql.NO_DATE_CANCELLED)
                .single(call().bind("station_id", stationId))
                .map(EventGroup.map())
                .all();
    }

    /**
     * Notes that managers were notified that an event group's sign-ups closed at an instant.
     *
     * @param eventGroupId the event group
     * @param closesAt     the close they were notified of
     */
    public void markDeadlineNotified(int eventGroupId, Instant closesAt) {
        query("UPDATE event_group SET deadline_notified_for = :closes_at WHERE id = :id;")
                .single(call().bind("id", eventGroupId).bind("closes_at", closesAt, INSTANT_TIMESTAMP))
                .update();
    }

    /**
     * Event groups whose sign-ups close within the given number of days and whose warning for that lead
     * time has not gone out for the close as it stands.
     *
     * @param daysBefore the lead time warned about
     * @return those event groups
     */
    public List<ClosingEventGroup> findClosingIn(int daysBefore) {
        return query("""
                SELECT c.id AS event_group_id, c.station_id, c.name, x.closes_at
                FROM event_group c
                         CROSS JOIN LATERAL (SELECT event_group_closes_at(c.id) AS closes_at) x
                WHERE NOT c.cancelled
                  AND x.closes_at > now()
                  AND x.closes_at <= now() + make_interval(days => :days_before)
                  AND EXISTS (SELECT 1
                              FROM station_event e
                                       JOIN event_group_set cs ON cs.id = e.event_group_set_id
                              WHERE cs.event_group_id = c.id
                                AND e.start_time > now()
                                AND NOT e.cancelled
                                AND %s)
                  AND NOT EXISTS (SELECT 1
                                  FROM event_group_deadline_reminder_sent s
                                  WHERE s.event_group_id = c.id
                                    AND s.days_before = :days_before
                                    AND s.closes_at = x.closes_at);""", CancellationSql.NO_DATE_CANCELLED)
                .single(call().bind("days_before", daysBefore))
                .map(row -> new ClosingEventGroup(
                        row.getInt("event_group_id"),
                        row.getInt("station_id"),
                        row.getString("name"),
                        row.get("closes_at", INSTANT_TIMESTAMP)))
                .all();
    }

    /**
     * Notes that the warning for a lead time went out for an event group closing at an instant,
     * replacing a warning about an earlier close.
     *
     * @param eventGroupId the event group
     * @param daysBefore   the lead time
     * @param closesAt     the close warned about
     */
    public void markClosingWarned(int eventGroupId, int daysBefore, Instant closesAt) {
        query("""
                INSERT INTO event_group_deadline_reminder_sent(event_group_id, days_before, closes_at)
                VALUES (:event_group_id, :days_before, :closes_at)
                ON CONFLICT (event_group_id, days_before)
                    DO UPDATE SET closes_at = excluded.closes_at, sent_at = now();""")
                .single(call().bind("event_group_id", eventGroupId)
                        .bind("days_before", daysBefore)
                        .bind("closes_at", closesAt, INSTANT_TIMESTAMP))
                .insert();
    }

    /**
     * The current members of a station who never answered an event group: neither signed up nor withdrew.
     * Whether the event group is meant for them is not decided here.
     *
     * @param eventGroupId the event group
     * @param stationId    the station
     * @return the members
     */
    public List<Integer> findUnansweredMemberIds(int eventGroupId, int stationId) {
        return query("""
                SELECT sm.id AS member_id
                FROM station_member sm
                WHERE sm.station_id = :station_id
                  AND sm.former = FALSE
                  AND NOT EXISTS (SELECT 1
                                  FROM event_group_registration r
                                  WHERE r.event_group_id = :event_group_id
                                    AND r.member_id = sm.id);""")
                .single(call().bind("event_group_id", eventGroupId).bind("station_id", stationId))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * An event group whose sign-ups closed with some still waiting.
     *
     * @param eventGroupId the event group
     * @param stationId    its station
     * @param name         its name
     * @param closesAt     the close that passed
     * @param pendingCount how many wait for a decision
     */
    public record ExpiredEventGroupDeadline(
            int eventGroupId, int stationId, String name, Instant closesAt, int pendingCount) {}

    /**
     * An event group whose sign-ups close soon.
     *
     * @param eventGroupId the event group
     * @param stationId    its station
     * @param name         its name
     * @param closesAt     when it closes
     */
    public record ClosingEventGroup(int eventGroupId, int stationId, String name, Instant closesAt) {}
}

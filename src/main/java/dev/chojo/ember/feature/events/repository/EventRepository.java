/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.feature.content.entity.BlockAudience;
import dev.chojo.ember.feature.events.entity.EventLink;
import dev.chojo.ember.feature.events.entity.PickerEvent;
import dev.chojo.ember.feature.events.entity.PickerMode;
import dev.chojo.ember.feature.events.entity.QueueOrder;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSql;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.util.sql.SqlSupport;
import dev.chojo.ember.util.sql.WhereBuilder;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Repository for the {@code station_event} table: event definitions, their visibility filtering,
 * cancellation state and the scheduler reads that drive deadline, threshold and reminder handling.
 */
@Singleton
public class EventRepository {

    private static final String OWN_COLUMNS =
            "id, station_id, name, description, event_type, day_of_week, start_time, end_time, requires_registration, requires_confirmation, restriction_mode, view_restriction_mode, \"public\", cancelled, cancelled_at, cancel_reason, min_registrations, threshold_days, repeat_until, repeat_count, queue_order";

    /** The columns of an appointment written to as {@code station_event}, for a {@code RETURNING}. */
    private static final String EVENT_COLUMNS = eventColumns("station_event");

    /** The columns of an appointment read as {@code e}. */
    private static final String E_COLUMNS = eventColumns("e");

    /**
     * The columns {@link StationEvent#map()} reads, with the attendance template, the category and the
     * participant limit as they take effect: a part of an event group without its own follows the
     * event group's. A part's deadline is always the event group's close.
     *
     * @param table the name or alias the appointment row is read under
     */
    private static String eventColumns(String table) {
        return "%s, %s AS template_id, %s AS category_id, %s AS registration_limit, %s"
                .formatted(
                        SqlSupport.alias(table, OWN_COLUMNS),
                        EventGroupInheritance.template(table),
                        EventGroupInheritance.category(table),
                        EventGroupInheritance.registrationLimit(table),
                        EventGroupInheritance.deadline(table));
    }

    /**
     * The lock the lists draw, and what decides whether an event is handed out at all: both stand
     * for the view audience. An event narrowed only for registration stays in every list and carries
     * no lock, which is the whole point of keeping the two apart.
     */
    private static final String EVENT_RESTRICTED_COLUMN =
            RestrictionSql.restrictedFlag(RestrictionType.EVENT_VIEW, "e.id");

    /**
     * The same lock for a statement that names the appointment table itself, such as the {@code RETURNING} of
     * an insert. The id is qualified by the table name: unqualified, it would bind to the restriction row's own
     * id inside the subquery.
     */
    private static final String EVENT_RESTRICTED_COLUMN_BARE =
            RestrictionSql.restrictedFlag(RestrictionType.EVENT_VIEW, "station_event.id");

    /**
     * Whether the member manages the category an event is filed under, which lets them see the event
     * whatever its view audience defines. A category without managers takes in nobody.
     */
    private static final String CATEGORY_MANAGED_BY_MEMBER = "(%s AND %s)"
            .formatted(
                    RestrictionSql.existsRestriction(
                            RestrictionType.EVENT_CATEGORY, EventGroupInheritance.category("e")),
                    RestrictionSql.admits(
                            RestrictionType.EVENT_CATEGORY, EventGroupInheritance.category("e"), ":member_id"));

    private static final String EVENT_VISIBLE_FOR_MEMBER = "(%s OR %s)"
            .formatted(
                    RestrictionSql.visibleFor(RestrictionType.EVENT_VIEW, "e.id", ":member_id", ":is_manager"),
                    CATEGORY_MANAGED_BY_MEMBER);
    private static final String EVENT_ADMITS_MEMBER_PREDICATE = "AND (%s OR %s)"
            .formatted(
                    RestrictionSql.admits(RestrictionType.EVENT_VIEW, "e.id", ":member_id"),
                    CATEGORY_MANAGED_BY_MEMBER);
    private static final String EVENT_UNRESTRICTED =
            "AND " + RestrictionSql.unrestricted(RestrictionType.EVENT_VIEW, "e.id");
    private static final String EVENT_ON_PUBLIC_CALENDAR = """
            AND (e.public = TRUE OR (e.public IS NULL AND EXISTS(
                SELECT 1 FROM event_category pc WHERE pc.id = %s AND pc.public = TRUE)))""".formatted(EventGroupInheritance.category("e"));

    /**
     * What every reader of the audience may see of the station's events, for a query that reads the
     * event as {@code e}.
     */
    private static WhereBuilder openTo(BlockAudience audience) {
        var where = WhereBuilder.create().add(EVENT_UNRESTRICTED);
        return audience == BlockAudience.PUBLIC ? where.add(EVENT_ON_PUBLIC_CALENDAR) : where;
    }

    /**
     * Retrieves all events for a station, ordered by event type and name.
     * No restriction filtering - used internally and for managers.
     *
     * @param stationId the station ID
     * @return the list of station events
     */
    public List<StationEvent> findByStation(int stationId) {
        return query("""
                SELECT %s, %s
                FROM station_event e
                WHERE e.station_id = :station_id
                ORDER BY e.event_type, e.name;""", E_COLUMNS, EVENT_RESTRICTED_COLUMN)
                .single(call().bind("station_id", stationId))
                .map(StationEvent.map())
                .all();
    }

    /**
     * Bulk-resolves the public UUIDs for a set of event ids belonging to a single station. Used by
     * the public-events list endpoint to expose the {@code public_uid} column without bloating
     * every {@code new StationEvent(...)} call site.
     */
    public Map<Integer, UUID> findPublicUidsByIds(int stationId, Collection<Integer> ids) {
        if (ids.isEmpty()) return Map.of();
        var result = new HashMap<Integer, UUID>();
        query("""
                SELECT id, public_uid
                FROM station_event
                WHERE station_id = :station_id
                  AND id = ANY(:ids);""")
                .single(call().bind("station_id", stationId).bind("ids", ids, PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("id"), row.get("public_uid", StandardValueConverter.UUID_STRING)))
                .all()
                .forEach(e -> result.put(e.getKey(), e.getValue()));
        return result;
    }

    /**
     * Resolves a single station event by its public UUID. Used by the cell renderers to look up
     * the event a FEATURED_EVENT / PAST_EVENT_RECAP cell references.
     */
    public Optional<StationEvent> findByPublicUid(int stationId, UUID publicUid) {
        return query("""
                SELECT %s, %s
                FROM station_event e
                WHERE e.station_id = :station_id
                  AND e.public_uid = :public_uid::uuid;""", E_COLUMNS, EVENT_RESTRICTED_COLUMN)
                .single(call().bind("station_id", stationId)
                        .bind("public_uid", publicUid, StandardValueConverter.UUID_STRING))
                .map(StationEvent.map())
                .first();
    }

    /**
     * Resolves an event of the station by its public UUID, when every reader of the given audience
     * may see it: kept to nobody in particular, and for the public also on the public calendar (its
     * own public flag, or its category's where it names none). Empty for anything else, never distinguished
     * apart. Used to draw an event block and to check one on the way in.
     */
    public Optional<StationEvent> findOpenByUid(int stationId, BlockAudience audience, UUID publicUid) {
        var where = openTo(audience);
        return query("""
                SELECT %s, %s
                FROM station_event e
                WHERE e.station_id = :station_id
                  AND e.public_uid = :public_uid::uuid
                  %s;""", E_COLUMNS, EVENT_RESTRICTED_COLUMN, where.fragment())
                .single(where.apply(call().bind("station_id", stationId)
                        .bind("public_uid", publicUid, StandardValueConverter.UUID_STRING)))
                .map(StationEvent.map())
                .first();
    }

    /**
     * The event picker of the content blocks. Returns a compact shape - UUID, name, start time,
     * category name - of the station's events every reader of the audience may see, the same rule
     * {@link #findOpenByUid} draws them by. {@code mode} filters by start time (FUTURE/PAST/ALL);
     * {@code search} is a case-insensitive substring match on the event name.
     */
    public List<PickerEvent> searchForPicker(
            int stationId, BlockAudience audience, @Nullable String search, PickerMode mode, int limit) {
        String timePredicate =
                switch (mode) {
                    case FUTURE -> "AND e.start_time > NOW()";
                    case PAST -> "AND e.end_time < NOW()";
                    case ALL -> "";
                };
        String order = mode == PickerMode.PAST ? "e.start_time DESC" : "e.start_time ASC";
        var where =
                openTo(audience).like("AND LOWER(e.name) LIKE :q", "q", search).add(timePredicate);
        return query("""
                SELECT e.public_uid, e.name, e.start_time, c.name AS category_name
                FROM station_event e
                LEFT JOIN event_category c ON c.id = %s
                WHERE e.station_id = :station_id
                  %s
                ORDER BY %s
                LIMIT :limit;""", EventGroupInheritance.category("e"), where.fragment(), order)
                .single(where.apply(call().bind("station_id", stationId).bind("limit", limit)))
                .map(row -> new PickerEvent(
                        row.get("public_uid", StandardValueConverter.UUID_STRING),
                        row.getString("name"),
                        row.get("start_time", INSTANT_TIMESTAMP),
                        row.getString("category_name")))
                .all();
    }

    /**
     * Retrieves events for a station that the given member is allowed to see: all of them for an
     * event manager, otherwise those whose view restrictions take the member in.
     *
     * @param stationId the station ID
     * @param memberId  the requesting member ID
     * @param manager   whether the member manages events, taken from their resolved permissions
     * @return the filtered list of station events
     */
    public List<StationEvent> findByStationForMember(int stationId, int memberId, boolean manager) {
        return query("""
                SELECT %s, %s
                FROM station_event e
                WHERE e.station_id = :station_id
                  AND %s
                ORDER BY e.event_type, e.name;""", E_COLUMNS, EVENT_RESTRICTED_COLUMN, EVENT_VISIBLE_FOR_MEMBER)
                .single(call().bind("station_id", stationId)
                        .bind("member_id", memberId)
                        .bind("is_manager", manager))
                .map(StationEvent.map())
                .all();
    }

    /**
     * Retrieves a station's events narrowed by any combination of member visibility, category and
     * registration requirement. Absent filters widen the result rather than restricting it.
     *
     * @param restrictedTo the member whose view restrictions narrow the list, or {@code null} for
     *                     the whole station, which is also what an event manager sees
     */
    public List<StationEvent> findFiltered(
            int stationId,
            @Nullable Integer restrictedTo,
            @Nullable Integer categoryId,
            @Nullable Boolean requiresRegistration) {
        var where = WhereBuilder.create()
                .add(EVENT_ADMITS_MEMBER_PREDICATE, "member_id", restrictedTo)
                .add("AND " + EventGroupInheritance.category("e") + " = :category_id", "category_id", categoryId)
                .add(
                        "AND e.requires_registration = :requires_registration",
                        "requires_registration",
                        requiresRegistration);
        return query("""
                SELECT %s, %s
                FROM station_event e
                WHERE e.station_id = :station_id
                  %s
                ORDER BY e.event_type, e.name;""", E_COLUMNS, EVENT_RESTRICTED_COLUMN, where.fragment())
                .single(where.apply(call().bind("station_id", stationId)))
                .map(StationEvent.map())
                .all();
    }

    /**
     * Finds a station event by its ID.
     *
     * @param id the event ID
     * @return the event, if found
     */
    public Optional<StationEvent> findById(int id) {
        return query("""
                SELECT %s, %s
                FROM station_event e
                WHERE e.id = :id;""", E_COLUMNS, EVENT_RESTRICTED_COLUMN)
                .single(call().bind("id", id))
                .map(StationEvent.map())
                .first();
    }

    /**
     * Creates a new station event.
     *
     * @param stationId            the station this event belongs to
     * @param name                 the event name
     * @param description          the event description
     * @param eventType            the recurrence type
     * @param dayOfWeek            the ISO day of week for recurring events, or null
     * @param startTime            the start time
     * @param endTime              the end time
     * @param templateId           the optional attendance template ID
     * @param requiresRegistration whether registration is required
     * @param registrationDeadline when sign-up closes
     * @param requiresConfirmation whether registrations require manager confirmation
     * @param categoryId           the optional category ID
     * @return the created event
     */
    public StationEvent create(
            int stationId,
            String name,
            @Nullable String description,
            StationEvent.EventType eventType,
            @Nullable Integer dayOfWeek,
            Instant startTime,
            Instant endTime,
            @Nullable Integer templateId,
            boolean requiresRegistration,
            RegistrationDeadline registrationDeadline,
            boolean requiresConfirmation,
            @Nullable Integer categoryId,
            @Nullable Integer registrationLimit,
            @Nullable Integer minRegistrations,
            @Nullable Integer thresholdDays) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO station_event(station_id, name, description, event_type, day_of_week, start_time, end_time, template_id, requires_registration, %s, requires_confirmation, category_id, registration_limit, min_registrations, threshold_days)
                VALUES (:station_id, :name, :description, :event_type, :day_of_week, :start_time, :end_time, :template_id, :requires_registration, %s, :requires_confirmation, :category_id, :registration_limit, :min_registrations, :threshold_days)
                RETURNING %s, %s;""".formatted(RegistrationDeadlineSql.COLUMNS, RegistrationDeadlineSql.VALUES, "%s", "%s"),
                RegistrationDeadlineSql.bind(call(), registrationDeadline)
                        .bind("station_id", stationId)
                        .bind("name", name)
                        .bind("description", description)
                        .bind("event_type", eventType)
                        .bind("day_of_week", dayOfWeek)
                        .bind("start_time", startTime, INSTANT_TIMESTAMP)
                        .bind("end_time", endTime, INSTANT_TIMESTAMP)
                        .bind("template_id", templateId)
                        .bind("requires_registration", requiresRegistration)
                        .bind("requires_confirmation", requiresConfirmation)
                        .bind("category_id", categoryId)
                        .bind("registration_limit", registrationLimit)
                        .bind("min_registrations", minRegistrations)
                        .bind("threshold_days", thresholdDays),
                StationEvent.map(),
                EVENT_COLUMNS,
                EVENT_RESTRICTED_COLUMN_BARE);
    }

    /**
     * Updates an existing station event.
     *
     * @param id                   the event ID
     * @param name                 the new event name
     * @param description          the new description
     * @param eventType            the new recurrence type
     * @param dayOfWeek            the new day of week, or null
     * @param startTime            the new start time
     * @param endTime              the new end time
     * @param templateId           the new template ID, or null
     * @param requiresRegistration whether registration is required
     * @param registrationDeadline when sign-up closes
     * @param requiresConfirmation whether registrations require confirmation
     * @param categoryId           the new category ID, or null
     * @param registrationLimit    the new limit, or null; a part of an event group keeps its own, which
     *                             only the part settings change, because what it reads back is the
     *                             limit in effect and writing that would pin the event group's
     * @return true if a row was updated
     */
    public boolean update(
            int id,
            String name,
            @Nullable String description,
            StationEvent.EventType eventType,
            @Nullable Integer dayOfWeek,
            Instant startTime,
            Instant endTime,
            @Nullable Integer templateId,
            boolean requiresRegistration,
            RegistrationDeadline registrationDeadline,
            boolean requiresConfirmation,
            @Nullable Integer categoryId,
            @Nullable Boolean isPublic,
            @Nullable Integer registrationLimit,
            @Nullable Integer minRegistrations,
            @Nullable Integer thresholdDays) {
        return query("""
                UPDATE station_event
                SET
                    name                    = :name,
                    description             = :description,
                    event_type              = :event_type,
                    day_of_week             = :day_of_week,
                    start_time              = :start_time,
                    end_time                = :end_time,
                    template_id             = :template_id,
                    requires_registration   = :requires_registration,
                    %s,
                    requires_confirmation   = :requires_confirmation,
                    category_id             = :category_id,
                    public                  = :public,
                    registration_limit      = CASE WHEN event_group_set_id IS NULL THEN :registration_limit ELSE registration_limit END,
                    min_registrations       = :min_registrations,
                    threshold_days          = :threshold_days,
                    updated_at              = now()
                WHERE id = :id;""", RegistrationDeadlineSql.SET)
                .single(RegistrationDeadlineSql.bind(call(), registrationDeadline)
                        .bind("name", name)
                        .bind("description", description)
                        .bind("event_type", eventType)
                        .bind("day_of_week", dayOfWeek)
                        .bind("start_time", startTime, INSTANT_TIMESTAMP)
                        .bind("end_time", endTime, INSTANT_TIMESTAMP)
                        .bind("template_id", templateId)
                        .bind("requires_registration", requiresRegistration)
                        .bind("requires_confirmation", requiresConfirmation)
                        .bind("category_id", categoryId)
                        .bind("public", isPublic)
                        .bind("registration_limit", registrationLimit)
                        .bind("min_registrations", minRegistrations)
                        .bind("threshold_days", thresholdDays)
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Sets when a repeating event stops repeating, as a last day or as a number of times.
     *
     * <p>Written on its own rather than as two more arguments of the general update, which every
     * caller that has no repetition to set would have to carry.
     *
     * @param id    the event
     * @param until the last day it may fall on, or null
     * @param count how many times it takes place in total, or null
     * @return true if a row was updated
     */
    public boolean updateRepeatEnd(int id, @Nullable LocalDate until, @Nullable Integer count) {
        return query("""
                UPDATE station_event
                SET repeat_until = :repeat_until,
                    repeat_count = :repeat_count,
                    updated_at   = now()
                WHERE id = :id;""")
                .single(call().bind("repeat_until", until)
                        .bind("repeat_count", count)
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Sets whether an appointment is on the public calendar, which creating one leaves to its category.
     *
     * @param id       the event
     * @param isPublic true or false, or null to follow the category
     * @return true if a row was updated
     */
    public boolean updatePublic(int id, @Nullable Boolean isPublic) {
        return query("""
                UPDATE station_event
                SET public     = :public,
                    updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("public", isPublic).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Records that an appointment took over from another one: a date taken out of a series, or a
     * series that ended where this one goes on.
     *
     * @param id     the appointment that took over
     * @param source the appointment it took over from
     * @param from   the date it took over from
     * @return true if a row was updated
     */
    public boolean setContinues(int id, int source, LocalDate from) {
        return query("""
                UPDATE station_event
                SET continues_event_id = :source,
                    continues_from     = :from,
                    updated_at         = now()
                WHERE id = :id;""")
                .single(call().bind("source", source).bind("from", from).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Notes that the people holding a place on an appointment that just took over dates of another one
     * are still to be notified about it.
     *
     * @param id the appointment that took over
     */
    public void markChangeNoticeDue(int id) {
        query("UPDATE station_event SET change_notice_due_at = now() WHERE id = :id;")
                .single(call().bind("id", id))
                .update();
    }

    /**
     * Takes the notifying of an appointment that took over dates on, once: whoever comes first notifies,
     * and everybody after finds nothing left to notify.
     *
     * @param id the appointment
     * @return true where it was still to be notified and is now taken on
     */
    public boolean claimChangeNotice(int id) {
        return query("""
                UPDATE station_event
                SET change_notice_due_at = NULL
                WHERE id = :id
                  AND change_notice_due_at IS NOT NULL;""").single(call().bind("id", id)).update().changed();
    }

    /**
     * The appointments that took over dates and were not notified about within a grace period after.
     *
     * @param grace how long the editor has to send the notice before it is sent without them
     * @return the appointments' ids, oldest first
     */
    public List<Integer> findChangeNoticesOverdue(Duration grace) {
        return query("""
                SELECT id
                FROM station_event
                WHERE change_notice_due_at IS NOT NULL
                  AND change_notice_due_at < :before
                ORDER BY change_notice_due_at;""")
                .single(call().bind("before", Instant.now().minus(grace), INSTANT_TIMESTAMP))
                .map(row -> row.getInt("id"))
                .all();
    }

    /**
     * Which appointment and date one took over from.
     *
     * @param id the appointment
     * @return the link, empty where it was created on its own or the source is gone
     */
    public Optional<EventLink> findContinues(int id) {
        return query("""
                SELECT s.id, s.name, s.event_type, e.continues_from
                FROM station_event e
                         JOIN station_event s ON s.id = e.continues_event_id
                WHERE e.id = :id;""")
                .single(call().bind("id", id))
                .map(EventLink.map("continues_from"))
                .first();
    }

    /**
     * The appointments that took over from this one, earliest date first.
     *
     * @param id the appointment
     * @return the appointments and the dates they took over from
     */
    public List<EventLink> findContinuations(int id) {
        return query("""
                SELECT e.id, e.name, e.event_type, e.continues_from
                FROM station_event e
                WHERE e.continues_event_id = :id
                ORDER BY e.continues_from, e.id;""")
                .single(call().bind("id", id))
                .map(EventLink.map("continues_from"))
                .all();
    }

    /**
     * Whether a member manages the category an appointment is filed under, its own or for a part of an event
     * group without one its event group's.
     *
     * @param id       the appointment
     * @param memberId the member
     * @return true where the category's managers take the member in
     */
    public boolean isCategoryManagedBy(int id, int memberId) {
        return SqlSupport.exists(
                "SELECT 1 FROM station_event e WHERE e.id = :id AND %s;",
                call().bind("id", id).bind("member_id", memberId), CATEGORY_MANAGED_BY_MEMBER);
    }

    /**
     * Whether an appointment is a part of an event group, which takes sign-ups only through the event group.
     *
     * @param id the appointment
     * @return true for a part
     */
    public boolean isEventGroupPart(int id) {
        return SqlSupport.exists(
                "SELECT 1 FROM station_event WHERE id = :id AND event_group_set_id IS NOT NULL;",
                call().bind("id", id));
    }

    /**
     * Whether an appointment is a part of an event group called off as a whole, whose parts stay off.
     *
     * @param id the appointment
     * @return true for a part of a called-off event group
     */
    public boolean isPartOfCancelledEventGroup(int id) {
        return SqlSupport.exists("""
                SELECT 1
                FROM station_event e
                         JOIN event_group_set s ON s.id = e.event_group_set_id
                         JOIN event_group c ON c.id = s.event_group_id
                WHERE e.id = :id
                  AND c.cancelled;""", call().bind("id", id));
    }

    /**
     * Locks an appointment for the rest of the running transaction, so a sign-up for it and its
     * becoming a part of an event group happen one after the other.
     *
     * @param id the appointment
     */
    public void lockForSignUp(int id) {
        SqlSupport.exists("SELECT 1 FROM station_event WHERE id = :id FOR UPDATE;", call().bind("id", id));
    }

    /**
     * Sets how the waiting lists of an appointment's dates are ordered from now on. Entries already
     * waiting keep their places.
     *
     * @param eventId the appointment
     * @param order   the order
     * @return whether the appointment exists
     */
    public boolean setQueueOrder(int eventId, QueueOrder order) {
        return query("UPDATE station_event SET queue_order = :order, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", eventId).bind("order", order))
                .update()
                .changed();
    }

    /**
     * Deletes a station event by ID.
     *
     * @param id the event ID
     * @return true if a row was deleted
     */
    public boolean delete(int id) {
        return SqlSupport.deleteById("station_event", id);
    }

    /**
     * Updates how the parts of the registration audience combine.
     *
     * @param eventId the event ID
     * @param mode    the restriction mode
     * @return true if a row was updated
     */
    public boolean updateRestrictionMode(int eventId, RestrictionMode mode) {
        return query("""
                UPDATE station_event
                SET
                    restriction_mode = :mode,
                    updated_at       = now()
                WHERE id = :id;""")
                .single(call().bind("mode", mode).bind("id", eventId))
                .update()
                .changed();
    }

    /**
     * Updates how the parts of the view audience combine.
     *
     * @param eventId the event ID
     * @param mode    the restriction mode
     * @return true if a row was updated
     */
    public boolean updateViewRestrictionMode(int eventId, RestrictionMode mode) {
        return query("""
                UPDATE station_event
                SET
                    view_restriction_mode = :mode,
                    updated_at            = now()
                WHERE id = :id;""")
                .single(call().bind("mode", mode).bind("id", eventId))
                .update()
                .changed();
    }

    /**
     * The dates of appointments with a sign-up deadline that still have sign-ups waiting for a
     * decision, one row per appointment and date, each with the close its passed deadline was last
     * handled for.
     *
     * <p>A date handled for the fixed deadline it still has is left out here, since nothing about it
     * can have changed. Whether the deadline of a date has passed, and whether the close handled for a
     * relative one is still the close, is decided by the caller on the station's clock,
     * since a series closes each date on its own. Only dates that can have closed are read: a fixed
     * deadline that has passed, or a relative one whose date lies within its span from today. Dates
     * more than a week back are left out: a deadline that old was handled before or never mattered.
     * Parts of an event group are left to the event group's own check.
     *
     * @return the waiting dates
     */
    public List<PendingDate> findPendingDatesWithDeadline() {
        return query("""
                SELECT
                    e.id         AS event_id,
                    er.event_date,
                    x.closes_at  AS handled_for,
                    count(er.id) AS pending_count
                FROM
                    station_event e
                        JOIN event_registration er
                        ON er.event_id = e.id AND er.status = 'PENDING'
                        LEFT JOIN event_deadline_expired x
                        ON x.event_id = e.id AND x.occurrence_date = er.event_date
                WHERE e.requires_registration
                  AND e.registration_deadline_kind <> 'NONE'
                  AND e.cancelled = FALSE
                  AND e.event_group_set_id IS NULL
                  AND er.event_date >= current_date - 7
                  AND CASE e.registration_deadline_kind
                          WHEN 'FIXED' THEN e.registration_deadline < now()
                          ELSE er.event_date <= current_date + e.registration_deadline_offset_minutes / 1440 + 2
                      END
                  AND (e.registration_deadline_kind <> 'FIXED' OR x.closes_at IS DISTINCT FROM e.registration_deadline)
                GROUP BY e.id, er.event_date, x.closes_at
                ORDER BY e.id, er.event_date;""")
                .single(call())
                .map(row -> new PendingDate(
                        row.getInt("event_id"),
                        row.getObject("event_date", LocalDate.class),
                        row.get("handled_for", INSTANT_TIMESTAMP),
                        row.getInt("pending_count")))
                .all();
    }

    /**
     * The appointments whose sign-up can still close: they take sign-ups, carry a deadline, are not
     * called off as a whole and still have a date ahead. Parts of an event group are left to the
     * event group.
     *
     * @return those appointments
     */
    public List<StationEvent> findWithDeadline() {
        return query("SELECT %s, %s FROM station_event e WHERE %s;", E_COLUMNS, EVENT_RESTRICTED_COLUMN, CAN_CLOSE)
                .single(call())
                .map(StationEvent.map())
                .all();
    }

    /**
     * The appointments of one station whose sign-up can close, as {@link #findWithDeadline()} reads
     * them.
     *
     * @param stationId the station
     * @return those appointments
     */
    public List<StationEvent> findWithDeadline(int stationId) {
        return query(
                        "SELECT %s, %s FROM station_event e WHERE e.station_id = :station_id AND %s;",
                        E_COLUMNS, EVENT_RESTRICTED_COLUMN, CAN_CLOSE)
                .single(call().bind("station_id", stationId))
                .map(StationEvent.map())
                .all();
    }

    /** What an appointment read as {@code e} needs for its sign-up to be able to close. */
    private static final String CAN_CLOSE = """
            e.requires_registration
              AND e.registration_deadline_kind <> 'NONE'
              AND e.event_group_set_id IS NULL
              AND e.cancelled = FALSE
              AND (e.event_type <> 'ONE_TIME' OR e.start_time > now())
              AND (e.repeat_until IS NULL OR e.repeat_until >= current_date)""";

    /**
     * Notes that the passed deadline of one date was handled for the instant it closed at, so it is
     * handled once for that close and again should the close move.
     *
     * @param eventId  the appointment
     * @param date     the date
     * @param closesAt the close that passed
     */
    public void markDeadlineExpired(int eventId, LocalDate date, Instant closesAt) {
        query("""
                INSERT INTO event_deadline_expired(event_id, occurrence_date, closes_at)
                VALUES (:event_id, :date, :closes_at)
                ON CONFLICT (event_id, occurrence_date)
                    DO UPDATE SET closes_at = excluded.closes_at, handled_at = now();""")
                .single(call().bind("event_id", eventId)
                        .bind("date", date)
                        .bind("closes_at", closesAt, INSTANT_TIMESTAMP))
                .insert();
    }

    /**
     * Marks an event as changed without changing anything on its row, for a change kept beside it,
     * such as one of its dates being called off, that the calendar feeds have to pick up.
     *
     * @param eventId the event
     */
    public void touch(int eventId) {
        query("UPDATE station_event SET updated_at = now() WHERE id = :id;")
                .single(call().bind("id", eventId))
                .update();
    }

    /**
     * Returns the most recent {@code updated_at} across all events of a station, or
     * {@link Instant#EPOCH} when the station has no events. Used to derive feed ETags so the
     * cached iCal feed picks up event mutations.
     */
    public Instant findMaxEventUpdatedAt(int stationId) {
        return query("SELECT max(updated_at) AS m FROM station_event WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .map(row -> row.get("m", INSTANT_TIMESTAMP))
                .first()
                .orElse(Instant.EPOCH);
    }

    /**
     * Cancels an event, recording the current timestamp and an optional reason.
     *
     * @param id     the event ID
     * @param reason optional cancellation reason
     * @return true if a row was updated
     */
    public boolean cancelEvent(int id, @Nullable String reason) {
        return query("""
                UPDATE station_event
                SET cancelled = TRUE,
                    cancelled_at = now(),
                    cancel_reason = :reason,
                    updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("reason", reason))
                .update()
                .changed();
    }

    /**
     * Finds the events whose dates are called off when too few registrations were accepted for them
     * in time: the ones with a minimum and a number of days before each date, whose series is not
     * called off as a whole.
     *
     * <p>Which of their dates fall short is the calendar's and the registrations' question, asked per
     * date by the caller.
     *
     * @return those events
     */
    public List<StationEvent> findThresholdCandidates() {
        return query("""
                SELECT %s, %s
                FROM station_event e
                WHERE e.cancelled = FALSE
                  AND e.min_registrations IS NOT NULL
                  AND e.threshold_days IS NOT NULL;""", E_COLUMNS, EVENT_RESTRICTED_COLUMN)
                .single(call())
                .map(StationEvent.map())
                .all();
    }

    /**
     * Finds all active events that have at least one reminder configured, their own or, for a part of
     * an event group, the event group's.
     */
    public List<StationEvent> findEventsWithReminders() {
        return query("""
                SELECT %s, %s
                FROM
                    station_event e
                WHERE e.cancelled = FALSE
                  AND (exists (
                    SELECT 1
                    FROM event_reminder er
                    WHERE er.event_id = e.id)
                    OR exists (
                    SELECT 1
                    FROM event_group_reminder gr
                             JOIN event_group_set gs ON gs.event_group_id = gr.event_group_id
                    WHERE gs.id = e.event_group_set_id));""", E_COLUMNS, EVENT_RESTRICTED_COLUMN)
                .single(call())
                .map(StationEvent.map())
                .all();
    }

    /**
     * Returns {@code true} if the station has at least one event. Used by the setup wizard's
     * status endpoint to mark the "first event" optional step complete.
     */
    public boolean existsForStation(int stationId) {
        return SqlSupport.exists(
                "SELECT 1 FROM station_event WHERE station_id = :station_id LIMIT 1;",
                call().bind("station_id", stationId));
    }

    /**
     * A date of an appointment with sign-ups still waiting for a decision.
     *
     * @param eventId      the appointment
     * @param date         the date
     * @param handledFor   the close its passed deadline was last handled for, null where it never was
     * @param pendingCount how many sign-ups wait
     */
    public record PendingDate(
            int eventId, LocalDate date, @Nullable Instant handledFor, int pendingCount) {}
}

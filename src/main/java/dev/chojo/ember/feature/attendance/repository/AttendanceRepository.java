/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.attendance.entity.AttendanceEntry;
import dev.chojo.ember.feature.attendance.entity.AttendanceFieldConfig;
import dev.chojo.ember.feature.attendance.entity.AttendanceReportPreset;
import dev.chojo.ember.feature.attendance.entity.AttendanceSession;
import dev.chojo.ember.feature.attendance.entity.AttendanceSessionField;
import dev.chojo.ember.feature.attendance.entity.AttendanceTemplate;
import dev.chojo.ember.feature.attendance.entity.AttendanceTemplateField;
import dev.chojo.ember.feature.attendance.entity.CaregiverKey;
import dev.chojo.ember.feature.attendance.entity.SessionAudience;
import dev.chojo.ember.feature.attendance.entity.SessionSummary;
import dev.chojo.ember.feature.attendance.entity.TemplateGroup;
import dev.chojo.ember.feature.members.entity.MemberAbsence;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.util.sql.MemberNameSql;
import dev.chojo.ember.util.sql.SqlSupport;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Repository for attendance data access, covering templates, sessions, entries, absences, and report presets.
 */
@Singleton
public class AttendanceRepository {
    private static final String ATTENDANCE_TEMPLATE_COLUMNS = "id, station_id, name";
    private static final String ATTENDANCE_TEMPLATE_FIELD_COLUMNS =
            "id, template_id, name, field_type, config, position";
    private static final String ATTENDANCE_SESSION_COLUMNS =
            "id, template_id, start_time, end_time, created_at, event_id, title, unlocked_until, locked_at, counted_minutes, "
                    + "bill_all_caregivers";
    private static final String ATTENDANCE_ENTRY_COLUMNS =
            "id, session_id, member_id, status, check_in, check_out, source, skip_extra_time";
    private static final String ATTENDANCE_REPORT_PRESET_COLUMNS =
            "id, station_id, name, user_types, group_ids, period, rounding, child_user_types, child_group_ids, "
                    + "children_per_caregiver, first_group_caregivers, list_participants";
    private static final String MEMBER_ABSENCE_COLUMNS =
            "id, member_id, absent_from, absent_until, reason, created_at, created_by";

    /**
     * Finds an attendance template by its ID.
     *
     * @param id the template ID
     * @return the template if found
     */
    public Optional<AttendanceTemplate> findTemplateById(int id) {
        return SqlSupport.findById("attendance_template", ATTENDANCE_TEMPLATE_COLUMNS, id, AttendanceTemplate.map());
    }

    /**
     * Finds a template that is still in use, leaving out one that was deleted and is only kept for
     * the sheets made from it.
     *
     * @param id the template ID
     * @return the template, empty where there is none or it was deleted
     */
    public Optional<AttendanceTemplate> findActiveTemplateById(int id) {
        return query("""
                SELECT %s FROM attendance_template WHERE id = :id AND archived_at IS NULL;""", ATTENDANCE_TEMPLATE_COLUMNS)
                .single(call().bind("id", id))
                .map(AttendanceTemplate.map())
                .first();
    }

    /**
     * Whether a template was deleted and is only kept for the sheets made from it.
     *
     * @param id the template ID
     * @return true where the template is archived, false where it is in use or unknown
     */
    public boolean isArchived(int id) {
        return SqlSupport.exists("""
                SELECT 1 FROM attendance_template WHERE id = :id AND archived_at IS NOT NULL;""", call().bind("id", id));
    }

    /**
     * Finds the attendance templates of a station that are still in use, leaving out deleted ones.
     *
     * @param stationId the station ID
     * @return list of templates for the station, in the order they were made
     */
    public List<AttendanceTemplate> findTemplatesByStation(int stationId) {
        return query("""
                SELECT %s FROM attendance_template WHERE station_id = :station_id AND archived_at IS NULL ORDER BY id;""", ATTENDANCE_TEMPLATE_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(AttendanceTemplate.map())
                .all();
    }

    /**
     * Creates a new attendance template for a station.
     *
     * @param stationId the station ID
     * @param name      the template name
     * @return the created template
     */
    public AttendanceTemplate createTemplate(int stationId, String name) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO attendance_template(station_id, name) VALUES(:station_id, :name)
                RETURNING %s;""",
                call().bind("station_id", stationId).bind("name", name),
                AttendanceTemplate.map(),
                ATTENDANCE_TEMPLATE_COLUMNS);
    }

    /**
     * Whether a template of the station in use already carries the name. A deleted template frees its
     * name, as the unique index allows.
     *
     * @param stationId the station
     * @param name      the name
     * @param exceptId  a template to leave out, the one being renamed, or null
     * @return whether another template in use has that name
     */
    public boolean templateNameInUse(int stationId, String name, @Nullable Integer exceptId) {
        return query("""
                        SELECT EXISTS(SELECT 1 FROM attendance_template
                                      WHERE station_id = :station AND name = :name AND archived_at IS NULL
                                        AND id <> coalesce(:except, -1)) AS taken;""")
                .single(call().bind("station", stationId).bind("name", name).bind("except", exceptId))
                .map(row -> row.getBoolean("taken"))
                .first()
                .orElse(false);
    }

    /**
     * Updates the name of an attendance template.
     *
     * @param id   the template ID
     * @param name the new name
     * @return {@code true} if the template was updated
     */
    public boolean updateTemplate(int id, String name) {
        return query("UPDATE attendance_template SET name = :name WHERE id = :id;")
                .single(call().bind("name", name).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Archives an attendance template, which is what deleting one does.
     *
     * <p>Nothing is removed: the template keeps its fields, groups and user types, and every sheet
     * made from it keeps reading them, so its sheets show and count exactly as before. It only leaves
     * every list a template is chosen from, and the appointments, appointment templates and event
     * groups that pointed at it let go of it, as they did when a template was really deleted. An
     * appointment template and an event group also drop the starting values they held for the fields
     * of that sheet, and the fields of an event group their ties to it.
     *
     * @param id the template ID
     * @return {@code true} if a template in use was archived
     */
    public boolean archiveTemplate(int id) {
        return Transactions.call(() -> {
            boolean archived = query("""
                    UPDATE attendance_template
                    SET archived_at = now()
                    WHERE id = :id
                      AND archived_at IS NULL;""").single(call().bind("id", id)).update().changed();
            if (!archived) return false;
            query("UPDATE station_event SET template_id = NULL WHERE template_id = :id;")
                    .single(call().bind("id", id))
                    .update();
            query("UPDATE event_group SET template_id = NULL WHERE template_id = :id;")
                    .single(call().bind("id", id))
                    .update();
            query("""
                    UPDATE event_group_field
                    SET attendance_field_id = NULL
                    WHERE attendance_field_id IN (SELECT id FROM attendance_template_field WHERE template_id = :id);""").single(call().bind("id", id)).update();
            query("""
                    DELETE FROM event_group_field_default d
                    USING attendance_template_field f
                    WHERE f.id = d.field_id
                      AND f.template_id = :id;""").single(call().bind("id", id)).delete();
            query("""
                    DELETE FROM event_template_field_default d
                    USING event_template t
                    WHERE t.id = d.template_id
                      AND t.attendance_template_id = :id;""").single(call().bind("id", id)).delete();
            query("UPDATE event_template SET attendance_template_id = NULL WHERE attendance_template_id = :id;")
                    .single(call().bind("id", id))
                    .update();
            return true;
        });
    }

    /**
     * Finds the fields of a template that are still in use, ordered by position, leaving out the
     * deleted ones that are only kept for the sheets that answered them.
     *
     * @param templateId the template ID
     * @return the fields a new sheet gets and the template is configured with
     */
    public List<AttendanceTemplateField> findTemplateFields(int templateId) {
        return query("""
                SELECT %s
                FROM attendance_template_field
                WHERE template_id = :template_id
                  AND archived_at IS NULL
                ORDER BY position, id;""", ATTENDANCE_TEMPLATE_FIELD_COLUMNS)
                .single(call().bind("template_id", templateId))
                .map(AttendanceTemplateField.map())
                .all();
    }

    /**
     * The ids of every field in use on a sheet of the station that is in use.
     *
     * @param stationId the station
     * @return the field ids
     */
    public Set<Integer> findFieldIdsOfStation(int stationId) {
        return new HashSet<>(query("""
                SELECT f.id
                FROM attendance_template_field f
                    JOIN attendance_template t ON t.id = f.template_id
                WHERE t.station_id = :station_id
                  AND t.archived_at IS NULL
                  AND f.archived_at IS NULL;""")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getInt("id"))
                .all());
    }

    /**
     * Finds the fields a sheet shows: the fields of its template in use, and the deleted ones the
     * sheet answered before they went, so an answer stays readable under its field's name and type.
     *
     * @param sessionId the sheet
     * @return the sheet's fields ordered by position, empty where there is no such sheet
     */
    public List<AttendanceTemplateField> findSheetFields(int sessionId) {
        return query("""
                SELECT %s
                FROM attendance_template_field f
                WHERE f.template_id = (SELECT template_id FROM attendance_session WHERE id = :session_id)
                  AND (f.archived_at IS NULL
                    OR EXISTS (SELECT 1
                               FROM attendance_session_field a
                               WHERE a.session_id = :session_id
                                 AND a.field_id = f.id))
                ORDER BY f.position, f.id;""", ATTENDANCE_TEMPLATE_FIELD_COLUMNS)
                .single(call().bind("session_id", sessionId))
                .map(AttendanceTemplateField.map())
                .all();
    }

    /**
     * Whether a field of a template was deleted and is only kept for the sheets that answered it.
     *
     * @param templateId the template the field belongs to
     * @param fieldId    the field
     * @return true where the field is archived, false where it is in use or not on that template
     */
    public boolean isFieldArchived(int templateId, int fieldId) {
        return SqlSupport.exists("""
                SELECT 1
                FROM attendance_template_field
                WHERE id = :id
                  AND template_id = :template_id
                  AND archived_at IS NOT NULL;""", call().bind("id", fieldId).bind("template_id", templateId));
    }

    /**
     * Creates a new field for a template.
     *
     * @param templateId the template ID
     * @param name       field display name
     * @param fieldType  the type of field
     * @param config     JSONB configuration string
     * @param position   ordering position
     */
    public void createTemplateField(
            int templateId, String name, FieldType fieldType, AttendanceFieldConfig config, int position) {
        query("""
                INSERT
                INTO
                    attendance_template_field(template_id, name, field_type, config, position)
                VALUES
                    (:template_id, :name, :field_type, :config::JSONB, :position);""")
                .single(call().bind("template_id", templateId)
                        .bind("name", name)
                        .bind("field_type", fieldType)
                        .bind("config", config.toJson())
                        .bind("position", position))
                .insert();
    }

    /**
     * Updates a field of a template that is still in use.
     *
     * @param templateId the template the field belongs to
     * @param id         the field ID
     * @param name       new display name
     * @param fieldType  new field type
     * @param config     new JSONB configuration
     * @param position   new ordering position
     * @return {@code true} if a field of that template in use was updated
     */
    public boolean updateTemplateField(
            int templateId, int id, String name, FieldType fieldType, AttendanceFieldConfig config, int position) {
        return query("""
                UPDATE attendance_template_field
                SET
                    name       = :name,
                    field_type = :field_type,
                    config     = :config::JSONB,
                    position   = :position
                WHERE id = :id
                  AND template_id = :template_id
                  AND archived_at IS NULL;""")
                .single(call().bind("name", name)
                        .bind("field_type", fieldType)
                        .bind("config", config.toJson())
                        .bind("position", position)
                        .bind("id", id)
                        .bind("template_id", templateId))
                .update()
                .changed();
    }

    /**
     * Archives a field of a template, which is what deleting one does.
     *
     * <p>The field and every answer given to it stay, so the sheets that answered it show and export
     * the answer as before. It leaves the template's configuration and every new sheet, and what
     * pointed at it for new work lets go of it, as it did when a field was really deleted: an
     * appointment's or appointment template's starting value for it is removed, and appointment and appointment template
     * questions tied to it are untied.
     *
     * @param templateId the template the field belongs to
     * @param id         the field ID
     * @return {@code true} if a field of that template in use was archived
     */
    public boolean archiveTemplateField(int templateId, int id) {
        return Transactions.call(() -> {
            boolean archived = query("""
                    UPDATE attendance_template_field
                    SET archived_at = now()
                    WHERE id = :id
                      AND template_id = :template_id
                      AND archived_at IS NULL;""")
                    .single(call().bind("id", id).bind("template_id", templateId))
                    .update()
                    .changed();
            if (!archived) return false;
            query("DELETE FROM event_field_default WHERE field_id = :id;")
                    .single(call().bind("id", id))
                    .delete();
            query("DELETE FROM event_template_field_default WHERE field_id = :id;")
                    .single(call().bind("id", id))
                    .delete();
            query("UPDATE event_field SET attendance_field_id = NULL WHERE attendance_field_id = :id;")
                    .single(call().bind("id", id))
                    .update();
            query("UPDATE event_template_field SET attendance_field_id = NULL WHERE attendance_field_id = :id;")
                    .single(call().bind("id", id))
                    .update();
            query("UPDATE event_group_field SET attendance_field_id = NULL WHERE attendance_field_id = :id;")
                    .single(call().bind("id", id))
                    .update();
            return true;
        });
    }

    /**
     * Finds all group associations for a template, ordered by position.
     *
     * @param templateId the template ID
     * @return list of template group associations
     */
    public List<TemplateGroup> findTemplateGroups(int templateId) {
        return query(
                        "SELECT group_id, position FROM attendance_template_group WHERE template_id = :template_id ORDER BY position;")
                .single(call().bind("template_id", templateId))
                .map(row -> new TemplateGroup(row.getInt("group_id"), row.getInt("position")))
                .all();
    }

    /**
     * Replaces all group associations for a template with the given list.
     *
     * @param templateId the template ID
     * @param groups     the new group associations to set
     */
    public void setTemplateGroups(int templateId, List<TemplateGroup> groups) {
        query("DELETE FROM attendance_template_group WHERE template_id = :template_id;")
                .single(call().bind("template_id", templateId))
                .delete();
        for (TemplateGroup group : groups) {
            query(
                            "INSERT INTO attendance_template_group(template_id, group_id, position) VALUES(:template_id, :group_id, :position);")
                    .single(call().bind("template_id", templateId)
                            .bind("group_id", group.groupId())
                            .bind("position", group.position()))
                    .insert();
        }
    }

    /**
     * The user types a template expects on its sheets besides the members of its groups.
     *
     * @param templateId the template ID
     * @return the user types, in their declared order, empty where the template names none
     */
    public Set<StationUserType> findTemplateUserTypes(int templateId) {
        return query("""
                        SELECT user_type
                        FROM attendance_template_user_type
                        WHERE template_id = :template_id;""")
                .single(call().bind("template_id", templateId))
                .map(row -> row.getEnum("user_type", StationUserType.class))
                .all()
                .stream()
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(StationUserType.class)));
    }

    /**
     * Replaces the user types a template expects.
     *
     * @param templateId the template ID
     * @param userTypes  the user types to expect, empty to expect nobody by type
     */
    public void setTemplateUserTypes(int templateId, Set<StationUserType> userTypes) {
        query("DELETE FROM attendance_template_user_type WHERE template_id = :template_id;")
                .single(call().bind("template_id", templateId))
                .delete();
        for (StationUserType userType : userTypes) {
            query("""
                    INSERT INTO attendance_template_user_type(template_id, user_type)
                    VALUES(:template_id, :user_type);""")
                    .single(call().bind("template_id", templateId).bind("user_type", userType))
                    .insert();
        }
    }

    /**
     * Whom a sheet was set up to expect when it was started.
     *
     * @param sessionId the session ID
     * @return the user types and groups, the groups in the order they were chosen; naming nobody
     *     where the sheet was left to its template
     */
    public SessionAudience findSessionAudience(int sessionId) {
        var rows = query("""
                        SELECT user_type, group_id
                        FROM attendance_session_audience
                        WHERE session_id = :session_id
                        ORDER BY position;""")
                .single(call().bind("session_id", sessionId))
                .map(row -> new AudienceRow(
                        row.getString("user_type") == null ? null : row.getEnum("user_type", StationUserType.class),
                        row.getObject("group_id", Integer.class)))
                .all();
        return new SessionAudience(
                rows.stream()
                        .map(AudienceRow::userType)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet()),
                rows.stream().map(AudienceRow::groupId).filter(Objects::nonNull).toList());
    }

    /**
     * Records whom a sheet was set up to expect, replacing what it was set up with before.
     *
     * @param sessionId the session ID
     * @param audience  the user types and groups, the groups in the order they were chosen
     */
    public void setSessionAudience(int sessionId, SessionAudience audience) {
        query("DELETE FROM attendance_session_audience WHERE session_id = :session_id;")
                .single(call().bind("session_id", sessionId))
                .delete();
        for (StationUserType userType : audience.userTypes()) {
            query("""
                    INSERT INTO attendance_session_audience(session_id, user_type)
                    VALUES(:session_id, :user_type);""")
                    .single(call().bind("session_id", sessionId).bind("user_type", userType))
                    .insert();
        }
        int position = 0;
        for (int groupId : audience.groupIds()) {
            query("""
                    INSERT INTO attendance_session_audience(session_id, group_id, position)
                    VALUES(:session_id, :group_id, :position)
                    ON CONFLICT DO NOTHING;""")
                    .single(call().bind("session_id", sessionId)
                            .bind("group_id", groupId)
                            .bind("position", position++))
                    .insert();
        }
    }

    /** One row of a sheet's audience, which names either a user type or a group. */
    private record AudienceRow(StationUserType userType, Integer groupId) {}

    /**
     * Finds an attendance session by its ID.
     *
     * @param id the session ID
     * @return the session if found
     */
    public Optional<AttendanceSession> findSessionById(int id) {
        return SqlSupport.findById("attendance_session", ATTENDANCE_SESSION_COLUMNS, id, AttendanceSession.map());
    }

    /**
     * Finds all sessions for a template, ordered by creation date descending.
     *
     * @param templateId the template ID
     * @return list of sessions
     */
    public List<AttendanceSession> findSessionsByTemplate(int templateId) {
        return query("""
                SELECT %s
                FROM attendance_session
                WHERE template_id = :template_id
                ORDER BY created_at DESC;""", ATTENDANCE_SESSION_COLUMNS)
                .single(call().bind("template_id", templateId))
                .map(AttendanceSession.map())
                .all();
    }

    /**
     * Finds session summaries with attendance counts for all sessions in a station.
     *
     * <p>Newest date first, by when the appointment was rather than by when somebody wrote it down.
     * A sheet filled in weeks later is an ordinary thing, and ordering by the writing put it among
     * this week's while showing a date from July.
     *
     * <p>A search keeps the sheets whose own title or whose template's name holds the text, in any
     * case. Sheets of the same moment come newest written first, so a page never splits them
     * differently from one request to the next.
     *
     * @param stationId the station ID
     * @param search    the text to look for, null for every sheet
     * @param limit     how many sheets the page holds
     * @param offset    how many sheets to pass over before the page begins
     * @return list of session summaries with present/absent/declined/unconfirmed counts
     */
    public List<SessionSummary> findSessionSummariesByStation(
            int stationId, @Nullable String search, int limit, int offset) {
        return query("""
                SELECT %s,
                       count(e.id) FILTER (WHERE e.status = 'PRESENT') AS present_count,
                       count(e.id) FILTER (WHERE e.status = 'ABSENT') AS absent_count,
                       count(e.id) FILTER (WHERE e.status = 'DECLINED') AS declined_count,
                       count(e.id) FILTER (WHERE e.status = 'UNCONFIRMED') AS unconfirmed_count
                FROM attendance_session s
                JOIN attendance_template t ON t.id = s.template_id
                LEFT JOIN attendance_entry e ON e.session_id = s.id
                WHERE t.station_id = :station_id
                  AND (:search::TEXT IS NULL
                       OR s.title ILIKE '%%' || :search || '%%'
                       OR t.name ILIKE '%%' || :search || '%%')
                GROUP BY s.id
                ORDER BY s.start_time DESC, s.id DESC
                LIMIT :limit OFFSET :offset;""", SqlSupport.alias("s", ATTENDANCE_SESSION_COLUMNS))
                .single(call().bind("station_id", stationId)
                        .bind("search", search)
                        .bind("limit", limit)
                        .bind("offset", offset))
                .map(row -> new SessionSummary(
                        row.getInt("id"),
                        row.getInt("template_id"),
                        row.get("start_time", INSTANT_TIMESTAMP),
                        row.get("end_time", INSTANT_TIMESTAMP),
                        row.get("created_at", INSTANT_TIMESTAMP),
                        row.getObject("event_id", Integer.class),
                        row.getString("title"),
                        row.getInt("present_count"),
                        row.getInt("absent_count"),
                        row.getInt("declined_count"),
                        row.getInt("unconfirmed_count")))
                .all();
    }

    /**
     * Finds the session an appointment has on one day.
     *
     * <p>A repeating appointment is one row that comes round again and again, so its sheets are distinguished
     * by the day they run on. Asked for the appointment alone, this answered with the sheet of
     * its first occurrence, and every later date opened that one instead of its own.
     *
     * @param eventId the event ID
     * @param from    the first moment of the day, on the station's clock
     * @param until   the first moment of the next day
     * @return the session if found
     */
    public Optional<AttendanceSession> findSessionByEventOnDay(int eventId, Instant from, Instant until) {
        return query("""
                SELECT %s FROM attendance_session
                WHERE event_id = :event_id AND start_time >= :from AND start_time < :until
                ORDER BY created_at DESC LIMIT 1;""", ATTENDANCE_SESSION_COLUMNS)
                .single(call().bind("event_id", eventId)
                        .bind("from", from, INSTANT_TIMESTAMP)
                        .bind("until", until, INSTANT_TIMESTAMP))
                .map(AttendanceSession.map())
                .first();
    }

    /**
     * Creates a new attendance session.
     *
     * @param templateId the template this session is based on
     * @param startTime  session start time
     * @param endTime    session end time
     * @param eventId    optional linked event ID
     * @param title      session title
     * @param countedMinutes what a whole presence counts as, null where the times decide
     * @return the created session
     */
    public AttendanceSession createSession(
            int templateId,
            Instant startTime,
            Instant endTime,
            @Nullable Integer eventId,
            @Nullable String title,
            @Nullable Integer countedMinutes) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO attendance_session(template_id, start_time, end_time, event_id, title, counted_minutes)
                VALUES(:template_id, :start_time, :end_time, :event_id, :title, :counted_minutes)
                RETURNING %s;""",
                call().bind("template_id", templateId)
                        .bind("start_time", startTime, INSTANT_TIMESTAMP)
                        .bind("end_time", endTime, INSTANT_TIMESTAMP)
                        .bind("event_id", eventId)
                        .bind("title", title)
                        .bind("counted_minutes", countedMinutes),
                AttendanceSession.map(),
                ATTENDANCE_SESSION_COLUMNS);
    }

    /**
     * Updates an attendance session's times, title, what it counts as and how a billed report counts its caregivers.
     *
     * @param id             the session ID
     * @param startTime      new start time
     * @param endTime        new end time
     * @param title          new title
     * @param countedMinutes what a whole presence counts as, null to let the times decide again
     * @param billAllCaregivers whether every caregiver present bills all their hours, null to keep what is set
     * @return {@code true} if the session was updated
     */
    public boolean updateSession(
            int id,
            Instant startTime,
            Instant endTime,
            @Nullable String title,
            @Nullable Integer countedMinutes,
            @Nullable Boolean billAllCaregivers) {
        return query("""
                        UPDATE attendance_session
                        SET start_time = :start_time,
                            end_time = :end_time,
                            title = :title,
                            counted_minutes = :counted_minutes,
                            bill_all_caregivers = coalesce(:bill_all_caregivers, bill_all_caregivers)
                        WHERE id = :id;""")
                .single(call().bind("start_time", startTime, INSTANT_TIMESTAMP)
                        .bind("end_time", endTime, INSTANT_TIMESTAMP)
                        .bind("title", title)
                        .bind("counted_minutes", countedMinutes)
                        .bind("bill_all_caregivers", billAllCaregivers)
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Reopens a frozen sheet until the given moment, clearing any deliberate closing.
     *
     * <p>Both columns are written together on purpose: a sheet closed by hand outranks a reopening,
     * so leaving the closing in place would make the reopening do nothing.
     *
     * @param id            the session ID
     * @param unlockedUntil when the reopening runs out
     * @return {@code true} if the session was reopened
     */
    public boolean unlockSession(int id, Instant unlockedUntil) {
        return query("UPDATE attendance_session SET unlocked_until = :unlocked_until, locked_at = NULL WHERE id = :id;")
                .single(call().bind("unlocked_until", unlockedUntil, INSTANT_TIMESTAMP)
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Closes a sheet at the given moment, whatever its age and whatever reopening was running.
     *
     * @param id       the session ID
     * @param lockedAt the moment it was closed
     * @return {@code true} if the session was closed
     */
    public boolean lockSession(int id, Instant lockedAt) {
        return query("UPDATE attendance_session SET locked_at = :locked_at WHERE id = :id;")
                .single(call().bind("locked_at", lockedAt, INSTANT_TIMESTAMP).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Deletes an attendance session by its ID.
     *
     * @param id the session ID
     * @return {@code true} if the session was deleted
     */
    public boolean deleteSession(int id) {
        return SqlSupport.deleteById("attendance_session", id);
    }

    /**
     * Finds all field values for a session.
     *
     * @param sessionId the session ID
     * @return list of session field values
     */
    public List<AttendanceSessionField> findSessionFields(int sessionId) {
        return query("SELECT session_id, field_id, value FROM attendance_session_field WHERE session_id = :session_id;")
                .single(call().bind("session_id", sessionId))
                .map(AttendanceSessionField.map())
                .all();
    }

    /**
     * Upserts a field value for a session. Inserts or updates on conflict.
     *
     * @param sessionId the session ID
     * @param fieldId   the template field ID
     * @param value     the JSONB value to store
     */
    public void setSessionField(int sessionId, int fieldId, String value) {
        query("""
                INSERT
                INTO
                    attendance_session_field(session_id, field_id, value)
                VALUES
                    (:session_id, :field_id, :value::JSONB)
                ON CONFLICT (session_id, field_id) DO UPDATE SET
                    value = excluded.value;""")
                .single(call().bind("session_id", sessionId)
                        .bind("field_id", fieldId)
                        .bind("value", value))
                .insert();
    }

    /**
     * Deletes a specific field value from a session.
     *
     * @param sessionId the session ID
     * @param fieldId   the field ID
     */
    public void deleteSessionField(int sessionId, int fieldId) {
        query("DELETE FROM attendance_session_field WHERE session_id = :session_id AND field_id = :field_id;")
                .single(call().bind("session_id", sessionId).bind("field_id", fieldId))
                .delete()
                .changed();
    }

    /**
     * Finds all attendance entries for a session, ordered by member name.
     *
     * @param sessionId the session ID
     * @return list of attendance entries
     */
    public List<AttendanceEntry> findEntries(int sessionId) {
        return query("""
                SELECT %s
                FROM attendance_entry e
                JOIN station_member sm ON sm.id = e.member_id
                LEFT JOIN account a ON a.id = sm.account_id
                WHERE e.session_id = :session_id
                ORDER BY %s;""", SqlSupport.alias("e", ATTENDANCE_ENTRY_COLUMNS), MemberNameSql.order("sm", "a"))
                .single(call().bind("session_id", sessionId))
                .map(AttendanceEntry.map())
                .all();
    }

    /**
     * Finds a specific attendance entry for a member in a session.
     *
     * @param sessionId the session ID
     * @param memberId  the member ID
     * @return the entry if found
     */
    public Optional<AttendanceEntry> findEntry(int sessionId, int memberId) {
        return query("""
                SELECT %s
                FROM attendance_entry
                WHERE session_id = :session_id
                  AND member_id = :member_id;""", ATTENDANCE_ENTRY_COLUMNS)
                .single(call().bind("session_id", sessionId).bind("member_id", memberId))
                .map(AttendanceEntry.map())
                .first();
    }

    /**
     * Finds an attendance entry by its ID.
     *
     * @param id the entry ID
     * @return the entry if found
     */
    public Optional<AttendanceEntry> findEntryById(int id) {
        return SqlSupport.findById("attendance_entry", ATTENDANCE_ENTRY_COLUMNS, id, AttendanceEntry.map());
    }

    /**
     * Finds all attendance entries for a specific member across all sessions.
     *
     * @param memberId the member ID
     * @return list of attendance entries
     */
    public List<AttendanceEntry> findEntriesByMember(int memberId) {
        return query("""
                SELECT %s FROM attendance_entry WHERE member_id = :member_id;""", ATTENDANCE_ENTRY_COLUMNS)
                .single(call().bind("member_id", memberId))
                .map(AttendanceEntry.map())
                .all();
    }

    /**
     * Creates a new attendance entry for a member in a session.
     *
     * @param sessionId the session ID
     * @param memberId  the member ID
     * @param status    initial attendance status
     * @param source    how the entry was created
     */
    public void createEntry(
            int sessionId, int memberId, AttendanceEntry.AttendanceStatus status, AttendanceEntry.EntrySource source) {
        query(
                        "INSERT INTO attendance_entry(session_id, member_id, status, source) VALUES(:session_id, :member_id, :status, :source);")
                .single(call().bind("session_id", sessionId)
                        .bind("member_id", memberId)
                        .bind("status", status)
                        .bind("source", source))
                .insert();
    }

    /**
     * Records whether the person on this row did the preparation and follow-up their sheet's rules
     * would credit them with.
     *
     * @param id   the entry ID
     * @param skip true where they did not
     * @return {@code true} if the entry was updated
     */
    public boolean setSkipExtraTime(int id, boolean skip) {
        return query("UPDATE attendance_entry SET skip_extra_time = :skip WHERE id = :id;")
                .single(call().bind("skip", skip).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Records the check-in time for an attendance entry.
     *
     * @param id      the entry ID
     * @param checkIn the check-in timestamp
     * @return {@code true} if the entry was updated
     */
    public boolean checkIn(int id, Instant checkIn) {
        return query("UPDATE attendance_entry SET check_in = :check_in WHERE id = :id;")
                .single(call().bind("check_in", checkIn, INSTANT_TIMESTAMP).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Records the check-out time for an attendance entry.
     *
     * @param id       the entry ID
     * @param checkOut the check-out timestamp
     * @return {@code true} if the entry was updated
     */
    public boolean checkOut(int id, Instant checkOut) {
        return query("UPDATE attendance_entry SET check_out = :check_out WHERE id = :id;")
                .single(call().bind("check_out", checkOut, INSTANT_TIMESTAMP).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Resets check-in and check-out times to {@code null} for an attendance entry.
     *
     * @param id the entry ID
     * @return {@code true} if the entry was updated
     */
    public boolean resetTimes(int id) {
        return query("UPDATE attendance_entry SET check_in = NULL, check_out = NULL WHERE id = :id;")
                .single(call().bind("id", id))
                .update()
                .changed();
    }

    /**
     * Updates the attendance status of an entry.
     *
     * @param id     the entry ID
     * @param status the new status
     * @return {@code true} if the entry was updated
     */
    public boolean updateEntryStatus(int id, AttendanceEntry.AttendanceStatus status) {
        return query("UPDATE attendance_entry SET status = :status WHERE id = :id;")
                .single(call().bind("status", status).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Deletes an attendance entry by its ID.
     *
     * @param id the entry ID
     * @return {@code true} if the entry was deleted
     */
    public boolean deleteEntry(int id) {
        return SqlSupport.deleteById("attendance_entry", id);
    }

    /**
     * Finds all sessions for a station within a time range, ordered by start time.
     *
     * @param stationId the station ID
     * @param from      start of the range (inclusive)
     * @param to        end of the range (exclusive)
     * @return list of sessions in the range
     */
    public List<AttendanceSession> findSessionsByStationInRange(int stationId, Instant from, Instant to) {
        return query("""
                SELECT %s
                FROM attendance_session s
                JOIN attendance_template t ON t.id = s.template_id
                WHERE t.station_id = :station_id
                  AND s.start_time >= :from_time
                  AND s.start_time < :to_time
                ORDER BY s.start_time;""", SqlSupport.alias("s", ATTENDANCE_SESSION_COLUMNS))
                .single(call().bind("station_id", stationId)
                        .bind("from_time", from, INSTANT_TIMESTAMP)
                        .bind("to_time", to, INSTANT_TIMESTAMP))
                .map(AttendanceSession.map())
                .all();
    }

    public List<AttendanceSession> findRecentSessions(int stationId, int limit) {
        return query("""
                SELECT %s
                FROM attendance_session s
                JOIN attendance_template t ON t.id = s.template_id
                WHERE t.station_id = :station_id
                ORDER BY s.start_time DESC
                LIMIT :limit;""", SqlSupport.alias("s", ATTENDANCE_SESSION_COLUMNS))
                .single(call().bind("station_id", stationId).bind("limit", limit))
                .map(AttendanceSession.map())
                .all();
    }

    /**
     * Finds all member IDs in a station that have a specific user type.
     *
     * @param stationId the station ID
     * @param userType  the user type to filter by
     * @return list of member IDs
     */
    public List<Integer> findMemberIdsByUserType(int stationId, StationUserType userType) {
        return query("""
                SELECT sm.id
                FROM station_member sm
                WHERE sm.station_id = :station_id AND sm.user_type = :user_type;""")
                .single(call().bind("station_id", stationId).bind("user_type", userType))
                .map(row -> row.getInt("id"))
                .all();
    }

    /**
     * Finds all member IDs belonging to a specific group.
     *
     * @param groupId the group ID
     * @return list of member IDs
     */
    public List<Integer> findMemberIdsByGroup(int groupId) {
        return query("""
                SELECT member_id FROM member_group_entry WHERE group_id = :group_id;""")
                .single(call().bind("group_id", groupId))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * Finds all report presets for a station, ordered by name.
     *
     * @param stationId the station ID
     * @return list of report presets
     */
    public List<AttendanceReportPreset> findPresets(int stationId) {
        return query("""
                SELECT %s FROM attendance_report_preset WHERE station_id = :station_id ORDER BY name;""", ATTENDANCE_REPORT_PRESET_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(AttendanceReportPreset.map())
                .all();
    }

    /**
     * Creates a new report preset for a station.
     *
     * @param stationId the station ID
     * @param name      preset display name
     * @param userTypes every user type the filter selects
     * @param groupIds  every group the filter selects
     * @param period    time period granularity
     * @param rounding  hour rounding mode
     * @param key       the caregiver key the report is billed with, or {@code null} for none
     * @return the created preset
     */
    public AttendanceReportPreset createPreset(
            int stationId,
            String name,
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            String period,
            String rounding,
            @Nullable CaregiverKey key) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO attendance_report_preset(station_id, name, user_types, group_ids, period, rounding,
                                                     child_user_types, child_group_ids, children_per_caregiver,
                                                     first_group_caregivers, list_participants)
                VALUES(:station_id, :name, :user_types, :group_ids, :period, :rounding,
                       :child_user_types, :child_group_ids, :children_per_caregiver, :first_group_caregivers,
                       :list_participants)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("name", name)
                        .bind("user_types", userTypes.stream().map(Enum::name).toList(), PostgreSqlTypes.TEXT)
                        .bind("group_ids", groupIds, PostgreSqlTypes.INTEGER)
                        .bind("period", period)
                        .bind("rounding", rounding)
                        .bind(
                                "child_user_types",
                                key == null
                                        ? List.<String>of()
                                        : key.childTypes().stream()
                                                .map(Enum::name)
                                                .toList(),
                                PostgreSqlTypes.TEXT)
                        .bind(
                                "child_group_ids",
                                key == null ? List.<Integer>of() : key.childGroupIds(),
                                PostgreSqlTypes.INTEGER)
                        .bind("children_per_caregiver", key == null ? null : key.childrenPerCaregiver())
                        .bind(
                                "first_group_caregivers",
                                key == null ? CaregiverKey.DEFAULT_FIRST_GROUP_CAREGIVERS : key.firstGroupCaregivers())
                        .bind("list_participants", key != null && key.listParticipants()),
                AttendanceReportPreset.map(),
                ATTENDANCE_REPORT_PRESET_COLUMNS);
    }

    /**
     * Deletes a report preset by its ID.
     *
     * @param id the preset ID
     * @return {@code true} if the preset was deleted
     */
    public boolean deletePreset(int id) {
        return SqlSupport.deleteById("attendance_report_preset", id);
    }

    /**
     * Creates a new absence record for a member.
     *
     * @param memberId    the member ID
     * @param absentFrom  start date of the absence
     * @param absentUntil end date of the absence
     * @param reason      optional reason for the absence
     * @param createdBy   optional ID of the member who created the absence (for managed members)
     * @return the created absence
     */
    public MemberAbsence createAbsence(
            int memberId,
            LocalDate absentFrom,
            LocalDate absentUntil,
            @Nullable String reason,
            @Nullable Integer createdBy) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO member_absence(member_id, absent_from, absent_until, reason, created_by)
                VALUES(:member_id, :absent_from, :absent_until, :reason, :created_by)
                RETURNING %s;""",
                call().bind("member_id", memberId)
                        .bind("absent_from", absentFrom)
                        .bind("absent_until", absentUntil)
                        .bind("reason", reason)
                        .bind("created_by", createdBy),
                MemberAbsence.map(),
                MEMBER_ABSENCE_COLUMNS);
    }

    /**
     * Finds an absence record by its ID.
     *
     * @param id the absence ID
     * @return the absence if found
     */
    public Optional<MemberAbsence> findAbsenceById(int id) {
        return SqlSupport.findById("member_absence", MEMBER_ABSENCE_COLUMNS, id, MemberAbsence.map());
    }

    /**
     * Finds all absences for a member, ordered by end date descending.
     *
     * @param memberId the member ID
     * @return list of absences
     */
    public List<MemberAbsence> findAbsencesByMember(int memberId) {
        return query("""
                SELECT %s FROM member_absence WHERE member_id = :member_id ORDER BY absent_until DESC;""", MEMBER_ABSENCE_COLUMNS)
                .single(call().bind("member_id", memberId))
                .map(MemberAbsence.map())
                .all();
    }

    /**
     * Finds all currently active absences for a station (where today falls within the absence range).
     *
     * @param stationId the station ID
     * @return list of active absences
     */
    public List<MemberAbsence> findActiveAbsencesByStation(int stationId) {
        return query("""
                SELECT %s
                FROM member_absence ma
                    JOIN station_member sm ON ma.member_id = sm.id
                WHERE sm.station_id = :station_id
                  AND ma.absent_from <= current_date
                  AND ma.absent_until >= current_date
                ORDER BY ma.absent_until;""", SqlSupport.alias("ma", MEMBER_ABSENCE_COLUMNS))
                .single(call().bind("station_id", stationId))
                .map(MemberAbsence.map())
                .all();
    }

    /**
     * Finds all absences for a station that are active on a specific date.
     *
     * @param stationId the station ID
     * @param date      the date to check
     * @return list of absences active on the given date
     */
    public List<MemberAbsence> findAbsencesByStationOnDate(int stationId, LocalDate date) {
        return query("""
                SELECT %s
                FROM member_absence ma
                    JOIN station_member sm ON ma.member_id = sm.id
                WHERE sm.station_id = :station_id
                  AND ma.absent_from <= :date
                  AND ma.absent_until >= :date
                ORDER BY ma.absent_until;""", SqlSupport.alias("ma", MEMBER_ABSENCE_COLUMNS))
                .single(call().bind("station_id", stationId).bind("date", date))
                .map(MemberAbsence.map())
                .all();
    }

    /**
     * Checks whether a member has an active absence today.
     *
     * @param memberId the member ID
     * @return {@code true} if the member is currently absent
     */
    public boolean isAbsent(int memberId) {
        return SqlSupport.exists("""
                SELECT 1 FROM member_absence WHERE member_id = :member_id AND absent_from <= current_date AND absent_until >= current_date LIMIT 1;""", call().bind("member_id", memberId));
    }

    /**
     * Deletes an absence record by its ID.
     *
     * @param id the absence ID
     * @return {@code true} if the absence was deleted
     */
    public boolean deleteAbsence(int id) {
        return SqlSupport.deleteById("member_absence", id);
    }

    /**
     * Deletes all absence records that have expired (end date before today).
     *
     * @return {@code true} if any absences were deleted
     */
    public boolean deleteExpiredAbsences() {
        return query("DELETE FROM member_absence WHERE absent_until < current_date;")
                .single()
                .delete()
                .changed();
    }

    /**
     * Deletes all absence records for a specific member.
     *
     * @param memberId the member ID
     */
    public void deleteAbsencesByMember(int memberId) {
        query("DELETE FROM member_absence WHERE member_id = :member_id;")
                .single(call().bind("member_id", memberId))
                .delete();
    }
}

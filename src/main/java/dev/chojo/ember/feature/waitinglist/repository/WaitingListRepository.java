/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.waitinglist.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.legal.entity.ConsentProof;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.waitinglist.entity.GuardianInput;
import dev.chojo.ember.feature.waitinglist.entity.WaitingList;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListAnswer;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListDeadlines;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListEntry;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListEntryGuardian;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListEntryStatus;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListEntryValue;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListField;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListFieldConfig;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListInvitation;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListInvite;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListVisitor;
import dev.chojo.ember.feature.waitinglist.entity.WaitlistVerificationToken;
import dev.chojo.ember.util.sql.SqlSupport;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static dev.chojo.ember.util.sql.SqlSupport.alias;
import static dev.chojo.ember.util.sql.SqlSupport.count;
import static dev.chojo.ember.util.sql.SqlSupport.deleteById;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

@Singleton
public class WaitingListRepository {

    private static final String WAITING_LIST_COLUMNS = """
            id, station_id, name, description, scoring_formula, confirm_interval_days, created_at, \
            visible_fields, testing_group_id, join_group_id, join_tag_id, join_user_type, attendance_threshold, public, \
            sends_mail, min_age_register, min_age_join""";
    private static final String WAITING_LIST_FIELD_COLUMNS =
            "id, list_id, name, field_type, config, position, required, public";
    private static final String WAITING_LIST_INVITE_COLUMNS =
            "id, list_id, code, max_uses, uses, expires_at, created_at";
    private static final String WAITING_LIST_ENTRY_COLUMNS = """
            id, list_id, firstname, lastname, parent_name, email, access_token, status, confirmed_at, \
            reminder_sent_at, created_at, notes, member_id, invited_at, testing_at, joined_at, \
            withdrawn_at, attendance_count, invitation_round, invited_message, invitation_answer, \
            invitation_answered_at, invitation_answer_note, invitation_answer_position, trial_message, \
            invitation_mailed_at, invitation_dates_gone_at, \
            (SELECT jsonb_agg(jsonb_build_object(
                        'position', invitation_option.position,
                        'event_id', invitation_option.event_id,
                        'event_date', invitation_option.event_date,
                        'arrival_time', invitation_option.arrival_time,
                        'event_name', invitation_event.name)
                    ORDER BY invitation_option.position)::TEXT
             FROM waiting_list_invitation_option invitation_option
             JOIN station_event invitation_event ON invitation_event.id = invitation_option.event_id
             WHERE invitation_option.entry_id = waiting_list_entry.id) AS invitation_options""";

    /**
     * The dates of the trial period, counted off the attendance sheets themselves.
     *
     * <p>A number kept beside the entry only ever went up, and only when somebody pressed the button
     * on the sheet: a mark taken back left it standing, a sheet thrown away left it standing, and
     * every other way of being written down as present, from an appointment or from a field that
     * attends by itself, never reached it at all. Reading it off the sheets makes the count match what
     * the sheets show.
     *
     * <p>The trial period is a stretch of time rather than a status: it begins when the entry moves
     * to testing and ends when whoever it is about joins or withdraws. A date outside that stretch
     * belongs to no trial and is counted towards none.
     */
    private static final String TRIAL_ATTENDANCE_COUNT = """
            (SELECT count(*)
             FROM attendance_entry trial_entry
             JOIN attendance_session trial_session ON trial_session.id = trial_entry.session_id
             WHERE trial_entry.member_id = waiting_list_entry.member_id
               AND trial_entry.status = 'PRESENT'
               AND waiting_list_entry.testing_at IS NOT NULL
               AND trial_session.start_time >= waiting_list_entry.testing_at
               AND (waiting_list_entry.joined_at IS NULL OR trial_session.start_time < waiting_list_entry.joined_at)
               AND (waiting_list_entry.withdrawn_at IS NULL
                    OR trial_session.start_time < waiting_list_entry.withdrawn_at)) AS attendance_count""";

    /**
     * Who from the station's waiting lists said they come to an appointment on a date: invited
     * entries whose answer is coming, by the date their answer picked.
     *
     * @param stationId the station
     * @param eventId   the appointment
     * @param date      the date of it
     * @return the visitors, by arrival time and name
     */
    public List<WaitingListVisitor> visitors(int stationId, int eventId, LocalDate date) {
        return query("""
                        SELECT entry.id, entry.list_id, list.name AS list_name, entry.firstname, entry.lastname,
                               invitation_option.event_date::TEXT AS event_date,
                               invitation_option.arrival_time::TEXT AS arrival_time
                        FROM waiting_list_entry entry
                        JOIN waiting_list list ON list.id = entry.list_id
                        JOIN waiting_list_invitation_option invitation_option
                             ON invitation_option.entry_id = entry.id
                            AND invitation_option.position = entry.invitation_answer_position
                        WHERE list.station_id = :station
                          AND entry.status = 'INVITED'
                          AND entry.invitation_answer = 'COMING'
                          AND invitation_option.event_id = :event
                          AND invitation_option.event_date = :date::DATE
                        ORDER BY invitation_option.arrival_time NULLS LAST, entry.lastname, entry.firstname;""")
                .single(call().bind("station", stationId).bind("event", eventId).bind("date", date.toString()))
                .map(row -> {
                    String arrival = row.getString("arrival_time");
                    return new WaitingListVisitor(
                            row.getInt("id"),
                            row.getInt("list_id"),
                            row.getString("list_name"),
                            row.getString("firstname"),
                            row.getString("lastname"),
                            LocalDate.parse(row.getString("event_date")),
                            arrival == null ? null : LocalTime.parse(arrival));
                })
                .all();
    }

    /** An entry as it is read, which is the only place the trial dates are counted. */
    private static final String WAITING_LIST_ENTRY_READ_COLUMNS =
            WAITING_LIST_ENTRY_COLUMNS.replace("attendance_count", TRIAL_ATTENDANCE_COUNT);

    private static final String WAITING_LIST_ENTRY_VALUE_COLUMNS = "entry_id, field_id, value";
    private static final String WAITING_LIST_ENTRY_GUARDIAN_COLUMNS =
            "id, entry_id, firstname, lastname, email, phone, position, member_id";
    private static final String WAITLIST_VERIFICATION_TOKEN_COLUMNS = """
            id, token, list_id, firstname, lastname, email, guardians, field_values, notes, \
            created_at, expires_at, consent_proof""";

    public List<WaitingList> findAll() {
        return query("SELECT %s FROM waiting_list ORDER BY created_at DESC;", WAITING_LIST_COLUMNS)
                .single(call())
                .map(WaitingList.map())
                .all();
    }

    public List<WaitingList> findByStation(int stationId) {
        return query(
                        "SELECT %s FROM waiting_list WHERE station_id = :station_id ORDER BY created_at DESC;",
                        WAITING_LIST_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(WaitingList.map())
                .all();
    }

    public Optional<WaitingList> findById(int id) {
        return SqlSupport.findById("waiting_list", WAITING_LIST_COLUMNS, id, WaitingList.map());
    }

    public WaitingList create(
            int stationId,
            String name,
            String description,
            @Nullable String scoringFormula,
            int confirmIntervalDays,
            @Nullable Integer testingGroupId,
            @Nullable Integer joinGroupId,
            int attendanceThreshold,
            boolean isPublic,
            boolean sendsMail,
            @Nullable Integer minAgeRegister,
            @Nullable Integer minAgeJoin) {
        return insertReturning(
                """
                INSERT
                INTO
                    waiting_list
                    (station_id, name, description, scoring_formula, confirm_interval_days,
                     testing_group_id, join_group_id, attendance_threshold, public, sends_mail,
                     min_age_register, min_age_join)
                VALUES
                    (:station_id, :name, :description, :scoring_formula, :confirm_interval_days,
                     :testing_group_id, :join_group_id, :attendance_threshold, :public, :sends_mail,
                     :min_age_register, :min_age_join)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("name", name)
                        .bind("description", description)
                        .bind("scoring_formula", scoringFormula)
                        .bind("confirm_interval_days", confirmIntervalDays)
                        .bind("testing_group_id", testingGroupId)
                        .bind("join_group_id", joinGroupId)
                        .bind("attendance_threshold", attendanceThreshold)
                        .bind("public", isPublic)
                        .bind("sends_mail", sendsMail)
                        .bind("min_age_register", minAgeRegister)
                        .bind("min_age_join", minAgeJoin),
                WaitingList.map(),
                WAITING_LIST_COLUMNS);
    }

    public Optional<WaitingList> update(
            int id,
            String name,
            String description,
            @Nullable String scoringFormula,
            int confirmIntervalDays,
            @Nullable Integer testingGroupId,
            @Nullable Integer joinGroupId,
            int attendanceThreshold,
            boolean isPublic,
            boolean sendsMail,
            @Nullable Integer minAgeRegister,
            @Nullable Integer minAgeJoin) {
        return query("""
                UPDATE waiting_list
                SET
                    name                  = :name,
                    description           = :description,
                    scoring_formula       = :scoring_formula,
                    confirm_interval_days = :confirm_interval_days,
                    testing_group_id      = :testing_group_id,
                    join_group_id         = :join_group_id,
                    attendance_threshold  = :attendance_threshold,
                    public                = :public,
                    sends_mail            = :sends_mail,
                    min_age_register      = :min_age_register,
                    min_age_join          = :min_age_join
                WHERE id = :id
                RETURNING %s;""", WAITING_LIST_COLUMNS)
                .single(call().bind("id", id)
                        .bind("name", name)
                        .bind("description", description)
                        .bind("scoring_formula", scoringFormula)
                        .bind("confirm_interval_days", confirmIntervalDays)
                        .bind("testing_group_id", testingGroupId)
                        .bind("join_group_id", joinGroupId)
                        .bind("attendance_threshold", attendanceThreshold)
                        .bind("public", isPublic)
                        .bind("sends_mail", sendsMail)
                        .bind("min_age_register", minAgeRegister)
                        .bind("min_age_join", minAgeJoin))
                .map(WaitingList.map())
                .first();
    }

    public Optional<WaitingList> updateVisibleFields(int id, String visibleFieldsJson) {
        return query("""
                UPDATE waiting_list SET visible_fields = :visible_fields::JSONB
                WHERE id = :id RETURNING %s;""", WAITING_LIST_COLUMNS)
                .single(call().bind("id", id).bind("visible_fields", visibleFieldsJson))
                .map(WaitingList.map())
                .first();
    }

    /**
     * Sets the tag the list gives everybody it takes in, or clears it with null.
     *
     * @param id    the list
     * @param tagId the tag, already checked to belong to the list's station
     * @return the list as saved, empty where it is gone
     */
    public Optional<WaitingList> setJoinTag(int id, @Nullable Integer tagId) {
        return query("""
                UPDATE waiting_list SET join_tag_id = :join_tag_id
                WHERE id = :id RETURNING %s;""", WAITING_LIST_COLUMNS)
                .single(call().bind("id", id).bind("join_tag_id", tagId))
                .map(WaitingList.map())
                .first();
    }

    public void delete(int id) {
        deleteById("waiting_list", id);
    }

    public Optional<WaitingListField> findFieldById(int id) {
        return SqlSupport.findById("waiting_list_field", WAITING_LIST_FIELD_COLUMNS, id, WaitingListField.map());
    }

    public List<WaitingListField> findFieldsByList(int listId) {
        return query(
                        "SELECT %s FROM waiting_list_field WHERE list_id = :list_id ORDER BY position;",
                        WAITING_LIST_FIELD_COLUMNS)
                .single(call().bind("list_id", listId))
                .map(WaitingListField.map())
                .all();
    }

    public WaitingListField createField(
            int listId,
            String name,
            FieldType fieldType,
            WaitingListFieldConfig config,
            int position,
            boolean required,
            boolean isPublic) {
        return insertReturning(
                """
                INSERT INTO waiting_list_field (list_id, name, field_type, config, position, required, public)
                VALUES (:list_id, :name, :field_type, :config::JSONB, :position, :required, :public)
                RETURNING %s;""",
                call().bind("list_id", listId)
                        .bind("name", name)
                        .bind("field_type", fieldType)
                        .bind("config", config.toJson())
                        .bind("position", position)
                        .bind("required", required)
                        .bind("public", isPublic),
                WaitingListField.map(),
                WAITING_LIST_FIELD_COLUMNS);
    }

    public Optional<WaitingListField> updateField(
            int fieldId,
            String name,
            FieldType fieldType,
            WaitingListFieldConfig config,
            int position,
            boolean required,
            boolean isPublic) {
        return query("""
                UPDATE waiting_list_field
                SET
                    name       = :name,
                    field_type = :field_type,
                    config     = :config::JSONB,
                    position   = :position,
                    required   = :required,
                    public     = :public
                WHERE id = :id
                RETURNING %s;""", WAITING_LIST_FIELD_COLUMNS)
                .single(call().bind("id", fieldId)
                        .bind("name", name)
                        .bind("field_type", fieldType)
                        .bind("config", config.toJson())
                        .bind("position", position)
                        .bind("required", required)
                        .bind("public", isPublic))
                .map(WaitingListField.map())
                .first();
    }

    public void deleteField(int fieldId) {
        deleteById("waiting_list_field", fieldId);
    }

    public List<WaitingListInvite> findInvitesByList(int listId) {
        return query(
                        "SELECT %s FROM waiting_list_invite WHERE list_id = :list_id ORDER BY created_at DESC;",
                        WAITING_LIST_INVITE_COLUMNS)
                .single(call().bind("list_id", listId))
                .map(WaitingListInvite.map())
                .all();
    }

    public WaitingListInvite createInvite(int listId, String code, int maxUses, @Nullable Instant expiresAt) {
        return insertReturning(
                """
                INSERT
                INTO
                    waiting_list_invite
                    (list_id, code, max_uses, expires_at)
                VALUES
                    (:list_id, :code, :max_uses, :expires_at)
                RETURNING %s;""",
                call().bind("list_id", listId)
                        .bind("code", code)
                        .bind("max_uses", maxUses)
                        .bind("expires_at", expiresAt, INSTANT_TIMESTAMP),
                WaitingListInvite.map(),
                WAITING_LIST_INVITE_COLUMNS);
    }

    public void incrementInviteUses(int inviteId) {
        query("UPDATE waiting_list_invite SET uses = uses + 1 WHERE id = :id;")
                .single(call().bind("id", inviteId))
                .update();
    }

    public Optional<WaitingListInvite> findInviteByCode(String code) {
        return query("SELECT %s FROM waiting_list_invite WHERE code = :code;", WAITING_LIST_INVITE_COLUMNS)
                .single(call().bind("code", code))
                .map(WaitingListInvite.map())
                .first();
    }

    public void deleteInvite(int inviteId) {
        deleteById("waiting_list_invite", inviteId);
    }

    public List<WaitingListEntry> findEntriesByList(int listId) {
        return query(
                        "SELECT %s FROM waiting_list_entry WHERE list_id = :list_id ORDER BY created_at;",
                        WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("list_id", listId))
                .map(WaitingListEntry.map())
                .all();
    }

    public List<WaitingListEntry> findEntriesByStatus(int listId, WaitingListEntryStatus status) {
        return query(
                        "SELECT %s FROM waiting_list_entry WHERE list_id = :list_id AND status = :status ORDER BY created_at;",
                        WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("list_id", listId).bind("status", status.name()))
                .map(WaitingListEntry.map())
                .all();
    }

    public Optional<WaitingListEntry> findEntryById(int id) {
        return SqlSupport.findById("waiting_list_entry", WAITING_LIST_ENTRY_READ_COLUMNS, id, WaitingListEntry.map());
    }

    /**
     * The entries in their trial period whose member is one of the given ones, oldest trial first.
     */
    public List<WaitingListEntry> findTrialsOfMembers(List<Integer> memberIds) {
        if (memberIds.isEmpty()) return List.of();
        return query("""
                SELECT %s
                FROM waiting_list_entry
                WHERE member_id = ANY(:ids)
                  AND status = 'TESTING'
                ORDER BY testing_at;""", WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("ids", memberIds, PostgreSqlTypes.INTEGER))
                .map(WaitingListEntry.map())
                .all();
    }

    public Optional<WaitingListEntry> findEntryByToken(String token) {
        return query("SELECT %s FROM waiting_list_entry WHERE access_token = :token;", WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("token", token))
                .map(WaitingListEntry.map())
                .first();
    }

    public WaitingListEntry createEntry(
            int listId,
            String firstname,
            String lastname,
            String parentName,
            String email,
            String accessToken,
            String notes,
            @Nullable ConsentProof consent) {
        return insertReturning(
                """
                INSERT
                INTO
                    waiting_list_entry
                    (list_id, firstname, lastname, parent_name, email, access_token, notes, consent_proof)
                VALUES
                    (:list_id, :firstname, :lastname, :parent_name, :email, :access_token, :notes, :consent_proof::JSONB)
                RETURNING %s;""",
                call().bind("list_id", listId)
                        .bind("firstname", firstname)
                        .bind("lastname", lastname)
                        .bind("parent_name", parentName)
                        .bind("email", email)
                        .bind("access_token", accessToken)
                        .bind("notes", notes)
                        .bind("consent_proof", consent != null ? consent.toJson() : null),
                WaitingListEntry.map(),
                WAITING_LIST_ENTRY_COLUMNS);
    }

    public void updateEntryStatus(int id, WaitingListEntryStatus status) {
        query("UPDATE waiting_list_entry SET status = :status WHERE id = :id;")
                .single(call().bind("id", id).bind("status", status.name()))
                .update();
    }

    public void updateEntryStatusWithTimestamp(int id, WaitingListEntryStatus status, String timestampColumn) {
        query("UPDATE waiting_list_entry SET status = :status, %s = :ts WHERE id = :id;", timestampColumn)
                .single(call().bind("id", id)
                        .bind("status", status.name())
                        .bind("ts", Instant.now(), INSTANT_TIMESTAMP))
                .update();
    }

    public void updateCreatedAt(int id, Instant createdAt) {
        query("UPDATE waiting_list_entry SET created_at = :created_at WHERE id = :id;")
                .single(call().bind("id", id).bind("created_at", createdAt, INSTANT_TIMESTAMP))
                .update();
    }

    public void updateEntry(int id, String firstname, String lastname, String parentName, String email, String notes) {
        query("""
                UPDATE waiting_list_entry
                SET
                    firstname   = :firstname,
                    lastname    = :lastname,
                    parent_name = :parent_name,
                    email       = :email,
                    notes       = :notes
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("firstname", firstname)
                        .bind("lastname", lastname)
                        .bind("parent_name", parentName)
                        .bind("email", email)
                        .bind("notes", notes))
                .update();
    }

    public void updateConfirmedAt(int id, Instant confirmedAt) {
        query("""
                UPDATE waiting_list_entry
                SET
                    confirmed_at     = :confirmed_at,
                    reminder_sent_at = NULL
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("confirmed_at", confirmedAt, INSTANT_TIMESTAMP))
                .update();
    }

    public void updateReminderSentAt(int id, Instant sentAt) {
        query("UPDATE waiting_list_entry SET reminder_sent_at = :sent_at WHERE id = :id;")
                .single(call().bind("id", id).bind("sent_at", sentAt, INSTANT_TIMESTAMP))
                .update();
    }

    /**
     * The entry's status, read with a row lock held until the calling transaction ends, so a step that
     * starts from one status cannot be overtaken by another step on the same entry.
     *
     * @return the status, or empty when the entry is gone
     */
    public Optional<WaitingListEntryStatus> lockEntryStatus(int entryId) {
        return query("SELECT status FROM waiting_list_entry WHERE id = :id FOR UPDATE;")
                .single(call().bind("id", entryId))
                .map(row -> row.getEnum("status", WaitingListEntryStatus.class))
                .first();
    }

    /** Keeps what the station wrote to the family as the trial began. */
    public void updateTrialMessage(int entryId, String message) {
        query("UPDATE waiting_list_entry SET trial_message = :message WHERE id = :id;")
                .single(call().bind("id", entryId).bind("message", message))
                .update();
    }

    public void linkMember(int entryId, int memberId) {
        query("UPDATE waiting_list_entry SET member_id = :member_id WHERE id = :id;")
                .single(call().bind("id", entryId).bind("member_id", memberId))
                .update();
    }

    /**
     * Replaces the current invitation with the dates and the note given, or clears it when the
     * invitation is withdrawn. Any answer goes with the invitation it answered.
     *
     * <p>A new invitation starts a new round, so an answer given on a page that still showed the
     * dates it replaced is refused. Clearing leaves the round where it is: nothing can be answered
     * until the next invitation raises it.
     *
     * <p>A new invitation counts as mailed now, which is where its weekly reminders count from, and
     * forgets that the station was notified its dates had run out. Clearing forgets both.
     */
    public void updateInvitation(int entryId, @Nullable WaitingListInvitation invitation) {
        Transactions.run(() -> {
            query("DELETE FROM waiting_list_invitation_option WHERE entry_id = :entry_id;")
                    .single(call().bind("entry_id", entryId))
                    .delete();
            if (invitation != null) {
                for (var option : invitation.options()) {
                    query("""
                            INSERT INTO waiting_list_invitation_option
                                (entry_id, position, event_id, event_date, arrival_time)
                            VALUES
                                (:entry_id, :position, :event_id, :event_date, :arrival_time);""")
                            .single(call().bind("entry_id", entryId)
                                    .bind("position", option.position())
                                    .bind("event_id", option.eventId())
                                    .bind("event_date", option.date())
                                    .bind("arrival_time", option.arrivalTime()))
                            .insert();
                }
            }
            query("""
                    UPDATE waiting_list_entry
                    SET
                        invited_message            = :message,
                        invitation_round           = invitation_round + :round_step,
                        invitation_answer          = NULL,
                        invitation_answered_at     = NULL,
                        invitation_answer_note     = '',
                        invitation_answer_position = NULL,
                        invitation_mailed_at       = CASE WHEN :round_step = 1 THEN now() END,
                        invitation_dates_gone_at   = NULL
                    WHERE id = :id;""")
                    .single(call().bind("id", entryId)
                            .bind("message", invitation != null ? invitation.message() : "")
                            .bind("round_step", invitation != null ? 1 : 0))
                    .update();
        });
    }

    /**
     * The open invitations of a list whose last mail went out at or before the given moment: invited,
     * unanswered, and with at least one offered date. Whether a date is still ahead is the caller's
     * to decide, since it depends on the appointment's time of day on the station's clock.
     *
     * @param mailedBefore the latest moment the last mail may have gone out
     */
    public List<WaitingListEntry> findInvitationsMailedBefore(int listId, Instant mailedBefore) {
        return query("""
                SELECT %s FROM waiting_list_entry
                WHERE list_id = :list_id
                  AND status = 'INVITED'
                  AND invitation_answer IS NULL
                  AND invitation_mailed_at <= :before
                  AND EXISTS (SELECT 1 FROM waiting_list_invitation_option WHERE entry_id = waiting_list_entry.id)
                ORDER BY id;""", WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("list_id", listId).bind("before", mailedBefore, INSTANT_TIMESTAMP))
                .map(WaitingListEntry.map())
                .all();
    }

    /**
     * Records that the family was sent the invitation again, which is where the next reminder counts
     * from. Written only while the entry still holds the same open invitation: other dates sent in the
     * meantime start their own count, and an answer ends the reminders.
     *
     * @param round the invitation round the reminder was about
     * @return whether it was written
     */
    public boolean markInvitationMailed(int entryId, int round, Instant at) {
        return query("""
                UPDATE waiting_list_entry
                SET invitation_mailed_at = :at
                WHERE id = :id
                  AND invitation_round = :round
                  AND status = 'INVITED'
                  AND invitation_answer IS NULL;""")
                .single(call().bind("id", entryId).bind("round", round).bind("at", at, INSTANT_TIMESTAMP))
                .update()
                .changed();
    }

    /**
     * The open invitations of a list the station has not yet been notified about: invited, unanswered, with
     * at least one offered date and not marked as run out. Whether every date has begun is the caller's
     * to decide.
     */
    public List<WaitingListEntry> findOpenInvitationsNotReportedGone(int listId) {
        return query("""
                SELECT %s FROM waiting_list_entry
                WHERE list_id = :list_id
                  AND status = 'INVITED'
                  AND invitation_answer IS NULL
                  AND invitation_dates_gone_at IS NULL
                  AND EXISTS (SELECT 1 FROM waiting_list_invitation_option WHERE entry_id = waiting_list_entry.id)
                ORDER BY id;""", WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("list_id", listId))
                .map(WaitingListEntry.map())
                .all();
    }

    /**
     * Records that the station was notified the invitation has no date left, so it is notified once. Written
     * only while the entry still holds the same open invitation and nobody marked it yet.
     *
     * @param round the invitation round whose dates ran out
     * @return whether it was written, false when another run or other dates came first
     */
    public boolean markInvitationDatesGone(int entryId, int round, Instant at) {
        return query("""
                UPDATE waiting_list_entry
                SET invitation_dates_gone_at = :at
                WHERE id = :id
                  AND invitation_round = :round
                  AND status = 'INVITED'
                  AND invitation_answer IS NULL
                  AND invitation_dates_gone_at IS NULL;""")
                .single(call().bind("id", entryId).bind("round", round).bind("at", at, INSTANT_TIMESTAMP))
                .update()
                .changed();
    }

    /**
     * Records what came back to the invitation the entry currently holds.
     *
     * <p>Written together with its moment, because an answer nobody can date shows nothing about how
     * long an invitation has been sitting.
     *
     * <p>Written only while the entry is still invited in the round the answer was given in. A station
     * inviting again between the answer being checked and being written starts a new round, and the
     * answer then belongs to dates that are no longer offered.
     *
     * @param round the invitation round the answer was given in
     * @return whether the answer was written, false when the entry has moved on in the meantime
     */
    public boolean updateInvitationAnswer(
            int entryId, int round, WaitingListAnswer answer, String note, @Nullable Integer position) {
        return query("""
                UPDATE waiting_list_entry
                SET
                    invitation_answer          = :answer,
                    invitation_answered_at     = :answered_at,
                    invitation_answer_note     = :note,
                    invitation_answer_position = :position
                WHERE id = :id
                  AND invitation_round = :round
                  AND status = 'INVITED';""")
                .single(call().bind("id", entryId)
                        .bind("round", round)
                        .bind("answer", answer.name())
                        .bind("answered_at", Instant.now(), INSTANT_TIMESTAMP)
                        .bind("note", note)
                        .bind("position", position))
                .update()
                .changed();
    }

    public void deleteEntry(int id) {
        deleteById("waiting_list_entry", id);
    }

    public List<WaitingListEntry> findExpiredConfirmations(int listId, int intervalDays) {
        return query("""
                SELECT %s
                FROM
                    waiting_list_entry
                WHERE list_id = :list_id
                  AND status = 'WAITING'
                  AND confirmed_at + make_interval(days => :interval_days) < now()
                  AND reminder_sent_at IS NULL;""", WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("list_id", listId).bind("interval_days", intervalDays))
                .map(WaitingListEntry.map())
                .all();
    }

    public List<WaitingListEntry> findPreRemovalWarningDue(int listId) {
        return query("""
                SELECT %s
                FROM
                    waiting_list_entry
                WHERE list_id = :list_id
                  AND status = 'WAITING'
                  AND reminder_sent_at IS NOT NULL
                  AND reminder_sent_at + make_interval(days => :warning_day) < now()
                  AND reminder_sent_at + make_interval(days => :warning_day + 1) > now();""", WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("list_id", listId)
                        .bind("warning_day", (int) WaitingListDeadlines.removalWarningDay()))
                .map(WaitingListEntry.map())
                .all();
    }

    public List<WaitingListEntry> findGracePeriodExpired(int listId) {
        return query("""
                SELECT %s
                FROM
                    waiting_list_entry
                WHERE list_id = :list_id
                  AND status = 'WAITING'
                  AND reminder_sent_at IS NOT NULL
                  AND reminder_sent_at + make_interval(days => :grace_days) < now();""", WAITING_LIST_ENTRY_READ_COLUMNS)
                .single(call().bind("list_id", listId)
                        .bind("grace_days", (int) WaitingListDeadlines.CONFIRMATION_GRACE.toDays()))
                .map(WaitingListEntry.map())
                .all();
    }

    public int countEntriesByList(int listId) {
        return count(
                "SELECT count(*) AS cnt FROM waiting_list_entry WHERE list_id = :list_id AND status = 'WAITING';",
                call().bind("list_id", listId));
    }

    public List<WaitingListEntryValue> findEntryValues(int entryId) {
        return query(
                        "SELECT %s FROM waiting_list_entry_value WHERE entry_id = :entry_id;",
                        WAITING_LIST_ENTRY_VALUE_COLUMNS)
                .single(call().bind("entry_id", entryId))
                .map(WaitingListEntryValue.map())
                .all();
    }

    public void upsertEntryValue(int entryId, int fieldId, JsonNode value) {
        query("""
                INSERT INTO waiting_list_entry_value (entry_id, field_id, value)
                VALUES (:entry_id, :field_id, :value::JSONB)
                ON CONFLICT (entry_id, field_id) DO UPDATE SET value = :value::JSONB;""")
                .single(call().bind("entry_id", entryId)
                        .bind("field_id", fieldId)
                        .bind("value", value == null ? "{}" : value.toString()))
                .insert();
    }

    /**
     * Removes what an entry held for one question, which is how a cleared answer is kept.
     *
     * @param entryId the entry
     * @param fieldId the question
     */
    public void deleteEntryValue(int entryId, int fieldId) {
        query("DELETE FROM waiting_list_entry_value WHERE entry_id = :entry_id AND field_id = :field_id;")
                .single(call().bind("entry_id", entryId).bind("field_id", fieldId))
                .delete();
    }

    /**
     * The waiting entries of the station's lists that the member has not been shown yet: on a list
     * they never opened every one, otherwise those above the highest entry they were shown there. An
     * entry put back to waiting keeps its place in that order, so it is new again only if it was never
     * shown.
     *
     * @param stationId the station
     * @param memberId  the member reading the sidebar
     * @return how many entries are new to them
     */
    public int countUnseenEntries(int stationId, int memberId) {
        return count("""
                SELECT
                    count(*) AS cnt
                FROM
                    waiting_list_entry wle
                        JOIN waiting_list wl
                        ON wl.id = wle.list_id
                        LEFT JOIN waiting_list_seen seen
                        ON seen.list_id = wl.id AND seen.member_id = :member_id
                WHERE wl.station_id = :station_id
                  AND wle.status = 'WAITING'
                  AND wle.id > coalesce(seen.seen_up_to, 0);""", call().bind("station_id", stationId).bind("member_id", memberId));
    }

    /**
     * Records that the member was shown the list up to an entry. Never moves back, and never past the
     * list's highest entry, so an id from elsewhere cannot hide entries that do not exist yet.
     *
     * @param listId    the list
     * @param memberId  the member who looked
     * @param upToEntry the highest entry id they were shown
     */
    public void markSeen(int listId, int memberId, int upToEntry) {
        query("""
                INSERT
                INTO
                    waiting_list_seen
                    (list_id, member_id, seen_up_to)
                SELECT
                    :list_id, :member_id, least(:up_to, coalesce(max(id), 0))
                FROM
                    waiting_list_entry
                WHERE list_id = :list_id
                ON CONFLICT (list_id, member_id) DO UPDATE
                    SET seen_up_to = greatest(waiting_list_seen.seen_up_to, excluded.seen_up_to);""")
                .single(call().bind("list_id", listId)
                        .bind("member_id", memberId)
                        .bind("up_to", upToEntry))
                .insert();
    }

    public List<WaitingListEntryGuardian> findGuardiansByEntry(int entryId) {
        return query(
                        "SELECT %s FROM waiting_list_entry_guardian WHERE entry_id = :entry_id ORDER BY position;",
                        WAITING_LIST_ENTRY_GUARDIAN_COLUMNS)
                .single(call().bind("entry_id", entryId))
                .map(WaitingListEntryGuardian.map())
                .all();
    }

    /** Records which station member a guardian became when the trial began. */
    public void linkGuardianMember(int guardianId, int memberId) {
        query("UPDATE waiting_list_entry_guardian SET member_id = :member_id WHERE id = :id;")
                .single(call().bind("id", guardianId).bind("member_id", memberId))
                .update();
    }

    public List<WaitingListEntryGuardian> findGuardiansByList(int listId) {
        return query("""
                SELECT
                    %s
                FROM
                    waiting_list_entry_guardian g
                        JOIN waiting_list_entry e
                        ON e.id = g.entry_id
                WHERE e.list_id = :list_id
                ORDER BY g.entry_id, g.position;""", alias("g", WAITING_LIST_ENTRY_GUARDIAN_COLUMNS))
                .single(call().bind("list_id", listId))
                .map(WaitingListEntryGuardian.map())
                .all();
    }

    public void createGuardian(
            int entryId, String firstname, String lastname, String email, String phone, int position) {
        insertReturning(
                """
                INSERT
                INTO
                    waiting_list_entry_guardian
                    (entry_id, firstname, lastname, email, phone, position)
                VALUES
                    (:entry_id, :firstname, :lastname, :email, :phone, :position)
                RETURNING %s;""",
                call().bind("entry_id", entryId)
                        .bind("firstname", firstname)
                        .bind("lastname", lastname)
                        .bind("email", email)
                        .bind("phone", phone)
                        .bind("position", position),
                WaitingListEntryGuardian.map(),
                WAITING_LIST_ENTRY_GUARDIAN_COLUMNS);
    }

    public void deleteGuardiansByEntry(int entryId) {
        query("DELETE FROM waiting_list_entry_guardian WHERE entry_id = :entry_id;")
                .single(call().bind("entry_id", entryId))
                .delete();
    }

    public List<WaitingList> findPublicByStation(int stationId) {
        return query(
                        "SELECT %s FROM waiting_list WHERE station_id = :station_id AND public = TRUE ORDER BY created_at DESC;",
                        WAITING_LIST_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(WaitingList.map())
                .all();
    }

    public List<WaitingListField> findPublicFieldsByList(int listId) {
        return query(
                        "SELECT %s FROM waiting_list_field WHERE list_id = :list_id AND public = TRUE ORDER BY position;",
                        WAITING_LIST_FIELD_COLUMNS)
                .single(call().bind("list_id", listId))
                .map(WaitingListField.map())
                .all();
    }

    public boolean hasPublicWaitlists(int stationId) {
        return withPublicWaitlists(List.of(stationId)).contains(stationId);
    }

    /**
     * The stations among the given ones with at least one public waiting list.
     *
     * @param stationIds the stations asked about
     * @return those of them with a public waiting list
     */
    public Set<Integer> withPublicWaitlists(Collection<Integer> stationIds) {
        if (stationIds.isEmpty()) return Set.of();
        return Set.copyOf(query("""
                SELECT DISTINCT station_id
                FROM waiting_list
                WHERE station_id = ANY(:station_ids) AND public = TRUE;""")
                .single(call().bind("station_ids", List.copyOf(stationIds), PostgreSqlTypes.INTEGER))
                .map(row -> row.getInt("station_id"))
                .all());
    }

    public WaitingListEntry createEntryWithStatus(
            int listId,
            String firstname,
            String lastname,
            String parentName,
            String email,
            String accessToken,
            String notes,
            WaitingListEntryStatus status,
            @Nullable ConsentProof consent) {
        return insertReturning(
                """
                INSERT
                INTO
                    waiting_list_entry
                    (list_id, firstname, lastname, parent_name, email, access_token, notes, status, consent_proof)
                VALUES
                    (:list_id, :firstname, :lastname, :parent_name, :email, :access_token, :notes, :status, :consent_proof::JSONB)
                RETURNING %s;""",
                call().bind("list_id", listId)
                        .bind("firstname", firstname)
                        .bind("lastname", lastname)
                        .bind("parent_name", parentName)
                        .bind("email", email)
                        .bind("access_token", accessToken)
                        .bind("notes", notes)
                        .bind("status", status.name())
                        .bind("consent_proof", consent != null ? consent.toJson() : null),
                WaitingListEntry.map(),
                WAITING_LIST_ENTRY_COLUMNS);
    }

    public void createVerificationToken(
            String token,
            int listId,
            String firstname,
            String lastname,
            String email,
            List<GuardianInput> guardians,
            Map<Integer, JsonNode> fieldValues,
            String notes,
            ConsentProof consent) {
        insertReturning(
                """
                INSERT
                INTO
                    waitlist_verification_token
                    (token, list_id, firstname, lastname, email, guardians, field_values, notes, consent_proof, expires_at)
                VALUES
                    (:token, :list_id, :firstname, :lastname, :email, :guardians::JSONB, :field_values::JSONB, :notes, :consent_proof::JSONB, :expires_at)
                RETURNING %s;""".formatted(WAITLIST_VERIFICATION_TOKEN_COLUMNS),
                call().bind("token", token)
                        .bind("list_id", listId)
                        .bind("firstname", firstname)
                        .bind("lastname", lastname)
                        .bind("email", email)
                        .bind("guardians", WaitlistVerificationToken.guardiansToJson(guardians))
                        .bind("field_values", WaitlistVerificationToken.fieldValuesToJson(fieldValues))
                        .bind("notes", notes)
                        .bind("consent_proof", consent.toJson())
                        .bind(
                                "expires_at",
                                Instant.now().plus(WaitingListDeadlines.VERIFICATION_VALIDITY),
                                INSTANT_TIMESTAMP),
                WaitlistVerificationToken.map(),
                WAITLIST_VERIFICATION_TOKEN_COLUMNS);
    }

    public Optional<WaitlistVerificationToken> findVerificationByToken(String token) {
        return query(
                        "SELECT %s FROM waitlist_verification_token WHERE token = :token;",
                        WAITLIST_VERIFICATION_TOKEN_COLUMNS)
                .single(call().bind("token", token))
                .map(WaitlistVerificationToken.map())
                .first();
    }

    public void deleteVerificationToken(int id) {
        deleteById("waitlist_verification_token", id);
    }
}

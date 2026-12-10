/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.repository;

import dev.chojo.ember.feature.events.entity.AppointmentTemplateField;
import dev.chojo.ember.feature.events.entity.AppointmentTemplateFieldDraft;
import dev.chojo.ember.feature.events.entity.EventTemplate;
import dev.chojo.ember.feature.events.entity.EventTemplateSettings;
import dev.chojo.ember.feature.events.entity.QueueOrder;
import dev.chojo.ember.feature.events.entity.RegistrationFieldDraft;
import dev.chojo.ember.feature.events.entity.RegistrationTemplateField;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

@Singleton
public class EventTemplateRepository {

    private static final String EVENT_TEMPLATE_COLUMNS = """
            id, station_id, name, title, description, category_id, event_type, requires_registration,
            NULL::TIMESTAMP AS registration_deadline, registration_deadline_kind,
            registration_deadline_offset_minutes, registration_deadline_anchor,
            requires_confirmation, restriction_mode, view_restriction_mode, attendance_template_id,
            registration_limit, min_registrations, threshold_days, queue_order""";

    public List<EventTemplate> findByStation(int stationId) {
        return query("""
                SELECT %s
                FROM event_template
                WHERE station_id = :station_id
                ORDER BY name;""", EVENT_TEMPLATE_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(EventTemplate.map())
                .all();
    }

    public Optional<EventTemplate> findById(int id) {
        return SqlSupport.findById("event_template", EVENT_TEMPLATE_COLUMNS, id, EventTemplate.map());
    }

    public EventTemplate create(int stationId, String name) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO event_template(station_id, name)
                VALUES (:station_id, :name)
                RETURNING %s;""",
                call().bind("station_id", stationId).bind("name", name), EventTemplate.map(), EVENT_TEMPLATE_COLUMNS);
    }

    /**
     * Writes the settings of a template, leaving its fields, questions, reminders and audiences alone.
     *
     * @param id       the template
     * @param settings what it now sets
     * @return whether the template was there to write
     */
    public boolean update(int id, EventTemplateSettings settings) {
        return query("""
                UPDATE event_template SET
                    name = :name,
                    title = :title,
                    description = :description,
                    category_id = :category_id,
                    event_type = :event_type,
                    requires_registration = :requires_registration,
                    %s,
                    requires_confirmation = :requires_confirmation,
                    restriction_mode = :restriction_mode,
                    attendance_template_id = :attendance_template_id,
                    registration_limit = :registration_limit,
                    min_registrations = :min_registrations,
                    threshold_days = :threshold_days,
                    queue_order = :queue_order
                WHERE id = :id;""", RegistrationDeadlineSql.RULE_SET)
                .single(RegistrationDeadlineSql.bindRule(call(), settings.registrationDeadline())
                        .bind("id", id)
                        .bind("name", settings.name())
                        .bind("title", settings.title())
                        .bind("description", settings.description())
                        .bind("category_id", settings.categoryId())
                        .bind("event_type", settings.eventType())
                        .bind("requires_registration", settings.requiresRegistration())
                        .bind("requires_confirmation", settings.requiresConfirmation())
                        .bind("restriction_mode", settings.restrictionMode())
                        .bind("attendance_template_id", settings.attendanceTemplateId())
                        .bind("registration_limit", settings.registrationLimit())
                        .bind("min_registrations", settings.minRegistrations())
                        .bind("threshold_days", settings.thresholdDays())
                        .bind("queue_order", settings.queueOrder() == null ? QueueOrder.TIME : settings.queueOrder()))
                .update()
                .changed();
    }

    /**
     * Sets how the registration audience of a template combines, without touching anything else it
     * holds.
     *
     * <p>Apart from the general update because the audience is saved on its own: the editor writes
     * the template and its audience in two steps, and the second must not undo the first.
     */
    public boolean updateRestrictionMode(int id, RestrictionMode mode) {
        return query("UPDATE event_template SET restriction_mode = :mode WHERE id = :id;")
                .single(call().bind("mode", mode).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Sets how the view audience of a template combines, for the same reason as its counterpart.
     */
    public boolean updateViewRestrictionMode(int id, RestrictionMode mode) {
        return query("UPDATE event_template SET view_restriction_mode = :mode WHERE id = :id;")
                .single(call().bind("mode", mode).bind("id", id))
                .update()
                .changed();
    }

    public boolean delete(int id) {
        return SqlSupport.deleteById("event_template", id);
    }

    public List<AppointmentTemplateField> findFields(int templateId) {
        return query("""
                SELECT id, template_id, name, field_type, config, position, overview, public, attendance_field_id,
                       default_value
                FROM event_template_field
                WHERE template_id = :template_id
                ORDER BY position;""")
                .single(call().bind("template_id", templateId))
                .map(AppointmentTemplateField.map())
                .all();
    }

    public void replaceFields(int templateId, List<AppointmentTemplateFieldDraft> fields) {
        query("DELETE FROM event_template_field WHERE template_id = :template_id;")
                .single(call().bind("template_id", templateId))
                .delete();
        for (var field : fields) {
            query("""
                    INSERT INTO event_template_field(template_id, name, field_type, config, position, overview, public, attendance_field_id, default_value)
                    VALUES (:template_id, :name, :field_type, :config::JSONB, :position, :overview, :public, :attendance_field_id, :default_value);""")
                    .single(call().bind("template_id", templateId)
                            .bind("name", field.name())
                            .bind("field_type", field.fieldType())
                            .bind("config", field.config().toJson())
                            .bind("position", field.position())
                            .bind("overview", field.overview())
                            .bind("public", field.isPublic())
                            .bind("attendance_field_id", field.attendanceFieldId())
                            .bind("default_value", field.defaultValue()))
                    .insert();
        }
    }

    public List<RegistrationTemplateField> findRegistrationFields(int templateId) {
        return query("""
                SELECT id, template_id, name, field_type, config, position, overview
                FROM event_template_registration_field
                WHERE template_id = :template_id
                ORDER BY position, id;""")
                .single(call().bind("template_id", templateId))
                .map(RegistrationTemplateField.map())
                .all();
    }

    public void replaceRegistrationFields(int templateId, List<RegistrationFieldDraft> fields) {
        query("DELETE FROM event_template_registration_field WHERE template_id = :template_id;")
                .single(call().bind("template_id", templateId))
                .delete();
        for (int i = 0; i < fields.size(); i++) {
            var field = fields.get(i);
            query("""
                    INSERT INTO event_template_registration_field(template_id, name, field_type, config, position, overview)
                    VALUES (:template_id, :name, :field_type, :config::JSONB, :position, :overview);""")
                    .single(call().bind("template_id", templateId)
                            .bind("name", field.name())
                            .bind("field_type", field.fieldType())
                            .bind("config", field.config().toJson())
                            .bind("position", i)
                            .bind("overview", field.overview()))
                    .insert();
        }
    }

    /**
     * Copies a template's registration questions onto an appointment, as they stand.
     *
     * <p>Copied in one statement and untouched: a question the template has carried since before
     * registration questions were narrowed to the kinds the editor offers is still copied, because
     * the template was accepted when it was written.
     *
     * @return how many questions were copied
     */
    public int copyRegistrationFields(int templateId, int eventId) {
        return query("""
                INSERT INTO event_registration_field(event_id, name, field_type, config, position, overview)
                SELECT :event_id, name, field_type, config, position, overview
                FROM event_template_registration_field
                WHERE template_id = :template_id
                ORDER BY position, id;""")
                .single(call().bind("template_id", templateId).bind("event_id", eventId))
                .insert()
                .rows();
    }

    /**
     * Hands a template's documents to bring to an appointment made from it, in the template's order.
     *
     * @return how many were handed over
     */
    public int copyDocumentRequirements(int templateId, int eventId) {
        return query("""
                INSERT INTO event_document_requirement(event_id, template_id, position)
                SELECT :event_id, template_id, position
                FROM event_document_requirement
                WHERE event_template_id = :template_id
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("template_id", templateId).bind("event_id", eventId))
                .insert()
                .rows();
    }

    /**
     * Hands a template's withdrawal deadline to an appointment made from it, where the appointment has none yet.
     *
     * @return how many deadlines were handed over, one at most
     */
    public int copyWithdrawalDeadline(int templateId, int eventId) {
        return query("""
                INSERT INTO event_withdrawal_deadline(event_id, kind, deadline_at, offset_minutes, anchor)
                SELECT :event_id, kind, deadline_at, offset_minutes, anchor
                FROM event_withdrawal_deadline
                WHERE event_template_id = :template_id
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("template_id", templateId).bind("event_id", eventId))
                .insert()
                .rows();
    }

    /**
     * Links every file a template attaches to an appointment made from it, in the template's order.
     * The files are the same files; nothing is copied.
     *
     * @return how many files were linked
     */
    public int copyAttachments(int templateId, int eventId) {
        return query("""
                INSERT INTO event_attachment(event_id, file_id, label, internal, sort_order)
                SELECT :event_id, file_id, label, internal, sort_order
                FROM event_template_attachment
                WHERE template_id = :template_id
                ORDER BY sort_order, id;""")
                .single(call().bind("template_id", templateId).bind("event_id", eventId))
                .insert()
                .rows();
    }

    public List<Integer> findReminderDays(int templateId) {
        return query("""
                SELECT days_before
                FROM event_template_reminder
                WHERE template_id = :template_id
                ORDER BY days_before;""")
                .single(call().bind("template_id", templateId))
                .map(row -> row.getInt("days_before"))
                .all();
    }

    public void replaceReminders(int templateId, List<Integer> daysBefore) {
        query("DELETE FROM event_template_reminder WHERE template_id = :template_id;")
                .single(call().bind("template_id", templateId))
                .delete();
        for (int days : daysBefore) {
            query("""
                    INSERT INTO event_template_reminder(template_id, days_before)
                    VALUES (:template_id, :days_before)
                    ON CONFLICT DO NOTHING;""")
                    .single(call().bind("template_id", templateId).bind("days_before", days))
                    .insert();
        }
    }

    /**
     * Drops the starting values a template holds for fields that are not in use on its attendance
     * sheet, which is all of them once it has none. Run after the template's sheet changed.
     *
     * @param templateId the template
     */
    public void dropFieldDefaultsOffSheet(int templateId) {
        query("""
                DELETE FROM event_template_field_default d
                WHERE d.template_id = :template_id
                  AND NOT EXISTS (
                    SELECT 1
                    FROM event_template t
                    JOIN attendance_template_field f ON f.template_id = t.attendance_template_id
                    WHERE t.id = d.template_id
                      AND f.id = d.field_id
                      AND f.archived_at IS NULL);""").single(call().bind("template_id", templateId)).delete();
    }
}

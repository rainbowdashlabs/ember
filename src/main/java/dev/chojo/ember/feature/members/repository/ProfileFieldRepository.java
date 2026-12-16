/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.members.entity.AssignedProfileField;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldAssignment;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.ProfileFieldValue;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Repository for profile field definitions and their values per member.
 */
@Singleton
public class ProfileFieldRepository {

    private static final String PROFILE_FIELD_COLUMNS =
            "id, station_id, name, field_type, config, required, readonly, width, keep_on_archive, shown_if_field_id,"
                    + " field_set_id, set_position";

    private static final String FIELD_COLUMNS_F =
            "f.id, f.station_id, f.name, f.field_type, f.config, f.required, f.readonly, f.width,"
                    + " f.keep_on_archive, f.shown_if_field_id, f.field_set_id, f.set_position";

    private static final String ASSIGNMENT_COLUMNS =
            "id, field_id, target_kind, role, group_id, position, width_override, readonly_override,"
                    + " required_override, suggestable_override";

    private static final String ASSIGNMENT_COLUMNS_A =
            "a.id, a.field_id, a.target_kind, a.role, a.group_id, a.position, a.width_override,"
                    + " a.readonly_override, a.required_override, a.suggestable_override";

    /**
     * Finds a profile field definition by its identifier.
     */
    public Optional<ProfileField> findById(int id) {
        return SqlSupport.findById("profile_field", PROFILE_FIELD_COLUMNS, id, ProfileField.map());
    }

    /**
     * Finds all profile field definitions for a station, by name.
     *
     * <p>There is no order to inherit any more. A definition sits wherever each audience puts it, so
     * the order belongs to the assignment and this is the list of questions rather than a form.
     */
    public List<ProfileField> findByStation(int stationId) {
        return query("""
                SELECT %s
                FROM profile_field
                WHERE station_id = :station_id
                ORDER BY name;""", PROFILE_FIELD_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(ProfileField.map())
                .all();
    }

    /**
     * The fields one kind of member is asked, in the order that audience sees them.
     *
     * @param stationId the station asking
     * @param role      the kind of member being asked
     * @return the definitions assigned to that role
     */
    public List<AssignedProfileField> findByStationAndScope(int stationId, ProfileFieldScope role) {
        return query("""
                SELECT %s
                FROM profile_field f
                         JOIN profile_field_assignment a ON a.field_id = f.id
                WHERE f.station_id = :station_id
                  AND a.target_kind = 'ROLE'
                  AND a.role = :role
                ORDER BY a.position, f.name;""", AssignedProfileField.COLUMNS)
                .single(call().bind("station_id", stationId).bind("role", role))
                .map(AssignedProfileField.map())
                .all();
    }

    /**
     * The fields asked of anyone in one of these groups.
     *
     * <p>Where several groups reach one field, the assignment with the lowest position wins, which is
     * where the field sits on the member's form.
     *
     * @param stationId the station asking
     * @param groupIds  the groups the member is in
     * @return the definitions assigned to any of them, each once however many groups reach it
     */
    public List<AssignedProfileField> findByStationAndGroups(int stationId, List<Integer> groupIds) {
        if (groupIds.isEmpty()) return List.of();
        return query("""
                SELECT DISTINCT ON (f.id) %s
                FROM profile_field f
                         JOIN profile_field_assignment a ON a.field_id = f.id
                WHERE f.station_id = :station_id
                  AND a.target_kind = 'GROUP'
                  AND a.group_id = ANY (CAST(:group_ids AS INTEGER[]))
                ORDER BY f.id, a.position;""", AssignedProfileField.COLUMNS)
                .single(call().bind("station_id", stationId).bind("group_ids", groupIds, PostgreSqlTypes.INTEGER))
                .map(AssignedProfileField.map())
                .all();
    }

    /**
     * The fields a reader holding these roles may see.
     *
     * <p>Scope used to answer two questions at once: who is asked, and who may read the answer. Now
     * that a field is assigned rather than scoped, the second is read from the assignments it carries:
     * a field is readable where any role it is put to is one the reader may read. Every field stays
     * visible to exactly who saw it before, because each assignment replaced one scope.
     *
     * @param stationId the station whose fields these are
     * @param roles     the roles the reader may read, from {@code ProfileFieldScopes.readableBy}
     * @return the definitions, each once however many of their roles the reader may read
     */
    public List<ProfileField> findReadableBy(int stationId, Collection<ProfileFieldScope> roles) {
        if (roles.isEmpty()) return List.of();
        var names = roles.stream().map(Enum::name).toList();
        return query("""
                SELECT DISTINCT %s
                FROM profile_field f
                         JOIN profile_field_assignment a ON a.field_id = f.id
                WHERE f.station_id = :station_id
                  AND a.target_kind = 'ROLE'
                  AND a.role = ANY (CAST(:roles AS TEXT[]))
                ORDER BY f.name;""", FIELD_COLUMNS_F)
                .single(call().bind("station_id", stationId).bind("roles", names, PostgreSqlTypes.TEXT))
                .map(ProfileField.map())
                .all();
    }

    /**
     * Every assignment of one station's fields, for the screen that configures them.
     */
    public List<ProfileFieldAssignment> findAssignmentsByStation(int stationId) {
        return query("""
                SELECT %s
                FROM profile_field_assignment a
                         JOIN profile_field f ON f.id = a.field_id
                WHERE f.station_id = :station_id
                ORDER BY a.field_id, a.position;""", ASSIGNMENT_COLUMNS_A)
                .single(call().bind("station_id", stationId))
                .map(ProfileFieldAssignment.map())
                .all();
    }

    /**
     * The assignments of one field.
     */
    public List<ProfileFieldAssignment> findAssignments(int fieldId) {
        return query("""
                SELECT %s
                FROM profile_field_assignment
                WHERE field_id = :field_id
                ORDER BY position;""", ASSIGNMENT_COLUMNS)
                .single(call().bind("field_id", fieldId))
                .map(ProfileFieldAssignment.map())
                .all();
    }

    /**
     * Assigns a field to a kind of member, or updates how it is put to them.
     */
    public void assignToRole(
            int fieldId,
            ProfileFieldScope role,
            int position,
            @Nullable String widthOverride,
            @Nullable Boolean readonlyOverride,
            @Nullable Boolean requiredOverride) {
        assignToRole(fieldId, role, position, widthOverride, readonlyOverride, requiredOverride, null);
    }

    /**
     * Assigns a field to a kind of member, or updates how it is put to them, including whether they may
     * suggest a new answer where they may only read it.
     */
    public void assignToRole(
            int fieldId,
            ProfileFieldScope role,
            int position,
            @Nullable String widthOverride,
            @Nullable Boolean readonlyOverride,
            @Nullable Boolean requiredOverride,
            @Nullable Boolean suggestableOverride) {
        query("""
                INSERT INTO profile_field_assignment
                    (field_id, target_kind, role, position, width_override, readonly_override, required_override,
                     suggestable_override)
                VALUES (:field_id, 'ROLE', :role, :position, :width_override, :readonly_override,
                        :required_override, :suggestable_override)
                ON CONFLICT (field_id, role) WHERE target_kind = 'ROLE' DO UPDATE SET
                    position          = excluded.position,
                    width_override    = excluded.width_override,
                    readonly_override = excluded.readonly_override,
                    required_override = excluded.required_override,
                    suggestable_override = excluded.suggestable_override;""")
                .single(call().bind("field_id", fieldId)
                        .bind("role", role)
                        .bind("position", position)
                        .bind("width_override", widthOverride)
                        .bind("readonly_override", readonlyOverride)
                        .bind("required_override", requiredOverride)
                        .bind("suggestable_override", suggestableOverride))
                .insert();
    }

    /**
     * Assigns a field to a group, or updates how it is put to them.
     */
    public void assignToGroup(
            int fieldId,
            int groupId,
            int position,
            @Nullable String widthOverride,
            @Nullable Boolean readonlyOverride,
            @Nullable Boolean requiredOverride) {
        assignToGroup(fieldId, groupId, position, widthOverride, readonlyOverride, requiredOverride, null);
    }

    /**
     * Assigns a field to a group, or updates how it is put to them, including whether they may
     * suggest a new answer where they may only read it.
     */
    public void assignToGroup(
            int fieldId,
            int groupId,
            int position,
            @Nullable String widthOverride,
            @Nullable Boolean readonlyOverride,
            @Nullable Boolean requiredOverride,
            @Nullable Boolean suggestableOverride) {
        query("""
                INSERT INTO profile_field_assignment
                    (field_id, target_kind, group_id, position, width_override, readonly_override, required_override,
                     suggestable_override)
                VALUES (:field_id, 'GROUP', :group_id, :position, :width_override, :readonly_override,
                        :required_override, :suggestable_override)
                ON CONFLICT (field_id, group_id) WHERE target_kind = 'GROUP' DO UPDATE SET
                    position          = excluded.position,
                    width_override    = excluded.width_override,
                    readonly_override = excluded.readonly_override,
                    required_override = excluded.required_override,
                    suggestable_override = excluded.suggestable_override;""")
                .single(call().bind("field_id", fieldId)
                        .bind("group_id", groupId)
                        .bind("position", position)
                        .bind("width_override", widthOverride)
                        .bind("readonly_override", readonlyOverride)
                        .bind("required_override", requiredOverride)
                        .bind("suggestable_override", suggestableOverride))
                .insert();
    }

    /**
     * Stops asking a kind of member this question. The definition stays.
     */
    public boolean unassignRole(int fieldId, ProfileFieldScope role) {
        return query("""
                DELETE FROM profile_field_assignment
                WHERE field_id = :field_id AND target_kind = 'ROLE' AND role = :role;""")
                .single(call().bind("field_id", fieldId).bind("role", role))
                .delete()
                .changed();
    }

    /**
     * Stops asking a group this question. The definition stays.
     */
    public boolean unassignGroup(int fieldId, int groupId) {
        return query("""
                DELETE FROM profile_field_assignment
                WHERE field_id = :field_id AND target_kind = 'GROUP' AND group_id = :group_id;""")
                .single(call().bind("field_id", fieldId).bind("group_id", groupId))
                .delete()
                .changed();
    }

    /**
     * Writes the order of a station's fields in one statement.
     *
     * <p>Ordering used to be one update per field, which for a screen holding twenty of them meant twenty
     * round trips for a single drag. The positions all change together, so they are written together.
     *
     * @param stationId the station whose fields these are, so one station cannot reorder another's
     * @param fieldIds  the fields in the order they should stand
     * @return how many were moved
     */
    public int applyOrder(int stationId, ProfileFieldScope role, List<Integer> fieldIds) {
        if (fieldIds.isEmpty()) return 0;
        return query("""
                UPDATE profile_field_assignment AS a
                SET position = ordered.position
                FROM unnest(CAST(:ids AS INTEGER[])) WITH ORDINALITY AS ordered(id, position),
                     profile_field f
                WHERE a.field_id = ordered.id
                  AND f.id = a.field_id
                  AND f.station_id = :station_id
                  AND a.target_kind = 'ROLE'
                  AND a.role = :role;""")
                .single(call().bind("ids", fieldIds, PostgreSqlTypes.INTEGER)
                        .bind("station_id", stationId)
                        .bind("role", role))
                .update()
                .rows();
    }

    /**
     * Every field of one station carrying a given type.
     *
     * <p>More than one is legitimate for the date of birth, which may be asked once of each kind of member,
     * so the question of whether two collide is about who meets them rather than how many there are.
     *
     * @param stationId the station to search
     * @param fieldType the type to look for
     * @return the fields, oldest first
     */
    public List<ProfileField> findAllByStationAndType(int stationId, FieldType fieldType) {
        return query("""
                SELECT %s
                FROM profile_field
                WHERE station_id = :station_id
                  AND field_type = :field_type
                ORDER BY id;""", PROFILE_FIELD_COLUMNS)
                .single(call().bind("station_id", stationId).bind("field_type", fieldType))
                .map(ProfileField.map())
                .all();
    }

    /**
     * Every station's fields of one type, which is how a sweep over all stations finds its work.
     *
     * @param fieldType the type to look for
     * @return the fields, grouped by station and oldest first within one
     */
    public List<ProfileField> findAllByType(FieldType fieldType) {
        return query("""
                SELECT %s
                FROM profile_field
                WHERE field_type = :field_type
                ORDER BY station_id, id;""", PROFILE_FIELD_COLUMNS)
                .single(call().bind("field_type", fieldType))
                .map(ProfileField.map())
                .all();
    }

    /**
     * Creates a new profile field definition for a station, whose answers go when a member leaves.
     */
    public ProfileField create(
            int stationId,
            String name,
            FieldType fieldType,
            ProfileFieldConfig config,
            boolean required,
            boolean readonly,
            @Nullable String width) {
        return create(stationId, name, fieldType, config, required, readonly, width, false);
    }

    /**
     * Creates a new profile field definition for a station.
     */
    public ProfileField create(
            int stationId,
            String name,
            FieldType fieldType,
            ProfileFieldConfig config,
            boolean required,
            boolean readonly,
            @Nullable String width,
            boolean keepOnArchive) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO profile_field(station_id, name, field_type, config, required, readonly, width,
                                          keep_on_archive)
                VALUES (:station_id, :name, :field_type, :config::JSONB, :required, :readonly, :width,
                        :keep_on_archive)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("name", name)
                        .bind("field_type", fieldType)
                        .bind("config", config.toJson())
                        .bind("required", required)
                        .bind("readonly", readonly)
                        .bind("width", width)
                        .bind("keep_on_archive", keepOnArchive),
                ProfileField.map(),
                PROFILE_FIELD_COLUMNS);
    }

    /**
     * Updates an existing profile field definition.
     */
    public boolean update(
            int id,
            String name,
            FieldType fieldType,
            ProfileFieldConfig config,
            boolean required,
            boolean readonly,
            @Nullable String width,
            boolean keepOnArchive) {
        return query("""
                UPDATE profile_field
                SET
                    name             = :name,
                    field_type       = :field_type,
                    config           = :config::JSONB,
                    required         = :required,
                    readonly         = :readonly,
                    width            = :width,
                    keep_on_archive  = :keep_on_archive
                WHERE id = :id;""")
                .single(call().bind("name", name)
                        .bind("field_type", fieldType)
                        .bind("config", config.toJson())
                        .bind("required", required)
                        .bind("readonly", readonly)
                        .bind("width", width)
                        .bind("keep_on_archive", keepOnArchive)
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Deletes a profile field definition and all associated values.
     */
    public boolean delete(int id) {
        return SqlSupport.deleteById("profile_field", id);
    }

    /**
     * Sets the question this one is shown behind, or clears it.
     *
     * @param id         the question
     * @param controller the question it depends on, or {@code null} for none
     */
    public void setShownIf(int id, @Nullable Integer controller) {
        query("UPDATE profile_field SET shown_if_field_id = :controller WHERE id = :id;")
                .single(call().bind("id", id).bind("controller", controller))
                .update();
    }

    /**
     * Finds all profile field values for a member.
     */
    public List<ProfileFieldValue> findValues(int memberId) {
        return query("SELECT member_id, field_id, value FROM profile_field_value WHERE member_id = :member_id;")
                .single(call().bind("member_id", memberId))
                .map(ProfileFieldValue.map())
                .all();
    }

    /**
     * Every profile field value of several members, in one read.
     *
     * @param memberIds the members
     * @return one entry per member and answered field
     */
    public List<ProfileFieldValue> findValuesOf(Collection<Integer> memberIds) {
        if (memberIds.isEmpty()) return List.of();
        return query("""
                SELECT member_id, field_id, value
                FROM profile_field_value
                WHERE member_id = ANY(:member_ids);""")
                .single(call().bind("member_ids", List.copyOf(memberIds), PostgreSqlTypes.INTEGER))
                .map(ProfileFieldValue.map())
                .all();
    }

    /**
     * Whether a member has answered everything their profile asks of them, judged as
     * {@link ProfileCompletenessSql} defines.
     *
     * @param memberId the member whose profile is being judged
     * @return whether nothing required of them is left blank, true for a member that does not exist
     */
    public boolean isProfileComplete(int memberId) {
        return query("""
                SELECT NOT %s AS complete
                FROM station_member sm
                WHERE sm.id = :member_id;""", ProfileCompletenessSql.incomplete("sm"))
                .single(call().bind("member_id", memberId))
                .map(row -> row.getBoolean("complete"))
                .first()
                .orElse(true);
    }

    /**
     * The answers to one field from every member of a station, in one read.
     *
     * <p>For anything that asks the same question of a whole list at once. Asking member by member is
     * a query a member, which on a list of fifty is fifty round trips for one column.
     *
     * @param fieldId the field whose answers are wanted
     * @return the answers, one row per member who has given one
     */
    public List<ProfileFieldValue> findValuesOfField(int fieldId) {
        return query("SELECT member_id, field_id, value FROM profile_field_value WHERE field_id = :field_id;")
                .single(call().bind("field_id", fieldId))
                .map(ProfileFieldValue.map())
                .all();
    }

    /**
     * Finds a specific profile field value for a member.
     */
    public Optional<ProfileFieldValue> findValue(int memberId, int fieldId) {
        return query("""
                SELECT
                    member_id,
                    field_id,
                    value
                FROM
                    profile_field_value
                WHERE member_id = :member_id
                  AND field_id = :field_id;""")
                .single(call().bind("member_id", memberId).bind("field_id", fieldId))
                .map(ProfileFieldValue.map())
                .first();
    }

    /**
     * Sets a profile field value for a member, inserting or updating as needed.
     *
     * <p>The answer arrives as a JSON document rather than as text, and that is the point: the column
     * is JSONB, and a bare {@code 0170...} or {@code Müller} handed over as a string is not JSON and
     * ends the whole statement in an error. Taking a node instead leaves no caller a way to write one.
     *
     * @param memberId the member the answer belongs to
     * @param fieldId  the field being answered
     * @param value    the answer, or null to record no answer at all
     */
    public void setValue(int memberId, int fieldId, @Nullable JsonNode value) {
        query("""
                INSERT
                INTO
                    profile_field_value(member_id, field_id, value)
                VALUES
                    (:member_id, :field_id, :value::JSONB)
                ON CONFLICT (member_id, field_id) DO UPDATE SET
                    value = excluded.value;""")
                .single(call().bind("member_id", memberId)
                        .bind("field_id", fieldId)
                        .bind("value", value == null ? null : value.toString()))
                .insert();
    }

    /**
     * Deletes a specific profile field value for a member.
     */
    public boolean deleteValue(int memberId, int fieldId) {
        return query("DELETE FROM profile_field_value WHERE member_id = :member_id AND field_id = :field_id;")
                .single(call().bind("member_id", memberId).bind("field_id", fieldId))
                .delete()
                .changed();
    }

    /**
     * Delete all field values for a member where the field is NOT marked as keep_on_archive.
     */
    public void deleteNonArchivedValues(int memberId) {
        query("""
                DELETE FROM profile_field_value
                WHERE member_id = :member_id
                  AND field_id NOT IN (
                      SELECT id FROM profile_field WHERE keep_on_archive
                  );""").single(call().bind("member_id", memberId)).delete();
    }
}

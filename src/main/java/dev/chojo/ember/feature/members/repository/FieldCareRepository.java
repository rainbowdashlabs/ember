/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.members.entity.FieldCare;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Which member groups look after which profile fields of a station.
 */
@Singleton
public class FieldCareRepository {

    /**
     * The groups looking after one field.
     *
     * @param fieldId the field
     * @return its caretakers, by group
     */
    public List<FieldCare> findByField(int fieldId) {
        return query("""
                SELECT field_id, group_id, access
                FROM profile_field_group_access
                WHERE field_id = :field_id
                ORDER BY group_id;""")
                .single(call().bind("field_id", fieldId))
                .map(FieldCare.map())
                .all();
    }

    /**
     * Every field a group looks after.
     *
     * @param groupId the group
     * @return what it looks after, by field
     */
    public List<FieldCare> findByGroup(int groupId) {
        return query("""
                SELECT field_id, group_id, access
                FROM profile_field_group_access
                WHERE group_id = :group_id
                ORDER BY field_id;""")
                .single(call().bind("group_id", groupId))
                .map(FieldCare.map())
                .all();
    }

    /**
     * Every caretaker of a station's fields, for the screen that configures them.
     *
     * @param stationId the station
     * @return its caretakers, by field and group
     */
    public List<FieldCare> findByStation(int stationId) {
        return query("""
                SELECT a.field_id, a.group_id, a.access
                FROM profile_field_group_access a
                         JOIN profile_field f ON f.id = a.field_id
                WHERE f.station_id = :station_id
                ORDER BY a.field_id, a.group_id;""")
                .single(call().bind("station_id", stationId))
                .map(FieldCare.map())
                .all();
    }

    /**
     * What the groups one member is in look after, one row per field and group.
     *
     * @param memberId the member
     * @return the fields their groups look after
     */
    public List<FieldCare> findOfMember(int memberId) {
        return query("""
                SELECT a.field_id, a.group_id, a.access
                FROM profile_field_group_access a
                         JOIN member_group_entry e ON e.group_id = a.group_id
                WHERE e.member_id = :member_id
                ORDER BY a.field_id, a.group_id;""")
                .single(call().bind("member_id", memberId))
                .map(FieldCare.map())
                .all();
    }

    /**
     * The members of the groups looking after one field with writing, each once.
     *
     * @param fieldId the field
     * @return the member ids, in no particular order
     */
    public List<Integer> findMembersWriting(int fieldId) {
        return query("""
                SELECT DISTINCT e.member_id
                FROM profile_field_group_access a
                         JOIN member_group_entry e ON e.group_id = a.group_id
                WHERE a.field_id = :field_id
                  AND a.access = 'EDIT';""")
                .single(call().bind("field_id", fieldId))
                .map(row -> row.getInt("member_id"))
                .all();
    }

    /**
     * Replaces the groups looking after one field in one transaction. A group of another station than
     * the field's is left out; the caller refuses it before.
     *
     * @param fieldId the field
     * @param access  the groups from now on, each with how far it reaches
     */
    public void replaceForField(int fieldId, Map<Integer, FieldCareAccess> access) {
        Transactions.run(() -> {
            query("DELETE FROM profile_field_group_access WHERE field_id = :field_id;")
                    .single(call().bind("field_id", fieldId))
                    .delete();
            if (access.isEmpty()) return;
            var groupIds = List.copyOf(access.keySet());
            var levels = groupIds.stream().map(id -> access.get(id).name()).toList();
            query("""
                            INSERT INTO profile_field_group_access(field_id, group_id, access)
                            SELECT f.id, g.id, given.access
                            FROM unnest(:group_ids, :levels) AS given(group_id, access)
                                     JOIN member_group g ON g.id = given.group_id
                                     JOIN profile_field f ON f.id = :field_id AND f.station_id = g.station_id;""")
                    .single(call().bind("field_id", fieldId)
                            .bind("group_ids", groupIds, PostgreSqlTypes.INTEGER)
                            .bind("levels", levels, PostgreSqlTypes.TEXT))
                    .insert();
        });
    }

    /**
     * The current and former members of their station each field is asked of, by their kind of member or
     * by a group they are in.
     *
     * <p>The same rule as {@code ProfileFieldCore.fieldsFor} applies to one member, written for many at
     * once; a change to who is asked a question changes both.
     *
     * @param fieldIds the station fields
     * @return the member ids per field, missing for a field asked of nobody
     */
    public Map<Integer, Set<Integer>> membersAskedOf(Collection<Integer> fieldIds) {
        if (fieldIds.isEmpty()) return Map.of();
        var asked = new HashMap<Integer, Set<Integer>>();
        query("""
                SELECT DISTINCT a.field_id, sm.id AS member_id
                FROM profile_field_assignment a
                         JOIN profile_field f ON f.id = a.field_id
                         JOIN station_member sm ON sm.station_id = f.station_id
                WHERE a.field_id = ANY (:field_ids)
                  AND (a.role = coalesce(sm.user_type, 'MEMBER')
                       OR a.group_id IN (SELECT e.group_id FROM member_group_entry e WHERE e.member_id = sm.id));""")
                .single(call().bind("field_ids", List.copyOf(fieldIds), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("field_id"), row.getInt("member_id")))
                .all()
                .forEach(entry -> asked.computeIfAbsent(entry.getKey(), id -> new HashSet<>())
                        .add(entry.getValue()));
        return asked;
    }
}

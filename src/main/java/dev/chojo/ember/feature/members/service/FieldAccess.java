/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.members.entity.FieldCare;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.repository.FieldCareRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Which of a station's profile fields somebody reads and writes of other members, and whose answers they
 * reach at all.
 *
 * <p>Two things open a field. A reader's role opens the fields put to the kinds of member it may read,
 * as {@link ProfileFieldScopes} works out. A group the reader is in opens the fields it looks after, with
 * or without writing, once the reader may list members at all: without {@link StationPermission#MEMBER_LIST}
 * a group's care opens nothing. Every screen that shows answers of other members asks here, so no two of them can
 * disagree about a field.
 *
 * <p>A member's own answers and a guardian's view of the people in their care are not decided here.
 */
@Singleton
public class FieldAccess {
    private final ProfileFieldRepository fields;
    private final FieldCareRepository care;
    private final ProfileFieldService profileFields;
    private final GuardianPolicy guardians;

    @Inject
    public FieldAccess(
            ProfileFieldRepository fields,
            FieldCareRepository care,
            ProfileFieldService profileFields,
            GuardianPolicy guardians) {
        this.fields = fields;
        this.care = care;
        this.profileFields = profileFields;
        this.guardians = guardians;
    }

    /**
     * The station fields a reader reads of other members, by name.
     *
     * <p>On the member screens the role opens fields only with {@link StationPermission#MEMBER_READ};
     * elsewhere it opens them as it always did. The fields the reader's groups look after are added either
     * way, so somebody who reads the register and also looks after a field of the management sees it too.
     * Which member's answer to such a field the reader reaches is {@link #readable(FieldReader)}.
     *
     * @param reader the reader
     * @return the fields, each once
     */
    public List<ProfileField> readableFields(FieldReader reader) {
        return fieldsOf(reader).fields();
    }

    /**
     * The station fields a reader reads of other members, and whose answer to each.
     *
     * <p>A field the role opens is read of everybody, as it always was. A field opened only by a group
     * looking after it is read of the members it is asked of and of nobody else: somebody who left the
     * youth group keeps their old answer, and the youth leaders no longer read it.
     *
     * @param reader the reader
     * @return the fields and whose answers they reach
     */
    public ReadableFields readable(FieldReader reader) {
        var found = fieldsOf(reader);
        var caredOnly = found.fields().stream()
                .map(ProfileField::id)
                .filter(id -> !found.everybody().contains(id))
                .toList();
        return new ReadableFields(found.fields(), found.everybody(), care.membersAskedOf(caredOnly));
    }

    private ReadableFields fieldsOf(FieldReader reader) {
        var byId = new LinkedHashMap<Integer, ProfileField>();
        if (!reader.memberScreens() || reader.holds(StationPermission.MEMBER_READ)) {
            fields.findReadableBy(reader.stationId(), ProfileFieldScopes.readableBy(reader.permissions()))
                    .forEach(field -> byId.put(field.id(), field));
        }
        var everybody = Set.copyOf(byId.keySet());
        var caredOnly = new HashSet<>(caredFieldIds(reader, false));
        caredOnly.removeAll(everybody);
        if (!caredOnly.isEmpty()) {
            fields.findByStation(reader.stationId()).stream()
                    .filter(field -> caredOnly.contains(field.id()))
                    .forEach(field -> byId.put(field.id(), field));
        }
        var sorted = byId.values().stream()
                .sorted(Comparator.comparing(ProfileField::name))
                .toList();
        return new ReadableFields(sorted, everybody, Map.of());
    }

    /**
     * The fields a reader reads of other members, and whose answers.
     *
     * @param fields    the fields, by name
     * @param everybody the fields read of every member
     * @param askedOf   for each other field, the members it is asked of, whose answers alone are read
     */
    public record ReadableFields(
            List<ProfileField> fields, Set<Integer> everybody, Map<Integer, Set<Integer>> askedOf) {

        /**
         * Whether the reader reads one member's answer to one field.
         *
         * @param fieldId  the field
         * @param memberId the member
         * @return whether the answer reaches the reader
         */
        public boolean reads(int fieldId, int memberId) {
            return everybody.contains(fieldId)
                    || askedOf.getOrDefault(fieldId, Set.of()).contains(memberId);
        }

        /**
         * The fields the reader reads of one member.
         *
         * @param memberId the member
         * @return the field ids
         */
        public Set<Integer> idsOf(int memberId) {
            return fields.stream()
                    .map(ProfileField::id)
                    .filter(fieldId -> reads(fieldId, memberId))
                    .collect(Collectors.toUnmodifiableSet());
        }
    }

    /**
     * The ids of the station fields a reader reads of other members.
     *
     * @param reader the reader
     * @return the field ids
     * @see #readableFields(FieldReader)
     */
    public Set<Integer> readableFieldIds(FieldReader reader) {
        return readableFields(reader).stream().map(ProfileField::id).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * The ids of the station fields a reader writes of other members: every field with
     * {@link StationPermission#MEMBER_EDIT}, otherwise the ones their groups look after with writing.
     *
     * @param reader the writer
     * @return the field ids
     */
    public Set<Integer> editableFieldIds(FieldReader reader) {
        if (reader.holds(StationPermission.MEMBER_EDIT)) {
            return fields.findByStation(reader.stationId()).stream()
                    .map(ProfileField::id)
                    .collect(Collectors.toUnmodifiableSet());
        }
        return caredFieldIds(reader, true);
    }

    /**
     * The ids of the fields the reader's groups look after that are asked of one member. A field a member
     * is not asked is no reason to read anything of them.
     *
     * @param reader   the reader
     * @param memberId the member
     * @param writing  whether only the fields looked after with writing count
     * @return the field ids
     */
    public Set<Integer> caredFieldIdsAskedOf(FieldReader reader, int memberId, boolean writing) {
        var cared = caredFieldIds(reader, writing);
        if (cared.isEmpty()) return Set.of();
        return profileFields.findApplicableFields(memberId).stream()
                .filter(field -> field.origin() == FieldOrigin.STATION)
                .map(ProfileFieldService.MergedField::id)
                .filter(cared::contains)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Whether somebody reads answers of this member at all: the member themselves or whoever acts for
     * them, a reader of the register, or a lister whose groups look after a field asked of them.
     *
     * @param session  the reader
     * @param memberId the member, already known to be of the reader's station
     * @return whether they reach the member's answers
     */
    public boolean mayReadAnswersOf(StationSession session, int memberId) {
        if (session.hasPermission(StationPermission.MEMBER_READ)) return true;
        if (guardians.mayActFor(session.user(), memberId)) return true;
        return !caredFieldIdsAskedOf(FieldReader.onMemberScreens(session), memberId, false)
                .isEmpty();
    }

    /**
     * Whether somebody writes answers of this member at all: the member themselves or whoever acts for
     * them, an editor of the register, or a lister whose groups look after a field asked of them with
     * writing.
     *
     * @param session  the writer
     * @param memberId the member, already known to be of the writer's station
     * @return whether they may write any answer of the member
     */
    public boolean mayWriteAnswersOf(StationSession session, int memberId) {
        if (session.hasPermission(StationPermission.MEMBER_EDIT)) return true;
        if (guardians.mayActFor(session.user(), memberId)) return true;
        return !caredFieldIdsAskedOf(FieldReader.onMemberScreens(session), memberId, true)
                .isEmpty();
    }

    private Set<Integer> caredFieldIds(FieldReader reader, boolean writing) {
        if (!reader.holds(StationPermission.MEMBER_LIST)) return Set.of();
        var ids = new HashSet<Integer>();
        for (FieldCare entry : care.findOfMember(reader.memberId())) {
            if (!writing || entry.access().writes()) ids.add(entry.fieldId());
        }
        return Set.copyOf(ids);
    }
}

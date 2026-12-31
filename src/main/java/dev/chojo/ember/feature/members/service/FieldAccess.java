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
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.repository.FieldCareRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.ProfileFieldService.MergedField;
import dev.chojo.ember.feature.members.service.ProfileFieldService.MergedValue;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Which of a station's profile fields somebody reads and writes of other members, and whose answers they
 * reach at all.
 *
 * <p>Two things open a field. On the member screens {@link StationPermission#MEMBER_READ} opens every field, as
 * it does on a member's own page; elsewhere a reader's role opens the fields put to the kinds of member it may
 * read, as {@link ProfileFieldScopes} works out. A group the reader is in opens the fields it looks after, with
 * or without writing, once the reader may list members at all: without {@link StationPermission#MEMBER_LIST}
 * a group's care opens nothing. Every screen that shows answers of other members asks here, so no two of them can
 * disagree about a field.
 *
 * <p>A member's own answers and a guardian's view of the people in their care are passed through
 * unchanged: whoever reaches the whole profile is never narrowed here.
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
     * <p>On the member screens these are all fields with {@link StationPermission#MEMBER_READ} and none without
     * it; elsewhere the role opens them. The fields the reader's groups look after are added either way.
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
        openedFields(reader).forEach(field -> byId.put(field.id(), field));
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

    /** The fields the reader's own rights open of every member, before what their groups look after. */
    private List<ProfileField> openedFields(FieldReader reader) {
        if (!reader.memberScreens()) {
            return fields.findReadableBy(reader.stationId(), ProfileFieldScopes.readableBy(reader.permissions()));
        }
        return reader.holds(StationPermission.MEMBER_READ) ? fields.findByStation(reader.stationId()) : List.of();
    }

    /**
     * Whom a member list is exported as: with {@link StationPermission#MEMBER_EXPORT} the reader themselves,
     * otherwise somebody holding nothing but the right to list members, which leaves the names, the kinds of
     * member and the answers to the fields their groups look after.
     *
     * @param session the reader
     * @return the reader to export as, empty where they have neither the right nor a field to look after
     */
    public Optional<FieldReader> exporterFor(StationSession session) {
        var reader = FieldReader.onMemberScreens(session);
        if (reader.holds(StationPermission.MEMBER_EXPORT)) return Optional.of(reader);
        if (caredFieldIds(reader, false).isEmpty()) return Optional.empty();
        return Optional.of(
                new FieldReader(reader.stationId(), reader.memberId(), Set.of(StationPermission.MEMBER_LIST), true));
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
        return askedOf(memberId, caredFieldIds(reader, writing));
    }

    /**
     * The fields the reader's groups look after that each member of the station is asked, for every member at once.
     *
     * @param reader  the reader
     * @param writing whether only the fields looked after with editing count
     * @return the field ids by member id, missing for a member asked none of them
     */
    public Map<Integer, Set<Integer>> caredFieldIdsByMember(FieldReader reader, boolean writing) {
        var byMember = new HashMap<Integer, Set<Integer>>();
        care.membersAskedOf(caredFieldIds(reader, writing))
                .forEach((fieldId, members) ->
                        members.forEach(memberId -> byMember.computeIfAbsent(memberId, id -> new HashSet<>())
                                .add(fieldId)));
        return byMember;
    }

    /**
     * How far somebody reaches into one member's profile, worked out once for a request.
     *
     * <p>The member themselves and whoever acts for them reach the whole profile, as does a reader of the
     * register for reading and an editor of it for writing. Anybody else reaches the fields their groups
     * look after that are asked of the member, which may be none.
     *
     * @param session  the reader or writer
     * @param memberId the member, already known to be of their station
     * @return the reach
     */
    public ProfileReach reachOf(StationSession session, int memberId) {
        boolean actsFor = guardians.mayActFor(session.user(), memberId);
        boolean readsAll = actsFor || session.hasPermission(StationPermission.MEMBER_READ);
        boolean writesAll = actsFor || session.hasPermission(StationPermission.MEMBER_EDIT);
        if (readsAll && writesAll) return new ProfileReach(null, null);
        var reader = FieldReader.onMemberScreens(session);
        var caredRead = caredFieldIds(reader, false);
        var caredWritten = caredFieldIds(reader, true);
        var asked = caredRead.isEmpty() ? Set.<Integer>of() : askedOf(memberId, caredRead);
        return new ProfileReach(
                readsAll ? null : asked,
                writesAll
                        ? null
                        : asked.stream().filter(caredWritten::contains).collect(Collectors.toUnmodifiableSet()));
    }

    /**
     * How far somebody reaches into one member's profile.
     *
     * @param readsOnly  the station fields they read, or null for the whole profile
     * @param writesOnly the station fields they write, or null for the whole profile
     */
    public record ProfileReach(
            @Nullable Set<Integer> readsOnly, @Nullable Set<Integer> writesOnly) {

        /**
         * Whether they read any answer of the member.
         *
         * @return whether the answers reach them
         */
        public boolean mayRead() {
            return readsOnly == null || !readsOnly.isEmpty();
        }

        /**
         * Whether they write any answer of the member.
         *
         * @return whether they may save answers
         */
        public boolean mayWrite() {
            return writesOnly == null || !writesOnly.isEmpty();
        }
    }

    /**
     * Whether somebody reads answers of this member at all.
     *
     * @param session  the reader
     * @param memberId the member, already known to be of the reader's station
     * @return whether they reach the member's answers
     * @see #reachOf(StationSession, int)
     */
    public boolean mayReadAnswersOf(StationSession session, int memberId) {
        return reachOf(session, memberId).mayRead();
    }

    /**
     * Whether somebody writes answers of this member at all.
     *
     * @param session  the writer
     * @param memberId the member, already known to be of the writer's station
     * @return whether they may write any answer of the member
     * @see #reachOf(StationSession, int)
     */
    public boolean mayWriteAnswersOf(StationSession session, int memberId) {
        return reachOf(session, memberId).mayWrite();
    }

    /**
     * The questions of one member's form as somebody sees them.
     *
     * <p>Who reads only some fields sees those, and a condition on a field they do not see is dropped, so
     * the question shows rather than hanging on an answer they cannot read. Who writes only some fields
     * sees every other one locked.
     *
     * @param reach how far the reader reaches into this member's profile
     * @param form  the member's form
     * @return the questions this reader sees
     */
    public List<MergedField> formAsSeenBy(ProfileReach reach, List<MergedField> form) {
        var read = reach.readsOnly();
        var written = reach.writesOnly();
        return form.stream()
                .filter(field -> read == null || isStationField(field.origin(), field.id(), read))
                .map(field -> {
                    boolean locked =
                            written == null ? field.readonly() : !isStationField(field.origin(), field.id(), written);
                    Integer condition = field.shownIfFieldId();
                    boolean conditionSeen = read == null || condition == null || read.contains(condition);
                    return field.seenAs(locked, conditionSeen ? condition : null);
                })
                .toList();
    }

    /**
     * The answers of one member as somebody sees them: who reads only some fields, only those answers.
     *
     * @param reach   how far the reader reaches into this member's profile
     * @param answers every answer of the member
     * @return the answers this reader sees
     */
    public List<MergedValue> answersAsSeenBy(ProfileReach reach, List<MergedValue> answers) {
        var read = reach.readsOnly();
        if (read == null) return answers;
        return answers.stream()
                .filter(answer -> isStationField(answer.origin(), answer.fieldId(), read))
                .toList();
    }

    /**
     * Who somebody writes a member's answers as: the management with the right to edit the register, the
     * member or whoever acts for them, or a caretaker of the fields their groups look after.
     *
     * @param session the writer
     * @param reach   how far they reach into this member's profile
     * @return the writer, which decides the locks they pass
     */
    public ProfileWriter writerFor(StationSession session, ProfileReach reach) {
        var held = session.user().permissions();
        if (session.hasPermission(StationPermission.MEMBER_EDIT)) return ProfileWriter.station(true, held);
        var written = reach.writesOnly();
        return written == null ? ProfileWriter.station(false, held) : ProfileWriter.caretaker(written, held);
    }

    private static boolean isStationField(FieldOrigin origin, int fieldId, Set<Integer> fieldIds) {
        return origin == FieldOrigin.STATION && fieldIds.contains(fieldId);
    }

    private Set<Integer> askedOf(int memberId, Set<Integer> cared) {
        if (cared.isEmpty()) return Set.of();
        return profileFields.findApplicableFields(memberId).stream()
                .filter(field -> isStationField(field.origin(), field.id(), cared))
                .map(MergedField::id)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * The ids of the fields the reader's groups look after, whoever they are asked of. Only a reader who may list
     * members has any.
     *
     * @param reader  the reader
     * @param writing whether only the fields looked after with writing count
     * @return the field ids
     */
    public Set<Integer> caredFieldIds(FieldReader reader, boolean writing) {
        if (!reader.holds(StationPermission.MEMBER_LIST)) return Set.of();
        var ids = new HashSet<Integer>();
        for (FieldCare entry : care.findOfMember(reader.memberId())) {
            if (!writing || entry.access().writes()) ids.add(entry.fieldId());
        }
        return Set.copyOf(ids);
    }
}

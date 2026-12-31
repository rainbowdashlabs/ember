/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.FieldValueEntry;
import dev.chojo.ember.feature.members.entity.ProfileAuthor;
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.ProfileFieldService.MergedField;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Writes the answers of many members to the station's fields in one go.
 *
 * <p>Each member is written the way their own page writes them, with the reach and the locks of the writer worked
 * out for that member, so a batch never writes what a single save would not. One value turned away keeps no other
 * from being stored: every value that was not written comes back with the reason.
 */
@Singleton
public class ProfileBatchService {
    /** The most members one batch writes. */
    public static final int MAX_MEMBERS = 500;
    /** The most values one batch writes. */
    public static final int MAX_VALUES = 5000;

    private final ProfileFieldService profileFields;
    private final StationMemberRepository members;
    private final FieldAccess fieldAccess;
    private final Notifier notifier;

    @Inject
    public ProfileBatchService(
            ProfileFieldService profileFields,
            StationMemberRepository members,
            FieldAccess fieldAccess,
            Notifier notifier) {
        this.notifier = notifier;
        this.profileFields = profileFields;
        this.members = members;
        this.fieldAccess = fieldAccess;
    }

    /**
     * Stores the values, member by member, each member's in one transaction. What was stored is announced even
     * where a fault ends the batch early.
     *
     * @param session the writer, at the station the members belong to
     * @param values  the values to store
     * @return the values that were not stored, each with the reason
     * @throws RefusalResponse {@link MemberRefusal#PROFILE_BATCH_TOO_LARGE} for more members or values than one
     *                         batch takes; nothing is stored then
     */
    public List<BatchProblem> write(StationSession session, List<BatchValue> values) {
        var byMember = values.stream()
                .collect(Collectors.groupingBy(BatchValue::memberId, LinkedHashMap::new, Collectors.toList()));
        if (values.size() > MAX_VALUES || byMember.size() > MAX_MEMBERS) {
            throw MemberRefusal.PROFILE_BATCH_TOO_LARGE.raise();
        }
        var outcome = new Outcome();
        try {
            byMember.forEach((memberId, asked) -> writeMember(session, memberId, lastPerField(asked), outcome));
        } finally {
            announce(session, outcome.changes);
        }
        return outcome.problems;
    }

    /** One value per field, the last one where a field is given twice. */
    private static List<BatchValue> lastPerField(List<BatchValue> values) {
        var byField = new LinkedHashMap<Integer, BatchValue>();
        values.forEach(value -> byField.put(value.fieldId(), value));
        return List.copyOf(byField.values());
    }

    /** What a batch came to so far: the values turned away, and what changed of whom. */
    private static final class Outcome {
        private final List<BatchProblem> problems = new ArrayList<>();
        private final List<MemberChange> changes = new ArrayList<>();
    }

    private record MemberChange(int memberId, ProfileWriter writer, List<String> fieldNames) {}

    private void writeMember(StationSession session, int memberId, List<BatchValue> values, Outcome outcome) {
        boolean here = members.findById(memberId)
                .filter(member -> member.stationId() == session.stationId())
                .isPresent();
        if (!here) {
            outcome.problems.addAll(refuseAll(values, GeneralRefusal.NOT_HERE_OR_NOT_YOURS));
            return;
        }
        var reach = fieldAccess.reachOf(session, memberId);
        if (!reach.mayWrite()) {
            outcome.problems.addAll(refuseAll(values, MemberRefusal.PROFILE_NOT_YOURS_TO_WRITE));
            return;
        }

        var writer = fieldAccess.writerFor(session, reach);
        var writable = writableFields(memberId, writer);
        var stored = storedAnswers(memberId);
        var accepted = new ArrayList<BatchValue>();
        for (var value : values) {
            var problem = writable.contains(value.fieldId())
                    ? problemWith(value, stored.get(value.fieldId()))
                    : BatchProblem.refused(value, MemberRefusal.PROFILE_FIELD_NOT_WRITABLE.raise());
            if (problem == null) accepted.add(value);
            else outcome.problems.add(problem);
        }
        var changed = store(session, memberId, accepted, writer, outcome.problems);
        if (!changed.isEmpty()) outcome.changes.add(new MemberChange(memberId, writer, changed));
    }

    /**
     * Stores one member's values together. Where that is refused, each is tried on its own, so the refusal is
     * found on the value it is about and the others are kept.
     *
     * @return the names of the fields whose answer changed
     */
    private List<String> store(
            StationSession session,
            int memberId,
            List<BatchValue> values,
            ProfileWriter writer,
            List<BatchProblem> problems) {
        if (values.isEmpty()) return List.of();
        var entries = values.stream()
                .map(value -> new FieldValueEntry(value.fieldId(), value.value()))
                .toList();
        try {
            return profileFields.setValuesUnannounced(
                    memberId, entries, ProfileAuthor.member(session.member()), writer);
        } catch (RefusalResponse refusal) {
            if (values.size() == 1) {
                problems.add(BatchProblem.refused(values.getFirst(), refusal));
                return List.of();
            }
            return values.stream()
                    .flatMap(value -> store(session, memberId, List.of(value), writer, problems).stream())
                    .toList();
        }
    }

    /**
     * Notifies the member management of what changed: about one member as their own page does, about several in one
     * notice, so forty new dates are not forty notices.
     */
    private void announce(StationSession session, List<MemberChange> changes) {
        if (changes.isEmpty()) return;
        if (changes.size() == 1) {
            var change = changes.getFirst();
            profileFields.announceChange(
                    change.memberId(), change.fieldNames(), ProfileAuthor.member(session.member()), change.writer());
            return;
        }
        String fieldNames = changes.stream()
                .flatMap(change -> change.fieldNames().stream())
                .distinct()
                .collect(Collectors.joining(", "));
        notifier.notify(
                StationAudience.holders(session.stationId(), StationPermission.MEMBER_MANAGER)
                        .except(session.member().id()),
                NotificationType.PROFILE_FIELDS_CHANGED,
                NotificationData.of(
                        new NotificationParams.ProfileFieldsChanged(changes.size(), fieldNames),
                        NotificationLinks.memberChangeHistory()),
                Delivery.EVERY_TIME);
    }

    private Set<Integer> writableFields(int memberId, ProfileWriter writer) {
        return profileFields.findApplicableFields(memberId).stream()
                .filter(field -> field.origin() == FieldOrigin.STATION && ProfileAnswers.writable(field, writer))
                .map(MergedField::id)
                .collect(Collectors.toSet());
    }

    private Map<Integer, String> storedAnswers(int memberId) {
        var stored = new HashMap<Integer, String>();
        for (var answer : profileFields.findValues(memberId)) {
            if (answer.origin() == FieldOrigin.STATION) stored.put(answer.fieldId(), answer.value());
        }
        return stored;
    }

    /**
     * What keeps a value from being stored before it is measured against its field: somebody changed the answer
     * since the writer saw it, to something else than the writer wants, or one of the two cannot be read.
     */
    private static @Nullable BatchProblem problemWith(BatchValue value, @Nullable String stored) {
        try {
            boolean asSeen = ProfileAnswers.unchanged(stored, ProfileAnswers.said(value.before()));
            boolean asWanted = ProfileAnswers.unchanged(stored, ProfileAnswers.said(value.value()));
            return asSeen || asWanted ? null : BatchProblem.conflict(value, stored);
        } catch (RefusalResponse unreadable) {
            return BatchProblem.refused(value, unreadable);
        }
    }

    private static List<BatchProblem> refuseAll(List<BatchValue> values, Refusal refusal) {
        return values.stream()
                .map(value -> BatchProblem.refused(value, refusal.raise()))
                .toList();
    }

    /**
     * One answer to store.
     *
     * @param memberId whose answer it is
     * @param fieldId  the station's field it answers
     * @param before   the answer the writer saw, as its JSON document, or null where there was none
     * @param value    the new answer as its JSON document, or null to clear it
     */
    public record BatchValue(
            int memberId,
            int fieldId,
            @Nullable String before,
            @Nullable String value) {}

    /** Why a value was not stored. */
    public enum BatchProblemKind {
        /** Somebody changed the answer after the writer saw it. */
        CONFLICT,
        /** The writer may not write it, or the field does not take it. */
        REFUSED
    }

    /**
     * One value that was not stored.
     *
     * @param memberId whose answer it would have been
     * @param fieldId  the field
     * @param kind     why it was not stored
     * @param current  the answer stored now, as its JSON document, on a conflict; null where there is none
     * @param refusal  what refused it, null on a conflict
     */
    public record BatchProblem(
            int memberId,
            int fieldId,
            BatchProblemKind kind,
            @Nullable String current,
            @Nullable ErrorResponseWrapper refusal) {

        static BatchProblem conflict(BatchValue value, @Nullable String current) {
            return new BatchProblem(value.memberId(), value.fieldId(), BatchProblemKind.CONFLICT, current, null);
        }

        static BatchProblem refused(BatchValue value, RefusalResponse refusal) {
            var body = ErrorResponseWrapper.of(refusal.refusal(), refusal.getMessage(), null, refusal.detail());
            return new BatchProblem(value.memberId(), value.fieldId(), BatchProblemKind.REFUSED, null, body);
        }
    }
}

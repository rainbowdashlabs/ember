/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.RuleNode;
import dev.chojo.ember.feature.members.entity.RuleOperator;
import dev.chojo.ember.feature.members.entity.RuleOwner;
import dev.chojo.ember.feature.members.entity.RuleValue;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.ProfileBatchService.BatchProblem;
import dev.chojo.ember.feature.members.service.ProfileBatchService.BatchProblemKind;
import dev.chojo.ember.feature.members.service.ProfileBatchService.BatchValue;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.QuestionValues;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.StringNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/** Answers of many members written at once: who writes which of them, and what becomes of those turned away. */
class ProfileBatchServiceTest extends RepositoryTestBase {
    private final List<Integer> accounts = new ArrayList<>();
    private ProfileBatchService service;
    private Notifier notifier;
    private Station station;
    private Station elsewhere;
    private StationMember anna;
    private StationMember ben;
    private StationMember caretaker;
    private StationSession management;
    private StationSession caring;
    private int size;
    private int expiry;

    @BeforeEach
    void setup() {
        notifier = mock(Notifier.class);
        service = new ProfileBatchService(
                newProfileFieldService(newProfileFieldCore(notifier, mock(DomainEventBus.class))),
                stationMemberRepo,
                fieldAccess,
                notifier);
        station = stationRepo.create("Batch Station");
        elsewhere = stationRepo.create("Batch Elsewhere");
        anna = member(station, "anna", StationUserType.MEMBER);
        ben = member(station, "ben", StationUserType.MEMBER);
        caretaker = member(station, "caretaker", StationUserType.TEAM);
        size = field("Schuhgröße", FieldType.TEXT);
        expiry = field("Ablaufdatum", FieldType.DATE);
        var carers = memberGroupRepo.create(station.id(), "Pflege");
        memberGroupRepo.addMember(carers.id(), caretaker.id());
        fieldCareRepo.replaceForField(expiry, Map.of(carers.id(), FieldCareAccess.EDIT));
        fieldCareRepo.replaceForField(size, Map.of(carers.id(), FieldCareAccess.READ));
        management = stationSession(
                caretaker, StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ, StationPermission.MEMBER_EDIT);
        caring = stationSession(caretaker, StationPermission.MEMBER_LIST);
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        accounts.forEach(accountRepo::delete);
    }

    @Test
    void theManagementWritesManyMembersAtOnce() {
        var problems = service.write(
                management,
                List.of(
                        value(anna, size, null, "\"38\""),
                        value(ben, size, null, "\"43\""),
                        value(ben, expiry, null, "\"2027-04-01\"")));

        assertTrue(problems.isEmpty());
        assertEquals("38", answer(anna, size));
        assertEquals("43", answer(ben, size));
        assertEquals("2027-04-01", answer(ben, expiry));
    }

    /** A value left empty takes the stored answer away. */
    @Test
    void noValueClearsTheAnswer() {
        profileFieldRepo.setValue(anna.id(), size, StringNode.valueOf("38"));

        var problems = service.write(management, List.of(value(anna, size, "\"38\"", null)));

        assertTrue(problems.isEmpty());
        assertEquals("", answer(anna, size));
    }

    /** One value the field does not take is turned away alone, and the member's other value is kept. */
    @Test
    void aRefusedValueKeepsNoOtherFromBeingStored() {
        var problems = service.write(
                management, List.of(value(anna, expiry, null, "\"irgendwann\""), value(anna, size, null, "\"38\"")));

        refused(MemberRefusal.PROFILE_ANSWER_NOT_ACCEPTED, anna, expiry, problems);
        assertEquals("38", answer(anna, size));
        assertEquals("", answer(anna, expiry));
    }

    /** A caretaker writes the fields they look after with editing, and learns nothing about any other. */
    @Test
    void aCaretakerWritesOnlyWhatTheyLookAfterWithEditing() {
        profileFieldRepo.setValue(anna.id(), size, StringNode.valueOf("38"));

        var problems = service.write(
                caring, List.of(value(anna, expiry, null, "\"2027-04-01\""), value(anna, size, "\"40\"", "\"41\"")));

        refused(MemberRefusal.PROFILE_FIELD_NOT_WRITABLE, anna, size, problems);
        assertNull(problems.getFirst().current(), "the stored answer is not shown");
        assertEquals("2027-04-01", answer(anna, expiry));
        assertEquals("38", answer(anna, size));
    }

    @Test
    void aMemberNotAskedTheFieldTakesNoValue() {
        var guardian = member(station, "guardian", StationUserType.GUARDIAN);

        refused(
                MemberRefusal.PROFILE_FIELD_NOT_WRITABLE,
                guardian,
                size,
                service.write(management, List.of(value(guardian, size, null, "\"38\""))));
        refused(
                MemberRefusal.PROFILE_NOT_YOURS_TO_WRITE,
                guardian,
                expiry,
                service.write(caring, List.of(value(guardian, expiry, null, "\"2027-04-01\""))));
    }

    /** An answer somebody changed meanwhile stays, unless both wanted the same. */
    @Test
    void anAnswerChangedMeanwhileIsAConflict() {
        profileFieldRepo.setValue(anna.id(), size, StringNode.valueOf("39"));
        profileFieldRepo.setValue(ben.id(), size, StringNode.valueOf("43"));

        var problems = service.write(
                management, List.of(value(anna, size, "\"38\"", "\"40\""), value(ben, size, null, "\"43\"")));

        assertEquals(1, problems.size());
        assertEquals(BatchProblemKind.CONFLICT, problems.getFirst().kind());
        assertEquals("39", QuestionValues.read(problems.getFirst().current()));
        assertEquals("39", answer(anna, size));
    }

    @Test
    void aMemberOfAnotherStationIsNotHere() {
        var stranger = member(elsewhere, "stranger", StationUserType.MEMBER);

        refused(
                GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                stranger,
                size,
                service.write(management, List.of(value(stranger, size, null, "\"38\""))));
    }

    /** Several members come as one notice, a single one as a save on their own page does, and no change as none. */
    @Test
    void severalMembersAreOneNotice() {
        service.write(management, List.of(value(anna, size, null, "\"38\""), value(ben, size, null, "\"43\"")));

        verify(notifier)
                .notify(
                        any(),
                        eq(NotificationType.PROFILE_FIELDS_CHANGED),
                        argThat(data ->
                                data.params().equals(new NotificationParams.ProfileFieldsChanged(2, "Schuhgröße"))),
                        eq(Delivery.EVERY_TIME));
        verifyNoMoreInteractions(notifier);

        service.write(management, List.of(value(anna, size, "\"38\"", "\"39\"")));
        verify(notifier).notify(any(), eq(NotificationType.PROFILE_FIELD_CHANGED), any(), any());

        service.write(management, List.of(value(anna, size, "\"39\"", "\"39\"")));
        verifyNoMoreInteractions(notifier);
    }

    /**
     * An answer that would move somebody into a group granting more than the writer holds is refused by itself, and
     * the member's other answer is kept.
     */
    @Test
    void anAnswerARuleOfAGrantingGroupReadsIsRefusedAlone() {
        var granting = memberGroupRepo.create(station.id(), "Verwaltung");
        memberGroupRepo.addGroupPermission(
                granting.id(),
                stationMemberRepo
                        .findPermissionByName(StationPermission.MEMBER_MANAGE_GROUP)
                        .orElseThrow()
                        .id());
        memberRuleRepo.replace(
                station.id(),
                RuleOwner.group(granting.id()),
                RuleNode.all(RuleNode.field(expiry, RuleOperator.EMPTY, RuleValue.empty())));

        var problems = service.write(
                management, List.of(value(anna, expiry, null, "\"2027-04-01\""), value(anna, size, null, "\"38\"")));

        refused(MemberRefusal.GROUP_GRANTS_MORE_THAN_YOURS_THROUGH_RULE, anna, expiry, problems);
        assertEquals("", answer(anna, expiry));
        assertEquals("38", answer(anna, size));
    }

    @Test
    void theLastOfTwoValuesForOneFieldCounts() {
        profileFieldRepo.setValue(anna.id(), size, StringNode.valueOf("38"));

        service.write(
                management, List.of(value(anna, size, "\"38\"", "\"40\""), value(anna, size, "\"38\"", "\"38\"")));

        assertEquals("38", answer(anna, size));
    }

    @Test
    void moreValuesThanABatchTakesStoreNothing() {
        var values = IntStream.rangeClosed(0, ProfileBatchService.MAX_VALUES)
                .mapToObj(field -> new BatchValue(anna.id(), field, null, "\"38\""))
                .toList();

        assertEquals(
                MemberRefusal.PROFILE_BATCH_TOO_LARGE,
                assertThrows(RefusalResponse.class, () -> service.write(management, values))
                        .refusal());
    }

    @Test
    void moreMembersThanABatchTakesStoreNothing() {
        var values = new ArrayList<BatchValue>();
        values.add(value(anna, size, null, "\"38\""));
        IntStream.range(0, ProfileBatchService.MAX_MEMBERS)
                .forEach(offset -> values.add(new BatchValue(1_000_000 + offset, size, null, "\"38\"")));

        var refusal = assertThrows(RefusalResponse.class, () -> service.write(management, values));

        assertEquals(MemberRefusal.PROFILE_BATCH_TOO_LARGE, refusal.refusal());
        assertEquals("", answer(anna, size));
    }

    private static void refused(Refusal refusal, StationMember member, int fieldId, List<BatchProblem> problems) {
        assertEquals(1, problems.size());
        var problem = problems.getFirst();
        assertEquals(member.id(), problem.memberId());
        assertEquals(fieldId, problem.fieldId());
        assertEquals(BatchProblemKind.REFUSED, problem.kind());
        assertEquals(refusal.code(), problem.refusal().code());
    }

    private static BatchValue value(StationMember member, int fieldId, String before, String value) {
        return new BatchValue(member.id(), fieldId, before, value);
    }

    private static String answer(StationMember member, int fieldId) {
        return profileFieldService.findValues(member.id()).stream()
                .filter(stored -> stored.fieldId() == fieldId)
                .map(stored -> QuestionValues.read(stored.value()))
                .findFirst()
                .orElse("");
    }

    private int field(String name, FieldType type) {
        int id = profileFieldRepo
                .create(station.id(), name, type, ProfileFieldConfig.parse("{}"), false, false, null)
                .id();
        profileFieldRepo.assignToRole(id, ProfileFieldScope.MEMBER, 0, null, null, null);
        return id;
    }

    private StationMember member(Station at, String name, StationUserType type) {
        var account = accountRepo.create("batch-" + name + "@test.com", name, "Batch");
        accounts.add(account.id());
        var created = stationMemberRepo.create(at.id(), account.id());
        stationMemberRepo.setUserType(created.id(), type);
        return stationMemberRepo.findById(created.id()).orElseThrow();
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository.MemberGrant;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.restriction.RestrictionSet;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

/**
 * Decides who may take a test: the role, group and tag restrictions, the per-member access
 * grants that bypass them, and the test's own status and time window.
 */
@Singleton
public class QuizTestAccessService {
    private static final Logger log = LoggerFactory.getLogger(QuizTestAccessService.class);

    private final QuizTestRepository testRepository;
    private final RestrictionService restrictionService;
    private final MemberNameResolver names;

    @Inject
    public QuizTestAccessService(
            QuizTestRepository testRepository, RestrictionService restrictionService, MemberNameResolver names) {
        this.testRepository = testRepository;
        this.restrictionService = restrictionService;
        this.names = names;
    }

    /**
     * Checks whether a member may take a test right now: it has to be active and started, and either granted to the
     * member directly or admitted by its restrictions inside its time window. An open direct grant reaches past the
     * test's end, until the grant's own closing time, so somebody can make the test up afterwards.
     */
    public boolean isTestAccessible(QuizTest test, int memberId, Set<StationPermission> memberPermissions) {
        if (!hasStarted(test)) return false;
        if (testRepository.hasMemberAccess(test.id(), memberId)) return true;
        return isOpen(test) && canMemberAccess(test.id(), memberId, memberPermissions);
    }

    /**
     * Whether a member may write the test now as far as its time goes: inside its window, or after its end with an
     * open direct grant. Who the test is meant for is a separate question.
     */
    public boolean admitsNow(QuizTest test, int memberId) {
        if (isOpen(test)) return true;
        return hasStarted(test) && testRepository.hasMemberAccess(test.id(), memberId);
    }

    /** Whether a test can be taken right now by everybody it is meant for: active and inside its time window. */
    public static boolean isOpen(QuizTest test) {
        if (!hasStarted(test)) return false;
        return test.endAt() == null || !Instant.now().isAfter(test.endAt());
    }

    /** Whether a test is active and its start has come, whether or not its end has passed. */
    public static boolean hasStarted(QuizTest test) {
        if (test.status() != TestStatus.ACTIVE) return false;
        return test.startAt() == null || !Instant.now().isBefore(test.startAt());
    }

    /**
     * Whether a test is meant for a member: granted directly, or taken in by its restrictions without the bypass
     * a manager has for looking at it.
     */
    public boolean isMeantFor(int testId, int memberId) {
        return testRepository.hasMemberAccess(testId, memberId)
                || restrictionService.includes(RestrictionType.QUIZ_TEST, testId, memberId);
    }

    /** The current members of the test's station it is meant for, as {@link #isMeantFor} decides, in one read. */
    public Set<Integer> meantFor(QuizTest test) {
        var members = new HashSet<>(testRepository.findMembersWithAccess(test.id(), test.stationId()));
        members.addAll(restrictionService.matchingMembers(RestrictionType.QUIZ_TEST, test.id(), test.stationId()));
        return members;
    }

    /**
     * Checks if a member can access a quiz test based on its restrictions.
     * Delegates to the DB function which resolves the member's identity internally.
     */
    public boolean canMemberAccess(int testId, int memberId, Set<StationPermission> memberPermissions) {
        return restrictionService.checkRestriction(RestrictionType.QUIZ_TEST, testId, memberId, memberPermissions);
    }

    /**
     * Retrieves the restriction set for a test.
     */
    public RestrictionSet findRestrictions(int testId) {
        var test = testRepository.findById(testId).orElse(null);
        RestrictionMode mode = test != null ? test.restrictionMode() : RestrictionMode.OR;
        return restrictionService.findRestrictionSet(RestrictionType.QUIZ_TEST, testId, mode);
    }

    public void setRestrictions(int testId, RestrictionSelection selection) {
        restrictionService.setRestrictions(RestrictionType.QUIZ_TEST, testId, selection);
        log.info("Updated restrictions for quiz test {}", testId);
    }

    public void updateRestrictionMode(int testId, RestrictionMode mode) {
        testRepository.updateRestrictionMode(testId, mode);
        log.info("Updated restriction mode for quiz test {} to {}", testId, mode);
    }

    public void grantMemberAccess(int testId, int memberId, @Nullable Instant closesAt) {
        testRepository.grantMemberAccess(testId, memberId, closesAt);
        log.info("Granted access to quiz test {} for member {}", testId, memberId);
    }

    public void revokeMemberAccess(int testId, int memberId) {
        testRepository.revokeMemberAccess(testId, memberId);
        log.info("Revoked access to quiz test {} for member {}", testId, memberId);
    }

    /**
     * The members who could have written the test and have not: it is meant for them by its restrictions or by a
     * direct grant, open or run out, and they have no attempt at it in any state. Each comes with their name, so the
     * list can be read without the station's member list, and the direct grant they hold already, if any.
     */
    public List<MakeUpCandidate> makeUpCandidates(QuizTest test) {
        var attempted = testRepository.findAttempts(test.id()).stream()
                .map(QuizTestAttempt::memberId)
                .collect(Collectors.toSet());
        var grants = new HashMap<Integer, MemberGrant>();
        testRepository
                .findMemberGrants(test.id(), test.stationId())
                .forEach(grant -> grants.put(grant.memberId(), grant));
        var could = new HashSet<>(meantFor(test));
        could.addAll(grants.keySet());
        var writers = could.stream()
                .filter(memberId -> !attempted.contains(memberId))
                .sorted()
                .toList();
        var nameOf = names.identified(writers);
        return writers.stream()
                .map(memberId -> {
                    var grant = grants.get(memberId);
                    return new MakeUpCandidate(
                            memberId, nameOf.get(memberId), grant != null, grant != null ? grant.closesAt() : null);
                })
                .toList();
    }

    /**
     * Lets every member who could have written the test and has not in until the closing time, as make-up writers,
     * in one transaction. A member who holds a grant already has its closing time moved there. A closing time that
     * would end any of those grants sooner is refused, so the action never shortens a grant. Only an active test takes
     * make-up writers, and only until a time still to come.
     *
     * @param closesAt  when the grants end, absent for once the test is closed
     * @param alongside what else happens for each member let in, inside the same transaction
     * @return how many grants were added and how many moved
     */
    public MakeUpResult admitMakeUp(QuizTest test, @Nullable Instant closesAt, IntConsumer alongside) {
        if (test.status() != TestStatus.ACTIVE) throw QuizRefusal.QUIZ_MAKE_UP_TEST_NOT_ACTIVE.raise();
        if (closesAt != null && !closesAt.isAfter(Instant.now())) throw QuizRefusal.QUIZ_MAKE_UP_IN_THE_PAST.raise();
        var candidates = makeUpCandidates(test);
        if (candidates.stream()
                .anyMatch(candidate -> candidate.granted() && shortens(candidate.closesAt(), closesAt))) {
            throw QuizRefusal.QUIZ_MAKE_UP_SHORTENS.raise();
        }
        Transactions.run(() -> candidates.forEach(candidate -> {
            testRepository.grantMemberAccess(test.id(), candidate.memberId(), closesAt);
            alongside.accept(candidate.memberId());
        }));
        int moved = (int) candidates.stream().filter(MakeUpCandidate::granted).count();
        log.info("Let {} make-up writers into quiz test {}, {} of them moved", candidates.size(), test.id(), moved);
        return new MakeUpResult(candidates.size() - moved, moved);
    }

    private static boolean shortens(@Nullable Instant current, @Nullable Instant next) {
        if (next == null) return false;
        return current == null || next.isBefore(current);
    }

    /**
     * @param memberId the member who could have written the test
     * @param name     the name that shows who they are, absent where it cannot be read
     * @param granted  whether they hold a direct grant already
     * @param closesAt when that grant ends, absent for never or without a grant
     */
    public record MakeUpCandidate(
            int memberId,
            @Nullable String name,
            boolean granted,
            @Nullable Instant closesAt) {}

    /**
     * @param added grants given to members who held none
     * @param moved grants whose closing time was moved
     */
    public record MakeUpResult(int added, int moved) {}
}

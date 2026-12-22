/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuizTestAccessServiceTest extends RepositoryTestBase {
    private static QuizTestAccessService service;
    private static Station station;
    private static Account account;
    private static StationMember member;

    @BeforeAll
    static void setup() {
        service = new QuizTestAccessService(quizTestRepo, restrictionService, memberNameResolver);
        station = stationRepo.create("QuizAccessSvcStation");
        account = accountRepo.create("quiz-access-svc@test.com", "Quiz", "Tester");
        member = stationMemberRepo.create(station.id(), account.id());
    }

    @AfterAll
    static void cleanup() {
        for (var test : quizTestRepo.findByStation(station.id())) {
            quizTestRepo.delete(test.id());
        }
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private static QuizTest activeTest(String title) {
        var test = quizTestRepo.create(station.id(), title, "", null, false, false, member.id());
        quizTestRepo.updateStatus(test.id(), TestStatus.ACTIVE);
        return quizTestRepo.findById(test.id()).orElseThrow();
    }

    @Test
    void draftTestIsNotAccessible() {
        var test = quizTestRepo.create(station.id(), "Draft", "", null, false, false, member.id());
        assertFalse(service.isTestAccessible(test, member.id(), EnumSet.noneOf(StationPermission.class)));
    }

    @Test
    void activeTestIsAccessible() {
        var test = activeTest("Active");
        assertTrue(service.isTestAccessible(test, member.id(), EnumSet.noneOf(StationPermission.class)));
    }

    @Test
    void testWithFutureStartIsNotAccessible() {
        var test = activeTest("Future");
        quizTestRepo.update(
                test.id(), "Future", "", null, false, false, Instant.now().plusSeconds(86400), null);
        var updated = quizTestRepo.findById(test.id()).orElseThrow();
        assertFalse(service.isTestAccessible(updated, member.id(), EnumSet.noneOf(StationPermission.class)));
    }

    @Test
    void testWithPastEndIsNotAccessible() {
        var test = activeTest("Ended");
        quizTestRepo.update(
                test.id(),
                "Ended",
                "",
                null,
                false,
                false,
                Instant.now().minusSeconds(86400),
                Instant.now().minusSeconds(3600));
        var updated = quizTestRepo.findById(test.id()).orElseThrow();
        assertFalse(service.isTestAccessible(updated, member.id(), EnumSet.noneOf(StationPermission.class)));
    }

    @Test
    void grantedMemberAccessOpensTheTest() {
        var test = activeTest("Granted");
        service.grantMemberAccess(test.id(), member.id(), null);
        assertTrue(service.isTestAccessible(test, member.id(), EnumSet.noneOf(StationPermission.class)));
        service.revokeMemberAccess(test.id(), member.id());
    }

    @Test
    void restrictionsRoundTrip() {
        var test = activeTest("Restricted");
        service.setRestrictions(test.id(), RestrictionSelection.empty());
        var restrictions = service.findRestrictions(test.id());
        assertNotNull(restrictions);
        assertFalse(restrictions.hasRestrictions());

        service.updateRestrictionMode(test.id(), RestrictionMode.AND);
        assertEquals(
                RestrictionMode.AND,
                quizTestRepo.findById(test.id()).orElseThrow().restrictionMode());
        assertEquals(RestrictionMode.AND, service.findRestrictions(test.id()).mode());

        assertTrue(service.canMemberAccess(test.id(), member.id(), EnumSet.noneOf(StationPermission.class)));
    }

    @Test
    void restrictionsOfUnknownTestFallBackToOrMode() {
        assertEquals(RestrictionMode.OR, service.findRestrictions(99999).mode());
    }

    private static QuizTest timed(String title, Instant startAt, Instant endAt) {
        var test = activeTest(title);
        quizTestRepo.update(test.id(), title, "", null, false, false, startAt, endAt);
        return quizTestRepo.findById(test.id()).orElseThrow();
    }

    /** A direct grant lets a member in after the test's end, until the grant closes, but never before its start. */
    @Test
    void aGrantReachesPastTheEndButNotBeforeTheStart() {
        var none = EnumSet.noneOf(StationPermission.class);
        var ended = timed(
                "Nachschreiben",
                Instant.now().minusSeconds(86400),
                Instant.now().minusSeconds(3600));
        assertFalse(service.admitsNow(ended, member.id()));

        service.grantMemberAccess(ended.id(), member.id(), null);
        assertTrue(service.isTestAccessible(ended, member.id(), none));
        assertTrue(service.admitsNow(ended, member.id()));

        service.grantMemberAccess(ended.id(), member.id(), Instant.now().minusSeconds(60));
        assertFalse(
                service.isTestAccessible(ended, member.id(), none), "a closed grant no longer reaches past the end");

        var future = timed(
                "Noch nicht", Instant.now().plusSeconds(86400), Instant.now().plusSeconds(90000));
        service.grantMemberAccess(future.id(), member.id(), null);
        assertFalse(service.isTestAccessible(future, member.id(), none));

        var closed = activeTest("Geschlossen");
        service.grantMemberAccess(closed.id(), member.id(), null);
        quizTestRepo.updateStatus(closed.id(), TestStatus.CLOSED);
        assertFalse(service.isTestAccessible(quizTestRepo.findById(closed.id()).orElseThrow(), member.id(), none));
    }

    /**
     * The make-up writers are everybody the test is meant for without an attempt. Granted members have their grant
     * moved, the action never shortens one, and whatever goes alongside happens for each of them.
     */
    @Test
    void makeUpWritersAreLetInAndTheirGrantsMovedButNeverShortened() {
        var writtenAccount = accountRepo.create("quiz-access-written@test.com", "Quiz", "Geschrieben");
        var written = stationMemberRepo.create(station.id(), writtenAccount.id());
        var formerAccount = accountRepo.create("quiz-access-former@test.com", "Quiz", "Ehemalig");
        var former = stationMemberRepo.create(station.id(), formerAccount.id());
        stationMemberRepo.setFormer(former.id(), true);
        var test = timed(
                "Nachschreiber",
                Instant.now().minusSeconds(86400),
                Instant.now().minusSeconds(3600));
        quizTestRepo.createAttempt(test.id(), written.id(), 1);
        var later = Instant.now().plusSeconds(86400).truncatedTo(ChronoUnit.SECONDS);
        service.grantMemberAccess(test.id(), member.id(), later);

        var candidates = service.makeUpCandidates(test).stream()
                .map(QuizTestAccessService.MakeUpCandidate::memberId)
                .toList();
        assertTrue(candidates.contains(member.id()));
        assertTrue(service.makeUpCandidates(test).stream()
                .allMatch(candidate ->
                        candidate.name() != null && !candidate.name().isBlank()));
        assertFalse(candidates.contains(written.id()), "somebody with an attempt writes no make-up");
        assertFalse(candidates.contains(former.id()), "a former member writes no make-up");

        assertEquals(
                QuizRefusal.QUIZ_MAKE_UP_SHORTENS,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.admitMakeUp(test, later.minusSeconds(3600), memberId -> {}))
                        .refusal());

        var alongside = new ArrayList<Integer>();
        var result = service.admitMakeUp(test, later.plusSeconds(3600), alongside::add);

        assertEquals(candidates.size() - 1, result.added());
        assertEquals(1, result.moved());
        assertEquals(candidates, alongside);
        assertTrue(service.admitsNow(test, member.id()));
        accountRepo.delete(writtenAccount.id());
        accountRepo.delete(formerAccount.id());
    }

    /**
     * On a restricted test, somebody outside the restrictions is no make-up writer, unless a grant of theirs ran out:
     * that grant is moved to the new closing time.
     */
    @Test
    void aRunOutGrantIsMovedOnARestrictedTestAndOutsidersStayOut() {
        var outsiderAccount = accountRepo.create("quiz-access-outsider@test.com", "Quiz", "Draussen");
        var outsider = stationMemberRepo.create(station.id(), outsiderAccount.id());
        var grantedAccount = accountRepo.create("quiz-access-ranout@test.com", "Quiz", "Abgelaufen");
        var ranOut = stationMemberRepo.create(station.id(), grantedAccount.id());
        var test = activeTest("Eingeschraenkt");
        service.setRestrictions(
                test.id(), new RestrictionSelection(null, null, null, List.of(member.id()), RestrictionMode.OR));
        service.grantMemberAccess(test.id(), ranOut.id(), Instant.now().minusSeconds(60));

        var candidates = service.makeUpCandidates(test).stream()
                .map(QuizTestAccessService.MakeUpCandidate::memberId)
                .toList();
        assertTrue(candidates.contains(member.id()));
        assertTrue(candidates.contains(ranOut.id()), "a run-out grant is still a grant");
        assertFalse(candidates.contains(outsider.id()));

        var result = service.admitMakeUp(test, Instant.now().plusSeconds(86400), memberId -> {});
        assertEquals(1, result.moved());
        assertTrue(service.admitsNow(test, ranOut.id()));
        accountRepo.delete(outsiderAccount.id());
        accountRepo.delete(grantedAccount.id());
    }

    /** A grant without closing time counts as the latest: only a closing time of none leaves it as long. */
    @Test
    void aGrantWithoutClosingTimeIsOnlyKeptByNone() {
        var test = activeTest("Ohne Frist");
        service.grantMemberAccess(test.id(), member.id(), null);

        assertEquals(
                QuizRefusal.QUIZ_MAKE_UP_SHORTENS,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.admitMakeUp(test, Instant.now().plusSeconds(86400), memberId -> {}))
                        .refusal());
        assertTrue(service.admitMakeUp(test, null, memberId -> {}).moved() >= 1);
    }

    /** Should anything alongside fail for one member, none of the grants is written. */
    @Test
    void aFailureAlongsideWritesNoGrantAtAll() {
        var otherAccount = accountRepo.create("quiz-access-rollback@test.com", "Quiz", "Zurueck");
        var other = stationMemberRepo.create(station.id(), otherAccount.id());
        var test = activeTest("Zurueckgerollt");
        service.setRestrictions(
                test.id(),
                new RestrictionSelection(null, null, null, List.of(member.id(), other.id()), RestrictionMode.OR));
        var seen = new ArrayList<Integer>();

        assertThrows(
                IllegalStateException.class,
                () -> service.admitMakeUp(test, null, memberId -> {
                    seen.add(memberId);
                    if (seen.size() == 2) throw new IllegalStateException("alongside failed");
                }));

        assertTrue(service.makeUpCandidates(test).stream().noneMatch(QuizTestAccessService.MakeUpCandidate::granted));
        accountRepo.delete(otherAccount.id());
    }

    /** Make-up writers are let in only on a running test and only until a time still to come. */
    @Test
    void aPastClosingTimeOrATestNotRunningTakesNoMakeUpWriters() {
        var test = activeTest("Vorbei");
        assertEquals(
                QuizRefusal.QUIZ_MAKE_UP_IN_THE_PAST,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.admitMakeUp(test, Instant.now().minusSeconds(60), memberId -> {}))
                        .refusal());

        var draft = quizTestRepo.create(station.id(), "Entwurf", "", null, false, false, member.id());
        assertEquals(
                QuizRefusal.QUIZ_MAKE_UP_TEST_NOT_ACTIVE,
                assertThrows(RefusalResponse.class, () -> service.admitMakeUp(draft, null, memberId -> {}))
                        .refusal());
    }
}

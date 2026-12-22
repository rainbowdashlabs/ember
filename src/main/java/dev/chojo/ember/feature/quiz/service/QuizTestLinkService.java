/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.util.RandomTokens;
import dev.chojo.ember.util.Sha256;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Tests taken by link: people without a login open the link of a running test, pick their name among those the
 * test is meant for and take it on their phone. Picking a name binds that person's attempt to the phone by a token
 * only the phone holds. Another device that picks the same name and confirms it takes the attempt over with its
 * answers, so a test goes on there when the first phone runs empty; the first phone then holds nothing any more.
 * A reviewer can also free the attempt from its phone. A renewed or
 * removed link takes no new names, while attempts already running go on until they are handed in or the test
 * closes.
 *
 * <p>The names on the link page are written as {@link PublicMemberNames} writes them, because the page is open to
 * anyone holding the link.
 */
@Singleton
public class QuizTestLinkService {
    private static final Logger log = LoggerFactory.getLogger(QuizTestLinkService.class);
    private static final int TOKEN_BYTES = 32;

    private final QuizTestRepository testRepository;
    private final QuizAttemptService attemptService;
    private final QuizTestAccessService accessService;
    private final StationMemberRepository memberRepository;
    private final PublicMemberNames publicNames;
    private final ModuleAvailability modules;

    @Inject
    public QuizTestLinkService(
            QuizTestRepository testRepository,
            QuizAttemptService attemptService,
            QuizTestAccessService accessService,
            StationMemberRepository memberRepository,
            PublicMemberNames publicNames,
            ModuleAvailability modules) {
        this.testRepository = testRepository;
        this.attemptService = attemptService;
        this.accessService = accessService;
        this.memberRepository = memberRepository;
        this.publicNames = publicNames;
        this.modules = modules;
    }

    /** The token of a test's link, empty while it has none. */
    public Optional<String> linkOf(int testId) {
        return testRepository.findLinkToken(testId);
    }

    /** Gives a test a new link; an older one stops taking new names, while attempts already running go on. */
    public String renewLink(int testId) {
        var token = RandomTokens.urlSafe(TOKEN_BYTES);
        testRepository.setLinkToken(testId, token);
        log.info("Gave quiz test {} a new link", testId);
        return token;
    }

    /** Switches a test's link off; attempts already running on phones go on. */
    public void removeLink(int testId) {
        testRepository.setLinkToken(testId, null);
        log.info("Switched off the link of quiz test {}", testId);
    }

    /**
     * The test a link opens, once it has started. After the test's end the link stays usable for members with an
     * open direct grant, the make-up writers; {@link #names} and {@link #claim} keep everybody else out.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link is unknown or the test has not started
     */
    public QuizTest openTest(String linkToken) {
        var test = testRepository
                .findByLinkToken(linkToken)
                .filter(this::quizOn)
                .orElseThrow(QuizRefusal.QUIZ_LINK_NOT_HERE::raise);
        if (!QuizTestAccessService.hasStarted(test)) throw QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN.raise();
        return test;
    }

    /**
     * The people a test is meant for who have not handed it in yet, as the link page lists them, in name order.
     * After the test's end only those with an open direct grant are listed.
     */
    public List<LinkName> names(QuizTest test) {
        var meantFor = accessService.meantFor(test);
        var attempts = testRepository.findAttempts(test.id()).stream()
                .collect(Collectors.toMap(QuizTestAttempt::memberId, attempt -> attempt, (first, second) -> first));
        var listed = meantFor.stream()
                .filter(memberId -> {
                    var attempt = attempts.get(memberId);
                    return attempt == null || attempt.status() == AttemptStatus.IN_PROGRESS;
                })
                .filter(admittedNow(test))
                .toList();
        return publicNames.of(listed).entrySet().stream()
                .map(entry -> {
                    var attempt = attempts.get(entry.getKey());
                    return new LinkName(entry.getKey(), entry.getValue(), attempt != null && attempt.linkBound());
                })
                .toList();
    }

    /**
     * Starts or picks up the attempt of the person named and binds it to the phone asking. The token handed back
     * is what the phone answers, saves and hands in with; only its hash is kept.
     *
     * @param takeOver whether the device confirmed going on with an attempt another device holds, which then
     *                 moves here with its answers
     */
    public Claim claim(String linkToken, int memberId, boolean takeOver) {
        var test = openTest(linkToken);
        if (memberRepository.findCurrentAt(test.stationId(), memberId).isEmpty()
                || !accessService.isMeantFor(test.id(), memberId)) {
            throw QuizRefusal.QUIZ_LINK_NAME_NOT_HERE.raise();
        }
        if (!accessService.admitsNow(test, memberId)) throw QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN.raise();
        var attempt = testRepository.findAttempt(test.id(), memberId);
        if (attempt.isPresent() && attempt.get().status() != AttemptStatus.IN_PROGRESS) {
            throw QuizRefusal.QUIZ_LINK_ALREADY_HANDED_IN.raise();
        }
        if (attempt.isPresent() && attempt.get().linkBound() && !takeOver) {
            throw QuizRefusal.QUIZ_LINK_NAME_TAKEN.raise();
        }
        var running = attempt.orElseGet(() -> startOrPickUp(test.id(), memberId));
        var token = RandomTokens.urlSafe(TOKEN_BYTES);
        boolean bound = takeOver
                ? testRepository.moveAttempt(running.id(), Sha256.hex(token))
                : testRepository.bindAttempt(running.id(), Sha256.hex(token));
        if (!bound) throw QuizRefusal.QUIZ_LINK_NAME_TAKEN.raise();
        log.info(
                "{} attempt {} at quiz test {} to a device by link",
                takeOver ? "Moved" : "Bound",
                running.id(),
                test.id());
        return new Claim(token, testRepository.findAttemptById(running.id()).orElse(running));
    }

    /**
     * Starts the attempt, or picks up the one another phone started at the same moment, whose binding then decides
     * which phone keeps it.
     */
    private QuizTestAttempt startOrPickUp(int testId, int memberId) {
        try {
            return attemptService.startAttempt(testId, memberId);
        } catch (NoSuchElementException e) {
            return testRepository.findAttempt(testId, memberId).orElseThrow(QuizRefusal.QUIZ_LINK_NAME_TAKEN::raise);
        }
    }

    /**
     * The attempt a phone holds by its token, while its test is open to its person: inside the test's window, or
     * after it with an open direct grant. A renewed or removed link does not end it.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the token holds no attempt or the test is not open
     */
    public LinkAttempt attemptOf(String attemptToken) {
        var attempt = testRepository
                .findAttemptByLinkHash(Sha256.hex(attemptToken))
                .orElseThrow(QuizRefusal.QUIZ_LINK_ATTEMPT_NOT_HERE::raise);
        var test = testRepository
                .findById(attempt.testId())
                .filter(this::quizOn)
                .orElseThrow(QuizRefusal.QUIZ_LINK_ATTEMPT_NOT_HERE::raise);
        if (!accessService.admitsNow(test, attempt.memberId())) throw QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN.raise();
        return new LinkAttempt(test, attempt);
    }

    /**
     * Who may write the test now as far as its time goes: everybody inside its window, after its end only the members
     * with an open direct grant, read once for the whole list.
     */
    private Predicate<Integer> admittedNow(QuizTest test) {
        if (QuizTestAccessService.isOpen(test)) return memberId -> true;
        var granted = testRepository.findMembersWithAccess(test.id(), test.stationId());
        return granted::contains;
    }

    /** Whether the test's station has the quiz switched on; with it off, its links lead nowhere. */
    private boolean quizOn(QuizTest test) {
        return !StationModule.QUIZ.isOffIn(modules.disabledAt(test.stationId()));
    }

    /** Frees a person's attempt from the phone it was bound to, so their next pick binds another one. */
    public boolean release(int testId, int memberId) {
        boolean released = testRepository.releaseAttempt(testId, memberId);
        if (released) log.info("Freed the attempt of member {} at quiz test {} from its device", memberId, testId);
        return released;
    }

    /** Counts that the page of a running attempt went to the background. */
    public boolean countBackground(int attemptId) {
        return testRepository.countBackground(attemptId);
    }

    /**
     * A person a test link lists.
     *
     * @param memberId the member
     * @param name     the name as the link page shows it
     * @param taken    whether their attempt runs on a phone already
     */
    public record LinkName(int memberId, String name, boolean taken) {}

    /**
     * A name picked on a test link.
     *
     * @param attemptToken the token the phone keeps for the attempt
     * @param attempt      the attempt
     */
    public record Claim(String attemptToken, QuizTestAttempt attempt) {}

    /** The test and the attempt a phone holds. */
    public record LinkAttempt(QuizTest test, QuizTestAttempt attempt) {}
}

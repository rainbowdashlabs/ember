/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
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

import java.text.Collator;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;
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
 * <p>The names on the link page are first names with the initial of the surname, and the full name where two
 * would read the same, because the page is open to anyone holding the link.
 */
@Singleton
public class QuizTestLinkService {
    private static final Logger log = LoggerFactory.getLogger(QuizTestLinkService.class);
    private static final int TOKEN_BYTES = 32;

    private final QuizTestRepository testRepository;
    private final QuizAttemptService attemptService;
    private final QuizTestAccessService accessService;
    private final StationMemberRepository memberRepository;
    private final MemberNameResolver names;
    private final ModuleAvailability modules;

    @Inject
    public QuizTestLinkService(
            QuizTestRepository testRepository,
            QuizAttemptService attemptService,
            QuizTestAccessService accessService,
            StationMemberRepository memberRepository,
            MemberNameResolver names,
            ModuleAvailability modules) {
        this.testRepository = testRepository;
        this.attemptService = attemptService;
        this.accessService = accessService;
        this.memberRepository = memberRepository;
        this.names = names;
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
     * The test a link opens, while it runs.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link is unknown or the test is not open
     */
    public QuizTest openTest(String linkToken) {
        var test = testRepository
                .findByLinkToken(linkToken)
                .filter(this::quizOn)
                .orElseThrow(QuizRefusal.QUIZ_LINK_NOT_HERE::raise);
        if (!QuizTestAccessService.isOpen(test)) throw QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN.raise();
        return test;
    }

    /**
     * The people a test is meant for who have not handed it in yet, as the link page lists them, in name order.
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
                .toList();
        var shortNames = new HashMap<Integer, String>();
        var shortCount = new HashMap<String, Integer>();
        for (int memberId : listed) {
            var shortName = shortName(names.parts(memberId), memberId);
            shortNames.put(memberId, shortName);
            shortCount.merge(shortName, 1, Integer::sum);
        }
        var collator = Collator.getInstance(Locale.GERMAN);
        return listed.stream()
                .map(memberId -> {
                    var shortName = shortNames.get(memberId);
                    var shown = shortCount.getOrDefault(shortName, 0) > 1 ? fullName(memberId, shortName) : shortName;
                    var attempt = attempts.get(memberId);
                    return new LinkName(memberId, shown, attempt != null && attempt.linkBound());
                })
                .sorted(Comparator.comparing(LinkName::name, collator))
                .toList();
    }

    private String shortName(NameParts parts, int memberId) {
        var first = parts.firstName();
        var last = parts.lastName();
        if (first == null || first.isBlank()) return fullName(memberId, "?");
        if (last == null || last.isBlank()) return first.strip();
        return first.strip() + " " + last.strip().charAt(0) + ".";
    }

    private String fullName(int memberId, String fallback) {
        var official = names.official(memberId);
        return official == null || official.isBlank() ? fallback : official;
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
     * The attempt a phone holds by its token, while its test is open. A renewed or removed link does not end it.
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
        if (!QuizTestAccessService.isOpen(test)) throw QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN.raise();
        return new LinkAttempt(test, attempt);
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

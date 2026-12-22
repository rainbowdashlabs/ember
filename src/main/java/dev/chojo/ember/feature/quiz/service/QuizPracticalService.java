/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.protocol.entity.TestProtocol;
import dev.chojo.ember.feature.protocol.entity.TestProtocolRun;
import dev.chojo.ember.feature.protocol.entity.TestProtocolRunMember;
import dev.chojo.ember.feature.protocol.entity.TestProtocolSection;
import dev.chojo.ember.feature.protocol.repository.TestProtocolRepository;
import dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationService;
import dev.chojo.ember.feature.protocol.service.TestProtocolExaminerService;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.RunAttempt;
import dev.chojo.ember.feature.quiz.entity.TestPractical;
import dev.chojo.ember.feature.quiz.repository.QuizPracticalRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The practical part of a quiz test: one protocol run whose examiners the person goes to after the
 * theory, and whose points are added to the test's.
 *
 * <p>Submitting the theory puts the person on the run and counts their run entry into the attempt. A run
 * entry recorded before the test existed, or a paper sheet entered later, is offered and counted with one
 * step. The practical points are read from the run whenever a result is shown, never copied, so a
 * correction in the run reaches the test. The result passes when the test's threshold over theory and
 * practice together is met and the protocol's own thresholds, overall and per section, hold as well.
 */
@Singleton
public class QuizPracticalService {
    private static final Logger log = LoggerFactory.getLogger(QuizPracticalService.class);

    private final QuizPracticalRepository repository;
    private final QuizAttemptService attemptService;
    private final TestProtocolRepository protocols;
    private final TestProtocolEvaluationService evaluation;
    private final TestProtocolExaminerService examiners;
    private final MemberNameResolver names;
    private final StationRepository stations;
    private final StationMemberRepository members;

    @Inject
    public QuizPracticalService(
            QuizPracticalRepository repository,
            QuizAttemptService attemptService,
            TestProtocolRepository protocols,
            TestProtocolEvaluationService evaluation,
            TestProtocolExaminerService examiners,
            MemberNameResolver names,
            StationRepository stations,
            StationMemberRepository members) {
        this.stations = stations;
        this.members = members;
        this.repository = repository;
        this.attemptService = attemptService;
        this.protocols = protocols;
        this.evaluation = evaluation;
        this.examiners = examiners;
        this.names = names;
    }

    public TestPractical practicalOf(int testId) {
        return repository.findPractical(testId);
    }

    /**
     * The runs a test of the station can name as its practical part: its open runs, newest first, each
     * with its protocol's name, so choosing one needs no right on the protocols themselves.
     */
    public List<PracticalRun> openRuns(int stationId) {
        return protocols.findRuns(stationId).stream()
                .filter(run -> run.status() == TestProtocolRun.RunStatus.OPEN)
                .sorted(Comparator.comparing(TestProtocolRun::testDate).reversed())
                .map(this::describe)
                .toList();
    }

    /**
     * The run a test names, described for its settings, open or closed; empty without one.
     */
    public Optional<PracticalRun> runOf(TestPractical practical) {
        Integer runId = practical.runId();
        if (runId == null) return Optional.empty();
        return protocols.findRunById(runId).map(this::describe);
    }

    private PracticalRun describe(TestProtocolRun run) {
        String protocol = protocols
                .findProtocolById(run.protocolId())
                .map(TestProtocol::name)
                .orElse("");
        return new PracticalRun(
                run.id(),
                run.name(),
                protocol,
                run.testDate().toString(),
                run.status() == TestProtocolRun.RunStatus.OPEN,
                run.protocolId());
    }

    /**
     * The station's protocols a test can take its practical part from, by name.
     *
     * @param stationId the station
     * @return the protocols
     */
    public List<PracticalTemplate> templates(int stationId) {
        return protocols.findProtocols(stationId).stream()
                .map(protocol -> new PracticalTemplate(protocol.id(), protocol.name()))
                .sorted(Comparator.comparing(PracticalTemplate::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Sets the protocol the test's practical part follows, or none, with the threshold over both parts. A protocol
     * other than the one the test's run follows starts a run of its own for the test, named after the test and dated on
     * the day the test starts, or today; the attempts let go of the run entries they counted. The same protocol keeps
     * the run and what was entered in it.
     *
     * @param test          the test, already checked to belong to the station
     * @param protocolId    the protocol, one of the same station, or null for no practical part
     * @param passThreshold percent of both parts together needed to pass, 0 to 100, or null for none
     * @param memberId      the member setting it, recorded as who started the run
     * @return how many attempts let go of their run entry
     */
    public int setPractical(
            QuizTest test, @Nullable Integer protocolId, @Nullable Integer passThreshold, int memberId) {
        if (passThreshold != null && (passThreshold < 0 || passThreshold > 100)) {
            throw QuizRefusal.QUIZ_PRACTICAL_THRESHOLD_OUT_OF_RANGE.raise();
        }
        var current = repository.findPractical(test.id());
        Integer currentRunId = current.runId();
        var currentRun = currentRunId == null ? Optional.<TestProtocolRun>empty() : protocols.findRunById(currentRunId);
        boolean keeps = protocolId != null
                && currentRun.map(run -> run.protocolId() == protocolId).orElse(false);
        if (protocolId != null && !keeps) {
            var protocol =
                    protocols.findProtocolById(protocolId).orElseThrow(QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE::raise);
            if (protocol.stationId() != test.stationId()) throw QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE.raise();
        }
        return Transactions.call(() -> {
            Integer runId = protocolId == null
                    ? null
                    : keeps
                            ? currentRunId
                            : protocols
                                    .createRun(protocolId, test.stationId(), test.title(), dayOf(test), memberId)
                                    .id();
            return linkRun(test, runId, passThreshold);
        });
    }

    /**
     * Names the run that is the test's practical part, or none, with the threshold over both parts. Naming another run
     * lets go of the run entries the test's attempts counted.
     *
     * @param test          the test, already checked to belong to the station
     * @param runId         the run, an open run of the same station, or null for none
     * @param passThreshold percent of both parts together needed to pass, 0 to 100, or null for none
     * @return how many attempts let go of their run entry
     */
    int linkRun(QuizTest test, @Nullable Integer runId, @Nullable Integer passThreshold) {
        if (passThreshold != null && (passThreshold < 0 || passThreshold > 100)) {
            throw QuizRefusal.QUIZ_PRACTICAL_THRESHOLD_OUT_OF_RANGE.raise();
        }
        var current = repository.findPractical(test.id());
        if (runId != null && !runId.equals(current.runId())) {
            var run = protocols.findRunById(runId).orElseThrow(QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE::raise);
            if (run.stationId() != test.stationId()) throw QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE.raise();
            if (run.status() != TestProtocolRun.RunStatus.OPEN) throw QuizRefusal.QUIZ_PRACTICAL_RUN_CLOSED.raise();
        }
        return Transactions.call(() -> {
            int released = Objects.equals(runId, current.runId()) ? 0 : repository.unlinkRunMembers(test.id());
            repository.setPractical(test.id(), runId, passThreshold);
            log.info("Quiz test {} now has practical run {} (threshold {})", test.id(), runId, passThreshold);
            return released;
        });
    }

    /**
     * Carries a changed title and start of a test over to its run: the run is named after the test and dated on the
     * day it starts, while the run is open and no other test counts its entries. A run several tests share, or one that
     * is closed, stays as it is.
     *
     * @param test the test as it was saved
     */
    public void followTest(QuizTest test) {
        Integer runId = repository.findPractical(test.id()).runId();
        if (runId == null || repository.countTestsOfRun(runId) > 1) return;
        protocols
                .findRunById(runId)
                .filter(run -> run.status() == TestProtocolRun.RunStatus.OPEN)
                .filter(run ->
                        !run.name().equals(test.title()) || !run.testDate().equals(dayOf(test)))
                .ifPresent(run -> protocols.updateRun(run.id(), test.title(), dayOf(test)));
    }

    /** The day a test's run is dated on: the day the test starts in the station's time zone, or today without a start. */
    private LocalDate dayOf(QuizTest test) {
        var station = stations.findById(test.stationId()).orElse(null);
        Instant start = test.startAt();
        return start == null
                ? StationFormat.today(station)
                : start.atZone(StationFormat.timezoneOf(station)).toLocalDate();
    }

    /**
     * The attempts that count entries of a run of the station, for the run's member list.
     */
    public List<RunAttempt> attemptsOfRun(int stationId, int runId) {
        var run = protocols.findRunById(runId).orElseThrow(QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE::raise);
        if (run.stationId() != stationId) throw QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE.raise();
        return repository.findAttemptsOfRun(runId);
    }

    /**
     * How many attempts count a run entry, which naming another run lets go of.
     */
    public int linkedAttempts(int testId) {
        return repository.countLinkedAttempts(testId);
    }

    /**
     * Hands in an attempt and, where the test has a practical part in an open run, puts the person on that
     * run and counts their run entry into the attempt.
     *
     * @return whether the attempt was handed in
     */
    public boolean submit(QuizTestAttempt attempt) {
        if (!attemptService.submitAttempt(attempt.id())) return false;
        try {
            joinRun(attempt.id(), attempt.testId(), attempt.memberId());
        } catch (RuntimeException e) {
            log.warn("Quiz attempt {} was handed in but could not join the practical run", attempt.id(), e);
        }
        return true;
    }

    /**
     * Waives the test's practical part for a member, or asks it again. A waived member's attempt lets go of the run
     * entry it counts. Asked again, a current member who has handed in already joins the run as on hand-in. Only a current
     * member of the test's station can be waived; asking again works for anybody, since it only removes the test's
     * own record.
     *
     * @param test     the test
     * @param memberId the member
     * @param exempt   whether the practical part is waived for them
     */
    public void setExemption(QuizTest test, int memberId, boolean exempt) {
        if (exempt) {
            waive(test, memberId, () -> {});
            return;
        }
        if (!repository.dropExemption(test.id(), memberId)) return;
        if (members.findCurrentAt(test.stationId(), memberId).isPresent()) {
            attemptService
                    .findAttempt(test.id(), memberId)
                    .filter(attempt -> attempt.status() != AttemptStatus.IN_PROGRESS)
                    .ifPresent(attempt -> joinRun(attempt.id(), test.id(), memberId));
        }
        log.info("Quiz test {} asks its practical part of member {} again", test.id(), memberId);
    }

    /**
     * Lets a member into a test and waives its practical part for them, both or neither.
     *
     * @param test     the test
     * @param memberId the member let in
     * @param grant    what lets them in, run in the same transaction
     */
    public void grantWithoutPractical(QuizTest test, int memberId, Runnable grant) {
        waive(test, memberId, grant);
    }

    /**
     * Waives the practical part for a current member of the test's station and lets go of the run entry their
     * attempt counts, together with whatever else has to happen in the same transaction.
     */
    private void waive(QuizTest test, int memberId, Runnable alongside) {
        if (members.findCurrentAt(test.stationId(), memberId).isEmpty()) {
            throw QuizRefusal.QUIZ_MEMBER_NOT_HERE.raise();
        }
        Transactions.run(() -> {
            repository.exempt(test.id(), memberId);
            repository.unlinkRunMember(test.id(), memberId);
            alongside.run();
        });
        log.info("Quiz test {} waives its practical part for member {}", test.id(), memberId);
    }

    /**
     * Puts the person of a handed-in attempt on the test's practical run, where the test has one and it is
     * open, and counts their run entry into the attempt. A paper sheet entered later joins the same way. A person
     * the practical part is waived for does not join.
     */
    public void joinRun(int attemptId, int testId, int memberId) {
        var runId = repository.findPractical(testId).runId();
        if (runId == null || repository.isExempt(testId, memberId)) return;
        protocols
                .findRunById(runId)
                .filter(run -> run.status() == TestProtocolRun.RunStatus.OPEN)
                .ifPresent(run -> {
                    var entry = protocols.addRunMember(run.id(), memberId);
                    repository.linkRunMember(attemptId, entry.id());
                });
    }

    /**
     * Where the person goes for the practical part: every section of the run with its examiners, and
     * whether their run entry is complete. Only someone with an attempt at the test is shown it.
     *
     * @param test     the test
     * @param memberId the person asking
     * @return the note, empty for a test without a practical part and for anyone without an attempt at it, so the
     *     two cannot be told apart
     */
    public Optional<PracticalNote> noteFor(QuizTest test, int memberId) {
        if (attemptService.findAttempt(test.id(), memberId).isEmpty()) return Optional.empty();
        if (repository.isExempt(test.id(), memberId)) return Optional.empty();
        return runOf(test)
                .map(run -> noteOf(
                        run,
                        protocols
                                .findRunMember(run.id(), memberId)
                                .map(TestProtocolRunMember::completed)
                                .orElse(false)));
    }

    /**
     * The practical part as a printed sheet shows it under its title: the run, its day and every top section
     * with its examiners, for nobody in particular.
     *
     * @return the plan, empty for a test without a practical part
     */
    public Optional<PracticalNote> planOf(QuizTest test) {
        return runOf(test).map(run -> noteOf(run, false));
    }

    private Optional<TestProtocolRun> runOf(QuizTest test) {
        var runId = repository.findPractical(test.id()).runId();
        if (runId == null) return Optional.empty();
        return protocols.findRunById(runId);
    }

    private PracticalNote noteOf(TestProtocolRun run, boolean complete) {
        var sections = protocols.findSections(run.protocolId());
        var bySection = examiners.examinersOf(run.id());
        var stops = sections.stream()
                .filter(section -> section.parentId() == null)
                .map(section -> new PracticalNote.Stop(
                        section.name(),
                        bySection.stream()
                                .filter(assignment -> assignment.sectionId() == section.id())
                                .flatMap(assignment -> assignment.memberIds().stream())
                                .map(names::called)
                                .filter(Objects::nonNull)
                                .toList()))
                .toList();
        return new PracticalNote(run.name(), run.testDate().toString(), stops, complete);
    }

    /**
     * The result of an attempt over theory and practice, and the run entry it could count when it counts
     * none yet.
     */
    public CombinedResult resultOf(QuizTestAttempt attempt) {
        return resultsOf(attempt.testId(), List.of(attempt)).get(attempt.id());
    }

    /**
     * The results of several attempts at one test over theory and practice, with the run evaluated once.
     *
     * @return each attempt's result by its id
     */
    public Map<Integer, CombinedResult> resultsOf(int testId, List<QuizTestAttempt> attempts) {
        var practical = repository.findPractical(testId);
        Integer runId = practical.runId();
        var run = runId != null ? protocols.findRunById(runId).orElse(null) : null;
        RunState state = null;
        if (run != null) {
            var entries = new HashMap<Integer, TestProtocolRunMember>();
            protocols.findRunMembers(run.id()).forEach(entry -> entries.put(entry.memberId(), entry));
            state = new RunState(
                    run,
                    evaluation.evaluate(run),
                    entries,
                    repository.findRunMembersOfTest(testId),
                    repository.findCountedRunMembers(run.id()));
        }
        var exempt = runId != null ? repository.findExemptMembers(testId) : Set.<Integer>of();
        var results = new HashMap<Integer, CombinedResult>();
        for (var attempt : attempts) {
            boolean waived = exempt.contains(attempt.memberId());
            results.put(attempt.id(), combine(attempt, practical, waived ? null : state, waived));
        }
        return results;
    }

    /**
     * A run as the results of one test read it, loaded once for all of the test's attempts.
     *
     * @param run       the run
     * @param evaluated its evaluation
     * @param entries   its entries by person
     * @param linked    the entry each attempt of the test counts, by attempt id
     * @param counted   the entries any attempt counts
     */
    private record RunState(
            TestProtocolRun run,
            TestProtocolEvaluationService.EvaluationResponse evaluated,
            Map<Integer, TestProtocolRunMember> entries,
            Map<Integer, Integer> linked,
            Set<Integer> counted) {}

    /**
     * Every attempt at a test with its result over theory and practice, for the test's attempt list.
     */
    public List<AttemptResult> attemptResults(int testId) {
        var attempts = attemptService.findAttempts(testId);
        var results = resultsOf(testId, attempts);
        return attempts.stream()
                .map(attempt -> new AttemptResult(attempt.id(), results.get(attempt.id())))
                .toList();
    }

    /**
     * One attempt's result. Nothing is decided and no total is given before the theory is graded, since its
     * points are only summed up then. A person the practical part is waived for is judged on the theory alone,
     * against the test's own threshold, as on a test without a practical part.
     *
     * @param state  the test's run, null without one or where the practical part is waived
     * @param waived whether the practical part is waived for the attempt's person
     */
    private CombinedResult combine(
            QuizTestAttempt attempt, TestPractical practical, @Nullable RunState state, boolean waived) {
        boolean graded = attempt.status() == AttemptStatus.GRADED;
        double theory = attempt.totalPoints();
        double theoryMax = attempt.maxPoints();
        if (state == null) {
            return new CombinedResult(
                    theory,
                    theoryMax,
                    graded,
                    null,
                    null,
                    null,
                    null,
                    false,
                    graded ? passes(practical, theory, theoryMax) : null,
                    null,
                    waived);
        }
        double practicalMax = state.evaluated().sectionMaxPoints().values().stream()
                .mapToDouble(Double::doubleValue)
                .sum();
        double max = theoryMax + practicalMax;
        var own = state.entries().get(attempt.memberId());
        Integer linkedId = state.linked().get(attempt.id());
        var linked = own != null && linkedId != null && own.id() == linkedId ? own : null;
        Integer offer = linked == null && own != null && !state.counted().contains(own.id()) ? own.id() : null;
        if (linked == null || !linked.completed()) {
            return new CombinedResult(
                    theory, theoryMax, graded, null, practicalMax, null, max, true, null, offer, false);
        }
        double practicalPoints = linked.totalScore();
        if (!graded) {
            return new CombinedResult(
                    theory, theoryMax, false, practicalPoints, practicalMax, null, max, false, null, null, false);
        }
        var scores = state.evaluated().members().stream()
                .filter(member -> member.memberId() == linked.memberId())
                .findFirst()
                .orElse(null);
        boolean protocolHolds = protocolThresholdsHold(
                state.evaluated().passThreshold(), state.evaluated().sections(), practicalPoints, scores);
        double total = theory + practicalPoints;
        return new CombinedResult(
                theory,
                theoryMax,
                true,
                practicalPoints,
                practicalMax,
                total,
                max,
                false,
                protocolHolds ? passes(practical, total, max) : Boolean.FALSE,
                null,
                false);
    }

    /**
     * Counts a run entry into an attempt: the person's own entry in the test's run, not counted by
     * another attempt.
     */
    public void takeOver(QuizTestAttempt attempt, int runMemberId) {
        if (repository.isExempt(attempt.testId(), attempt.memberId())) {
            throw QuizRefusal.QUIZ_PRACTICAL_WAIVED.raise();
        }
        var runId = repository.findPractical(attempt.testId()).runId();
        var entry = runId == null
                ? null
                : protocols.findRunMember(runId, attempt.memberId()).orElse(null);
        if (entry == null || entry.id() != runMemberId) throw QuizRefusal.QUIZ_PRACTICAL_ENTRY_NOT_HERE.raise();
        if (!repository.linkRunMember(attempt.id(), runMemberId)) throw QuizRefusal.QUIZ_PRACTICAL_ENTRY_TAKEN.raise();
        log.info("Quiz attempt {} now counts protocol run entry {}", attempt.id(), runMemberId);
    }

    /**
     * Whether a total passes the test's threshold; true when the test sets none.
     */
    private static @Nullable Boolean passes(TestPractical practical, double total, double max) {
        Integer threshold = practical.passThreshold();
        if (threshold == null) return null;
        if (max <= 0) return false;
        return total / max * 100 >= threshold;
    }

    private static boolean protocolThresholdsHold(
            @Nullable Integer passThreshold,
            List<TestProtocolSection> sections,
            double points,
            TestProtocolEvaluationService.@Nullable EvalMemberData scores) {
        if (passThreshold != null && points < passThreshold) return false;
        if (scores == null) return true;
        for (var section : sections) {
            Integer threshold = section.passThreshold();
            if (threshold == null) continue;
            if (subtreeScore(section.id(), sections, scores.sectionScores()) < threshold) return false;
        }
        return true;
    }

    /**
     * A section's points with those of every section below it, as the protocol's own evaluation counts
     * them, since a section's threshold covers its subsections.
     */
    private static double subtreeScore(int sectionId, List<TestProtocolSection> sections, Map<Integer, Double> own) {
        double score = own.getOrDefault(sectionId, 0.0);
        for (var child : sections) {
            if (Objects.equals(child.parentId(), sectionId)) score += subtreeScore(child.id(), sections, own);
        }
        return score;
    }

    /**
     * Where to go for the practical part.
     *
     * @param run      the run's name
     * @param date     the run's date
     * @param stops    the top sections with their examiners' names
     * @param complete whether the person's run entry is complete
     */
    public record PracticalNote(String run, String date, List<Stop> stops, boolean complete) {

        /** A section of the run and who examines it. */
        public record Stop(String section, List<String> examiners) {}
    }

    /**
     * A protocol run as a test's settings offer it.
     *
     * @param id       the run
     * @param name     its name
     * @param protocol its protocol's name
     * @param date     the day it is held, as an ISO date
     * @param open     whether it still takes people
     * @param protocolId the protocol the run follows
     */
    public record PracticalRun(int id, String name, String protocol, String date, boolean open, int protocolId) {}

    /**
     * A protocol a test can take its practical part from.
     *
     * @param id   the protocol
     * @param name what it is called
     */
    public record PracticalTemplate(int id, String name) {}

    /**
     * One attempt's result over theory and practice.
     *
     * @param attemptId the attempt
     * @param result    its result
     */
    public record AttemptResult(int attemptId, CombinedResult result) {}

    /**
     * An attempt's result over both parts.
     *
     * @param theory         the theory's points
     * @param theoryMax      what the theory was worth
     * @param theoryGraded   whether the theory is graded; before that nothing is decided and no total given
     * @param practical      the practical part's points, null while it is open or without one
     * @param practicalMax   what the practical part is worth, null without one
     * @param total          both together, null while the practical part is open or the theory is not graded
     * @param max            what both together are worth
     * @param practicalOpen  whether the practical part is still to be recorded
     * @param passed         whether the result passes, null when the test sets no threshold, the practical part is
     *     open or the theory is not graded
     * @param offeredEntry   a run entry of the person that the attempt could count, null when there is none
     * @param practicalExempt whether the practical part is waived for the person, who is then judged on the theory
     *     alone
     */
    public record CombinedResult(
            double theory,
            double theoryMax,
            boolean theoryGraded,
            @Nullable Double practical,
            @Nullable Double practicalMax,
            @Nullable Double total,
            @Nullable Double max,
            boolean practicalOpen,
            @Nullable Boolean passed,
            @Nullable Integer offeredEntry,
            boolean practicalExempt) {

        /** The result without a run entry to count, for the person it belongs to, who does not link entries. */
        public CombinedResult withoutOffer() {
            return new CombinedResult(
                    theory,
                    theoryMax,
                    theoryGraded,
                    practical,
                    practicalMax,
                    total,
                    max,
                    practicalOpen,
                    passed,
                    null,
                    practicalExempt);
        }
    }
}

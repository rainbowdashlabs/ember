/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.quiz.entity.PaperSheetSnapshot.PrintedQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue;
import dev.chojo.ember.feature.quiz.entity.QuizPaperSheet;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.repository.QuizPaperSheetRepository;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.quiz.service.PaperEntry.EntryQuestion;
import dev.chojo.ember.feature.quiz.service.PaperEntry.Written;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Entering the answers written on a returned paper sheet.
 *
 * <p>The sheet is shown as it was printed, from its snapshot and seed, so the person entering finds every
 * choice, term and picture where the paper has it. What they enter reads like the paper too: ticked
 * positions, numbers written beside terms, letters under pictures. Here it is turned into the answer each
 * question takes, graded against the question as printed, and kept as an attempt of the person who wrote
 * the sheet. Free text is left for grading by hand, and every answer's points can be changed afterwards
 * on the grading page as for any attempt.
 */
@Singleton
public class QuizPaperEntryService {
    private static final Logger log = LoggerFactory.getLogger(QuizPaperEntryService.class);

    /**
     * Names every further picture by its key, so the entry page loads it from the station's own pictures.
     */
    private static final QuizSheetBody.PictureFiles PICTURE_KEYS = key -> key;

    private final QuizPaperSheetRepository sheetRepository;
    private final QuizTestRepository testRepository;
    private final StationMemberRepository memberRepository;
    private final MemberNameResolver names;
    private final QuizAnswerGrader grader;
    private final QuizPracticalService practical;

    @Inject
    public QuizPaperEntryService(
            QuizPaperSheetRepository sheetRepository,
            QuizTestRepository testRepository,
            StationMemberRepository memberRepository,
            MemberNameResolver names,
            QuizAnswerGrader grader,
            QuizPracticalService practical) {
        this.sheetRepository = sheetRepository;
        this.testRepository = testRepository;
        this.memberRepository = memberRepository;
        this.names = names;
        this.grader = grader;
        this.practical = practical;
    }

    /**
     * The sheet with a code, if it belongs to a test of the station.
     *
     * @param stationId the station asking
     * @param code      the code printed on the sheet, in any case
     */
    public QuizPaperSheet requireSheet(int stationId, String code) {
        return sheetRepository
                .findByCode(code.trim().toUpperCase())
                .filter(sheet -> testOf(sheet).stationId() == stationId)
                .orElseThrow(QuizRefusal.QUIZ_PAPER_SHEET_NOT_HERE::raise);
    }

    /**
     * The sheet as printed, every question beside its answers.
     */
    public PaperEntry entry(QuizPaperSheet sheet) {
        var test = testOf(sheet);
        var questions = sheet.snapshot().questions().stream()
                .map(question -> new EntryQuestion(
                        question.number(),
                        question.questionId(),
                        question.type(),
                        question.title(),
                        question.points(),
                        hasImage(question),
                        printed(sheet, question),
                        QuizSheetBody.of(
                                question.typedConfig(),
                                true,
                                PICTURE_KEYS,
                                QuizPdfService.shuffleOf(sheet.snapshot().seed(), question.number()))))
                .toList();
        Integer printedFor = sheet.memberId();
        return new PaperEntry(
                sheet.code(),
                test.id(),
                test.title(),
                printedFor,
                printedFor != null ? names.official(printedFor) : null,
                sheet.attemptId(),
                sheet.voidedAt() != null,
                questions,
                writersWithAttempts(sheet));
    }

    /**
     * The people who already have an attempt at the sheet's test, each with that attempt, so the entry
     * page leads to it instead of a form it would refuse. Empty once the sheet is entered or voided.
     */
    private List<PaperEntry.WriterAttempt> writersWithAttempts(QuizPaperSheet sheet) {
        if (sheet.attemptId() != null || sheet.voidedAt() != null) return List.of();
        Integer printedFor = sheet.memberId();
        return testRepository.findAttempts(sheet.testId()).stream()
                .filter(attempt -> printedFor == null || attempt.memberId() == printedFor)
                .map(attempt -> new PaperEntry.WriterAttempt(attempt.memberId(), attempt.id()))
                .toList();
    }

    /**
     * Keeps what was written on a sheet as a graded attempt of the person who wrote it. The test's
     * restrictions do not apply to the writer: whoever enters the sheet names who wrote it. Questions
     * deleted since printing are left out, and every other question is graded against the copy the
     * sheet was printed from. The attempt takes the sheet's seed and each question keeps its printed number
     * as its position, so it is shown in the order it was printed. Like handing in on screen, it puts the
     * writer on the test's practical run.
     *
     * @param sheet the sheet, already checked to belong to the station
     * @param request what was written, and for a blank sheet who wrote it
     * @return the attempt the answers were kept as
     */
    public int enter(QuizPaperSheet sheet, PaperEntry.Request request) {
        if (sheet.voidedAt() != null) throw QuizRefusal.QUIZ_PAPER_SHEET_VOIDED.raise();
        if (sheet.attemptId() != null) throw QuizRefusal.QUIZ_PAPER_SHEET_ENTERED.raise();
        var test = testOf(sheet);
        int memberId = writerOf(sheet, request, test);
        if (testRepository.findAttempt(test.id(), memberId).isPresent()) {
            throw QuizRefusal.QUIZ_PAPER_PERSON_HAS_AN_ATTEMPT.raise();
        }
        var written = request.answers() != null ? request.answers() : Map.<Integer, Written>of();
        int attemptId = Transactions.call(() -> keep(sheet, test, memberId, written));
        practical.joinRun(attemptId, test.id(), memberId);
        log.info("Entered paper sheet {} of quiz test {} as attempt {}", sheet.code(), test.id(), attemptId);
        return attemptId;
    }

    /**
     * Voids a sheet that was not entered, so its code leads nowhere any more.
     */
    public void voidSheet(QuizPaperSheet sheet) {
        if (sheet.attemptId() != null) throw QuizRefusal.QUIZ_PAPER_SHEET_ENTERED.raise();
        sheetRepository.voidSheet(sheet.id());
        log.info("Voided paper sheet {}", sheet.code());
    }

    public List<QuizPaperSheet> sheetsOf(int testId) {
        return sheetRepository.findByTest(testId);
    }

    private int keep(QuizPaperSheet sheet, QuizTest test, int memberId, Map<Integer, Written> written) {
        var printed = sheet.snapshot().questions().stream()
                .filter(this::questionStillExists)
                .toList();
        double maxPoints = printed.stream().mapToDouble(PrintedQuestion::points).sum();
        var attempt = testRepository.createAttempt(
                test.id(), memberId, maxPoints, sheet.snapshot().seed());
        if (attempt == null) throw QuizRefusal.QUIZ_PAPER_PERSON_HAS_AN_ATTEMPT.raise();
        for (var question : printed) {
            int position = question.number() - 1;
            testRepository.createAttemptQuestion(attempt.id(), question.questionId(), null, position);
            var answer = answerOf(sheet, question, written.get(question.number()));
            testRepository.upsertAnswerJson(
                    attempt.id(), question.questionId(), answer != null ? answer.toJson() : "{}", position);
        }
        testRepository.submitAttempt(attempt.id());
        for (var answer : testRepository.findAnswers(attempt.id())) {
            printed.stream()
                    .filter(question -> question.questionId() == answer.questionId())
                    .findFirst()
                    .ifPresent(question -> {
                        double points = grader.autoGrade(asQuestion(question), answer.answer());
                        if (points >= 0) testRepository.gradeAnswer(answer.id(), points);
                    });
        }
        if (!sheetRepository.setAttempt(sheet.id(), attempt.id())) {
            throw QuizRefusal.QUIZ_PAPER_SHEET_ENTERED.raise();
        }
        return attempt.id();
    }

    /**
     * The config index at each position of an ordering, as the numbers written beside the printed steps
     * give it. A position nobody wrote a number for holds -1, which grading never counts as right; a number
     * out of range, and a number given a second time, are not read.
     */
    static List<Integer> orderOf(QuizSheetBody.SheetOrdering ordering, Written written) {
        var numbers = Objects.requireNonNullElse(written.order(), Map.<String, Integer>of());
        int size = ordering.order().size();
        var positions = new ArrayList<Integer>();
        for (int i = 0; i < size; i++) positions.add(-1);
        for (int printed = 0; printed < size; printed++) {
            Integer number = numbers.get(String.valueOf(printed));
            if (number == null || number < 1 || number > size || positions.get(number - 1) != -1) continue;
            positions.set(number - 1, ordering.order().get(printed));
        }
        return positions;
    }

    private static boolean hasImage(PrintedQuestion question) {
        String imageUrl = question.imageUrl();
        return imageUrl != null && !imageUrl.isBlank();
    }

    private boolean questionStillExists(PrintedQuestion question) {
        return testRepository.questionExists(question.questionId());
    }

    private int writerOf(QuizPaperSheet sheet, PaperEntry.Request request, QuizTest test) {
        Integer memberId = sheet.memberId() != null ? sheet.memberId() : request.memberId();
        if (memberId == null) throw QuizRefusal.QUIZ_PAPER_PERSON_MISSING.raise();
        var member = memberRepository.findById(memberId);
        if (member.isEmpty() || member.get().stationId() != test.stationId()) {
            throw QuizRefusal.QUIZ_PAPER_PERSON_NOT_HERE.raise();
        }
        return memberId;
    }

    private QuizTest testOf(QuizPaperSheet sheet) {
        return testRepository.findById(sheet.testId()).orElseThrow(QuizRefusal.QUIZ_PAPER_SHEET_NOT_HERE::raise);
    }

    private static QuizSheetBody printed(QuizPaperSheet sheet, PrintedQuestion question) {
        return QuizSheetBody.of(
                question.typedConfig(),
                false,
                PICTURE_KEYS,
                QuizPdfService.shuffleOf(sheet.snapshot().seed(), question.number()));
    }

    /**
     * The question as it was printed, which is what a paper answer is graded against.
     */
    private static QuizQuestion asQuestion(PrintedQuestion question) {
        return new QuizQuestion(
                question.questionId(),
                0,
                null,
                question.type(),
                question.title(),
                question.description(),
                question.imageUrl(),
                question.points(),
                false,
                question.typedConfig(),
                question.number(),
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    /**
     * Turns what was written for a question, in the terms of the printed sheet, into the answer the
     * question takes. Nothing written becomes no answer, which earns nothing.
     */
    static @Nullable QuizAnswerValue answerOf(
            QuizPaperSheet sheet, PrintedQuestion question, @Nullable Written written) {
        if (written == null) return null;
        var printed = printed(sheet, question);
        return switch (printed) {
            case QuizSheetBody.SheetChoice choice -> {
                var ticked = Objects.requireNonNullElse(written.ticked(), List.<Integer>of());
                yield new QuizAnswerValue.MultipleChoice(ticked.stream()
                        .filter(position ->
                                position >= 0 && position < choice.options().size())
                        .map(position -> choice.options().get(position).index())
                        .distinct()
                        .sorted()
                        .toList());
            }
            case QuizSheetBody.SheetTrueFalse _ -> {
                Boolean value = written.value();
                yield value == null ? null : new QuizAnswerValue.TrueFalse(value);
            }
            case QuizSheetBody.SheetGaps _ ->
                new QuizAnswerValue.FillInTheBlank(Objects.requireNonNullElse(written.gaps(), Map.of()), null);
            case QuizSheetBody.SheetConnect connect -> new QuizAnswerValue.Connect(connections(connect, written));
            case QuizSheetBody.SheetOrdering ordering -> new QuizAnswerValue.Ordering(orderOf(ordering, written));
            case QuizSheetBody.SheetLabelling labelling -> labelAnswer(labelling, written);
            case QuizSheetBody.SheetMatching matching -> {
                var termByNumber = new HashMap<Integer, String>();
                matching.terms().forEach(term -> termByNumber.put(term.number(), term.id()));
                var matches = new HashMap<String, String>();
                Objects.requireNonNullElse(written.letters(), Map.<String, Integer>of())
                        .forEach((itemId, number) -> {
                            String termId = termByNumber.get(number);
                            if (termId != null) matches.put(itemId, termId);
                        });
                yield new QuizAnswerValue.ImageMatch(matches);
            }
            case QuizSheetBody.SheetEnumeration _ ->
                new QuizAnswerValue.Enumeration(Objects.requireNonNullElse(written.items(), List.of()));
            case QuizSheetBody.SheetFreeAnswer _ ->
                new QuizAnswerValue.FreeAnswer(Objects.requireNonNullElse(written.text(), ""));
            case QuizSheetBody.SheetImageText _ ->
                new QuizAnswerValue.ImageText(Objects.requireNonNullElse(written.text(), ""));
            case QuizSheetBody.SheetNone _ -> null;
        };
    }

    /**
     * The pairs written on a matching question, keyed by the left entry's place among the left entries as grading
     * reads them. An entry page loaded before the keys were places still sends the left entry's text, which is
     * mapped to its place; a written number becomes the right entry printed at that position.
     */
    private static Map<String, String> connections(QuizSheetBody.SheetConnect connect, Written written) {
        var placeOfText = new HashMap<String, Integer>();
        connect.left().forEach(entry -> placeOfText.putIfAbsent(entry.text(), entry.index()));
        var pairs = new HashMap<String, String>();
        Objects.requireNonNullElse(written.connections(), Map.<String, Integer>of())
                .forEach((left, position) -> {
                    var place = leftPlace(left, connect, placeOfText);
                    if (place != null
                            && position != null
                            && position >= 0
                            && position < connect.right().size()) {
                        pairs.put(
                                String.valueOf(place),
                                connect.right().get(position).text());
                    }
                });
        return pairs;
    }

    private static @Nullable Integer leftPlace(
            String key, QuizSheetBody.SheetConnect connect, Map<String, Integer> placeOfText) {
        try {
            int place = Integer.parseInt(key);
            if (place >= 0 && place < connect.left().size()) return place;
        } catch (NumberFormatException e) {
            log.trace("Paper connection keyed by the left text {}", key);
        }
        return placeOfText.get(key);
    }

    private static QuizAnswerValue labelAnswer(QuizSheetBody.SheetLabelling labelling, Written written) {
        var placements = new HashMap<String, QuizAnswerValue.ImageLabel.Placement>();
        if (labelling.zones()) {
            Objects.requireNonNullElse(written.points(), Map.<String, PaperEntry.Point>of())
                    .forEach((termId, point) -> placements.put(
                            termId, new QuizAnswerValue.ImageLabel.Placement(null, point.x(), point.y())));
        } else {
            var placeByMarker = new HashMap<Integer, String>();
            labelling.marks().forEach(mark -> placeByMarker.put(mark.number(), mark.placeId()));
            Objects.requireNonNullElse(written.markers(), Map.<String, Integer>of())
                    .forEach((termId, marker) -> {
                        String placeId = placeByMarker.get(marker);
                        if (placeId != null) {
                            placements.put(termId, new QuizAnswerValue.ImageLabel.Placement(placeId, null, null));
                        }
                    });
        }
        return new QuizAnswerValue.ImageLabel(placements);
    }
}

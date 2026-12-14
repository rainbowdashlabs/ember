/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.quiz.entity.PaperSheetSnapshot;
import dev.chojo.ember.feature.quiz.entity.PaperSheetSnapshot.PrintedQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizPaperSheet;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.repository.QuizPaperSheetRepository;
import dev.chojo.ember.feature.quiz.service.QuizPdfService.PrintedSheet;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.ExportedDocument;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.QrCodes;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;

/**
 * Printing a test on paper: a number of blank sheets, or one sheet for each person chosen.
 *
 * <p>Every sheet gets a code of its own, printed as text and as a QR code leading to the page where its
 * answers are entered, and keeps a snapshot of its questions and the seed they were shuffled with, so
 * what is entered later follows what was printed. A test that shuffles its questions prints every sheet in an
 * order of its own within the sections, as an attempt in the app is shown. Codes use letters and digits that cannot be mistaken
 * for one another when typed from paper.
 */
@Singleton
public class QuizPaperSheetService {
    private static final Logger log = LoggerFactory.getLogger(QuizPaperSheetService.class);
    /** The most sheets one print may hold. */
    static final int MAX_SHEETS = 100;
    /** The characters a code is made of, without the ones easily mistaken for each other. */
    private static final String CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private static final int CODE_LENGTH = 8;
    private static final int QR_SIZE = 300;

    private final QuizPaperSheetRepository repository;
    private final QuizPdfService pdfService;
    private final StationMemberRepository memberRepository;
    private final MemberNameResolver names;
    private final StationRepository stationRepository;
    private final Api apiConfig;
    private final QuizPracticalService practicalService;
    private final SecureRandom random = new SecureRandom();

    @Inject
    public QuizPaperSheetService(
            QuizPaperSheetRepository repository,
            QuizPdfService pdfService,
            StationMemberRepository memberRepository,
            MemberNameResolver names,
            StationRepository stationRepository,
            Api apiConfig,
            QuizPracticalService practicalService) {
        this.repository = repository;
        this.pdfService = pdfService;
        this.memberRepository = memberRepository;
        this.names = names;
        this.stationRepository = stationRepository;
        this.apiConfig = apiConfig;
        this.practicalService = practicalService;
    }

    /**
     * Prints sheets of a test, either a number of blank ones or one for each person named. The sheets are
     * kept before the document is built, outside a transaction so no connection waits for the renderer, and
     * deleted again when the document cannot be built. A closed test prints as well, for entering answers
     * written on paper after it closed.
     *
     * @param test      the test, already checked to belong to the printing station
     * @param count     how many blank sheets, used when no person is named
     * @param memberIds the people to print a sheet each for, all of the test's station
     * @param printedBy who prints, recorded on every sheet
     * @return the document holding every sheet
     */
    public ExportedDocument print(QuizTest test, int count, List<Integer> memberIds, @Nullable Integer printedBy) {
        var questions = pdfService.printableQuestions(test.id());
        if (questions.isEmpty()) throw QuizRefusal.QUIZ_PAPER_NOTHING_TO_PRINT.raise();
        List<@Nullable Integer> recipients = memberIds.isEmpty() ? blank(count) : people(test.stationId(), memberIds);
        String stationUid = stationRepository.requireUid(test.stationId()).toString();
        var printed = Transactions.call(() -> {
            var sheets = new ArrayList<PrintedSheet>();
            for (Integer memberId : recipients) {
                long seed = random.nextLong();
                var snapshot = new PaperSheetSnapshot(seed, test.shuffle() ? sheetOrderOf(questions, seed) : questions);
                var sheet = repository.create(
                        test.id(), freeCode(), memberId, printedBy, Json.MAPPER.writeValueAsString(snapshot));
                String name = memberId != null ? names.official(memberId) : null;
                sheets.add(new PrintedSheet(sheet.code(), name, qr(entryLink(stationUid, sheet)), snapshot));
            }
            return sheets;
        });
        try {
            var document = pdfService.exportSheets(
                    test.id(), printed, practicalService.planOf(test).orElse(null));
            log.info("Printed {} paper sheets of quiz test {}", printed.size(), test.id());
            return document;
        } catch (IOException e) {
            discard(printed);
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            discard(printed);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Printing the sheets was interrupted", e);
        } catch (RuntimeException e) {
            discard(printed);
            throw e;
        }
    }

    /**
     * The questions in the order a sheet with this seed prints them: shuffled within their sections, the way an
     * attempt in the app is, and numbered anew, so the entry page and the attempt follow the printed numbers. A
     * section is a run of questions printed under one title.
     */
    static List<PrintedQuestion> sheetOrderOf(List<PrintedQuestion> questions, long seed) {
        var runs = new IdentityHashMap<PrintedQuestion, Integer>();
        int run = 0;
        String title = null;
        for (var question : questions) {
            if (title != null && !title.equals(question.section())) run++;
            title = question.section();
            runs.put(question, run);
        }
        var shuffled = SectionShuffle.within(questions, runs::get, new Random(seed));
        var numbered = new ArrayList<PrintedQuestion>(shuffled.size());
        for (int i = 0; i < shuffled.size(); i++) {
            var question = shuffled.get(i);
            numbered.add(new PrintedQuestion(
                    question.questionId(),
                    i + 1,
                    question.section(),
                    question.type(),
                    question.title(),
                    question.description(),
                    question.points(),
                    question.imageUrl(),
                    question.config()));
        }
        return numbered;
    }

    private void discard(List<PrintedSheet> printed) {
        repository.deleteByCodes(printed.stream().map(PrintedSheet::code).toList());
    }

    /**
     * The link a sheet's QR code leads to: its entry page at its station.
     */
    String entryLink(String stationUid, QuizPaperSheet sheet) {
        return apiConfig.baseUrl() + "/station/quiz/paper/" + sheet.code() + "?station=" + stationUid;
    }

    private static List<@Nullable Integer> blank(int count) {
        if (count < 1 || count > MAX_SHEETS) throw QuizRefusal.QUIZ_PAPER_COUNT_OUT_OF_RANGE.raise();
        var recipients = new ArrayList<@Nullable Integer>();
        for (int i = 0; i < count; i++) recipients.add(null);
        return recipients;
    }

    private List<@Nullable Integer> people(int stationId, List<Integer> memberIds) {
        if (memberIds.size() > MAX_SHEETS) throw QuizRefusal.QUIZ_PAPER_COUNT_OUT_OF_RANGE.raise();
        var recipients = new ArrayList<@Nullable Integer>();
        for (int memberId : memberIds.stream().distinct().toList()) {
            var member = memberRepository.findById(memberId);
            if (member.isEmpty() || member.get().stationId() != stationId) {
                throw QuizRefusal.QUIZ_PAPER_PERSON_NOT_HERE.raise();
            }
            recipients.add(memberId);
        }
        return recipients;
    }

    private String freeCode() {
        while (true) {
            var code = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            if (repository.findByCode(code.toString()).isEmpty()) return code.toString();
        }
    }

    private static byte[] qr(String link) {
        return QrCodes.png(link, QR_SIZE);
    }
}

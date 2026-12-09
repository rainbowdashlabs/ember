/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.service.QuizAnswerGrader;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A proposal is kept beside its answer until the answer changes; an answer found right can join the samples. */
class QuizAiGradingRepositoryTest extends RepositoryTestBase {
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int catalogId;
    private static int freeId;
    private static int choiceId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizAiGradingRepoStation");
        account = accountRepo.create("quizaigrading-repo@test.com", "Quiz", "Grading");
        member = stationMemberRepo.create(station.id(), account.id());
        catalogId = quizCatalogRepo
                .create(station.id(), "Bewertung", "", false, CatalogMetadata.none(), null)
                .id();
        freeId = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.FREE_ANSWER,
                        "Wofür steht PSA?",
                        "",
                        null,
                        2.0,
                        false,
                        "{\"answers\":[\"Persönliche Schutzausrüstung\"],\"lines\":1,\"pointsPerCorrect\":1}",
                        0)
                .id();
        choiceId = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.TRUE_FALSE,
                        "Ist Wasser nass?",
                        "",
                        null,
                        1.0,
                        true,
                        "{\"correctAnswer\":true}",
                        1)
                .id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    void aProposalStaysUntilTheAnswerChangesAndOnlyOpenFreeAnswersAreOffered() {
        var test = quizTestRepo.create(station.id(), "Bewertung", "", null, false, false, member.id());
        var attempt = quizTestRepo.createAttempt(test.id(), member.id(), 3);
        quizTestRepo.saveAnswer(attempt.id(), freeId, new QuizAnswerValue.FreeAnswer("Schutzkleidung"));
        quizTestRepo.saveAnswer(attempt.id(), choiceId, new QuizAnswerValue.TrueFalse(true));

        var open = quizTestRepo.findAnswersForAiGrading(List.of(attempt.id()));
        assertEquals(1, open.size());
        int answerId = open.getFirst().id();

        String read = open.getFirst().answer();
        assertTrue(quizTestRepo.proposeGrade(answerId, read, 1.5, "Fast richtig.", true));
        quizTestRepo.saveAnswer(attempt.id(), freeId, new QuizAnswerValue.FreeAnswer("Schutzkleidung"));
        var kept = quizTestRepo.findAnswerById(answerId).orElseThrow();
        assertEquals(1.5, kept.aiPoints());
        assertTrue(kept.aiBeyondSamples());
        var attempts = new QuizAttemptService(
                quizTestRepo,
                new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo),
                new QuizAnswerGrader());
        var own = attempts.findOwnAnswers(attempt.id()).stream()
                .filter(entry -> entry.id() == answerId)
                .findFirst()
                .orElseThrow();
        assertNull(own.aiPoints());
        assertNull(own.aiReason());
        assertFalse(own.aiBeyondSamples());

        quizTestRepo.saveAnswer(attempt.id(), freeId, new QuizAnswerValue.FreeAnswer("Schutzausrüstung"));
        var dropped = quizTestRepo.findAnswerById(answerId).orElseThrow();
        assertNull(dropped.aiPoints());
        assertNull(dropped.aiProposedAt());
        assertFalse(quizTestRepo.proposeGrade(answerId, read, 1.5, "Fast richtig.", true));
        assertNull(quizTestRepo.findAnswerById(answerId).orElseThrow().aiPoints());

        quizTestRepo.gradeAnswer(answerId, 2);
        assertTrue(quizTestRepo.findAnswersForAiGrading(List.of(attempt.id())).isEmpty());
    }

    @Test
    void typedGapsNotFullyRightAreOfferedOnceAndGapsFromAWordListNever() {
        int typed = gapQuestion("{\"text\":\"Die Feuerwehr löscht [Brände] und rettet [Menschen].\"}");
        int listed = gapQuestion(
                "{\"text\":\"Die Feuerwehr löscht [Brände] und rettet [Menschen].\",\"distractors\":[\"Tiere\"]}");
        var test = quizTestRepo.create(station.id(), "Lücken", "", null, false, false, member.id());
        var attempt = quizTestRepo.createAttempt(test.id(), member.id(), 2);
        var given = new QuizAnswerValue.FillInTheBlank(Map.of("0", "Feuer", "1", "Menschen"), null);
        quizTestRepo.saveAnswer(attempt.id(), typed, given);
        quizTestRepo.saveAnswer(attempt.id(), listed, given);
        for (var answer : quizTestRepo.findAnswers(attempt.id())) quizTestRepo.gradeAnswer(answer.id(), 1);

        var open = quizTestRepo.findAnswersForAiGrading(List.of(attempt.id()));
        assertEquals(
                List.of(typed), open.stream().map(QuizTestAnswer::questionId).toList());

        assertTrue(quizTestRepo.proposeGrade(
                open.getFirst().id(), open.getFirst().answer(), 2, "Synonym.", false, List.of(true, true)));
        assertEquals(
                List.of(true, true),
                quizTestRepo.findAnswerById(open.getFirst().id()).orElseThrow().aiParts());
        assertTrue(quizTestRepo.findAnswersForAiGrading(List.of(attempt.id())).isEmpty());
    }

    private static int gapQuestion(String config) {
        return quizCatalogRepo
                .createQuestion(
                        catalogId, null, QuizQuestionType.FILL_IN_THE_BLANK, "Lücken", "", null, 2.0, true, config, 2)
                .id();
    }

    @Test
    void anAnswerFoundRightJoinsTheSamplesOnceAndOnlyForAFreeAnswer() {
        var service = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        var free = quizCatalogRepo.findQuestionById(freeId).orElseThrow();

        service.takeIntoSolution(free, " Schutzausrüstung ", null);
        service.takeIntoSolution(quizCatalogRepo.findQuestionById(freeId).orElseThrow(), "schutzausrüstung", null);

        var config = assertInstanceOf(
                QuestionConfig.FreeAnswer.class,
                quizCatalogRepo.findQuestionById(freeId).orElseThrow().config());
        assertEquals(List.of("Persönliche Schutzausrüstung", "Schutzausrüstung"), config.answers());
        assertEquals(2.0, quizCatalogRepo.findQuestionById(freeId).orElseThrow().points());
        assertThrows(
                RefusalResponse.class,
                () -> service.takeIntoSolution(
                        quizCatalogRepo.findQuestionById(choiceId).orElseThrow(), "Ja", null));
    }

    @Test
    void anAnswerFoundRightJoinsAnEnumerationAsAnAlternativeAndAGapAsAVariant() {
        var service = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        int enumerationId = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.ENUMERATION,
                        "Nenne zwei Löschmittel.",
                        "",
                        null,
                        2.0,
                        true,
                        "{\"answers\":[\"Wasser\",\"Schaum\"],\"requiredCount\":0}",
                        3)
                .id();
        service.takeIntoSolution(quizCatalogRepo.findQuestionById(enumerationId).orElseThrow(), "Pulver", null);
        var enumeration = assertInstanceOf(
                QuestionConfig.Enumeration.class,
                quizCatalogRepo.findQuestionById(enumerationId).orElseThrow().config());
        assertEquals(List.of("Wasser", "Schaum", "Pulver"), enumeration.answers());
        assertEquals(2, enumeration.requiredCount());

        int gapId = gapQuestion("{\"text\":\"Die Feuerwehr löscht [Brände] und rettet [Menschen].\"}");
        service.takeIntoSolution(quizCatalogRepo.findQuestionById(gapId).orElseThrow(), " Feuer ", 0);
        service.takeIntoSolution(quizCatalogRepo.findQuestionById(gapId).orElseThrow(), "feuer", 0);
        var gap = assertInstanceOf(
                QuestionConfig.FillInTheBlank.class,
                quizCatalogRepo.findQuestionById(gapId).orElseThrow().config());
        assertEquals("Die Feuerwehr löscht [Brände|Feuer] und rettet [Menschen].", gap.text());
        assertEquals(List.of("Brände", "Menschen"), gap.answers());
        assertThrows(
                RefusalResponse.class,
                () -> service.takeIntoSolution(
                        quizCatalogRepo.findQuestionById(gapId).orElseThrow(), "x", 5));
        assertThrows(
                RefusalResponse.class,
                () -> service.takeIntoSolution(
                        quizCatalogRepo.findQuestionById(gapId).orElseThrow(), "Feu]er", 0));
        assertThrows(
                RefusalResponse.class,
                () -> service.takeIntoSolution(
                        quizCatalogRepo.findQuestionById(gapId).orElseThrow(), "Feuer", null));

        int listedId = gapQuestion("{\"text\":\"Der [Helm] schützt.\",\"distractors\":[\"Hut\",\"Mütze\"]}");
        service.takeIntoSolution(quizCatalogRepo.findQuestionById(listedId).orElseThrow(), "Hut", 0);
        var listed = assertInstanceOf(
                QuestionConfig.FillInTheBlank.class,
                quizCatalogRepo.findQuestionById(listedId).orElseThrow().config());
        assertEquals("Der [Helm|Hut] schützt.", listed.text());
        assertEquals(List.of("Mütze"), listed.distractors());
    }

    @Test
    void anEnumerationKeepsItsExpectedNumberAndOneCountedInOrderTakesNoAnswer() {
        var service = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        int counted = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.ENUMERATION,
                        "Nenne eins.",
                        "",
                        null,
                        1.0,
                        true,
                        "{\"answers\":[\"Wasser\",\"Schaum\"],\"requiredCount\":1}",
                        4)
                .id();
        service.takeIntoSolution(quizCatalogRepo.findQuestionById(counted).orElseThrow(), "Pulver", null);
        service.takeIntoSolution(quizCatalogRepo.findQuestionById(counted).orElseThrow(), "wasser", null);
        var enumeration = assertInstanceOf(
                QuestionConfig.Enumeration.class,
                quizCatalogRepo.findQuestionById(counted).orElseThrow().config());
        assertEquals(List.of("Wasser", "Schaum", "Pulver"), enumeration.answers());
        assertEquals(1, enumeration.requiredCount());

        int ordered = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.ENUMERATION,
                        "Reihe.",
                        "",
                        null,
                        2.0,
                        true,
                        "{\"answers\":[\"Notruf\",\"Erste Hilfe\"],\"orderedRequired\":true}",
                        5)
                .id();
        assertThrows(
                RefusalResponse.class,
                () -> service.takeIntoSolution(
                        quizCatalogRepo.findQuestionById(ordered).orElseThrow(), "Rettung", null));
    }

    @Test
    void enumerationsNotFullyRightAreOfferedAndTheirPartsFollowTheAnswer() {
        int enumerationId = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.ENUMERATION,
                        "Nenne zwei.",
                        "",
                        null,
                        2.0,
                        true,
                        "{\"answers\":[\"Wasser\",\"Schaum\"],\"requiredCount\":2}",
                        6)
                .id();
        var partlyTest = quizTestRepo.create(station.id(), "Aufzählung", "", null, false, false, member.id());
        var fullTest = quizTestRepo.create(station.id(), "Aufzählung voll", "", null, false, false, member.id());
        var partly = quizTestRepo.createAttempt(partlyTest.id(), member.id(), 1);
        var full = quizTestRepo.createAttempt(fullTest.id(), member.id(), 1);
        quizTestRepo.saveAnswer(partly.id(), enumerationId, new QuizAnswerValue.Enumeration(List.of("Wasser", "Sand")));
        quizTestRepo.saveAnswer(full.id(), enumerationId, new QuizAnswerValue.Enumeration(List.of("Wasser", "Schaum")));
        for (var attempt : List.of(partly, full)) {
            for (var answer : quizTestRepo.findAnswers(attempt.id())) {
                quizTestRepo.gradeAnswer(answer.id(), attempt == partly ? 1 : 2);
            }
        }

        var open = quizTestRepo.findAnswersForAiGrading(List.of(partly.id(), full.id()));
        assertEquals(
                List.of(partly.id()),
                open.stream().map(QuizTestAnswer::attemptId).toList());
        var answer = open.getFirst();
        assertTrue(
                quizTestRepo.proposeGrade(answer.id(), answer.answer(), 2, "Sand passt.", false, List.of(true, true)));
        assertEquals(
                List.of(true, true),
                quizTestRepo.findAnswerById(answer.id()).orElseThrow().aiParts());

        quizTestRepo.saveAnswer(partly.id(), enumerationId, new QuizAnswerValue.Enumeration(List.of("Wasser", "Erde")));
        var changed = quizTestRepo.findAnswerById(answer.id()).orElseThrow();
        assertNull(changed.aiParts());
        assertNull(changed.aiPoints());
    }

    @Test
    void aFreeAnswerGradedByAPersonTakesNoProposal() {
        var test = quizTestRepo.create(station.id(), "Frei", "", null, false, false, member.id());
        var attempt = quizTestRepo.createAttempt(test.id(), member.id(), 1);
        quizTestRepo.saveAnswer(attempt.id(), freeId, new QuizAnswerValue.FreeAnswer("Schutz"));
        var answer = quizTestRepo.findAnswers(attempt.id()).getFirst();
        quizTestRepo.gradeAnswer(answer.id(), 1);

        assertFalse(quizTestRepo.proposeGrade(answer.id(), answer.answer(), 2, "Richtig.", false, null));
    }
}

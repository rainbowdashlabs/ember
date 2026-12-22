/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.BodyRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.StationAiProvider;
import dev.chojo.ember.feature.quiz.service.AiCatalogContext;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.feature.quiz.service.QuizCheckService;
import dev.chojo.ember.feature.quiz.service.QuizConversionService;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.BatchGenerateRequest;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.BatchResult;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.GenerationPollResponse;
import dev.chojo.ember.feature.quiz.service.QuizRatingService;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatcher;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Question and answer generation over HTTP: each request is handed to the generation service
 * together with the reader's station and account.
 */
class AiRoutesTest {
    private static final int STATION = 3;

    private final AiService ai = mock(AiService.class);
    private final QuizGenerationService generation = mock(QuizGenerationService.class);
    private final QuizConversionService conversion = mock(QuizConversionService.class);
    private final QuizRegenerationService regeneration = mock(QuizRegenerationService.class);
    private final QuizCheckService check = mock(QuizCheckService.class);
    private final QuizRatingService rating = mock(QuizRatingService.class);
    private final QuizExplanationService explanation = mock(QuizExplanationService.class);
    private final RouteHarness harness =
            RouteHarness.serving(new AiRoutes(ai, generation, conversion, regeneration, check, rating, explanation));

    @Test
    void aProviderIsNamedAndAnsweredByItsConstant() {
        when(ai.getProviders(STATION))
                .thenReturn(List.of(new StationAiProvider(1, STATION, AiVendor.CLAUDE, "k", null)));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.STATION_AI));
            assertEquals(
                    200,
                    client.put(PREFIX + "/ai/providers/GEMINI", body("""
                            {"apiKey":"sk-g","model":"gemini-pro"}"""), editor)
                            .code());
            assertEquals(
                    "CLAUDE",
                    json(client.get(PREFIX + "/ai/settings", editor))
                            .get("providers")
                            .get(0)
                            .get("provider")
                            .asString());
        });

        verify(ai).saveProvider(STATION, AiVendor.GEMINI, "sk-g", "gemini-pro");
    }

    @Test
    void theStationsKeyNeedsTheAiSettingsWhileItsUsersReadWhatItFallsBackOn() {
        when(ai.getProviders(STATION)).thenReturn(List.of());
        when(ai.fetchModels(STATION, TestSessions.ACCOUNT_ID, AiVendor.CLAUDE, null))
                .thenReturn(List.of());

        harness.run((server, client) -> {
            var catalogEditor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var wikiWriter = harness.as(TestSessions.member(STATION, StationPermission.AI_AGENT_WIKI));
            assertEquals(
                    403,
                    client.put(PREFIX + "/ai/providers/CLAUDE", body("{\"apiKey\":\"sk\"}"), catalogEditor)
                            .code());
            assertEquals(
                    403,
                    client.delete(PREFIX + "/ai/providers/CLAUDE", null, catalogEditor)
                            .code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/ai/settings/prompt", body("{\"prompt\":\"x\"}"), catalogEditor)
                            .code());
            assertEquals(200, client.get(PREFIX + "/ai/settings", catalogEditor).code());
            assertEquals(200, client.get(PREFIX + "/ai/settings", wikiWriter).code());
            assertEquals(
                    200,
                    client.post(PREFIX + "/ai/providers/CLAUDE/models", body("{}"), wikiWriter)
                            .code());
        });

        verify(ai, never()).saveProvider(anyInt(), any(), any(), any());
    }

    @Test
    void deepSeekModelsAreListedWithTheTypedKey() {
        when(ai.fetchModels(STATION, TestSessions.ACCOUNT_ID, AiVendor.DEEPSEEK, "ds-key"))
                .thenReturn(List.of(new AiService.ModelInfo("deepseek-chat", "deepseek-chat")));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var models = json(client.post(PREFIX + "/ai/providers/DEEPSEEK/models", body("""
                    {"apiKey":"ds-key"}"""), editor));
            assertEquals("deepseek-chat", models.get(0).get("id").asString());
        });
    }

    @Test
    void mistralIsSavedForTheStation() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.STATION_AI));
            assertEquals(
                    200,
                    client.put(PREFIX + "/ai/providers/MISTRAL", body("""
                            {"apiKey":"m-key"}"""), editor)
                            .code());
        });

        verify(ai).saveProvider(STATION, AiVendor.MISTRAL, "m-key", null);
    }

    @Test
    void aProviderThisInstanceCannotCallIsRefused() {
        harness.run((server, client) -> {
            var editor = harness.as(
                    TestSessions.member(STATION, StationPermission.STATION_AI, StationPermission.TEST_CATALOG_EDIT));
            assertEquals(
                    QuizRefusal.AI_KEY_PROVIDER_UNKNOWN,
                    refusalOf(client.put(PREFIX + "/ai/providers/mystery", body("""
                            {"apiKey":"sk"}"""), editor)));
            assertEquals(
                    QuizRefusal.AI_KEY_PROVIDER_UNKNOWN,
                    refusalOf(client.put(PREFIX + "/ai/providers/openai", body("""
                            {"apiKey":"sk"}"""), editor)));
            assertEquals(
                    BodyRefusal.BODY_DOES_NOT_MATCH,
                    refusalOf(client.post(PREFIX + "/ai/generate", body("""
                            {"provider":"mystery","question":"Q","correctAnswer":"A"}"""), editor)));
        });

        verifyNoInteractions(ai);
    }

    @Test
    void questionsAreStartedAndCollectedForTheReadersStation() {
        when(generation.startQuestions(eq(STATION), eq(TestSessions.ACCOUNT_ID), any()))
                .thenReturn("job-1");
        when(generation.poll(STATION, "job-1")).thenReturn(new GenerationPollResponse(List.of(), true));
        when(generation.poll(STATION, "job-2")).thenThrow(QuizRefusal.AI_GENERATION_NOT_HERE.raise());

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var started = client.post(PREFIX + "/ai/generate-questions", body("""
                    {"entries":[{"quizQuestionType":"FREE_ANSWER","count":2}]}"""), editor);
            assertEquals("job-1", json(started).get("jobId").asString());
            assertTrue(json(client.get(PREFIX + "/ai/generate-questions/job-1", editor))
                    .get("done")
                    .asBoolean());
            assertEquals(
                    QuizRefusal.AI_GENERATION_NOT_HERE,
                    refusalOf(client.get(PREFIX + "/ai/generate-questions/job-2", editor)));
        });
    }

    /** Distractor suggestions work on the question as written, for the reader's station, at most five at a time. */
    @Test
    void matchingDistractorsAreSuggestedForTheWrittenPairs() {
        var pairs = List.of(new QuestionConfig.Connect.Pair("LF", "Löschfahrzeug"));
        var written = new QuestionConfig.Connect(pairs, List.of("ELW"), QuestionConfig.Connect.Side.LEFT, 0);
        when(ai.connectDistractors(
                        STATION, TestSessions.ACCOUNT_ID, AiVendor.CLAUDE, null, "Ordne zu", written, 5, null))
                .thenReturn(List.of("HLF"));
        when(ai.connectDistractors(
                        eq(STATION),
                        eq(TestSessions.ACCOUNT_ID),
                        eq(AiVendor.OPENAI),
                        isNull(),
                        eq(""),
                        any(),
                        eq(2),
                        any()))
                .thenThrow(new IllegalStateException("offline"));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var suggested = client.post(PREFIX + "/ai/connect-distractors", body("""
                    {"provider":"CLAUDE","title":"Ordne zu","pairs":[{"left":"LF","right":"Löschfahrzeug"}],
                     "distractors":["ELW"],"distractorSide":"LEFT","count":9}"""), editor);
            assertEquals("HLF", json(suggested).get("answers").get(0).asString());
            assertEquals(
                    QuizRefusal.AI_GENERATION_FAILED,
                    refusalOf(client.post(PREFIX + "/ai/connect-distractors", body("""
                            {"pairs":[{"left":"LF","right":"Löschfahrzeug"}]}"""), editor)));
            assertEquals(
                    QuizRefusal.AI_GENERATION_NEEDS_THE_RIGHT_ANSWER,
                    refusalOf(client.post(PREFIX + "/ai/connect-distractors", body("{\"pairs\":[]}"), editor)));
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/ai/connect-distractors", body("""
                            {"pairs":[{"left":"LF","right":"Löschfahrzeug"}]}"""), member)
                            .code());
        });
    }

    /** A question written again is handed back unsaved; a provider failure reads as one. */
    @Test
    void aRegenerationIsProposedForTheReadersStation() {
        var request = new QuizRegenerationService.RegenerateQuestionRequest(7, AiVendor.CLAUDE, null, "15 Meter");
        when(regeneration.propose(STATION, TestSessions.ACCOUNT_ID, request))
                .thenReturn(new QuizRegenerationService.RegeneratedQuestion(
                        7, QuizQuestionType.FREE_ANSWER, "Wie lang?", "{}", null, null));
        when(regeneration.propose(
                        STATION,
                        TestSessions.ACCOUNT_ID,
                        new QuizRegenerationService.RegenerateQuestionRequest(8, null, null, null)))
                .thenThrow(new IllegalStateException("offline"));
        when(regeneration.propose(
                        STATION,
                        TestSessions.ACCOUNT_ID,
                        new QuizRegenerationService.RegenerateQuestionRequest(9, null, null, null)))
                .thenThrow(new IllegalArgumentException("No API key available"));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            assertEquals(
                    QuizRefusal.AI_GENERATION_REFUSED,
                    refusalOf(client.post(PREFIX + "/ai/regenerate", body("{\"questionId\":9}"), editor)));
            var proposed = client.post(PREFIX + "/ai/regenerate", body("""
                    {"questionId":7,"provider":"CLAUDE","note":"15 Meter"}"""), editor);
            assertEquals("Wie lang?", json(proposed).get("title").asString());
            assertEquals(
                    QuizRefusal.AI_GENERATION_FAILED,
                    refusalOf(client.post(PREFIX + "/ai/regenerate", body("{\"questionId\":8}"), editor)));
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/ai/regenerate", body("{\"questionId\":7}"), member)
                            .code());
        });
    }

    /** A batch is started and collected only by editors of the station, and another station's job is unknown. */
    @Test
    void aBatchRegenerationIsStartedAndCollectedForTheReadersStationOnly() {
        var request = new QuizRegenerationService.RegenerateBatchRequest(List.of(7), null, null, null, null);
        when(regeneration.startBatch(STATION, TestSessions.ACCOUNT_ID, request)).thenReturn("job-9");
        when(regeneration.poll(STATION, "job-9"))
                .thenReturn(new QuizRegenerationService.RegenerationPollResponse(List.of(), true));
        when(regeneration.poll(STATION, "job-foreign")).thenThrow(QuizRefusal.AI_GENERATION_NOT_HERE.raise());

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var started = client.post(PREFIX + "/ai/regenerate-batch", body("{\"questionIds\":[7]}"), editor);
            assertEquals("job-9", json(started).get("jobId").asString());
            assertTrue(json(client.get(PREFIX + "/ai/regenerate-batch/job-9", editor))
                    .get("done")
                    .asBoolean());
            assertEquals(
                    QuizRefusal.AI_GENERATION_NOT_HERE,
                    refusalOf(client.get(PREFIX + "/ai/regenerate-batch/job-foreign", editor)));
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/ai/regenerate-batch", body("{\"questionIds\":[7]}"), member)
                            .code());
            assertEquals(
                    403,
                    client.get(PREFIX + "/ai/regenerate-batch/job-9", member).code());
        });
    }

    /** The session of the test's member at the station, as the check is handed it. */
    private static ArgumentMatcher<StationSession> atStation() {
        return session ->
                session != null && session.stationId() == STATION && session.accountId() == TestSessions.ACCOUNT_ID;
    }

    /** A check runs for editors of the station, one question or a batch collected by the station that started it. */
    @Test
    void checksRunForEditorsOfTheStation() {
        when(check.check(argThat(atStation()), eq(new QuizCheckService.QuestionCheckRequest(7, null, null))))
                .thenReturn(new QuizCheckService.QuestionCheckResult(7, 2, null));
        when(check.check(argThat(atStation()), eq(new QuizCheckService.QuestionCheckRequest(8, null, null))))
                .thenThrow(new IllegalArgumentException("No API key available"));
        when(check.check(argThat(atStation()), eq(new QuizCheckService.QuestionCheckRequest(9, null, null))))
                .thenThrow(new IllegalStateException("offline"));
        when(check.startBatch(
                        argThat(atStation()),
                        eq(new QuizCheckService.QuestionCheckBatchRequest(List.of(7), null, null))))
                .thenReturn("check-1");
        when(check.poll(STATION, "check-1"))
                .thenReturn(new QuizCheckService.QuestionCheckPollResponse(List.of(), true));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            assertEquals(
                    2,
                    json(client.post(PREFIX + "/ai/check", body("{\"questionId\":7}"), editor))
                            .get("findings")
                            .asInt());
            assertEquals(
                    "check-1",
                    json(client.post(PREFIX + "/ai/check-batch", body("{\"questionIds\":[7]}"), editor))
                            .get("jobId")
                            .asString());
            assertTrue(json(client.get(PREFIX + "/ai/check-batch/check-1", editor))
                    .get("done")
                    .asBoolean());
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/ai/check", body("{\"questionId\":7}"), member)
                            .code());
            assertEquals(
                    403,
                    client.post(PREFIX + "/ai/check-batch", body("{\"questionIds\":[7]}"), member)
                            .code());
        });
    }

    /** A rating runs for editors of the station, one question or a batch collected by the station that started it. */
    @Test
    void ratingsRunForEditorsOfTheStation() {
        when(rating.rate(STATION, TestSessions.ACCOUNT_ID, new QuizRatingService.RateQuestionRequest(7, null, null)))
                .thenReturn(new QuizRatingService.QuestionRating(7, 4, null));
        when(rating.startBatch(
                        STATION,
                        TestSessions.ACCOUNT_ID,
                        new QuizRatingService.RateBatchRequest(List.of(7), null, null)))
                .thenReturn("rate-1");
        when(rating.poll(STATION, "rate-1")).thenReturn(new QuizRatingService.RatingPollResponse(List.of(), true));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            assertEquals(
                    4,
                    json(client.post(PREFIX + "/ai/rate", body("{\"questionId\":7}"), editor))
                            .get("difficulty")
                            .asInt());
            assertEquals(
                    "rate-1",
                    json(client.post(PREFIX + "/ai/rate-batch", body("{\"questionIds\":[7]}"), editor))
                            .get("jobId")
                            .asString());
            assertTrue(json(client.get(PREFIX + "/ai/rate-batch/rate-1", editor))
                    .get("done")
                    .asBoolean());
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/ai/rate", body("{\"questionId\":7}"), member)
                            .code());
            assertEquals(
                    403,
                    client.post(PREFIX + "/ai/rate-batch", body("{\"questionIds\":[7]}"), member)
                            .code());
        });
    }

    /** Wrong answers take the named catalog along as context, and a catalog of another station is refused as such. */
    @Test
    void wrongAnswersTakeTheirCatalogAlongAndRefuseAForeignOne() {
        var context = new AiCatalogContext("Brandlehre", "", DifficultyRange.level(4), "de");
        when(generation.catalogContext(STATION, 30)).thenReturn(context);
        when(generation.catalogContext(STATION, 99)).thenThrow(QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE.raise());
        when(ai.generate(STATION, TestSessions.ACCOUNT_ID, AiVendor.CLAUDE, null, "Q", "A", 3, context))
                .thenReturn(List.of("B"));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var answered = client.post(PREFIX + "/ai/generate", body("""
                    {"provider":"CLAUDE","question":"Q","correctAnswer":"A","catalogId":30}"""), editor);
            assertEquals("B", json(answered).get("answers").get(0).asString());
            assertEquals(
                    QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE,
                    refusalOf(client.post(PREFIX + "/ai/generate", body("""
                            {"provider":"CLAUDE","question":"Q","correctAnswer":"A","catalogId":99}"""), editor)));
            assertEquals(
                    QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE,
                    refusalOf(client.post(PREFIX + "/ai/connect-distractors", body("""
                            {"pairs":[{"left":"LF","right":"Löschfahrzeug"}],"catalogId":99}"""), editor)));
        });
    }

    @Test
    void wrongAnswersAreAddedToTheNamedCatalog() {
        when(generation.fillDistractors(
                        STATION, TestSessions.ACCOUNT_ID, 30, new BatchGenerateRequest(AiVendor.CLAUDE, null, 4)))
                .thenReturn(new BatchResult(2, List.of()));
        when(generation.fillDistractors(eq(STATION), eq(TestSessions.ACCOUNT_ID), eq(31), any()))
                .thenThrow(QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE.raise());

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var filled = client.post(PREFIX + "/ai/batch-generate/30", body("""
                    {"provider":"CLAUDE","targetTotalOptions":4}"""), editor);
            assertEquals(2, json(filled).get("generatedCount").asInt());
            assertEquals(
                    QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE,
                    refusalOf(client.post(PREFIX + "/ai/batch-generate/31", body("{}"), editor)));
        });
    }

    @Test
    void aConversionTheProviderCannotDoIsRefusedByItsCause() {
        when(conversion.propose(eq(STATION), eq(TestSessions.ACCOUNT_ID), any()))
                .thenThrow(new IllegalArgumentException("No API key available"))
                .thenThrow(new IllegalStateException("nothing fitting"));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var request = body("""
                    {"questionId":7,"targetType":"MULTIPLE_CHOICE"}""");
            assertEquals(
                    QuizRefusal.AI_GENERATION_REFUSED, refusalOf(client.post(PREFIX + "/ai/convert", request, editor)));
            assertEquals(
                    QuizRefusal.AI_GENERATION_FAILED, refusalOf(client.post(PREFIX + "/ai/convert", request, editor)));
        });
    }

    @Test
    void aBatchConversionWorksOnTheCatalogOfTheAddress() {
        when(conversion.convertAll(eq(STATION), eq(TestSessions.ACCOUNT_ID), eq(30), any()))
                .thenReturn(new BatchResult(2, List.of()));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var result = json(client.post(PREFIX + "/ai/batch-convert/30", body("""
                    {"questionIds":[7,8],"targetType":"MULTIPLE_CHOICE"}"""), editor));
            assertEquals(2, result.get("generatedCount").asInt());
        });
    }

    @Test
    void anExplanationIsDraftedForTheEditorsStationOnly() {
        var request = new QuizExplanationService.ExplainQuestionRequest(7, null, null);
        when(explanation.draft(STATION, TestSessions.ACCOUNT_ID, request))
                .thenReturn(new QuizExplanationService.ExplanationDraft(7, "Weil.", null));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var drafted = client.post(PREFIX + "/ai/explain", body("{\"questionId\":7}"), editor);
            assertEquals("Weil.", json(drafted).get("explanation").asString());
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/ai/explain", body("{\"questionId\":7}"), member)
                            .code());
        });
    }
}

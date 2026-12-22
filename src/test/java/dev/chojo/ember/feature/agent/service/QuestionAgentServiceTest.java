/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.QuestionAgentRequest;
import dev.chojo.ember.feature.agent.entity.QuestionBrief;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.AiProviderRepository;
import dev.chojo.ember.feature.quiz.service.AiCatalogContext;
import dev.chojo.ember.feature.quiz.service.AiClientFactory;
import dev.chojo.ember.feature.quiz.service.AiCredentialService;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogService;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Starting the question agent: what is checked, and what brief, instructions and request the run starts with. */
class QuestionAgentServiceTest {
    private static final int STATION = 3;
    private static final StationSession SESSION = StationSession.of(TestSessions.member(STATION));

    private final AgentRunService runs = mock(AgentRunService.class);
    private final QuizGenerationService generation = mock(QuizGenerationService.class);
    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final AiService ai = new AiService(
            mock(AiProviderRepository.class), mock(AiClientFactory.class), mock(AiCredentialService.class));
    private QuestionAgentService service;

    @BeforeEach
    void setUp() {
        when(generation.catalogContext(STATION, 5))
                .thenReturn(new AiCatalogContext("Atemschutz", "Grundlehrgang", new DifficultyRange(2, 8), "de"));
        when(generation.existingTitles(5)).thenReturn(List.of("Alte Frage"));
        when(catalogs.findCategories(STATION)).thenReturn(List.of(new QuizCategory(7, STATION, "Technik", "", 0)));
        service = new QuestionAgentService(runs, generation, catalogs, ai);
    }

    private static QuestionAgentRequest request(
            String topic,
            List<String> documents,
            Integer count,
            Integer min,
            Integer max,
            List<QuizQuestionType> types) {
        return new QuestionAgentRequest(
                5,
                7,
                topic,
                documents,
                count,
                min,
                max,
                types,
                "Zielgruppe Jugendfeuerwehr",
                false,
                AiVendor.CLAUDE,
                null);
    }

    private AgentStart started() {
        var captor = ArgumentCaptor.forClass(AgentStart.class);
        verify(runs).start(eq(SESSION), captor.capture());
        return captor.getValue();
    }

    private void refused(Refusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
        verifyNoInteractions(runs);
    }

    @Test
    void aRunStartsWithTheBriefTheInstructionsAndTheRequest() {
        service.start(
                SESSION, request("Atemschutz", List.of("wiki:12"), 4, null, null, List.of(QuizQuestionType.ORDERING)));

        var start = started();
        assertEquals(AgentToolset.QUESTIONS, start.toolset());
        assertEquals(AgentToolset.QUESTIONS.tools(), start.task().tools());
        assertEquals("de", start.locale());
        assertEquals(AiVendor.CLAUDE, start.vendor());
        var brief = (QuestionBrief) start.kept().getFirst();
        assertEquals(4, brief.count());
        assertEquals(2, brief.difficultyMin());
        assertEquals(8, brief.difficultyMax());
        assertEquals(List.of(QuizQuestionType.ORDERING), brief.types());
        assertEquals(List.of("Alte Frage"), brief.existingTitles());
        assertEquals(7, brief.categoryId());
        String system = start.task().systemPrompt();
        assertTrue(system.contains("genau 4 Fragen"));
        assertTrue(system.contains("Erlaubt sind nur diese Typen: ORDERING."));
        assertTrue(system.contains("Schreibe keine Frage ohne passende Stelle im Wiki"));
        assertFalse(system.contains("{"));
        String user = start.task().userMessage();
        assertTrue(user.contains("Schreibe 4 Fragen für den Katalog „Atemschutz“."));
        assertTrue(user.contains("Thema: Atemschutz"));
        assertTrue(user.contains("- wiki:12"));
        assertTrue(user.contains("Zielgruppe Jugendfeuerwehr"));
        assertEquals("Atemschutz", start.input().path("topic").asString());
    }

    @Test
    void theDefaultsAreTenQuestionsOfEveryTypeAnAiWrites() {
        service.start(
                SESSION,
                new QuestionAgentRequest(
                        5, null, "Leitern", null, null, null, null, null, null, true, AiVendor.OPENAI, "gpt"));

        var brief = (QuestionBrief) started().kept().getFirst();
        assertEquals(10, brief.count());
        assertTrue(brief.types().stream().allMatch(QuizQuestionType::writtenByAi));
        assertFalse(brief.types().contains(QuizQuestionType.IMAGE_LABEL));
        assertTrue(brief.generalKnowledge());
        assertTrue(started().task().systemPrompt().contains("Allgemeinwissen"));
    }

    @Test
    void aRequestOutsideTheLimitsIsRefused() {
        refused(
                AgentRefusal.AGENT_NEEDS_A_TOPIC_OR_DOCUMENTS,
                () -> service.start(SESSION, request(" ", List.of(), 3, null, null, null)));
        refused(
                AgentRefusal.AGENT_DOCUMENT_NOT_KNOWN,
                () -> service.start(SESSION, request("x", List.of("12"), 3, null, null, null)));
        refused(
                AgentRefusal.AGENT_QUESTION_COUNT_OUT_OF_RANGE,
                () -> service.start(SESSION, request("x", List.of(), 31, null, null, null)));
        refused(
                AgentRefusal.AGENT_QUESTION_COUNT_OUT_OF_RANGE,
                () -> service.start(SESSION, request("x", List.of(), 0, null, null, null)));
        refused(
                AgentRefusal.AGENT_DIFFICULTY_OUT_OF_RANGE,
                () -> service.start(SESSION, request("x", List.of(), 3, 7, 4, null)));
        refused(
                AgentRefusal.AGENT_DIFFICULTY_OUT_OF_RANGE,
                () -> service.start(SESSION, request("x", List.of(), 3, 0, 4, null)));
        refused(
                AgentRefusal.AGENT_TYPE_NOT_WRITTEN,
                () -> service.start(
                        SESSION, request("x", List.of(), 3, null, null, List.of(QuizQuestionType.IMAGE_MATCH))));
        refused(
                AgentRefusal.AGENT_REQUEST_TOO_LONG,
                () -> service.start(SESSION, request("x".repeat(501), List.of(), 3, null, null, null)));
        refused(
                AgentRefusal.AGENT_REQUEST_TOO_LONG,
                () -> service.start(SESSION, request("x", Collections.nCopies(21, "wiki:1"), 3, null, null, null)));
        refused(
                AgentRefusal.AGENT_TYPE_NOT_WRITTEN,
                () -> service.start(
                        SESSION,
                        request("x", List.of(), 3, null, null, Arrays.asList(QuizQuestionType.ORDERING, null))));
        refused(
                AgentRefusal.AGENT_NEEDS_A_VENDOR,
                () -> service.start(
                        SESSION,
                        new QuestionAgentRequest(5, null, "x", null, null, null, null, null, null, false, null, null)));
    }

    @Test
    void aCategoryOrCatalogOfAnotherStationIsRefused() {
        refused(
                AgentRefusal.AGENT_CATEGORY_NOT_HERE,
                () -> service.start(
                        SESSION,
                        new QuestionAgentRequest(
                                5, 99, "x", null, null, null, null, null, null, false, AiVendor.CLAUDE, null)));
        when(generation.catalogContext(STATION, 6)).thenThrow(QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE.raise());
        refused(
                QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE,
                () -> service.start(
                        SESSION,
                        new QuestionAgentRequest(
                                6, null, "x", null, null, null, null, null, null, false, AiVendor.CLAUDE, null)));
        verify(generation, never()).existingTitles(any());
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.QuestionAgentRequest;
import dev.chojo.ember.feature.agent.entity.QuestionBrief;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.agent.runtime.AgentTask;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.AiCatalogContext;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogService;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Starts the question agent: checks what the person asked for, builds the brief the tools hold the run to, and the
 * instructions and request the model starts from.
 *
 * <p>The catalog has to be one of the station's own and the category one of its categories. The person's question
 * types, difficulty range and number of questions are hard limits the propose tool enforces.
 */
@Singleton
public class QuestionAgentService {
    static final int DEFAULT_COUNT = 10;
    static final int MAX_COUNT = 30;
    static final int MAX_DOCUMENTS = 20;
    static final int MAX_TOPIC = 500;
    static final int MAX_NOTE = 1000;

    private final AgentRunService runs;
    private final QuizGenerationService generation;
    private final QuizCatalogService catalogs;
    private final AiService ai;

    @Inject
    public QuestionAgentService(
            AgentRunService runs, QuizGenerationService generation, QuizCatalogService catalogs, AiService ai) {
        this.runs = runs;
        this.generation = generation;
        this.catalogs = catalogs;
        this.ai = ai;
    }

    /**
     * Starts a run that proposes questions for a catalog.
     *
     * @return the run, going
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the request does not fit, the catalog or category is
     *                                                     not the station's, or the run cannot start
     */
    public AgentRun start(StationSession session, QuestionAgentRequest request) {
        AiVendor vendor = request.vendor();
        if (vendor == null) throw AgentRefusal.AGENT_NEEDS_A_VENDOR.raise();
        String topic = Objects.requireNonNullElse(request.topic(), "").strip();
        String note = Objects.requireNonNullElse(request.note(), "").strip();
        var documents = documentsOf(request.documents());
        if (topic.isEmpty() && documents.isEmpty()) throw AgentRefusal.AGENT_NEEDS_A_TOPIC_OR_DOCUMENTS.raise();
        if (topic.length() > MAX_TOPIC || note.length() > MAX_NOTE) throw AgentRefusal.AGENT_REQUEST_TOO_LONG.raise();
        int count = Objects.requireNonNullElse(request.count(), DEFAULT_COUNT);
        if (count < 1 || count > MAX_COUNT) throw AgentRefusal.AGENT_QUESTION_COUNT_OUT_OF_RANGE.raise();
        var types = typesOf(request.types());

        AiCatalogContext catalog =
                Objects.requireNonNull(generation.catalogContext(session.stationId(), request.catalogId()));
        var range = rangeOf(request, catalog.difficulty());
        var categories = catalogs.findCategories(session.stationId()).stream()
                .map(category -> new QuestionBrief.Category(category.id(), category.name()))
                .toList();
        Integer categoryId = request.categoryId();
        if (categoryId != null && categories.stream().noneMatch(category -> category.id() == categoryId)) {
            throw AgentRefusal.AGENT_CATEGORY_NOT_HERE.raise();
        }
        var brief = new QuestionBrief(
                request.catalogId(),
                catalog.name(),
                catalog.description(),
                categoryId,
                categories,
                count,
                range.min(),
                range.max(),
                types,
                request.generalKnowledge(),
                generation.existingTitles(request.catalogId()),
                catalog.locale());
        var scoped = new AiCatalogContext(
                catalog.name(), catalog.description(), new DifficultyRange(range.min(), range.max()), catalog.locale());
        var task = new AgentTask(
                systemPrompt(brief, scoped), request(brief, topic, documents, note), AgentToolset.QUESTIONS.tools());
        return runs.start(
                session,
                new AgentStart(
                        AgentToolset.QUESTIONS,
                        Json.MAPPER.valueToTree(request),
                        vendor,
                        request.model(),
                        catalog.locale(),
                        task,
                        List.of(brief)));
    }

    private static List<WikiDocumentRef> documentsOf(@Nullable List<String> refs) {
        if (refs == null) return List.of();
        if (refs.size() > MAX_DOCUMENTS) throw AgentRefusal.AGENT_REQUEST_TOO_LONG.raise();
        return refs.stream()
                .map(ref -> WikiDocumentRef.parse(ref).orElseThrow(AgentRefusal.AGENT_DOCUMENT_NOT_KNOWN::raise))
                .distinct()
                .toList();
    }

    private static List<QuizQuestionType> typesOf(@Nullable List<QuizQuestionType> asked) {
        if (asked == null || asked.isEmpty()) {
            return Arrays.stream(QuizQuestionType.values())
                    .filter(QuizQuestionType::writtenByAi)
                    .toList();
        }
        if (asked.stream().anyMatch(type -> type == null || !type.writtenByAi())) {
            throw AgentRefusal.AGENT_TYPE_NOT_WRITTEN.raise();
        }
        return asked.stream().distinct().toList();
    }

    private static Range rangeOf(QuestionAgentRequest request, DifficultyRange catalogs) {
        int min = firstOf(request.difficultyMin(), catalogs.min(), 1);
        int max = firstOf(request.difficultyMax(), catalogs.max(), 10);
        if (min < 1 || max > 10 || min > max) throw AgentRefusal.AGENT_DIFFICULTY_OUT_OF_RANGE.raise();
        return new Range(min, max);
    }

    private static int firstOf(@Nullable Integer asked, @Nullable Integer catalogs, int fallback) {
        if (asked != null) return asked;
        return catalogs != null ? catalogs : fallback;
    }

    private String systemPrompt(QuestionBrief brief, AiCatalogContext scoped) {
        var lines = requestLines(brief.locale());
        String levels = QuizGenerationService.levelsFor(scoped.difficulty(), brief.count()).stream()
                .distinct()
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(", "));
        return ai.promptTemplate("agent_questions", brief.locale())
                .replace("{count}", String.valueOf(brief.count()))
                .replace("{types}", brief.types().stream().map(Enum::name).collect(Collectors.joining(", ")))
                .replace("{difficulty}", ai.difficultyOf(scoped, brief.locale()).strip())
                .replace("{levels}", levels)
                .replace("{general}", lines.getOrDefault(brief.generalKnowledge() ? "general" : "wiki_only", ""));
    }

    private String request(QuestionBrief brief, String topic, List<WikiDocumentRef> documents, String note) {
        var lines = requestLines(brief.locale());
        var text = new StringBuilder(lines.getOrDefault("start", "")
                .replace("{count}", String.valueOf(brief.count()))
                .replace("{catalog}", brief.catalogName()));
        if (!topic.isEmpty())
            text.append("\n").append(lines.getOrDefault("topic", "").replace("{topic}", topic));
        if (!documents.isEmpty()) {
            text.append("\n").append(lines.getOrDefault("documents", ""));
            documents.forEach(document -> text.append("\n- ").append(document.text()));
        }
        if (!note.isEmpty())
            text.append("\n").append(lines.getOrDefault("note", "").replace("{note}", note));
        return text.toString();
    }

    private Map<String, String> requestLines(String locale) {
        return ai.promptTemplate("agent_questions_request", locale)
                .lines()
                .filter(line -> line.contains("="))
                .collect(Collectors.toMap(
                        line -> line.substring(0, line.indexOf('=')).strip(),
                        line -> line.substring(line.indexOf('=') + 1).strip(),
                        (first, second) -> first));
    }

    private record Range(int min, int max) {}
}

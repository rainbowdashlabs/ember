/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Questions and wrong answers written by an AI provider for a station's catalogs.
 *
 * <p>Whole questions are written in the background, one conversation per requested type so the
 * provider keeps the context across turns, and collected by polling a job. Wrong answers for the
 * multiple-choice questions of a catalog are written at once and saved onto the questions.
 * Either way the catalog has to be one of the caller's station: its titles are sent to the
 * provider, and its questions are rewritten.
 */
@Singleton
public class QuizGenerationService {
    private static final Logger log = LoggerFactory.getLogger(QuizGenerationService.class);
    private static final int DEFAULT_TOTAL_OPTIONS = 5;
    private static final int CONNECT_DISTRACTORS = 2;

    private final AiService aiService;
    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final AiJobs<GeneratedQuestionWithMeta> jobs;

    @Inject
    public QuizGenerationService(
            AiService aiService,
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            TaskScheduler scheduler) {
        this.aiService = aiService;
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.jobs = new AiJobs<>(scheduler, "ai-question-generation");
    }

    /**
     * Starts writing the questions asked for and answers the job to collect them from.
     *
     * <p>Titles already in the named catalog, and every title written so far, are handed to the
     * provider so it does not write the same question twice.
     */
    public String startQuestions(int stationId, int accountId, GenerateQuestionsRequest request) {
        if (request.entries() == null || request.entries().isEmpty()) {
            throw QuizRefusal.AI_GENERATION_NEEDS_ENTRIES.raise();
        }
        boolean unwritable = request.entries().stream()
                .anyMatch(entry ->
                        entry.asksForQuestions() && !entry.quizQuestionType().writtenByAi());
        if (unwritable) throw QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN.raise();
        request.entries().stream().filter(GenerateEntry::asksForQuestions).forEach(entry -> {
            entry.completedShape().check(entry.quizQuestionType());
            var difficulty = entry.difficulty();
            if (difficulty != null) difficulty.closed();
        });
        var catalog = catalogContext(stationId, request.catalogId());
        List<String> existingTitles = new ArrayList<>(existingTitles(request.catalogId()));
        Map<Integer, QuizCategory> categories = catalogService.findCategories(stationId).stream()
                .collect(Collectors.toMap(QuizCategory::id, Function.identity()));
        return jobs.start(stationId, answer -> {
            for (var entry : request.entries()) {
                if (!entry.asksForQuestions()) continue;
                var turn = new Turn(stationId, accountId, request, entry, categories.get(entry.categoryId()), catalog);
                writeQuestions(turn, existingTitles, answer);
            }
        });
    }

    /**
     * Hands over what a job has written since the last poll, and forgets the job once it is done.
     * A job is only ever handed to the station that started it.
     */
    public GenerationPollResponse poll(int stationId, String jobId) {
        var collected = jobs.poll(stationId, jobId);
        return new GenerationPollResponse(collected.items(), collected.done());
    }

    /**
     * What the AI is told about the named catalog, or nothing when no catalog is named.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the catalog belongs to another station
     */
    public @Nullable AiCatalogContext catalogContext(int stationId, @Nullable Integer catalogId) {
        if (catalogId == null) return null;
        return catalogService.aiContextOf(QuizAiSupport.ownedCatalog(catalogService, stationId, catalogId));
    }

    /**
     * Tops up every multiple-choice question of a catalog with wrong answers until it offers the
     * requested number of options, and gives every matching question without distractors two entries that pair
     * with nothing, on its distractor side. A question that fails is named in the result and the rest carry on.
     */
    public BatchResult fillDistractors(int stationId, int accountId, int catalogId, BatchGenerateRequest request) {
        var catalog = catalogContext(stationId, catalogId);
        int targetTotal = Objects.requireNonNullElse(request.targetTotalOptions(), DEFAULT_TOTAL_OPTIONS);
        int generated = 0;
        var errors = new ArrayList<String>();
        for (var question : questionService.findQuestions(catalogId)) {
            try {
                if (fillDistractors(stationId, accountId, question, targetTotal, request, catalog)) generated++;
            } catch (Exception e) {
                errors.add(QuizAiSupport.nameOf(question) + ": " + e.getMessage());
            }
        }
        return new BatchResult(generated, errors);
    }

    private boolean fillDistractors(
            int stationId,
            int accountId,
            QuizQuestion question,
            int targetTotal,
            BatchGenerateRequest request,
            @Nullable AiCatalogContext catalog) {
        if (question.config() instanceof QuestionConfig.Connect connect) {
            return fillConnectDistractors(stationId, accountId, question, connect, request, catalog);
        }
        if (!(question.config() instanceof QuestionConfig.MultipleChoice choice)) return false;
        var options = choice.options();
        if (options == null || options.isEmpty() || options.size() >= targetTotal) return false;
        var correctParts = options.stream()
                .filter(QuestionConfig.MultipleChoice.ChoiceOption::correct)
                .map(QuestionConfig.MultipleChoice.ChoiceOption::text)
                .toList();
        if (correctParts.isEmpty()) return false;
        var newAnswers = aiService.generate(
                stationId,
                accountId,
                QuizAiSupport.providerOf(request.provider()),
                request.model(),
                question.title(),
                String.join(", ", correctParts),
                targetTotal - options.size(),
                catalog);
        var updatedOptions = new ArrayList<>(options);
        newAnswers.forEach(answer -> updatedOptions.add(new QuestionConfig.MultipleChoice.ChoiceOption(answer, false)));
        String config = Json.CONFIG_MAPPER.writeValueAsString(choice.withOptions(updatedOptions));
        questionService.updateQuestion(
                question.id(),
                question.categoryId(),
                question.title(),
                question.description(),
                question.imageUrl(),
                question.points(),
                question.autoPoints(),
                config,
                question.position());
        questionService.markRewrittenByAi(question.id());
        return true;
    }

    private boolean fillConnectDistractors(
            int stationId,
            int accountId,
            QuizQuestion question,
            QuestionConfig.Connect connect,
            BatchGenerateRequest request,
            @Nullable AiCatalogContext catalog) {
        if (!connect.distractors().isEmpty() || connect.gradableItemCount() == 0) return false;
        var suggested = aiService.connectDistractors(
                stationId,
                accountId,
                QuizAiSupport.providerOf(request.provider()),
                request.model(),
                question.title(),
                connect,
                CONNECT_DISTRACTORS,
                catalog);
        if (suggested.isEmpty()) return false;
        var config = connect.withDistractors(suggested);
        questionService.updateQuestion(
                question.id(),
                question.categoryId(),
                question.title(),
                question.description(),
                question.imageUrl(),
                question.points(),
                question.autoPoints(),
                Json.CONFIG_MAPPER.writeValueAsString(config),
                question.position());
        questionService.markRewrittenByAi(question.id());
        return true;
    }

    private void writeQuestions(Turn turn, List<String> existingTitles, Consumer<GeneratedQuestionWithMeta> answer) {
        var entry = turn.entry();
        var category = turn.category();
        int count = Objects.requireNonNullElse(entry.count(), 0);
        var levels = levelsFor(rangeOf(entry, turn.catalog()), count);
        int position = 0;
        Integer asked = levels.isEmpty() ? null : levels.getFirst();
        var chat = aiService.createQuestionSession(
                turn.stationId(),
                turn.accountId(),
                QuizAiSupport.providerOf(turn.request().provider()),
                turn.request().model(),
                entry.quizQuestionType(),
                entry.completedShape(),
                turn.request().userPrompt(),
                turn.request().locale(),
                turn.catalog(),
                category == null ? null : category.name(),
                category == null ? null : category.description(),
                existingTitles,
                levelRequest(asked, turn));
        var shape = entry.completedShape();
        for (int i = 0; i < count; i++) {
            try {
                Integer next = position + 1 < levels.size() ? levels.get(position + 1) : null;
                var written = aiService.generateNextQuestion(chat, entry.quizQuestionType(), levelRequest(next, turn));
                for (var question : written) {
                    if (!shape.fits(entry.quizQuestionType().parseConfig(question.config()))) {
                        log.info("AI wrote a {} question that misses the chosen parts", entry.quizQuestionType());
                        continue;
                    }
                    answer.accept(new GeneratedQuestionWithMeta(
                            question.title(), question.config(), entry.quizQuestionType(), entry.categoryId(), asked));
                    existingTitles.add(QuizGapText.nameOf(question.title(), question.config()));
                }
                if (!written.isEmpty() && next != null) {
                    position++;
                    asked = next;
                }
            } catch (Exception e) {
                log.warn("AI generation failed for question {}/{}: {}", i + 1, entry.count(), e.getMessage());
            }
        }
    }

    /**
     * The range an entry's questions are written in: the entry's own when it narrows it, the catalog's otherwise,
     * none when neither sets one.
     */
    static DifficultyRange rangeOf(GenerateEntry entry, @Nullable AiCatalogContext catalog) {
        var own = entry.difficulty();
        if (own != null && !own.open()) return own.closed();
        return catalog == null ? DifficultyRange.ANY : catalog.difficulty();
    }

    /**
     * The level of each question of an entry, spread evenly over the range from the easiest to the hardest: the first
     * question takes the easiest level and the last the hardest, the ones between spread over the levels between. One
     * question takes the middle of the range. None without a range.
     */
    public static List<Integer> levelsFor(DifficultyRange range, int count) {
        Integer min = range.min();
        Integer max = range.max();
        if (min == null || max == null || count <= 0) return List.of();
        int steps = max - min;
        if (count == 1) return List.of(min + Math.round(steps / 2f));
        var levels = new ArrayList<Integer>();
        for (int i = 0; i < count; i++) {
            levels.add(min + Math.round((float) i * steps / (count - 1)));
        }
        return levels;
    }

    private @Nullable String levelRequest(@Nullable Integer level, Turn turn) {
        if (level == null) return null;
        String request =
                aiService.levelRequest(level, turn.catalog(), turn.request().locale());
        return request.isEmpty() ? null : request;
    }

    /**
     * The titles of the questions a catalog already holds, as an AI is shown them so it writes none twice.
     *
     * @param catalogId the catalog, or none for no titles
     */
    public List<String> existingTitles(@Nullable Integer catalogId) {
        if (catalogId == null) return List.of();
        return questionService.findQuestions(catalogId).stream()
                .map(QuizAiSupport::nameOf)
                .toList();
    }

    private record Turn(
            int stationId,
            int accountId,
            GenerateQuestionsRequest request,
            GenerateEntry entry,
            @Nullable QuizCategory category,
            @Nullable AiCatalogContext catalog) {}

    public record GenerateQuestionsRequest(
            @Nullable AiVendor provider,
            @Nullable String model,
            @Nullable String userPrompt,
            @Nullable String locale,
            @Nullable Integer catalogId,
            List<GenerateEntry> entries) {}

    /**
     * @param shape      the parts the questions are built of; parts left out, or all of them, take the type's defaults
     * @param difficulty the range the questions are spread over, meant to narrow the catalog's; absent or open for the
     *                   catalog's own. It is only held to the scale, not to the catalog's range, since it touches no
     *                   one's questions but the ones the caller asks for
     */
    public record GenerateEntry(
            QuizQuestionType quizQuestionType,
            @Nullable Integer count,
            @Nullable Integer categoryId,
            @Nullable GenerationShape shape,
            @Nullable DifficultyRange difficulty) {

        public GenerateEntry(QuizQuestionType quizQuestionType, @Nullable Integer count, @Nullable Integer categoryId) {
            this(quizQuestionType, count, categoryId, null, null);
        }

        public GenerateEntry(
                QuizQuestionType quizQuestionType,
                @Nullable Integer count,
                @Nullable Integer categoryId,
                @Nullable GenerationShape shape) {
            this(quizQuestionType, count, categoryId, shape, null);
        }

        boolean asksForQuestions() {
            return quizQuestionType != null && count != null && count >= 1;
        }

        /** The parts the questions are built of, every part left out taken from the type's defaults. */
        GenerationShape completedShape() {
            return Objects.requireNonNullElse(shape, GenerationShape.none()).completedFor(quizQuestionType);
        }
    }

    public record BatchGenerateRequest(
            @Nullable AiVendor provider,
            @Nullable String model,
            @Nullable Integer targetTotalOptions) {}

    /**
     * @param difficulty the level the question was written at, none when neither the catalog nor the entry set a
     *                   range
     */
    public record GeneratedQuestionWithMeta(
            String title,
            String config,
            QuizQuestionType quizQuestionType,
            @Nullable Integer categoryId,
            @Nullable Integer difficulty) {}

    public record GenerationPollResponse(List<GeneratedQuestionWithMeta> questions, boolean done) {}

    public record BatchResult(int generatedCount, List<String> errors) {}

    /**
     * A question-writing job and what it has written so far.
     *
     * <p>A job id is unguessable, but it is still a name in a map shared by the whole instance, and
     * polling both reads the questions and clears the job, so whoever polls has to be from the
     * station that asked for them.
     */
}

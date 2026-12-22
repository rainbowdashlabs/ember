/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.ModuleFree;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.StationAiProvider;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.feature.quiz.service.AiService.ModelInfo;
import dev.chojo.ember.feature.quiz.service.QuizCheckService;
import dev.chojo.ember.feature.quiz.service.QuizCheckService.QuestionCheckBatchRequest;
import dev.chojo.ember.feature.quiz.service.QuizCheckService.QuestionCheckPollResponse;
import dev.chojo.ember.feature.quiz.service.QuizCheckService.QuestionCheckRequest;
import dev.chojo.ember.feature.quiz.service.QuizCheckService.QuestionCheckResult;
import dev.chojo.ember.feature.quiz.service.QuizConversionService;
import dev.chojo.ember.feature.quiz.service.QuizConversionService.BatchConvertRequest;
import dev.chojo.ember.feature.quiz.service.QuizConversionService.ConvertQuestionRequest;
import dev.chojo.ember.feature.quiz.service.QuizConversionService.ConvertedQuestion;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService.ExplainBatchRequest;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService.ExplainQuestionRequest;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService.ExplanationDraft;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService.ExplanationPollResponse;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.BatchGenerateRequest;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.BatchResult;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.GenerateQuestionsRequest;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.GenerationPollResponse;
import dev.chojo.ember.feature.quiz.service.QuizRatingService;
import dev.chojo.ember.feature.quiz.service.QuizRatingService.QuestionRating;
import dev.chojo.ember.feature.quiz.service.QuizRatingService.RateBatchRequest;
import dev.chojo.ember.feature.quiz.service.QuizRatingService.RateQuestionRequest;
import dev.chojo.ember.feature.quiz.service.QuizRatingService.RatingPollResponse;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService.RegenerateBatchRequest;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService.RegenerateQuestionRequest;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService.RegeneratedQuestion;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService.RegenerationPollResponse;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import io.javalin.security.RouteRole;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;

@SuppressWarnings("DefaultAnnotationParam")
@Singleton
public class AiRoutes implements Routes {
    private static final Logger log = LoggerFactory.getLogger(AiRoutes.class);
    /**
     * Whoever may use AI at the station, and so read which provider the station falls back on and list a provider's
     * models: the station's AI settings, catalog editors and the agent's users.
     */
    /** Why the station's AI settings stay reachable with the quiz off: the wiki writer uses the same key. */
    private static final String STATION_AI =
            "The station's AI key, model and prompt serve the wiki writer as well as the"
                    + " quiz, so they stay while either the quiz or the wiki runs";

    private static final RouteRole[] AI_USERS = {
        StationPermission.STATION_AI,
        StationPermission.TEST_CATALOG_EDIT,
        StationPermission.AI_AGENT_QUESTIONS,
        StationPermission.AI_AGENT_WIKI
    };

    private final AiService aiService;
    private final QuizGenerationService generationService;
    private final QuizConversionService conversionService;
    private final QuizRegenerationService regenerationService;
    private final QuizCheckService checkService;
    private final QuizRatingService ratingService;
    private final QuizExplanationService explanationService;

    @Inject
    public AiRoutes(
            AiService aiService,
            QuizGenerationService generationService,
            QuizConversionService conversionService,
            QuizRegenerationService regenerationService,
            QuizCheckService checkService,
            QuizRatingService ratingService,
            QuizExplanationService explanationService) {
        this.aiService = aiService;
        this.generationService = generationService;
        this.conversionService = conversionService;
        this.regenerationService = regenerationService;
        this.checkService = checkService;
        this.ratingService = ratingService;
        this.explanationService = explanationService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/ai/settings", this::getSettings, AI_USERS);
        routes.put(prefix + "/ai/settings/prompt", this::savePrompt, StationPermission.STATION_AI);
        routes.put(prefix + "/ai/providers/{provider}", this::saveProvider, StationPermission.STATION_AI);
        routes.delete(prefix + "/ai/providers/{provider}", this::deleteProvider, StationPermission.STATION_AI);
        routes.post(prefix + "/ai/providers/{provider}/models", this::fetchModels, AI_USERS);
        routes.post(prefix + "/ai/generate", this::generate, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/connect-distractors", this::connectDistractors, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/generate-questions", this::generateQuestions, StationPermission.TEST_CATALOG_EDIT);
        routes.get(
                prefix + "/ai/generate-questions/{jobId}", this::pollGeneration, StationPermission.TEST_CATALOG_EDIT);
        routes.post(
                prefix + "/ai/batch-generate/{catalogId}", this::batchGenerate, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/convert", this::convertQuestion, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/batch-convert/{catalogId}", this::batchConvert, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/regenerate", this::regenerateQuestion, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/regenerate-batch", this::startRegeneration, StationPermission.TEST_CATALOG_EDIT);
        routes.get(
                prefix + "/ai/regenerate-batch/{jobId}", this::pollRegeneration, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/check", this::checkQuestion, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/check-batch", this::startCheck, StationPermission.TEST_CATALOG_EDIT);
        routes.get(prefix + "/ai/check-batch/{jobId}", this::pollCheck, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/explain", this::explainQuestion, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/explain-batch", this::startExplaining, StationPermission.TEST_CATALOG_EDIT);
        routes.get(prefix + "/ai/explain-batch/{jobId}", this::pollExplaining, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/rate", this::rateQuestion, StationPermission.TEST_CATALOG_EDIT);
        routes.post(prefix + "/ai/rate-batch", this::startRating, StationPermission.TEST_CATALOG_EDIT);
        routes.get(prefix + "/ai/rate-batch/{jobId}", this::pollRating, StationPermission.TEST_CATALOG_EDIT);
    }

    @OpenApi(
            path = "/api/v1/ai/settings",
            methods = HttpMethod.GET,
            summary = "Get AI settings including providers and prompt",
            tags = {"Quiz AI"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AiSettingsResponse.class)))
    @ModuleFree(STATION_AI)
    private void getSettings(Context ctx) {
        var session = StationSession.from(ctx);
        var providers = aiService.getProviders(session.stationId()).stream()
                .map(StationAiProvider::withoutKey)
                .toList();
        var prompt = aiService.getPrompt(session.stationId());
        ctx.json(new AiSettingsResponse(providers, prompt, aiService.getDefaultPrompt()));
    }

    @OpenApi(
            path = "/api/v1/ai/settings/prompt",
            methods = HttpMethod.PUT,
            summary = "Save the AI generation prompt",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AiPromptRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AiSuccessResponse.class)))
    @ModuleFree(STATION_AI)
    private void savePrompt(Context ctx) {
        var session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(AiPromptRequest.class);
        aiService.setPrompt(session.stationId(), Objects.requireNonNullElse(req.prompt(), ""));
        ctx.json(new AiSuccessResponse(true));
    }

    @OpenApi(
            path = "/api/v1/ai/providers/{provider}",
            methods = HttpMethod.PUT,
            summary = "Save an AI provider configuration",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "provider", type = AiVendor.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AiProviderRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AiSuccessResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @ModuleFree(STATION_AI)
    private void saveProvider(Context ctx) {
        var session = StationSession.from(ctx);
        AiVendor provider = vendorOf(ctx);
        var req = ctx.bodyAsClass(AiProviderRequest.class);
        if (req.apiKey() == null || req.apiKey().isBlank()) {
            throw QuizRefusal.AI_PROVIDER_NEEDS_A_KEY.raise();
        }
        aiService.saveProvider(session.stationId(), provider, req.apiKey(), req.model());
        ctx.json(new AiSuccessResponse(true));
    }

    @OpenApi(
            path = "/api/v1/ai/providers/{provider}",
            methods = HttpMethod.DELETE,
            summary = "Delete an AI provider configuration",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "provider", type = AiVendor.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    @ModuleFree(STATION_AI)
    private void deleteProvider(Context ctx) {
        var session = StationSession.from(ctx);
        AiVendor provider = vendorOf(ctx);
        aiService.deleteProvider(session.stationId(), provider);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/ai/providers/{provider}/models",
            methods = HttpMethod.POST,
            summary = "Fetch available models for an AI provider",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "provider", type = AiVendor.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TransientKeyRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ModelInfo[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @ModuleFree(STATION_AI)
    private void fetchModels(Context ctx) {
        var session = StationSession.from(ctx);
        AiVendor provider = vendorOf(ctx);
        var req = ctx.bodyAsClass(TransientKeyRequest.class);
        try {
            var models = aiService.fetchModels(session.stationId(), session.accountId(), provider, req.apiKey());
            ctx.json(models);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid argument fetching AI models for provider {}", provider, e);
            throw QuizRefusal.AI_MODELS_NOT_LISTED_KEY_NOT_GOOD.raise();
        } catch (Exception e) {
            log.warn("Failed to fetch AI models for provider {}", provider, e);
            throw QuizRefusal.AI_MODELS_NOT_LISTED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/ai/generate",
            methods = HttpMethod.POST,
            summary = "Generate distractor answers for a question",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AiGenerateRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AiGenerateResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void generate(Context ctx) {
        var session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(AiGenerateRequest.class);
        if (req.question() == null || req.question().isBlank()) {
            throw QuizRefusal.AI_GENERATION_NEEDS_A_QUESTION.raise();
        }
        if (req.correctAnswer() == null || req.correctAnswer().isBlank()) {
            throw QuizRefusal.AI_GENERATION_NEEDS_THE_RIGHT_ANSWER.raise();
        }
        var catalog = generationService.catalogContext(session.stationId(), req.catalogId());
        try {
            var results = aiService.generate(
                    session.stationId(),
                    session.accountId(),
                    Objects.requireNonNullElse(req.provider(), AiVendor.OPENAI),
                    req.model(),
                    req.question(),
                    req.correctAnswer(),
                    Objects.requireNonNullElse(req.count(), 3),
                    catalog);
            ctx.json(new AiGenerateResponse(results));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid argument during AI generation", e);
            throw QuizRefusal.AI_GENERATION_REFUSED.raise();
        } catch (Exception e) {
            log.warn("AI generation failed", e);
            throw QuizRefusal.AI_GENERATION_FAILED.raise();
        }
    }

    /**
     * Suggests entries for the distractor side of a matching question as it is being written, so they can be
     * checked before the question is saved.
     */
    @OpenApi(
            path = "/api/v1/ai/connect-distractors",
            methods = HttpMethod.POST,
            summary = "Suggest entries for a matching question that pair with nothing",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ConnectDistractorRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AiGenerateResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void connectDistractors(Context ctx) {
        var session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(ConnectDistractorRequest.class);
        var pairs = Objects.requireNonNullElse(req.pairs(), List.<QuestionConfig.Connect.Pair>of());
        if (pairs.isEmpty()) throw QuizRefusal.AI_GENERATION_NEEDS_THE_RIGHT_ANSWER.raise();
        var connect = new QuestionConfig.Connect(
                pairs, Objects.requireNonNullElse(req.distractors(), List.of()), req.distractorSide(), 0);
        var catalog = generationService.catalogContext(session.stationId(), req.catalogId());
        try {
            ctx.json(new AiGenerateResponse(aiService.connectDistractors(
                    session.stationId(),
                    session.accountId(),
                    Objects.requireNonNullElse(req.provider(), AiVendor.OPENAI),
                    req.model(),
                    Objects.requireNonNullElse(req.title(), ""),
                    connect,
                    Math.clamp(Objects.requireNonNullElse(req.count(), 2), 1, 5),
                    catalog)));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid argument during AI distractor generation", e);
            throw QuizRefusal.AI_GENERATION_REFUSED.raise();
        } catch (Exception e) {
            log.warn("AI distractor generation failed", e);
            throw QuizRefusal.AI_GENERATION_FAILED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/ai/generate-questions",
            methods = HttpMethod.POST,
            summary = "Start async question generation job",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GenerateQuestionsRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = JobIdResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void generateQuestions(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(GenerateQuestionsRequest.class);
        ctx.json(
                new JobIdResponse(generationService.startQuestions(session.stationId(), session.accountId(), request)));
    }

    @OpenApi(
            path = "/api/v1/ai/generate-questions/{jobId}",
            methods = HttpMethod.GET,
            summary = "Poll for question generation results",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "jobId", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = GenerationPollResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void pollGeneration(Context ctx) {
        ctx.json(generationService.poll(StationSession.from(ctx).stationId(), ctx.pathParam("jobId")));
    }

    @OpenApi(
            path = "/api/v1/ai/batch-generate/{catalogId}",
            methods = HttpMethod.POST,
            summary = "Batch generate distractor options for all MC questions in a catalog",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "catalogId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BatchGenerateRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BatchResult.class)))
    private void batchGenerate(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(BatchGenerateRequest.class);
        ctx.json(generationService.fillDistractors(
                session.stationId(), session.accountId(), pathInt(ctx, "catalogId"), request));
    }

    @OpenApi(
            path = "/api/v1/ai/convert",
            methods = HttpMethod.POST,
            summary = "Rewrite one question as another question type, without saving it",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ConvertQuestionRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ConvertedQuestion.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void convertQuestion(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ConvertQuestionRequest.class);
        try {
            ctx.json(conversionService.propose(session.stationId(), session.accountId(), request));
        } catch (IllegalArgumentException e) {
            log.warn("AI conversion was refused", e);
            throw QuizRefusal.AI_GENERATION_REFUSED.raise();
        } catch (IllegalStateException e) {
            log.warn("AI conversion failed", e);
            throw QuizRefusal.AI_GENERATION_FAILED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/ai/batch-convert/{catalogId}",
            methods = HttpMethod.POST,
            summary = "Rewrite the given questions of a catalog as another question type and save them",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "catalogId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BatchConvertRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BatchResult.class)))
    private void batchConvert(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(BatchConvertRequest.class);
        ctx.json(conversionService.convertAll(
                session.stationId(), session.accountId(), pathInt(ctx, "catalogId"), request));
    }

    @OpenApi(
            path = "/api/v1/ai/regenerate",
            methods = HttpMethod.POST,
            summary = "Write one question again as the same type, keeping its meaning, without saving it",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegenerateQuestionRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegeneratedQuestion.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void regenerateQuestion(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(RegenerateQuestionRequest.class);
        try {
            ctx.json(regenerationService.propose(session.stationId(), session.accountId(), request));
        } catch (IllegalArgumentException e) {
            log.warn("AI regeneration was refused", e);
            throw QuizRefusal.AI_GENERATION_REFUSED.raise();
        } catch (IllegalStateException e) {
            log.warn("AI regeneration failed", e);
            throw QuizRefusal.AI_GENERATION_FAILED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/ai/regenerate-batch",
            methods = HttpMethod.POST,
            summary = "Start writing several questions again, each as its own type, without saving them",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegenerateBatchRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = JobIdResponse.class)))
    private void startRegeneration(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(RegenerateBatchRequest.class);
        ctx.json(new JobIdResponse(regenerationService.startBatch(session.stationId(), session.accountId(), request)));
    }

    @OpenApi(
            path = "/api/v1/ai/regenerate-batch/{jobId}",
            methods = HttpMethod.GET,
            summary = "Collect the questions written again since the last poll",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "jobId", type = String.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = RegenerationPollResponse.class)))
    private void pollRegeneration(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(regenerationService.poll(session.stationId(), ctx.pathParam("jobId")));
    }

    @OpenApi(
            path = "/api/v1/ai/check",
            methods = HttpMethod.POST,
            summary = "Check one question for flaws and file each as a note on it",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuestionCheckRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuestionCheckResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void checkQuestion(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(QuestionCheckRequest.class);
        try {
            ctx.json(checkService.check(session, request));
        } catch (IllegalArgumentException e) {
            log.warn("AI check was refused", e);
            throw QuizRefusal.AI_GENERATION_REFUSED.raise();
        } catch (IllegalStateException e) {
            log.warn("AI check failed", e);
            throw QuizRefusal.AI_GENERATION_FAILED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/ai/check-batch",
            methods = HttpMethod.POST,
            summary = "Start checking several questions for flaws",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuestionCheckBatchRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = JobIdResponse.class)))
    private void startCheck(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(QuestionCheckBatchRequest.class);
        ctx.json(new JobIdResponse(checkService.startBatch(session, request)));
    }

    @OpenApi(
            path = "/api/v1/ai/check-batch/{jobId}",
            methods = HttpMethod.GET,
            summary = "Collect the questions checked since the last poll",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "jobId", type = String.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuestionCheckPollResponse.class)))
    private void pollCheck(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(checkService.poll(session.stationId(), ctx.pathParam("jobId")));
    }

    @OpenApi(
            path = "/api/v1/ai/rate",
            methods = HttpMethod.POST,
            summary = "Rate how hard one question is and keep the level",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RateQuestionRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuestionRating.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void rateQuestion(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(RateQuestionRequest.class);
        try {
            ctx.json(ratingService.rate(session.stationId(), session.accountId(), request));
        } catch (IllegalArgumentException e) {
            log.warn("AI rating was refused", e);
            throw QuizRefusal.AI_GENERATION_REFUSED.raise();
        } catch (IllegalStateException e) {
            log.warn("AI rating failed", e);
            throw QuizRefusal.AI_GENERATION_FAILED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/ai/rate-batch",
            methods = HttpMethod.POST,
            summary = "Start rating how hard several questions are",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RateBatchRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = JobIdResponse.class)))
    private void startRating(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(RateBatchRequest.class);
        ctx.json(new JobIdResponse(ratingService.startBatch(session.stationId(), session.accountId(), request)));
    }

    @OpenApi(
            path = "/api/v1/ai/rate-batch/{jobId}",
            methods = HttpMethod.GET,
            summary = "Collect the ratings since the last poll",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "jobId", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = RatingPollResponse.class)))
    private void pollRating(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(ratingService.poll(session.stationId(), ctx.pathParam("jobId")));
    }

    @OpenApi(
            path = "/api/v1/ai/explain",
            methods = HttpMethod.POST,
            summary = "Draft why the answer of one question is right, without saving it",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ExplainQuestionRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ExplanationDraft.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void explainQuestion(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ExplainQuestionRequest.class);
        try {
            ctx.json(explanationService.draft(session.stationId(), session.accountId(), request));
        } catch (IllegalArgumentException e) {
            log.warn("AI explanation was refused", e);
            throw QuizRefusal.AI_GENERATION_REFUSED.raise();
        } catch (IllegalStateException e) {
            log.warn("AI explanation failed", e);
            throw QuizRefusal.AI_GENERATION_FAILED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/ai/explain-batch",
            methods = HttpMethod.POST,
            summary = "Start drafting why the answers of several questions are right",
            tags = {"Quiz AI"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ExplainBatchRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = JobIdResponse.class)))
    private void startExplaining(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ExplainBatchRequest.class);
        ctx.json(new JobIdResponse(explanationService.startBatch(session.stationId(), session.accountId(), request)));
    }

    @OpenApi(
            path = "/api/v1/ai/explain-batch/{jobId}",
            methods = HttpMethod.GET,
            summary = "Collect the explanation drafts since the last poll",
            tags = {"Quiz AI"},
            pathParams = @OpenApiParam(name = "jobId", type = String.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = ExplanationPollResponse.class)))
    private void pollExplaining(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(explanationService.poll(session.stationId(), ctx.pathParam("jobId")));
    }

    /** The provider the address names, refused by name when it is none this instance can call. */
    private static AiVendor vendorOf(Context ctx) {
        return AiVendor.fromName(ctx.pathParam("provider")).orElseThrow(QuizRefusal.AI_KEY_PROVIDER_UNKNOWN::raise);
    }

    public record AiSuccessResponse(boolean success) {}

    public record JobIdResponse(String jobId) {}

    public record AiSettingsResponse(List<StationAiProvider> providers, String prompt, String defaultPrompt) {}

    public record AiPromptRequest(@Nullable String prompt) {}

    public record AiProviderRequest(String apiKey, @Nullable String model) {}

    public record TransientKeyRequest(@Nullable String apiKey) {}

    public record AiGenerateRequest(
            @Nullable AiVendor provider,
            @Nullable String model,
            String question,
            String correctAnswer,
            @Nullable Integer count,
            @Nullable Integer catalogId) {}

    public record AiGenerateResponse(List<String> answers) {}

    /**
     * A matching question as it is being written, for distractor suggestions.
     *
     * @param distractors    the distractors it already has, which the suggestions do not repeat
     * @param distractorSide the side the suggestions are for, right when not set
     * @param count          how many to suggest, two when not set, at most five
     */
    public record ConnectDistractorRequest(
            @Nullable AiVendor provider,
            @Nullable String model,
            @Nullable String title,
            @Nullable List<QuestionConfig.Connect.Pair> pairs,
            @Nullable List<String> distractors,
            QuestionConfig.Connect.@Nullable Side distractorSide,
            @Nullable Integer count,
            @Nullable Integer catalogId) {}
}

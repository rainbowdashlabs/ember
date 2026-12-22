/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.quiz.entity.AiDifficulty;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionRead;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionReport;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizSourceRef;
import dev.chojo.ember.feature.quiz.service.QuizConversionService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionImageService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionMoveService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionMoveService.MoveResult;
import dev.chojo.ember.feature.quiz.service.QuizQuestionPictureService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionReportService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionSanitizer;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizSourceRefService;
import dev.chojo.ember.feature.quiz.service.QuizSourceRefService.QuestionSources;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * Question endpoints: the catalog-scoped question CRUD and the per-question image.
 * Members without catalog access receive the answer-free question projection.
 */
@Singleton
public class QuizQuestionRoutes implements Routes {
    private static final Logger log = LoggerFactory.getLogger(QuizQuestionRoutes.class);
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/webp");

    private final QuizQuestionService questionService;
    private final QuizQuestionSanitizer sanitizer;
    private final QuizQuestionImageService imageService;
    private final QuizQuestionPictureService pictureService;
    private final QuizQuestionReportService reportService;
    private final QuizRouteGuards guards;
    private final QuizConversionService conversionService;
    private final Api apiConfig;
    private final QuizQuestionMoveService moveService;
    private final QuizSourceRefService sources;

    @Inject
    public QuizQuestionRoutes(
            QuizQuestionService questionService,
            QuizQuestionSanitizer sanitizer,
            QuizQuestionImageService imageService,
            QuizQuestionPictureService pictureService,
            QuizQuestionReportService reportService,
            QuizRouteGuards guards,
            QuizConversionService conversionService,
            Api apiConfig,
            QuizQuestionMoveService moveService,
            QuizSourceRefService sources) {
        this.sources = sources;
        this.questionService = questionService;
        this.sanitizer = sanitizer;
        this.imageService = imageService;
        this.pictureService = pictureService;
        this.reportService = reportService;
        this.guards = guards;
        this.conversionService = conversionService;
        this.apiConfig = apiConfig;
        this.moveService = moveService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/quiz/catalogs/{id}/questions",
                this::listQuestions,
                StationPermission.TEST_CATALOG_VIEW,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs/{id}/questions",
                this::createQuestion,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs/{id}/questions/move",
                this::moveQuestions,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs/{id}/questions/copy",
                this::copyQuestions,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs/{id}/questions/verify",
                this::verifyQuestions,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.get(prefix + "/quiz/questions/{id}", this::getQuestion, StationPermission.USER, StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/questions/{id}/sources",
                this::getSources,
                StationPermission.TEST_CATALOG_VIEW,
                StationModule.QUIZ);
        routes.put(
                prefix + "/quiz/questions/{id}",
                this::updateQuestion,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.put(
                prefix + "/quiz/questions/{id}/explanation",
                this::saveExplanation,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/questions/{id}",
                this::deleteQuestion,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);

        routes.get(
                prefix + "/quiz/questions/{id}/image",
                this::getQuestionImage,
                StationPermission.USER,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/questions/{id}/image",
                this::uploadQuestionImage,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/questions/{id}/image",
                this::deleteQuestionImage,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);

        routes.get(
                prefix + "/quiz/questions/{id}/pictures",
                this::listQuestionPictures,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/questions/{id}/pictures",
                this::uploadQuestionPicture,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/pictures/{key}", this::getQuestionPicture, StationPermission.USER, StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/pictures/{key}",
                this::deleteQuestionPicture,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);

        routes.post(
                prefix + "/quiz/questions/{id}/reports",
                this::reportQuestion,
                StationPermission.USER,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/catalogs/{id}/reports",
                this::listCatalogReports,
                StationPermission.TEST_CATALOG_VIEW,
                StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/reports/{id}",
                this::acknowledgeReport,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
    }

    /**
     * Records what a member says is wrong with a question. Open to anyone who may train, because
     * the person who trains against a catalog is the one who notices that an answer has gone stale.
     */
    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/reports",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizReportRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = QuizQuestionReport.class)))
    private void reportQuestion(Context ctx) {
        var question = guards.requireOwnedQuestion(ctx, pathInt(ctx, "id"));
        var session = UserSession.from(ctx);
        var req = ctx.bodyAsClass(QuizReportRequest.class);
        var member = session.member();
        ctx.status(HttpStatus.CREATED)
                .json(reportService.report(question.id(), member != null ? member.id() : null, req.note()));
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/reports",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizQuestionReport[].class)))
    private void listCatalogReports(Context ctx) {
        var catalog = guards.requireOwnedCatalog(ctx, pathInt(ctx, "id"));
        ctx.json(reportService.findByCatalog(catalog.id()));
    }

    /**
     * Acknowledges a note, which deletes it. Whoever maintains the catalog says with this that the
     * question has been dealt with, so what remains on a catalog is only what is still open.
     */
    @OpenApi(
            path = "/api/v1/quiz/reports/{id}",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void acknowledgeReport(Context ctx) {
        int reportId = pathInt(ctx, "id");
        int catalogId =
                reportService.findCatalogOfReport(reportId).orElseThrow(QuizRefusal.QUIZ_QUESTION_NOTE_NOT_HERE::raise);
        guards.requireOwnedCatalog(ctx, catalogId);
        if (!reportService.acknowledge(reportId)) throw QuizRefusal.QUIZ_QUESTION_NOTE_NOT_CLEARED.raise();
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/questions",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizQuestion[].class)))
    private void listQuestions(Context ctx) {
        int catalogId = pathInt(ctx, "id");
        guards.requireOwnedCatalog(ctx, catalogId);
        ctx.json(questionService.findQuestions(catalogId));
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizQuestionRead.class)))
    private void getQuestion(Context ctx) {
        int id = pathInt(ctx, "id");
        var session = UserSession.from(ctx);
        var question = guards.requireOwnedQuestion(ctx, id);
        if (session.permissions().contains(StationPermission.TEST_CATALOG_VIEW)) {
            ctx.json(question);
        } else {
            ctx.json(sanitizer.sanitize(question));
        }
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/sources",
            methods = HttpMethod.GET,
            summary = "The wiki passages a question rests on, as far as the caller may open their documents",
            tags = {"Quiz"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuestionSources.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void getSources(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedQuestion(ctx, id);
        ctx.json(sources.sourcesFor(StationSession.from(ctx), id));
    }

    /**
     * Gives the question the type the edit sets when an AI rewrote it as another type, as the editor saves a
     * reviewed conversion. Any other edit keeps the stored type, so a list that has not caught up cannot turn a
     * question back.
     *
     * @return whether the type changed
     */
    private boolean changeTypeIfAsked(int id, QuizQuestionRequest req) {
        if (!Boolean.TRUE.equals(req.rewrittenByAi()) || req.quizQuestionType() == null) return false;
        var stored =
                questionService.findQuestion(id).orElseThrow(QuizRefusal.QUIZ_QUESTION_NOT_HERE_AFTER_CHANGE::raise);
        if (req.quizQuestionType() == stored.quizQuestionType()) return false;
        conversionService.changeType(
                stored, req.quizQuestionType(), Objects.requireNonNullElse(req.title(), ""), req.configString());
        return true;
    }

    /** Whether a question of this kind is written with a title; a gap question gets its fixed one. */
    private static boolean needsTitle(QuizQuestionType type) {
        return type != QuizQuestionType.FILL_IN_THE_BLANK;
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/questions",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizQuestionRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = QuizQuestion.class)))
    private void createQuestion(Context ctx) {
        int catalogId = pathInt(ctx, "id");
        var catalog = guards.requireOwnedCatalog(ctx, catalogId);
        var req = ctx.bodyAsClass(QuizQuestionRequest.class);
        if (req.quizQuestionType() == null) throw QuizRefusal.QUIZ_QUESTION_NEEDS_A_KIND.raise();
        AiDifficulty.checked(req.difficulty());
        if (needsTitle(req.quizQuestionType())
                && (req.title() == null || req.title().isBlank())) {
            throw QuizRefusal.QUIZ_QUESTION_NEEDS_A_TITLE.raise();
        }
        var command = CreateQuestionCommand.builder(
                        catalogId, req.quizQuestionType(), Objects.requireNonNullElse(req.title(), ""))
                .category(req.categoryId())
                .description(req.description())
                .imageUrl(req.imageUrl())
                .points(req.points())
                .autoPoints(req.autoPoints())
                .configJson(req.configString())
                .position(req.position())
                .source(
                        req.writtenByAi()
                                ? QuizQuestionSource.AI_GENERATED
                                : QuizQuestionSource.forCreation(req.source()))
                .difficulty(req.difficulty())
                .explanation(req.explanation())
                .build();
        ctx.status(HttpStatus.CREATED).json(sources.create(catalog.stationId(), command, req.sources()));
    }

    /**
     * Moves questions of a catalog into another catalog of the station; both must be the station's own, so nothing
     * moves into or out of a partner's catalog.
     */
    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/questions/move",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizQuestionTransferRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MoveResult.class)))
    private void moveQuestions(Context ctx) {
        int sourceId = pathInt(ctx, "id");
        var req = ctx.bodyAsClass(QuizQuestionTransferRequest.class);
        guards.requireOwnedCatalog(ctx, sourceId);
        guards.requireOwnedCatalog(ctx, req.targetCatalogId());
        ctx.json(moveService.move(sourceId, req.targetCatalogId(), req.questionIdsOrNone()));
    }

    /** Copies questions of a catalog into another catalog of the station, pictures included. */
    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/questions/copy",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizQuestionTransferRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizCopyResponse.class)))
    private void copyQuestions(Context ctx) {
        int sourceId = pathInt(ctx, "id");
        var req = ctx.bodyAsClass(QuizQuestionTransferRequest.class);
        guards.requireOwnedCatalog(ctx, sourceId);
        guards.requireOwnedCatalog(ctx, req.targetCatalogId());
        int copied = moveService.copy(
                StationSession.from(ctx).stationId(), sourceId, req.targetCatalogId(), req.questionIdsOrNone());
        ctx.json(new QuizCopyResponse(copied));
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/questions/verify",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizVerifyRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizVerifyResponse.class)))
    private void verifyQuestions(Context ctx) {
        int catalogId = pathInt(ctx, "id");
        guards.requireOwnedCatalog(ctx, catalogId);
        var req = ctx.bodyAsClass(QuizVerifyRequest.class);
        List<Integer> ids = Objects.requireNonNullElse(req.questionIds(), List.of());
        ctx.json(new QuizVerifyResponse(questionService.verifyQuestions(catalogId, ids)));
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/explanation",
            methods = HttpMethod.PUT,
            summary = "Save why the answer of a question is right, leaving the rest of it as it is",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizExplanationRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizQuestion.class)))
    private void saveExplanation(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedQuestion(ctx, id);
        var req = ctx.bodyAsClass(QuizExplanationRequest.class);
        questionService.setExplanation(id, Objects.requireNonNullElse(req.explanation(), ""));
        if (Boolean.TRUE.equals(req.writtenByAi())) questionService.markRewrittenByAi(id);
        questionService.findQuestion(id).ifPresentOrElse(ctx::json, () -> {
            throw QuizRefusal.QUIZ_QUESTION_NOT_HERE_AFTER_CHANGE.raise();
        });
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}",
            methods = HttpMethod.PUT,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizQuestionRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizQuestion.class)))
    private void updateQuestion(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedQuestion(ctx, id);
        var req = ctx.bodyAsClass(QuizQuestionRequest.class);
        AiDifficulty.checked(req.difficulty());
        boolean rewrittenByAi = req.writtenByAi();
        var source = req.source();
        if (source != null && !rewrittenByAi) questionService.requireSourceChange(id, source);
        boolean typeChanged = changeTypeIfAsked(id, req);
        if (!questionService.updateQuestion(
                id,
                req.categoryId(),
                req.title(),
                Objects.requireNonNullElse(req.description(), ""),
                typeChanged ? null : req.imageUrl(),
                Objects.requireNonNullElse(req.points(), 1.0),
                !Boolean.FALSE.equals(req.autoPoints()),
                req.configString(),
                Objects.requireNonNullElse(req.position(), 0))) {
            throw QuizRefusal.QUIZ_QUESTION_NOT_CHANGED.raise();
        }
        questionService.applyEditedSource(id, source, rewrittenByAi);
        reportService.resolve(id, req.resolvesReports());
        Integer difficulty = req.difficulty();
        if (Boolean.TRUE.equals(req.clearDifficulty())) {
            questionService.setDifficulty(id, null);
        } else if (difficulty != null) {
            questionService.setDifficulty(id, difficulty);
        }
        String explanation = req.explanation();
        if (explanation != null) questionService.setExplanation(id, explanation);
        questionService.findQuestion(id).ifPresentOrElse(ctx::json, () -> {
            throw QuizRefusal.QUIZ_QUESTION_NOT_HERE_AFTER_CHANGE.raise();
        });
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteQuestion(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedQuestion(ctx, id);
        if (questionService.deleteQuestion(id)) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw QuizRefusal.QUIZ_QUESTION_NOT_DELETED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/image",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200"))
    private void getQuestionImage(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        guards.requireOwnedQuestion(ctx, id);
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        imageService
                .read(session.stationId(), id, size)
                .ifPresentOrElse(
                        img -> {
                            ctx.contentType(img.contentType());
                            ctx.header("Cache-Control", "public, max-age=3600");
                            ctx.result(img.data());
                        },
                        () -> {
                            throw QuizRefusal.QUIZ_QUESTION_PICTURE_NOT_HERE.raise();
                        });
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/image",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizSuccessResponse.class)))
    private void uploadQuestionImage(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        guards.requireOwnedQuestion(ctx, id);
        byte[] data = readUploadedPicture(ctx);
        try {
            imageService.store(session.stationId(), id, data, apiConfig.maxImageSizeBytes());
            questionService.markContentChanged(id);
            ctx.json(new QuizSuccessResponse(true));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid argument storing question image for question {}", id, e);
            throw QuizRefusal.QUIZ_PICTURE_NOT_SAVED.raise();
        } catch (IOException e) {
            log.error("Failed to process question image for question {}", id, e);
            throw QuizRefusal.QUIZ_PICTURE_NOT_PROCESSED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/image",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteQuestionImage(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        guards.requireOwnedQuestion(ctx, id);
        imageService.delete(session.stationId(), id);
        questionService.markContentChanged(id);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/pictures",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizQuestionPicture[].class)))
    private void listQuestionPictures(Context ctx) {
        var question = guards.requireOwnedQuestion(ctx, pathInt(ctx, "id"));
        ctx.json(pictureService.list(question.id()));
    }

    @OpenApi(
            path = "/api/v1/quiz/questions/{id}/pictures",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = QuizQuestionPicture.class)))
    private void uploadQuestionPicture(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var question = guards.requireOwnedQuestion(ctx, pathInt(ctx, "id"));
        byte[] data = readUploadedPicture(ctx);
        try {
            var picture = pictureService.add(session.stationId(), question.id(), data, apiConfig.maxImageSizeBytes());
            ctx.status(HttpStatus.CREATED).json(picture);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid argument storing a picture for question {}", question.id(), e);
            throw QuizRefusal.QUIZ_EXTRA_PICTURE_NOT_SAVED.raise();
        } catch (IOException e) {
            log.error("Failed to process a picture for question {}", question.id(), e);
            throw QuizRefusal.QUIZ_PICTURE_NOT_PROCESSED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/quiz/pictures/{key}",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200"))
    private void getQuestionPicture(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var picture = guards.requireOwnedPicture(ctx, pathUuid(ctx, "key"));
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        pictureService
                .read(session.stationId(), picture.key(), size)
                .ifPresentOrElse(
                        img -> {
                            ctx.contentType(img.contentType());
                            ctx.header("Cache-Control", "public, max-age=3600");
                            ctx.result(img.data());
                        },
                        () -> {
                            throw QuizRefusal.QUIZ_PICTURE_NOT_HERE.raise();
                        });
    }

    @OpenApi(
            path = "/api/v1/quiz/pictures/{key}",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteQuestionPicture(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var picture = guards.requireOwnedPicture(ctx, pathUuid(ctx, "key"));
        pictureService.delete(session.stationId(), picture);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * Reads the picture of a multipart upload, refusing a request without one or in a format not taken.
     */
    private static byte[] readUploadedPicture(Context ctx) {
        var file = ctx.uploadedFile("image");
        if (file == null) {
            throw QuizRefusal.QUIZ_PICTURE_UPLOAD_WITHOUT_FILE.raise();
        }
        String contentType = file.contentType();
        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType)) {
            throw QuizRefusal.QUIZ_PICTURE_KIND_NOT_TAKEN.raise();
        }
        try (var content = file.content()) {
            return content.readAllBytes();
        } catch (IOException e) {
            log.error("Failed to read an uploaded quiz picture", e);
            throw QuizRefusal.QUIZ_PICTURE_NOT_PROCESSED.raise();
        }
    }

    /**
     * @param source        where the question comes from: on creation a person's or an unchecked AI question, on
     *                      update an AI question checked or unchecked; absent keeps what is stored
     * @param rewrittenByAi set when an AI wrote the answers sent, which makes the question an unchecked AI
     *                      question whatever it was; it can only lower the trust in a question, never raise it
     * @param editedByAi    set when an AI wrote part of what is sent, such as wrong answers or an explanation, without
     *                      changing the type: the question becomes or is created as an unchecked AI question
     * @param resolvesReports the reports of the question the saved version answers, acknowledged with the save;
     *                        reports of other questions named here stay open
     * @param difficulty      how hard the question is, 1 to 10; a save without it keeps the level the question has,
     *                        so a rating made while an editor was open is not undone by it
     * @param clearDifficulty set to take the level away and leave the question unrated
     * @param explanation     why the answer is right, shown once the question is answered; a save without it keeps
     *                        the explanation the question has, an empty one takes it away
     * @param sources         the wiki passages a new question rests on, as the AI agent proposed it; kept only when the
     *                        question is created, a save of an existing question leaves its sources as they are
     */
    public record QuizQuestionRequest(
            QuizQuestionType quizQuestionType,
            @Nullable Integer categoryId,
            String title,
            @Nullable String description,
            @Nullable String imageUrl,
            @Nullable Double points,
            @Nullable Boolean autoPoints,
            @Nullable JsonNode config,
            @Nullable Integer position,
            @Nullable QuizQuestionSource source,
            @Nullable Boolean rewrittenByAi,
            @Nullable Boolean editedByAi,
            @Nullable List<Integer> resolvesReports,
            @Nullable Integer difficulty,
            @Nullable Boolean clearDifficulty,
            @Nullable String explanation,
            @Nullable List<QuizSourceRef> sources) {

        public String configString() {
            return config != null ? config.toString() : "{}";
        }

        /** Whether an AI wrote any of what is sent, by rewriting the question or by filling part of it. */
        public boolean writtenByAi() {
            return Boolean.TRUE.equals(rewrittenByAi) || Boolean.TRUE.equals(editedByAi);
        }
    }

    /**
     * @param questionIds the questions to mark as checked; a person's question and one already checked
     *                    among them stay as they are
     */
    public record QuizVerifyRequest(@Nullable List<Integer> questionIds) {}

    /**
     * @param verified how many questions were marked as checked
     */
    public record QuizVerifyResponse(int verified) {}

    /**
     * @param note what the member says is wrong with the question, in their own words
     */
    public record QuizReportRequest(String note) {}

    /**
     * @param questionIds     the questions of the catalog in the address to move or copy
     * @param targetCatalogId the station's catalog they go to
     */
    public record QuizQuestionTransferRequest(@Nullable List<Integer> questionIds, int targetCatalogId) {
        public List<Integer> questionIdsOrNone() {
            return questionIds == null ? List.of() : List.copyOf(questionIds);
        }
    }

    /** @param copied how many questions were copied */
    public record QuizCopyResponse(int copied) {}

    /**
     * @param explanation why the answer is right; empty or absent takes the explanation away
     * @param writtenByAi set when an AI wrote the explanation, which makes the question an unchecked AI question
     */
    public record QuizExplanationRequest(
            @Nullable String explanation, @Nullable Boolean writtenByAi) {}
}

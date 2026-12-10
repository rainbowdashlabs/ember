/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.FileResponse;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationFree;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.share.ShareAudience;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.CatalogProgress;
import dev.chojo.ember.feature.quiz.entity.CatalogTransfer;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizCatalogTemplate;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.service.QuizCatalogArchiveService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogArchiveService.StagedCatalog;
import dev.chojo.ember.feature.quiz.service.QuizCatalogService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogTransferService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogTransferService.CatalogTransferProblem;
import dev.chojo.ember.feature.quiz.service.QuizFederationService;
import dev.chojo.ember.feature.quiz.service.QuizFederationService.SharedQuizCatalog;
import dev.chojo.ember.feature.quiz.service.QuizImportService;
import dev.chojo.ember.feature.quiz.service.QuizImportService.CsvDraft;
import dev.chojo.ember.feature.quiz.service.QuizImportService.CsvMappings;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.QuestionStatistics;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService.TrainingAnswerRequest;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService.TrainingFilter;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService.TrainingMode;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService.TrainingVerdict;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.util.SafeContentDisposition;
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
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * Local catalog-scoped quiz endpoints: catalogs and their station-wide categories, the training
 * view, the export, the two ways a file is imported, the reading of a sheet into a draft, and the
 * example files that document both formats.
 */
@Singleton
public class QuizCatalogRoutes implements Routes {

    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final QuizFederationService federationService;
    private final QuizImportService importService;
    private final QuizCatalogTransferService transferService;
    private final QuizCatalogArchiveService archiveService;
    private final QuizRouteGuards guards;
    private final QuizTrainingService trainingService;
    private final QuizStatisticsService statisticsService;

    @Inject
    public QuizCatalogRoutes(
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            QuizFederationService federationService,
            QuizImportService importService,
            QuizCatalogTransferService transferService,
            QuizCatalogArchiveService archiveService,
            QuizRouteGuards guards,
            QuizTrainingService trainingService,
            QuizStatisticsService statisticsService) {
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.federationService = federationService;
        this.importService = importService;
        this.transferService = transferService;
        this.archiveService = archiveService;
        this.guards = guards;
        this.trainingService = trainingService;
        this.statisticsService = statisticsService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/quiz/catalogs",
                this::listCatalogs,
                StationPermission.TEST_CATALOG_VIEW,
                StationPermission.TEST_RESULT_READ,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs",
                this::createCatalog,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/catalogs/sharing",
                this::listSharing,
                StationPermission.TEST_CATALOG_SHARE,
                StationModule.QUIZ);
        routes.put(
                prefix + "/quiz/catalogs/{id}/sharing",
                this::setSharing,
                StationPermission.TEST_CATALOG_SHARE,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/catalogs/{id}",
                this::getCatalog,
                StationPermission.TEST_CATALOG_VIEW,
                StationPermission.TEST_RESULT_READ,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/catalogs/{id}/statistics",
                this::catalogStatistics,
                StationPermission.TEST_CATALOG_VIEW,
                StationModule.QUIZ);
        routes.put(
                prefix + "/quiz/catalogs/{id}",
                this::updateCatalog,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/catalogs/{id}",
                this::deleteCatalog,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);

        routes.get(
                prefix + "/quiz/categories",
                this::listCategories,
                StationPermission.TEST_CATALOG_VIEW,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/categories",
                this::createCategory,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.put(
                prefix + "/quiz/categories/{id}",
                this::updateCategory,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.delete(
                prefix + "/quiz/categories/{id}",
                this::deleteCategory,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);

        routes.get(
                prefix + "/quiz/training/catalogs",
                this::listTrainingCatalogs,
                StationPermission.USER,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/training/catalogs/{id}/questions",
                this::getTrainingQuestions,
                StationPermission.USER,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/training/questions/{id}/answer",
                this::answerInTraining,
                StationPermission.USER,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/training/progress",
                this::getTrainingProgress,
                StationPermission.USER,
                StationModule.QUIZ);

        routes.get(
                prefix + "/quiz/catalogs/{id}/export",
                this::exportCatalog,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs/import/stage",
                this::stageImport,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/catalogs/import/stage/{stagingId}/picture",
                this::stagedPicture,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs/import",
                this::importCatalog,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs/{id}/import",
                this::appendToCatalog,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.post(
                prefix + "/quiz/catalogs/csv-draft",
                this::draftFromCsv,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
        routes.get(
                prefix + "/quiz/catalogs/template/{format}",
                this::downloadTemplate,
                StationPermission.TEST_CATALOG_EDIT,
                StationModule.QUIZ);
    }

    /**
     * Lists the station's own catalogs plus the ones federated partners share. Reachable
     * with either catalog-view or result-read permission: the test detail page resolves
     * catalog names by id, and a reviewer evaluating attempts holds only the latter.
     */
    @OpenApi(
            path = "/api/v1/quiz/catalogs",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CatalogListResponse.class)))
    private void listCatalogs(Context ctx) {
        var session = StationSession.from(ctx);
        var catalogs = catalogService.findCatalogs(session.stationId());
        ctx.json(new CatalogListResponse(catalogs, federationService.browseSharedCatalogs(session.stationId())));
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/statistics",
            methods = HttpMethod.GET,
            summary = "How the questions of a catalog fare in tests and training since their content last changed",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuestionStatistics[].class)))
    private void catalogStatistics(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedCatalog(ctx, id);
        ctx.json(statisticsService.catalogStatistics(id));
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/sharing",
            methods = HttpMethod.GET,
            summary = "List which of the station's catalogs its partners may see",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CatalogSharing.class)))
    private void listSharing(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        ctx.json(new CatalogSharing(
                federationService.findSharedCatalogIds(stationId), federationService.findSharingAudiences(stationId)));
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/sharing",
            methods = HttpMethod.PUT,
            summary = "Share a catalog with every partner or with partners and federation groups, or stop sharing it",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CatalogSharingRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void setSharing(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedCatalog(ctx, id);
        var req = ctx.bodyAsClass(CatalogSharingRequest.class);
        federationService.setShared(
                StationSession.from(ctx).stationId(), id, req.shared(), req.scope(), req.partnerIds(), req.groupUids());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * Which of the station's catalogs its federation partners may see.
     *
     * @param catalogIds the shared catalogs, each once
     * @param audiences  who each shared catalog reaches
     */
    public record CatalogSharing(List<Integer> catalogIds, List<ShareAudience> audiences) {}

    /**
     * Whether and with whom a catalog is to be shared.
     *
     * @param shared     whether partners may see it
     * @param scope      every partner, or the partners and groups given; absent to keep whom a shared one
     *                   reaches, or every partner for a new share
     * @param partnerIds the partners named
     * @param groupUids  the federation groups named, each one the station is a member of
     */
    public record CatalogSharingRequest(
            boolean shared,
            @Nullable ShareScope scope,
            @Nullable List<Integer> partnerIds,
            @Nullable List<UUID> groupUids) {}

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizCatalogDetail.class)))
    private void getCatalog(Context ctx) {
        int id = pathInt(ctx, "id");
        var catalog = guards.requireOwnedCatalog(ctx, id);
        var questions = questionService.findQuestions(id);
        var categories = catalogService.findCategories(catalog.stationId());
        var typeCounts = new LinkedHashMap<String, Integer>();
        for (var q : questions) {
            typeCounts.merge(q.quizQuestionType().name(), 1, Integer::sum);
        }
        var categoryCounts = categoryCounts(questions);
        ctx.json(new QuizCatalogDetail(
                catalog.id(),
                catalog.stationId(),
                catalog.name(),
                catalog.description(),
                catalog.trainingEnabled(),
                catalog.publicRender(),
                catalog.metadata(),
                catalog.aiDifficulty(),
                questions.size(),
                typeCounts,
                categoryCounts,
                questionLevels(questions),
                categories,
                catalog.createdAt(),
                catalog.updatedAt()));
    }

    /** How many of the questions share each pair of category and difficulty. */
    static List<QuestionLevelCount> questionLevels(List<QuizQuestion> questions) {
        var counts = new LinkedHashMap<QuestionLevelCount, Integer>();
        for (var question : questions) {
            counts.merge(new QuestionLevelCount(question.categoryId(), question.difficulty(), 0), 1, Integer::sum);
        }
        return counts.entrySet().stream()
                .map(entry -> new QuestionLevelCount(
                        entry.getKey().categoryId(), entry.getKey().difficulty(), entry.getValue()))
                .toList();
    }

    /**
     * How many of the questions fall in each category, by category id; questions without a category are not
     * counted.
     */
    static Map<String, Integer> categoryCounts(List<QuizQuestion> questions) {
        var counts = new LinkedHashMap<String, Integer>();
        for (var question : questions) {
            if (question.categoryId() != null) counts.merge(String.valueOf(question.categoryId()), 1, Integer::sum);
        }
        return counts;
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizCatalogRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = QuizCatalog.class)))
    private void createCatalog(Context ctx) {
        var session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(QuizCatalogRequest.class);
        if (req.name() == null || req.name().isBlank()) throw QuizRefusal.QUIZ_CATALOG_NEEDS_A_NAME.raise();
        var catalog = catalogService.createCatalog(
                session.stationId(),
                req.name(),
                Objects.requireNonNullElse(req.description(), ""),
                Boolean.TRUE.equals(req.trainingEnabled()),
                CatalogMetadata.orNone(req.metadata()),
                req.aiDifficulty());
        if (Boolean.TRUE.equals(req.publicRender())) {
            catalogService.setPublicRender(catalog.id(), true);
            catalog = catalogService.findCatalog(catalog.id()).orElse(catalog);
        }
        ctx.status(HttpStatus.CREATED).json(catalog);
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}",
            methods = HttpMethod.PUT,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizCatalogRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizCatalog.class)))
    private void updateCatalog(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedCatalog(ctx, id);
        var req = ctx.bodyAsClass(QuizCatalogRequest.class);
        if (!catalogService.updateCatalog(
                id,
                req.name(),
                Objects.requireNonNullElse(req.description(), ""),
                Boolean.TRUE.equals(req.trainingEnabled()),
                CatalogMetadata.orNone(req.metadata()),
                req.aiDifficulty())) {
            throw QuizRefusal.QUIZ_CATALOG_NOT_CHANGED.raise();
        }
        Boolean publicRender = req.publicRender();
        if (publicRender != null) catalogService.setPublicRender(id, publicRender);
        catalogService.findCatalog(id).ifPresentOrElse(ctx::json, () -> {
            throw QuizRefusal.QUIZ_CATALOG_NOT_HERE_AFTER_CHANGE.raise();
        });
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteCatalog(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedCatalog(ctx, id);
        if (catalogService.deleteCatalog(id)) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw QuizRefusal.QUIZ_CATALOG_NOT_DELETED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/quiz/categories",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizCategory[].class)))
    private void listCategories(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalogService.findCategories(session.stationId()));
    }

    @OpenApi(
            path = "/api/v1/quiz/categories",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizCategoryRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = QuizCategory.class)))
    private void createCategory(Context ctx) {
        var session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(QuizCategoryRequest.class);
        if (req.name() == null || req.name().isBlank()) throw QuizRefusal.QUIZ_CATEGORY_NEEDS_A_NAME.raise();
        ctx.status(HttpStatus.CREATED)
                .json(catalogService.createCategory(
                        session.stationId(),
                        req.name(),
                        Objects.requireNonNullElse(req.description(), ""),
                        Objects.requireNonNullElse(req.position(), 0)));
    }

    @OpenApi(
            path = "/api/v1/quiz/categories/{id}",
            methods = HttpMethod.PUT,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizCategoryRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizSuccessResponse.class)))
    private void updateCategory(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedCategory(ctx, id);
        var req = ctx.bodyAsClass(QuizCategoryRequest.class);
        if (!catalogService.updateCategory(
                id,
                req.name(),
                Objects.requireNonNullElse(req.description(), ""),
                Objects.requireNonNullElse(req.position(), 0))) {
            throw QuizRefusal.QUIZ_CATEGORY_NOT_CHANGED.raise();
        }
        ctx.status(HttpStatus.OK).json(new QuizSuccessResponse(true));
    }

    @OpenApi(
            path = "/api/v1/quiz/categories/{id}",
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteCategory(Context ctx) {
        int id = pathInt(ctx, "id");
        guards.requireOwnedCategory(ctx, id);
        if (catalogService.deleteCategory(id)) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw QuizRefusal.QUIZ_CATEGORY_NOT_DELETED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/quiz/training/catalogs",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizCatalog[].class)))
    private void listTrainingCatalogs(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(catalogService.findTrainingCatalogs(session.stationId()));
    }

    @OpenApi(
            path = "/api/v1/quiz/training/catalogs/{id}/questions",
            methods = HttpMethod.GET,
            queryParams = {
                @OpenApiParam(name = "mode", description = "DUE (default), WEAK or ALL"),
                @OpenApiParam(name = "categoryIds", description = "Comma-separated categories, all when absent"),
                @OpenApiParam(name = "minDifficulty", type = Integer.class),
                @OpenApiParam(name = "maxDifficulty", type = Integer.class),
                @OpenApiParam(name = "ratedOnly", type = Boolean.class)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizQuestion[].class)))
    private void getTrainingQuestions(Context ctx) {
        int catalogId = pathInt(ctx, "id");
        guards.requireOwnedCatalog(ctx, catalogId);
        var session = StationSession.from(ctx);
        var mode = TrainingMode.of(ctx.queryParam("mode"));
        var filter = new TrainingFilter(
                intsOf(ctx.queryParam("categoryIds")),
                intOrNull(ctx.queryParam("minDifficulty")),
                intOrNull(ctx.queryParam("maxDifficulty")),
                Boolean.parseBoolean(ctx.queryParam("ratedOnly")));
        ctx.json(trainingService.questions(session.stationId(), session.member().id(), catalogId, mode, filter));
    }

    private static Set<Integer> intsOf(@Nullable String list) {
        if (list == null || list.isBlank()) return Set.of();
        var ids = new HashSet<Integer>();
        for (String part : list.split(",")) {
            Integer id = intOrNull(part);
            if (id != null) ids.add(id);
        }
        return ids;
    }

    private static @Nullable Integer intOrNull(@Nullable String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Grades an answer given in training and moves the question through the reader's own boxes. */
    @OpenApi(
            path = "/api/v1/quiz/training/questions/{id}/answer",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TrainingAnswerRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = TrainingVerdict.class)))
    private void answerInTraining(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(TrainingAnswerRequest.class);
        ctx.json(trainingService.answer(session.stationId(), session.member().id(), pathInt(ctx, "id"), request));
    }

    /** How far the reader has got in each training catalog, for their eyes only. */
    @OpenApi(
            path = "/api/v1/quiz/training/progress",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CatalogProgress[].class)))
    private void getTrainingProgress(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(trainingService.progress(session.stationId(), session.member().id()));
    }

    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/export",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CatalogTransfer.class)))
    private void exportCatalog(Context ctx) {
        var catalog = guards.requireOwnedCatalog(ctx, pathInt(ctx, "id"));
        FileResponse.send(ctx, "application/zip", catalog.name() + ".zip", archiveService.export(catalog));
    }

    /**
     * Reads an uploaded catalog file or archive without writing anything. The catalog comes back to be
     * looked over and changed, and the pictures of an archive wait under the staging id the import
     * names when it is confirmed.
     */
    @OpenApi(
            path = "/api/v1/quiz/catalogs/import/stage",
            methods = HttpMethod.POST,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = StagedCatalog.class)))
    private void stageImport(Context ctx) {
        var session = StationSession.from(ctx);
        var file = ctx.uploadedFile("file");
        if (file == null) throw QuizRefusal.QUIZ_CATALOG_FILE_NOT_READ.raise();
        try (var content = file.content()) {
            ctx.json(archiveService.stage(session.stationId(), content.readAllBytes()));
        } catch (IOException e) {
            throw QuizRefusal.QUIZ_CATALOG_FILE_NOT_READ.raise();
        }
    }

    /** One staged picture of an archive, for the preview before the import is confirmed. */
    @OpenApi(
            path = "/api/v1/quiz/catalogs/import/stage/{stagingId}/picture",
            methods = HttpMethod.GET,
            queryParams = @OpenApiParam(name = "file", required = true),
            responses = @OpenApiResponse(status = "200"))
    private void stagedPicture(Context ctx) {
        var session = StationSession.from(ctx);
        String file = ctx.queryParam("file");
        if (file == null) throw QuizRefusal.QUIZ_IMPORT_STAGING_GONE.raise();
        var picture = archiveService.stagedPicture(pathUuid(ctx, "stagingId"), session.stationId(), file);
        ctx.contentType(picture.contentType());
        ctx.header("Cache-Control", "private, max-age=3600");
        ctx.result(picture.data());
    }

    /**
     * Creates a catalog from an uploaded file. A file with anything wrong in it is answered with
     * every problem at once and creates nothing, so the person correcting it sees the whole list
     * rather than the first line that failed.
     */
    @OpenApi(
            path = "/api/v1/quiz/catalogs/import",
            methods = HttpMethod.POST,
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = QuizCatalog.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = CatalogImportRejected.class))
            })
    private void importCatalog(Context ctx) {
        var session = StationSession.from(ctx);
        var transfer = transferService.read(ctx.bodyAsClass(JsonNode.class));
        var outcome = archiveService.importInto(session.stationId(), transfer, stagingOf(ctx));
        var imported = outcome.catalog();
        if (imported == null) {
            ctx.status(HttpStatus.BAD_REQUEST).json(new CatalogImportRejected(outcome.problems()));
            return;
        }
        ctx.status(HttpStatus.CREATED).json(imported);
    }

    /**
     * Adds the questions of an uploaded file to a catalog that already exists. Refused the same way
     * and for the same reasons as creating one, except that the file need not name a catalog.
     */
    @OpenApi(
            path = "/api/v1/quiz/catalogs/{id}/import",
            methods = HttpMethod.POST,
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizCatalog.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = CatalogImportRejected.class))
            })
    private void appendToCatalog(Context ctx) {
        var catalog = guards.requireOwnedCatalog(ctx, pathInt(ctx, "id"));
        var transfer = transferService.read(ctx.bodyAsClass(JsonNode.class));
        var outcome = archiveService.appendTo(catalog, transfer, stagingOf(ctx));
        var appended = outcome.catalog();
        if (appended == null) {
            ctx.status(HttpStatus.BAD_REQUEST).json(new CatalogImportRejected(outcome.problems()));
            return;
        }
        ctx.json(appended);
    }

    /**
     * The staging the pictures of an import wait in, from the {@code staging} query parameter; null for
     * an import of a plain catalog file.
     */
    private static @Nullable UUID stagingOf(Context ctx) {
        String staging = ctx.queryParam("staging");
        if (staging == null || staging.isBlank()) return null;
        try {
            return UUID.fromString(staging);
        } catch (IllegalArgumentException e) {
            throw QuizRefusal.QUIZ_IMPORT_STAGING_GONE.raise();
        }
    }

    /**
     * Reads an uploaded sheet into the same shape a catalog file has, without writing anything.
     * The wizard shows what came out, lets it be corrected, and sends the result back to one of the
     * two import endpoints, so what was confirmed on screen is what is created.
     */
    @OpenApi(
            path = "/api/v1/quiz/catalogs/csv-draft",
            methods = HttpMethod.POST,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CsvDraftRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CsvDraft.class)))
    private void draftFromCsv(Context ctx) {
        var request = ctx.bodyAsClass(CsvDraftRequest.class);
        if (request.content() == null || request.content().isBlank()) {
            throw QuizRefusal.QUIZ_SHEET_EMPTY.raise();
        }
        if (request.mappings() == null) throw QuizRefusal.QUIZ_SHEET_COLUMNS_NOT_MAPPED.raise();
        ctx.json(importService.draft(request.content(), request.mappings()));
    }

    /**
     * Hands out the example file the format panel and the help centre describe, so somebody
     * building their own starts from something that already imports rather than from a page of
     * prose about what the fields mean.
     */
    @StationFree("the parameter is a file format, not a row; the example file is the same for every station")
    @OpenApi(
            path = "/api/v1/quiz/catalogs/template/{format}",
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200"))
    private void downloadTemplate(Context ctx) {
        var template = QuizCatalogTemplate.byFormat(ctx.pathParam("format"));
        if (template == null) throw QuizRefusal.QUIZ_TEMPLATE_FORMAT_UNKNOWN.raise();
        ctx.contentType(template.contentType())
                .header(
                        "Content-Disposition",
                        SafeContentDisposition.build(
                                SafeContentDisposition.Disposition.ATTACHMENT, template.fileName()))
                .result(template.read());
    }

    /**
     * @param publicRender whether the quiz block of the public website may draw the questions; absent keeps it as
     *                     it is
     * @param metadata     where the questions came from; absent clears it, so an editor sends what it read
     * @param aiDifficulty the range of difficulty the questions are meant to lie in, from 1 to 10; absent or open for
     *                     none, one bound alone for that one level
     */
    public record QuizCatalogRequest(
            String name,
            @Nullable String description,
            @Nullable Boolean trainingEnabled,
            @Nullable CatalogMetadata metadata,
            @Nullable DifficultyRange aiDifficulty,
            @Nullable Boolean publicRender) {}

    /**
     * @param problems every reason the uploaded file was refused
     */
    public record CatalogImportRejected(List<CatalogTransferProblem> problems) {}

    /**
     * @param content  the decoded sheet
     * @param mappings which column carries which field, plus the parsing separators
     */
    public record CsvDraftRequest(String content, CsvMappings mappings) {}

    public record QuizCategoryRequest(
            String name,
            @Nullable String description,
            @Nullable Integer position) {}

    public record QuizCatalogDetail(
            int id,
            int stationId,
            String name,
            String description,
            boolean trainingEnabled,
            boolean publicRender,
            CatalogMetadata metadata,
            DifficultyRange aiDifficulty,
            int questionCount,
            Map<String, Integer> questionTypeCounts,
            Map<String, Integer> categoryQuestionCounts,
            List<QuestionLevelCount> questionLevels,
            List<QuizCategory> categories,
            Instant createdAt,
            Instant updatedAt) {}

    /**
     * How many questions of a catalog share a category and a difficulty, so a test source can count what a range
     * of difficulty leaves it.
     *
     * @param categoryId the category, none when absent
     * @param difficulty the difficulty, unrated when absent
     * @param count      how many questions
     */
    public record QuestionLevelCount(
            @Nullable Integer categoryId, @Nullable Integer difficulty, int count) {}

    public record CatalogListResponse(List<QuizCatalog> catalogs, List<SharedQuizCatalog> sharedCatalogs) {}
}

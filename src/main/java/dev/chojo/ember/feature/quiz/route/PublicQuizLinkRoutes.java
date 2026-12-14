/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.RateLimits;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.auth.StationFree;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.conf.file.elements.Network;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionView;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttemptQuestion;
import dev.chojo.ember.feature.quiz.service.QuizAttemptOrder;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizLinkRateLimiter;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionImageService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionPictureService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionSanitizer;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizTestLinkService;
import dev.chojo.ember.util.ClientIp;
import io.javalin.http.Context;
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

import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * A quiz test taken by link, without a login. The link lists the names the test is meant for, and picking one
 * hands the phone a token of its own; everything the phone then does with its attempt goes by that token, so a
 * renewed link takes no new names while attempts already running go on.
 *
 * <p>Questions come without their solutions, and pictures are served only for the questions of the attempt the
 * token holds. Picking a name is limited per test and network address, everything after per attempt.
 */
@Singleton
public class PublicQuizLinkRoutes implements Routes {
    private final QuizTestLinkService links;
    private final QuizAttemptService attempts;
    private final QuizQuestionService questions;
    private final QuizQuestionSanitizer sanitizer;
    private final QuizPracticalService practical;
    private final QuizQuestionImageService images;
    private final QuizQuestionPictureService pictures;
    private final QuizLinkRateLimiter rateLimiter;
    private final SubmitterHashService hashService;
    private final Network network;

    @Inject
    public PublicQuizLinkRoutes(
            QuizTestLinkService links,
            QuizAttemptService attempts,
            QuizQuestionService questions,
            QuizQuestionSanitizer sanitizer,
            QuizPracticalService practical,
            QuizQuestionImageService images,
            QuizQuestionPictureService pictures,
            QuizLinkRateLimiter rateLimiter,
            SubmitterHashService hashService,
            Network network) {
        this.links = links;
        this.attempts = attempts;
        this.questions = questions;
        this.sanitizer = sanitizer;
        this.practical = practical;
        this.images = images;
        this.pictures = pictures;
        this.rateLimiter = rateLimiter;
        this.hashService = hashService;
        this.network = network;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/public/quiz-link/{token}", this::getLink);
        routes.post(prefix + "/public/quiz-link/{token}/claim", this::claim);
        routes.get(prefix + "/public/quiz-attempt/{attemptToken}", this::getAttempt);
        routes.post(prefix + "/public/quiz-attempt/{attemptToken}/answer", this::saveAnswer);
        routes.post(prefix + "/public/quiz-attempt/{attemptToken}/submit", this::submit);
        routes.post(prefix + "/public/quiz-attempt/{attemptToken}/background", this::countBackground);
        routes.get(prefix + "/public/quiz-attempt/{attemptToken}/questions/{id}/image", this::getQuestionImage);
        routes.get(prefix + "/public/quiz-attempt/{attemptToken}/pictures/{key}", this::getPicture);
    }

    @OpenApi(
            path = "/api/v1/public/quiz-link/{token}",
            methods = HttpMethod.GET,
            summary = "A running test opened by its link, with the names it is meant for",
            tags = {"Public Quiz"},
            pathParams = @OpenApiParam(name = "token", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizLinkView.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the link is the authorisation: whoever holds it may see the test and pick their name")
    private void getLink(Context ctx) {
        var test = links.openTest(ctx.pathParam("token"));
        ctx.json(new QuizLinkView(test.title(), test.description(), test.timeLimit(), links.names(test)));
    }

    @OpenApi(
            path = "/api/v1/public/quiz-link/{token}/claim",
            methods = HttpMethod.POST,
            summary = "Pick a name on a test link and take the test on this device",
            tags = {"Public Quiz"},
            pathParams = @OpenApiParam(name = "token", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuizLinkClaimRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizLinkClaim.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the link is the authorisation, the names it lists are those the test is meant for, and the rate"
            + " limit per network address stands in for a session")
    private void claim(Context ctx) {
        var token = ctx.pathParam("token");
        var test = links.openTest(token);
        var addressHash = hashService.hash(ClientIp.resolve(ctx, network), test.id());
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, rateLimiter.tryPick(test.id(), addressHash));
        var request = ctx.bodyAsClass(QuizLinkClaimRequest.class);
        Integer memberId = request.memberId();
        if (memberId == null) throw QuizRefusal.QUIZ_LINK_NAME_NOT_HERE.raise();
        boolean takeOver = Boolean.TRUE.equals(request.takeOver());
        ctx.json(new QuizLinkClaim(links.claim(token, memberId, takeOver).attemptToken()));
    }

    @OpenApi(
            path = "/api/v1/public/quiz-attempt/{attemptToken}",
            methods = HttpMethod.GET,
            summary = "The attempt this device takes by link, with its questions without solutions",
            tags = {"Public Quiz"},
            pathParams = @OpenApiParam(name = "attemptToken", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizLinkAttempt.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the attempt token is the authorisation; only the device that picked the name holds it")
    private void getAttempt(Context ctx) {
        var held = heldAttempt(ctx);
        var attempt = held.attempt();
        var view = attempts.view(attempt);
        var test = held.test();
        ctx.json(new QuizLinkAttempt(
                test.title(),
                test.description(),
                test.timeLimit(),
                attempt,
                view.places(),
                attempts.findOwnAnswers(attempt.id()),
                view.questions().stream().map(sanitizer::sanitize).toList(),
                view.orders(),
                practical.noteFor(test, attempt.memberId()).orElse(null)));
    }

    @OpenApi(
            path = "/api/v1/public/quiz-attempt/{attemptToken}/answer",
            methods = HttpMethod.POST,
            summary = "Save an answer of the attempt this device takes by link",
            tags = {"Public Quiz"},
            pathParams = @OpenApiParam(name = "attemptToken", type = String.class, required = true),
            requestBody =
                    @OpenApiRequestBody(content = @OpenApiContent(from = QuizAttemptRoutes.QuizAnswerRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizSuccessResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the attempt token is the authorisation, and an answer is kept only for a question of that attempt")
    private void saveAnswer(Context ctx) {
        var attempt = runningAttempt(ctx);
        var req = ctx.bodyAsClass(QuizAttemptRoutes.QuizAnswerRequest.class);
        if (!asks(attempt, req.questionId())) throw QuizRefusal.QUIZ_QUESTION_NOT_HERE.raise();
        attempts.saveAnswer(attempt.id(), req.questionId(), req.answer());
        ctx.json(new QuizSuccessResponse(true));
    }

    @OpenApi(
            path = "/api/v1/public/quiz-attempt/{attemptToken}/submit",
            methods = HttpMethod.POST,
            summary = "Hand in the attempt this device takes by link",
            tags = {"Public Quiz"},
            pathParams = @OpenApiParam(name = "attemptToken", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizTestAttempt.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the attempt token is the authorisation; handing in ends what the device can do")
    private void submit(Context ctx) {
        var attempt = runningAttempt(ctx);
        if (!practical.submit(attempt)) throw QuizRefusal.QUIZ_NOT_HANDED_IN.raise();
        ctx.json(attempts.findAttemptById(attempt.id())
                .orElseThrow(QuizRefusal.QUIZ_ATTEMPT_NOT_HERE_AFTER_HANDING_IN::raise));
    }

    @OpenApi(
            path = "/api/v1/public/quiz-attempt/{attemptToken}/background",
            methods = HttpMethod.POST,
            summary = "Count that the page of the attempt this device takes went to the background",
            tags = {"Public Quiz"},
            pathParams = @OpenApiParam(name = "attemptToken", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = QuizSuccessResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the attempt token is the authorisation; the count only grows while the attempt runs")
    private void countBackground(Context ctx) {
        var attempt = heldAttempt(ctx).attempt();
        ctx.json(new QuizSuccessResponse(links.countBackground(attempt.id())));
    }

    @OpenApi(
            path = "/api/v1/public/quiz-attempt/{attemptToken}/questions/{id}/image",
            methods = HttpMethod.GET,
            summary = "The picture of a question of the attempt this device takes by link",
            tags = {"Public Quiz"},
            pathParams = {
                @OpenApiParam(name = "attemptToken", type = String.class, required = true),
                @OpenApiParam(name = "id", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/*")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the attempt token is the authorisation, and only pictures of the attempt's questions are served")
    private void getQuestionImage(Context ctx) {
        var held = heldAttempt(ctx);
        int questionId = pathInt(ctx, "id");
        if (!asks(held.attempt(), questionId)) throw QuizRefusal.QUIZ_QUESTION_PICTURE_NOT_HERE.raise();
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        serve(ctx, images.read(held.test().stationId(), questionId, size), QuizRefusal.QUIZ_QUESTION_PICTURE_NOT_HERE);
    }

    @OpenApi(
            path = "/api/v1/public/quiz-attempt/{attemptToken}/pictures/{key}",
            methods = HttpMethod.GET,
            summary = "A further picture of a question of the attempt this device takes by link",
            tags = {"Public Quiz"},
            pathParams = {
                @OpenApiParam(name = "attemptToken", type = String.class, required = true),
                @OpenApiParam(name = "key", type = String.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/*")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the attempt token is the authorisation, and only pictures of the attempt's questions are served")
    private void getPicture(Context ctx) {
        var held = heldAttempt(ctx);
        int stationId = held.test().stationId();
        var picture = pictures.findInStation(pathUuid(ctx, "key"), stationId)
                .filter(found -> asks(held.attempt(), found.questionId()))
                .orElseThrow(QuizRefusal.QUIZ_PICTURE_NOT_HERE::raise);
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        serve(ctx, pictures.read(stationId, picture.key(), size), QuizRefusal.QUIZ_PICTURE_NOT_HERE);
    }

    private boolean asks(QuizTestAttempt attempt, int questionId) {
        return attempts.findAttemptQuestions(attempt.id()).stream()
                .anyMatch(question -> question.questionId() == questionId);
    }

    private static void serve(Context ctx, Optional<MediaContent> image, QuizRefusal missing) {
        var found = image.orElseThrow(missing::raise);
        ctx.contentType(found.contentType());
        ctx.result(found.data());
    }

    private QuizTestLinkService.LinkAttempt heldAttempt(Context ctx) {
        var held = links.attemptOf(ctx.pathParam("attemptToken"));
        limited(held.attempt());
        return held;
    }

    private QuizTestAttempt runningAttempt(Context ctx) {
        var attempt = heldAttempt(ctx).attempt();
        if (attempt.status() != AttemptStatus.IN_PROGRESS) throw QuizRefusal.QUIZ_ALREADY_HANDED_IN.raise();
        return attempt;
    }

    private QuizTestAttempt limited(QuizTestAttempt attempt) {
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, rateLimiter.tryAttempt(attempt.id()));
        return attempt;
    }

    /**
     * A running test as its link shows it.
     *
     * @param timeLimit the minutes it may take, or null without a limit
     * @param names     the people it is meant for who have not handed it in
     */
    public record QuizLinkView(
            String title, String description, @Nullable Integer timeLimit, List<QuizTestLinkService.LinkName> names) {}

    /**
     * The name picked on a test link.
     *
     * @param takeOver whether the device confirmed going on with the attempt another device holds for this name
     */
    public record QuizLinkClaimRequest(
            @Nullable Integer memberId, @Nullable Boolean takeOver) {}

    /** The token the device keeps for the attempt it took by link. */
    public record QuizLinkClaim(String attemptToken) {}

    /**
     * An attempt taken by link, as the device needs it to write the test.
     *
     * @param questionDetails the questions without their solutions
     * @param practicalNote   where and when the practical part takes place, or null without one
     */
    public record QuizLinkAttempt(
            String title,
            String description,
            @Nullable Integer timeLimit,
            QuizTestAttempt attempt,
            List<QuizTestAttemptQuestion> questions,
            List<QuizTestAnswer> answers,
            List<QuizQuestionView> questionDetails,
            List<QuizAttemptOrder.QuestionOrder> orders,
            QuizPracticalService.@Nullable PracticalNote practicalNote) {}
}

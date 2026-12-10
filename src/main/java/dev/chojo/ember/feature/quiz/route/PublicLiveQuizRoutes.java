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
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Network;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.service.LiveQuizRateLimiter;
import dev.chojo.ember.feature.quiz.service.LiveQuizService;
import dev.chojo.ember.feature.quiz.service.LiveQuizSession;
import dev.chojo.ember.feature.quiz.service.LiveQuizSignals;
import dev.chojo.ember.feature.quiz.service.LiveQuizViews;
import dev.chojo.ember.feature.quiz.service.QuizQuestionImageService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionPictureService;
import dev.chojo.ember.util.ClientIp;
import io.javalin.http.Context;
import io.javalin.http.sse.SseHandler;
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
 * A live quiz as phones join it, without a login. The code shown on the projector opens the list of the station's
 * members, and picking a name hands the phone a token of its own, which it takes part with from then on: it follows
 * the quiz as server-sent events, answers the open question once and loads only that question's pictures.
 *
 * <p>Opening a code and picking a name are limited per network address, everything after per participant.
 */
@Singleton
public class PublicLiveQuizRoutes implements Routes {
    private static final int ADDRESS_SALT = 0;

    private final LiveQuizService live;
    private final LiveQuizViews views;
    private final LiveQuizSignals signals;
    private final QuizQuestionImageService images;
    private final QuizQuestionPictureService pictures;
    private final LiveQuizRateLimiter rateLimiter;
    private final SubmitterHashService hashService;
    private final Network network;

    @Inject
    public PublicLiveQuizRoutes(
            LiveQuizService live,
            LiveQuizViews views,
            LiveQuizSignals signals,
            QuizQuestionImageService images,
            QuizQuestionPictureService pictures,
            LiveQuizRateLimiter rateLimiter,
            SubmitterHashService hashService,
            Network network) {
        this.live = live;
        this.views = views;
        this.signals = signals;
        this.images = images;
        this.pictures = pictures;
        this.rateLimiter = rateLimiter;
        this.hashService = hashService;
        this.network = network;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/public/live/{code}", this::getJoinPage);
        routes.post(prefix + "/public/live/{code}/join", this::join);
        routes.get(prefix + "/public/live/{code}/participant/{token}", this::getParticipant);
        routes.get(prefix + "/public/live/{code}/participant/{token}/events", this::events);
        routes.post(prefix + "/public/live/{code}/participant/{token}/answer", this::answer);
        routes.get(prefix + "/public/live/{code}/participant/{token}/questions/{id}/image", this::getQuestionImage);
        routes.get(prefix + "/public/live/{code}/participant/{token}/pictures/{key}", this::getPicture);
    }

    @OpenApi(
            path = "/api/v1/public/live/{code}",
            methods = HttpMethod.GET,
            summary = "A running live quiz opened by its code, with the names that can join",
            tags = {"Public Live Quiz"},
            pathParams = @OpenApiParam(name = "code", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LiveQuizJoinView.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the code shown on the projector is the authorisation; opening it is limited per network address")
    private void getJoinPage(Context ctx) {
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, rateLimiter.tryOpen(addressOf(ctx)));
        var session = live.joinable(ctx.pathParam("code"));
        ctx.json(new LiveQuizJoinView(session.title(), live.names(session)));
    }

    @OpenApi(
            path = "/api/v1/public/live/{code}/join",
            methods = HttpMethod.POST,
            summary = "Pick a name and join a running live quiz on this device",
            tags = {"Public Live Quiz"},
            pathParams = @OpenApiParam(name = "code", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LiveQuizJoinRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LiveQuizJoined.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the code is the authorisation, the names are the station's current members, and the rate limit"
            + " per network address stands in for a session")
    private void join(Context ctx) {
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, rateLimiter.tryOpen(addressOf(ctx)));
        var session = live.joinable(ctx.pathParam("code"));
        var memberId = ctx.bodyAsClass(LiveQuizJoinRequest.class).memberId();
        if (memberId == null) throw QuizRefusal.QUIZ_LIVE_NAME_NOT_HERE.raise();
        ctx.json(new LiveQuizJoined(live.join(session, memberId)));
    }

    @OpenApi(
            path = "/api/v1/public/live/{code}/participant/{token}",
            methods = HttpMethod.GET,
            summary = "Who this device takes part in a running live quiz as",
            tags = {"Public Live Quiz"},
            pathParams = {
                @OpenApiParam(name = "code", type = String.class, required = true),
                @OpenApiParam(name = "token", type = String.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LiveQuizParticipantView.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the participant token is the authorisation; only the device that picked the name holds it")
    private void getParticipant(Context ctx) {
        var held = heldParticipant(ctx);
        ctx.json(new LiveQuizParticipantView(
                held.session().title(),
                held.participant().name(),
                views.phone(held.session(), held.participant().memberId())));
    }

    @OpenApi(
            path = "/api/v1/public/live/{code}/participant/{token}/events",
            methods = HttpMethod.GET,
            summary = "Stream what this device shows of a running live quiz as server-sent events",
            description = "Sends `state` once open and on every change, `ping` every 20 seconds, and `ended` once the"
                    + " quiz is over.",
            tags = {"Public Live Quiz"},
            pathParams = {
                @OpenApiParam(name = "code", type = String.class, required = true),
                @OpenApiParam(name = "token", type = String.class, required = true)
            },
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content =
                                @OpenApiContent(
                                        from = LiveQuizViews.LiveQuizPhoneState.class,
                                        type = "text/event-stream")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the participant token is the authorisation, and the stream carries only that participant's view")
    private void events(Context ctx) {
        var held = heldParticipant(ctx);
        int memberId = held.participant().memberId();
        new SseHandler(0, client -> SseLiveQuizStream.attach(signals, held.session(), memberId, client)).handle(ctx);
    }

    @OpenApi(
            path = "/api/v1/public/live/{code}/participant/{token}/answer",
            methods = HttpMethod.POST,
            summary = "Answer the open question of a running live quiz from this device",
            tags = {"Public Live Quiz"},
            pathParams = {
                @OpenApiParam(name = "code", type = String.class, required = true),
                @OpenApiParam(name = "token", type = String.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LiveQuizAnswerRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = LiveQuizViews.LiveQuizPhoneState.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the participant token is the authorisation, and only the open question takes one answer per device")
    private void answer(Context ctx) {
        var held = heldParticipant(ctx);
        var request = ctx.bodyAsClass(LiveQuizAnswerRequest.class);
        var questionId = request.questionId();
        var answer = request.answer();
        if (questionId == null || answer == null) throw QuizRefusal.QUIZ_LIVE_ANSWER_NOT_TAKEN.raise();
        live.answer(held.session(), held.participant(), questionId, answer);
        ctx.json(views.phone(held.session(), held.participant().memberId()));
    }

    @OpenApi(
            path = "/api/v1/public/live/{code}/participant/{token}/questions/{id}/image",
            methods = HttpMethod.GET,
            summary = "The picture of the current question of a running live quiz",
            tags = {"Public Live Quiz"},
            pathParams = {
                @OpenApiParam(name = "code", type = String.class, required = true),
                @OpenApiParam(name = "token", type = String.class, required = true),
                @OpenApiParam(name = "id", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/*")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the participant token is the authorisation, and only the picture of the current question is served")
    private void getQuestionImage(Context ctx) {
        var held = heldParticipant(ctx);
        int questionId = pathInt(ctx, "id");
        if (!isCurrent(held.session(), questionId)) throw QuizRefusal.QUIZ_QUESTION_PICTURE_NOT_HERE.raise();
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        serve(
                ctx,
                images.read(held.session().stationId(), questionId, size),
                QuizRefusal.QUIZ_QUESTION_PICTURE_NOT_HERE);
    }

    @OpenApi(
            path = "/api/v1/public/live/{code}/participant/{token}/pictures/{key}",
            methods = HttpMethod.GET,
            summary = "A further picture of the current question of a running live quiz",
            tags = {"Public Live Quiz"},
            pathParams = {
                @OpenApiParam(name = "code", type = String.class, required = true),
                @OpenApiParam(name = "token", type = String.class, required = true),
                @OpenApiParam(name = "key", type = String.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/*")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree("the participant token is the authorisation, and only pictures of the current question are served")
    private void getPicture(Context ctx) {
        var held = heldParticipant(ctx);
        int stationId = held.session().stationId();
        var picture = pictures.findInStation(pathUuid(ctx, "key"), stationId)
                .filter(found -> isCurrent(held.session(), found.questionId()))
                .orElseThrow(QuizRefusal.QUIZ_PICTURE_NOT_HERE::raise);
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        serve(ctx, pictures.read(stationId, picture.key(), size), QuizRefusal.QUIZ_PICTURE_NOT_HERE);
    }

    private static boolean isCurrent(LiveQuizSession session, int questionId) {
        var question = session.snapshot().question();
        return question != null && question.id() == questionId;
    }

    private static void serve(Context ctx, Optional<MediaContent> image, QuizRefusal missing) {
        var found = image.orElseThrow(missing::raise);
        ctx.contentType(found.contentType());
        ctx.result(found.data());
    }

    /**
     * The session and participant a phone's token stands for. A request that names no running session or no
     * participant in it counts against its network address, the way opening a code does, so trying tokens or codes
     * is held back; a participant found is counted on their own.
     */
    private Held heldParticipant(Context ctx) {
        Held held;
        try {
            var session = live.joinable(ctx.pathParam("code"));
            held = new Held(session, live.participant(session, ctx.pathParam("token")));
        } catch (RefusalResponse refused) {
            RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, rateLimiter.tryOpen(addressOf(ctx)));
            throw refused;
        }
        RateLimits.enforce(
                GeneralRefusal.REQUESTS_TOO_OFTEN,
                rateLimiter.tryParticipant(
                        held.session().id() + ":" + held.participant().memberId()));
        return held;
    }

    private byte[] addressOf(Context ctx) {
        return hashService.hash(ClientIp.resolve(ctx, network), ADDRESS_SALT);
    }

    /** A session and who a phone takes part in it as. */
    private record Held(LiveQuizSession session, LiveQuizSession.LiveQuizParticipant participant) {}

    /**
     * A running live quiz as the join page shows it.
     *
     * @param title the catalog's name
     * @param names the station's current members, in name order, with whether each has joined
     */
    public record LiveQuizJoinView(String title, List<LiveQuizService.JoinName> names) {}

    /** The name picked to join. */
    public record LiveQuizJoinRequest(@Nullable Integer memberId) {}

    /** The token a phone takes part with, which only it holds. */
    public record LiveQuizJoined(String participantToken) {}

    /**
     * Who a phone takes part as.
     *
     * @param title the catalog's name
     * @param name  the participant's name as the join page shows it
     * @param state what the phone shows at this moment
     */
    public record LiveQuizParticipantView(String title, String name, LiveQuizViews.LiveQuizPhoneState state) {}

    /**
     * An answer to the open question.
     *
     * @param questionId the question answered, which has to be the open one
     * @param answer     the answer in the shape its type prescribes, as JSON text
     */
    public record LiveQuizAnswerRequest(
            @Nullable Integer questionId, @Nullable String answer) {}
}

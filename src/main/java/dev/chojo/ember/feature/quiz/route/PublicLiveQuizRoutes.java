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
import dev.chojo.ember.feature.quiz.service.LiveQuizRateLimiter;
import dev.chojo.ember.feature.quiz.service.LiveQuizService;
import dev.chojo.ember.feature.quiz.service.LiveQuizSession;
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

/**
 * A live quiz as phones join it, without a login. The code shown on the projector opens the list of the station's
 * members, and picking a name hands the phone a token of its own, which it takes part with from then on.
 *
 * <p>Opening a code and picking a name are limited per network address, everything after per participant.
 */
@Singleton
public class PublicLiveQuizRoutes implements Routes {
    private static final int ADDRESS_SALT = 0;

    private final LiveQuizService live;
    private final LiveQuizRateLimiter rateLimiter;
    private final SubmitterHashService hashService;
    private final Network network;

    @Inject
    public PublicLiveQuizRoutes(
            LiveQuizService live, LiveQuizRateLimiter rateLimiter, SubmitterHashService hashService, Network network) {
        this.live = live;
        this.rateLimiter = rateLimiter;
        this.hashService = hashService;
        this.network = network;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/public/live/{code}", this::getJoinPage);
        routes.post(prefix + "/public/live/{code}/join", this::join);
        routes.get(prefix + "/public/live/{code}/participant/{token}", this::getParticipant);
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
                held.session().title(), held.participant().name()));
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
    private record Held(LiveQuizSession session, LiveQuizSession.Participant participant) {}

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
     */
    public record LiveQuizParticipantView(String title, String name) {}
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.CancellationNotice;
import dev.chojo.ember.feature.events.entity.CancelledEventDate;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCancellationService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventOwnership;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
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

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.feature.events.service.EventOwnership.requireOwnedEvent;

/**
 * Calling appointments off: one date at a time, a whole series in one go, and bringing a date back.
 *
 * <p>Calling off a date of a series leaves every other date of it as it was. A one-time appointment
 * is called off by its date too, since it has only the one; calling it off as a series is refused.
 *
 * <p>This class registers the literal {@code GET /events/cancellations}, so it is bound before
 * {@link EventRoutes}, whose {@code GET /events/{id}} would otherwise answer it.
 */
@Singleton
public class EventCancellationRoutes implements Routes {
    private final EventCrudService crudService;
    private final EventCancellationService cancellationService;
    private final GuardianPolicy guardianPolicy;
    private final EventVisibility visibility;
    private final EventAuthority authority;

    @Inject
    public EventCancellationRoutes(
            EventCrudService crudService,
            EventCancellationService cancellationService,
            GuardianPolicy guardianPolicy,
            EventVisibility visibility,
            EventAuthority authority) {
        this.authority = authority;
        this.crudService = crudService;
        this.cancellationService = cancellationService;
        this.guardianPolicy = guardianPolicy;
        this.visibility = visibility;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/events/cancellations",
                this::listStationCancelledDates,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/{id}/cancel",
                this::cancelSeries,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/{id}/dates/{date}/cancel",
                this::cancelDate,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.post(
                prefix + "/events/{id}/dates/{date}/restore",
                this::restoreDate,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.get(
                prefix + "/events/{id}/cancellations",
                this::listCancelledDates,
                StationPermission.USER,
                StationModule.EVENTS);
    }

    /**
     * Calls a whole series off. The series is read here only to check the caller runs it; one that is gone
     * or of another station is left to the service, which refuses it with the refusal of a cancellation.
     */
    @OpenApi(
            path = "/api/v1/events/{id}/cancel",
            methods = HttpMethod.POST,
            summary = "Cancel a whole series",
            description = "Every date of the series is off for good. A one-time appointment is refused: it is "
                    + "cancelled by its date.",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CancelRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void cancelSeries(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        EventOwnership.findAtStation(crudService, session.stationId(), id)
                .ifPresent(event -> authority.requireMayManage(session, event));
        var req = ctx.bodyAsClass(CancelRequest.class);
        cancellationService.cancelSeries(session.stationId(), id, req.reason());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/events/{id}/dates/{date}/cancel",
            methods = HttpMethod.POST,
            summary = "Cancel one date of an appointment",
            description = "Only this date is off; the other dates of a series take place as before. The date "
                    + "must be one the appointment falls on and must not lie in the past.",
            tags = {"Events"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "date", description = "ISO yyyy-MM-dd, on the station's calendar", required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CancelRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void cancelDate(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var event = requireOwnedEvent(crudService, pathInt(ctx, "id"), session);
        authority.requireMayManage(session, event);
        var req = ctx.bodyAsClass(CancelRequest.class);
        cancellationService.cancelDate(
                event, pathDate(ctx), req.reason(), session.member().id());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/events/{id}/dates/{date}/restore",
            methods = HttpMethod.POST,
            summary = "Restore a cancelled date",
            description = "The date takes place again and everybody who kept a place on it is told. Dates of "
                    + "a series cancelled as a whole stay cancelled.",
            tags = {"Events"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "date", description = "ISO yyyy-MM-dd, on the station's calendar", required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void restoreDate(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var event = requireOwnedEvent(crudService, pathInt(ctx, "id"), session);
        authority.requireMayManage(session, event);
        cancellationService.restoreDate(event, pathDate(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/events/{id}/cancellations",
            methods = HttpMethod.GET,
            summary = "List the cancelled dates of an appointment",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = CancellationNotice[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void listCancelledDates(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var event = visibility.requireVisibleEvent(session, pathInt(ctx, "id"));
        ctx.json(cancellationService.findCancelledDates(event.id()));
    }

    @OpenApi(
            path = "/api/v1/events/cancellations",
            methods = HttpMethod.GET,
            summary = "List the cancelled dates of every appointment the reader sees",
            description = "Only dates cancelled one by one. A series cancelled as a whole says so on the "
                    + "appointment itself.",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CancelledEventDate[].class)))
    private void listStationCancelledDates(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var visible = crudService.findFilteredForMembers(
                session.stationId(), EventVisibility.memberIdsSeenBy(session, guardianPolicy), null, null);
        ctx.json(cancellationService.findCancelledDates(
                session.stationId(), visible.stream().map(StationEvent::id).toList()));
    }

    private static LocalDate pathDate(Context ctx) {
        try {
            return LocalDate.parse(ctx.pathParam("date"));
        } catch (DateTimeParseException e) {
            throw EventRefusal.CANCELLATION_DAY_NOT_A_DATE.raise();
        }
    }

    /**
     * Why an appointment or one of its dates is called off.
     *
     * @param reason what the members are sent, or null to send them nothing more
     */
    public record CancelRequest(@Nullable String reason) {}
}

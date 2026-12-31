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
import dev.chojo.ember.feature.events.entity.BreakCalendar;
import dev.chojo.ember.feature.events.entity.CalendarBreaks;
import dev.chojo.ember.feature.events.entity.EventBreak;
import dev.chojo.ember.feature.events.service.BreakCalendarReader;
import dev.chojo.ember.feature.events.service.BreakCalendarService;
import dev.chojo.ember.feature.events.service.EventBreakService;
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

import java.io.IOException;
import java.time.Instant;
import java.util.List;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * Breaks that come from a calendar somebody else keeps, such as the school holidays a state publishes: taken once
 * from a file, or kept in step with an address.
 *
 * <p>Only whoever edits breaks reaches any of this, reading included, since the address of a calendar can hold a
 * private token.
 *
 * <p>Must be bound before {@link EventRoutes}, for the reason {@link EventStructureRoutes} gives.
 */
@Singleton
public class BreakCalendarRoutes implements Routes {
    private final BreakCalendarService calendars;
    private final EventBreakService breaks;

    @Inject
    public BreakCalendarRoutes(BreakCalendarService calendars, EventBreakService breaks) {
        this.calendars = calendars;
        this.breaks = breaks;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String at = prefix + "/events/breaks";
        routes.post(at + "/calendar-file", this::readFile, StationPermission.EVENT_EDIT, StationModule.EVENTS);
        routes.get(at + "/calendars", this::list, StationPermission.EVENT_EDIT, StationModule.EVENTS);
        routes.post(at + "/calendars", this::subscribe, StationPermission.EVENT_EDIT, StationModule.EVENTS);
        routes.delete(at + "/calendars/{id}", this::remove, StationPermission.EVENT_EDIT, StationModule.EVENTS);
        routes.put(at + "/{id}/hidden", this::setHidden, StationPermission.EVENT_EDIT, StationModule.EVENTS);
    }

    /** Reads a calendar file without writing anything, so the breaks to take over can be chosen first. */
    @OpenApi(
            path = "/api/v1/events/breaks/calendar-file",
            methods = HttpMethod.POST,
            summary = "Read the breaks a calendar file holds",
            description = "Multipart form with the iCalendar file in the field file. Nothing is written.",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(type = "multipart/form-data")),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = CalendarBreaks.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "413", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void readFile(Context ctx) {
        var file = ctx.uploadedFile("file");
        if (file == null) throw EventRefusal.BREAK_CALENDAR_FILE_MISSING.raise();
        try (var content = file.content()) {
            ctx.json(BreakCalendarReader.read(content));
        } catch (IOException e) {
            throw EventRefusal.BREAK_CALENDAR_UNREADABLE.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/events/breaks/calendars",
            methods = HttpMethod.GET,
            summary = "List the calendars breaks are taken over from, and the breaks of theirs that are hidden",
            tags = {"Events"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BreakCalendarList.class)))
    private void list(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        ctx.json(new BreakCalendarList(calendars.findByStation(stationId), calendars.findHidden(stationId)));
    }

    @OpenApi(
            path = "/api/v1/events/breaks/calendars",
            methods = HttpMethod.POST,
            summary = "Take breaks over from a calendar address and keep them in step with it",
            tags = {"Events"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BreakCalendarRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = BreakCalendar.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "413", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void subscribe(Context ctx) {
        var request = ctx.bodyAsClass(BreakCalendarRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(calendars.subscribe(
                        StationSession.from(ctx).stationId(), request.name(), request.address(), Instant.now()));
    }

    @OpenApi(
            path = "/api/v1/events/breaks/calendars/{id}",
            methods = HttpMethod.DELETE,
            summary = "Stop taking breaks over from a calendar",
            description = "Its breaks that are not over go with it, unless keepBreaks asks to keep them.",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "keepBreaks", type = Boolean.class),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void remove(Context ctx) {
        var calendar = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), calendars::findById, BreakCalendar::stationId);
        calendars.remove(calendar, Boolean.parseBoolean(ctx.queryParam("keepBreaks")), Instant.now());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/events/breaks/{id}/hidden",
            methods = HttpMethod.PUT,
            summary = "Hide a break of a calendar, so it suspends nothing, or bring it back",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BreakHiddenRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setHidden(Context ctx) {
        var entry = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), breaks::findById, EventBreak::stationId);
        calendars.setHidden(entry, ctx.bodyAsClass(BreakHiddenRequest.class).hidden());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * The calendars of a station.
     *
     * @param calendars the calendars
     * @param hidden    the breaks from any of them that are set aside
     */
    public record BreakCalendarList(List<BreakCalendar> calendars, List<EventBreak> hidden) {}

    /**
     * A calendar to take breaks over from.
     *
     * @param name    what the station calls it
     * @param address its address, starting with https:// or webcal://
     */
    public record BreakCalendarRequest(
            @Nullable String name, @Nullable String address) {}

    /**
     * Whether a break is set aside.
     *
     * @param hidden true to hide it
     */
    public record BreakHiddenRequest(boolean hidden) {}
}

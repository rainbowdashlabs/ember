/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.CalendarBreaks;
import dev.chojo.ember.feature.events.service.BreakCalendarReader;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Singleton;

import java.io.IOException;

/**
 * Breaks that come from a calendar somebody else keeps, such as the school holidays a state publishes.
 *
 * <p>Must be bound before {@link EventRoutes}, for the reason {@link EventStructureRoutes} gives.
 */
@Singleton
public class BreakCalendarRoutes implements Routes {

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/events/breaks/calendar-file",
                this::readFile,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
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
}

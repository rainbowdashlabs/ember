/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

import static dev.chojo.ember.feature.events.service.EventOwnership.requireOwnedEvent;

/**
 * What happens to a member's fee once whoever handles an appointment's sign-ups withdrew or turned the member down:
 * the withdrawal lets an unpaid fee go by itself, and this keeps it owed where that person decides so.
 */
@Singleton
public class EventFeeSignOffRoutes implements Routes {
    private final EventDuesService eventDues;
    private final EventCrudService crudService;
    private final EventAuthority authority;
    private final EventGroupService groups;

    @Inject
    public EventFeeSignOffRoutes(
            EventDuesService eventDues,
            EventCrudService crudService,
            EventAuthority authority,
            EventGroupService groups) {
        this.eventDues = eventDues;
        this.crudService = crudService;
        this.authority = authority;
        this.groups = groups;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/finance/dues/plans/event/keep",
                this::keep,
                StationPermission.USER,
                StationModule.EVENTS,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/dues/plans/event/keep",
            methods = HttpMethod.POST,
            summary =
                    "Keep a member's fee for an appointment date or event group owed after the organisers turned them down",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = KeepFeeRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void keep(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(KeepFeeRequest.class);
        Integer groupId = request.eventGroupId();
        if (groupId != null) {
            var group = groups.requireEventGroup(session.stationId(), groupId);
            if (!session.hasPermission(StationPermission.EVENT_MANAGER)
                    && !authority.mayHandleGroupSignUps(session, group)) {
                throw EventRefusal.EVENTS_NOT_YOURS_TO_RUN.raise();
            }
            eventDues.keepGroupAfterSignOff(session, group.id(), request.memberId());
            ctx.status(HttpStatus.NO_CONTENT);
            return;
        }
        Integer eventId = request.eventId();
        LocalDate date = request.date();
        if (eventId == null || date == null) throw EventRefusal.EVENTS_NOT_YOURS_TO_RUN.raise();
        var event = requireOwnedEvent(crudService, eventId, session);
        if (!session.hasPermission(StationPermission.EVENT_MANAGER) && !authority.mayHandleSignUps(session, event)) {
            throw EventRefusal.EVENTS_NOT_YOURS_TO_RUN.raise();
        }
        eventDues.keepAfterSignOff(session, event.id(), request.memberId(), date);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * A member taken off an appointment date or an event group whose fee stays owed.
     *
     * @param eventId      the appointment, null for an event group's fee
     * @param date         the date the fee is asked on, null for an event group's fee
     * @param eventGroupId the event group, null for an appointment's fee
     * @param memberId     the member
     */
    public record KeepFeeRequest(
            @Nullable Integer eventId,
            @Nullable LocalDate date,
            @Nullable Integer eventGroupId,
            int memberId) {}
}

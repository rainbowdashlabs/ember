/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.events.entity.EventTemplate;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.WithdrawalDeadlineOwner;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.events.service.WithdrawalDeadlineService;
import dev.chojo.ember.feature.station.entity.StationModule;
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

import java.time.Instant;
import java.time.LocalDate;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;
import static dev.chojo.ember.feature.events.service.EventOwnership.requireOwnedEvent;

/**
 * The withdrawal deadline of appointments, event groups and templates: read by whoever sees them, with the instant it
 * closes for a date, and set by whoever shapes them.
 */
@Singleton
public class WithdrawalDeadlineRoutes implements Routes {
    private final WithdrawalDeadlineService deadlines;
    private final EventCrudService crudService;
    private final EventVisibility visibility;
    private final EventAuthority authority;
    private final EventGroupService eventGroups;
    private final EventGroupGuards guards;
    private final EventTemplateService templates;

    @Inject
    public WithdrawalDeadlineRoutes(
            WithdrawalDeadlineService deadlines,
            EventCrudService crudService,
            EventVisibility visibility,
            EventAuthority authority,
            EventGroupService eventGroups,
            EventGroupGuards guards,
            EventTemplateService templates) {
        this.deadlines = deadlines;
        this.crudService = crudService;
        this.visibility = visibility;
        this.authority = authority;
        this.eventGroups = eventGroups;
        this.guards = guards;
        this.templates = templates;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/events/{id}/withdrawal-deadline",
                this::getForEvent,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/{id}/withdrawal-deadline",
                this::setForEvent,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.get(
                prefix + "/events/groups/{eventGroupId}/withdrawal-deadline",
                this::getForGroup,
                StationPermission.USER,
                StationModule.EVENTS);
        routes.put(
                prefix + "/events/groups/{eventGroupId}/withdrawal-deadline",
                this::setForGroup,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS);
        routes.get(
                prefix + "/event-templates/{id}/withdrawal-deadline",
                this::getForTemplate,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationPermission.EVENT_MANAGE_TEMPLATE,
                StationModule.EVENTS);
        routes.put(
                prefix + "/event-templates/{id}/withdrawal-deadline",
                this::setForTemplate,
                StationPermission.EVENT_MANAGE_TEMPLATE);
    }

    @OpenApi(
            path = "/api/v1/events/{id}/withdrawal-deadline",
            methods = HttpMethod.GET,
            summary = "The withdrawal deadline of an appointment, and when it closes for a date",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date", type = LocalDate.class),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = WithdrawalDeadlineView.class)))
    private void getForEvent(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        visibility.requireVisibleEvent(session, id);
        String date = ctx.queryParam("date");
        Instant closesAt = date == null
                ? null
                : deadlines.closesAt(id, LocalDate.parse(date)).orElse(null);
        ctx.json(new WithdrawalDeadlineView(deadlines.get(WithdrawalDeadlineOwner.EVENT, id), closesAt));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/withdrawal-deadline",
            methods = HttpMethod.PUT,
            summary = "Set the withdrawal deadline of an appointment",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegistrationDeadline.class)),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = WithdrawalDeadlineView.class)))
    private void setForEvent(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        authority.requireMayManage(session, requireOwnedEvent(crudService, id, session));
        var stored = deadlines.set(WithdrawalDeadlineOwner.EVENT, id, ctx.bodyAsClass(RegistrationDeadline.class));
        ctx.json(new WithdrawalDeadlineView(stored, null));
    }

    @OpenApi(
            path = "/api/v1/events/groups/{eventGroupId}/withdrawal-deadline",
            methods = HttpMethod.GET,
            summary = "The withdrawal deadline of an event group, and when it closes",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventGroupId", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = WithdrawalDeadlineView.class)))
    private void getForGroup(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var eventGroup = guards.requireOpen(session, pathInt(ctx, "eventGroupId"));
        ctx.json(new WithdrawalDeadlineView(
                deadlines.get(WithdrawalDeadlineOwner.EVENT_GROUP, eventGroup.id()),
                deadlines
                        .closesAtForGroup(eventGroup.id(), eventGroup.stationId())
                        .orElse(null)));
    }

    @OpenApi(
            path = "/api/v1/events/groups/{eventGroupId}/withdrawal-deadline",
            methods = HttpMethod.PUT,
            summary = "Set the withdrawal deadline of an event group",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventGroupId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegistrationDeadline.class)),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = WithdrawalDeadlineView.class)))
    private void setForGroup(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var eventGroup = eventGroups.requireEventGroup(session.stationId(), pathInt(ctx, "eventGroupId"));
        authority.requireMayManageGroup(session, eventGroup);
        var stored = deadlines.set(
                WithdrawalDeadlineOwner.EVENT_GROUP, eventGroup.id(), ctx.bodyAsClass(RegistrationDeadline.class));
        ctx.json(new WithdrawalDeadlineView(
                stored,
                deadlines
                        .closesAtForGroup(eventGroup.id(), eventGroup.stationId())
                        .orElse(null)));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}/withdrawal-deadline",
            methods = HttpMethod.GET,
            summary = "The withdrawal deadline an appointment template hands to its appointments",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = WithdrawalDeadlineView.class)))
    private void getForTemplate(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, templates::findById, EventTemplate::stationId);
        ctx.json(new WithdrawalDeadlineView(deadlines.get(WithdrawalDeadlineOwner.TEMPLATE, id), null));
    }

    @OpenApi(
            path = "/api/v1/event-templates/{id}/withdrawal-deadline",
            methods = HttpMethod.PUT,
            summary = "Set the withdrawal deadline an appointment template hands to its appointments",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = RegistrationDeadline.class)),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = WithdrawalDeadlineView.class)))
    private void setForTemplate(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, templates::findById, EventTemplate::stationId);
        var stored = deadlines.set(WithdrawalDeadlineOwner.TEMPLATE, id, ctx.bodyAsClass(RegistrationDeadline.class));
        ctx.json(new WithdrawalDeadlineView(stored, null));
    }

    /**
     * A withdrawal deadline as it is set, and when it closes where that was asked for.
     *
     * @param rule     the rule as set, no deadline where none is
     * @param closesAt when a member stops being able to withdraw themselves, for the date asked about or the event
     *                 group; null where no deadline holds, no date was asked, or there is no start to place it before
     */
    public record WithdrawalDeadlineView(
            RegistrationDeadline rule, @Nullable Instant closesAt) {}
}

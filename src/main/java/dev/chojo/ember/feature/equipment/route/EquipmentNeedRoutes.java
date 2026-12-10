/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.RouteSupport;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EquipmentRefusal;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.equipment.entity.EquipmentChoices;
import dev.chojo.ember.feature.equipment.entity.EquipmentHandover;
import dev.chojo.ember.feature.equipment.entity.EquipmentNeed;
import dev.chojo.ember.feature.equipment.entity.NeedCoverage;
import dev.chojo.ember.feature.equipment.service.EquipmentChoiceService;
import dev.chojo.ember.feature.equipment.service.EquipmentNeedService;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * What an appointment needs, and what actually went out for one date.
 *
 * <p>Two permissions meet here and neither was written for this before. Reading a line takes
 * {@code INVENTORY_READ}, because it is a statement about the station's gear. Writing one takes
 * {@code EVENT_EDIT}, because it is part of planning the appointment: nothing here reserves, holds or
 * moves anything, so no third permission is minted. Borrowing what a line still misses takes
 * {@code INVENTORY_LENDING_REQUEST}, where lending already asks for it.
 *
 * <p>What a line can be written for is read with {@code EVENT_EDIT} as well, through a list of its
 * own that carries no more than the pickers show. Whoever may write a line has to be able to choose
 * what it asks for, whether or not they may read the inventory.
 */
@Singleton
public class EquipmentNeedRoutes implements Routes {
    private static final Logger log = LoggerFactory.getLogger(EquipmentNeedRoutes.class);

    private final EquipmentNeedService needService;
    private final EquipmentChoiceService choiceService;
    private final EventCrudService eventService;
    private final EventVisibility visibility;
    private final EventAuthority authority;

    @Inject
    public EquipmentNeedRoutes(
            EquipmentNeedService needService,
            EquipmentChoiceService choiceService,
            EventCrudService eventService,
            EventVisibility visibility,
            EventAuthority authority) {
        this.authority = authority;
        this.needService = needService;
        this.choiceService = choiceService;
        this.eventService = eventService;
        this.visibility = visibility;
    }

    /**
     * What an appointment needs is read by whoever keeps the equipment and by whoever runs the
     * appointment. Until the second right existed, somebody who ran events without keeping the
     * inventory could not read the material of their own appointment at all. Writing it, and reading
     * what it can be written for, stays with whoever writes the event.
     */
    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/events/{eventId}/equipment",
                this::list,
                StationPermission.INVENTORY_READ,
                StationPermission.EVENT_INTERNAL,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.get(
                prefix + "/events/{eventId}/equipment/coverage",
                this::coverage,
                StationPermission.INVENTORY_READ,
                StationPermission.EVENT_INTERNAL,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.get(
                prefix + "/events/{eventId}/equipment/handovers",
                this::handovers,
                StationPermission.INVENTORY_READ,
                StationPermission.EVENT_INTERNAL,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.get(
                prefix + "/events/{eventId}/equipment/choices",
                this::choices,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.post(
                prefix + "/events/{eventId}/equipment",
                this::add,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.put(
                prefix + "/events/{eventId}/equipment/order",
                this::reorder,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.put(
                prefix + "/events/{eventId}/equipment/{needId}",
                this::update,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.delete(
                prefix + "/events/{eventId}/equipment/{needId}",
                this::delete,
                StationPermission.USER,
                StationPermission.EVENT_EDIT,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.post(
                prefix + "/events/{eventId}/equipment/{needId}/handovers",
                this::handOver,
                StationPermission.INVENTORY_ASSIGN,
                StationModule.EVENTS,
                StationModule.INVENTORY);
        routes.delete(
                prefix + "/events/{eventId}/equipment/handovers/{handoverId}",
                this::handBack,
                StationPermission.INVENTORY_ASSIGN,
                StationModule.EVENTS,
                StationModule.INVENTORY);
    }

    private StationEvent ownEvent(Context ctx) {
        StationSession session = StationSession.from(ctx);
        StationEvent event = eventService
                .findById(pathInt(ctx, "eventId"))
                .orElseThrow(EquipmentRefusal.EQUIPMENT_APPOINTMENT_NOT_HERE::raise);
        RouteSupport.requireSameStation(session.user(), event.stationId());
        if (!visibility.canSee(session, event)) throw EventRefusal.EVENT_NOT_YOURS_TO_SEE.raise();
        return event;
    }

    /** The appointment of the path, which the caller has to run: edit every appointment or manage its category. */
    private StationEvent managedEvent(Context ctx) {
        StationEvent event = ownEvent(ctx);
        authority.requireMayManage(StationSession.from(ctx), event);
        return event;
    }

    /** A line of an appointment the caller runs. */
    private EquipmentNeed managedNeed(Context ctx) {
        return needOf(managedEvent(ctx), ctx);
    }

    private EquipmentNeed ownNeed(Context ctx) {
        return needOf(ownEvent(ctx), ctx);
    }

    private EquipmentNeed needOf(StationEvent event, Context ctx) {
        EquipmentNeed need = needService
                .findById(pathInt(ctx, "needId"))
                .orElseThrow(EquipmentRefusal.EQUIPMENT_NEED_NOT_HERE::raise);
        if (need.eventId() != event.id()) throw EquipmentRefusal.EQUIPMENT_NEED_NOT_HERE.raise();
        return need;
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment",
            methods = HttpMethod.GET,
            summary = "List what an appointment needs",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EquipmentNeed[].class)))
    private void list(Context ctx) {
        ctx.json(needService.findByEvent(ownEvent(ctx).id()));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/coverage",
            methods = HttpMethod.GET,
            summary = "Read what one date needs against what is there",
            description =
                    "Answers per line how much of it the station has free, how much is here on loan and how much has been asked for and not arrived. An over-claim is reported with the appointments involved rather than being prevented.",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = NeedCoverage[].class)))
    private void coverage(Context ctx) {
        StationEvent event = ownEvent(ctx);
        try {
            ctx.json(needService.coverage(event.id(), requiredDate(ctx)));
        } catch (IllegalArgumentException e) {
            log.warn("Coverage for appointment {} was refused", event.id(), e);
            throw EquipmentRefusal.EQUIPMENT_COVERAGE_NOT_WORKED_OUT.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/handovers",
            methods = HttpMethod.GET,
            summary = "List the pieces that went out for one date",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EquipmentHandover[].class)))
    private void handovers(Context ctx) {
        ctx.json(needService.handovers(ownEvent(ctx).id(), requiredDate(ctx)));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/choices",
            methods = HttpMethod.GET,
            summary = "List what a line of an appointment can ask for",
            description =
                    "The station's inventories, the kinds of its mixed inventories and its pieces, with no more than a picker shows, for whoever may edit the appointment.",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EquipmentChoices.class)))
    private void choices(Context ctx) {
        ctx.json(choiceService.choicesFor(managedEvent(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment",
            methods = HttpMethod.POST,
            summary = "Write a line onto an appointment",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = NeedRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = EquipmentNeed.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void add(Context ctx) {
        StationEvent event = managedEvent(ctx);
        var body = ctx.bodyAsClass(NeedRequest.class);
        try {
            LineTarget target = LineTarget.of(body.itemId(), body.artId(), body.inventoryId());
            ctx.status(HttpStatus.CREATED)
                    .json(needService.add(
                            event.id(),
                            event.stationId(),
                            body.eventDate(),
                            target,
                            Objects.requireNonNullElse(body.quantity(), 1),
                            Objects.requireNonNullElse(body.leadMinutes(), EquipmentNeed.DEFAULT_LEAD_MINUTES),
                            Objects.requireNonNullElse(body.trailMinutes(), EquipmentNeed.DEFAULT_LEAD_MINUTES)));
        } catch (IllegalArgumentException e) {
            log.warn("A line for appointment {} was refused", event.id(), e);
            throw EquipmentRefusal.EQUIPMENT_NEED_NOT_SAVED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/{needId}",
            methods = HttpMethod.PUT,
            summary = "Change what a line asks for",
            tags = {"Events"},
            pathParams = {
                @OpenApiParam(name = "eventId", type = Integer.class, required = true),
                @OpenApiParam(name = "needId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = NeedUpdate.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void update(Context ctx) {
        EquipmentNeed need = managedNeed(ctx);
        var body = ctx.bodyAsClass(NeedUpdate.class);
        try {
            needService.update(
                    need.id(),
                    body.quantity() == null ? need.quantity() : body.quantity(),
                    body.leadMinutes() == null ? need.leadMinutes() : body.leadMinutes(),
                    body.trailMinutes() == null ? need.trailMinutes() : body.trailMinutes());
        } catch (IllegalArgumentException e) {
            log.warn("A change to line {} was refused", need.id(), e);
            throw EquipmentRefusal.EQUIPMENT_NEED_NOT_CHANGED.raise();
        }
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/order",
            methods = HttpMethod.PUT,
            summary = "Reorder the lines of an appointment",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = OrderRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reorder(Context ctx) {
        StationEvent event = managedEvent(ctx);
        var body = ctx.bodyAsClass(OrderRequest.class);
        needService.reorder(event.id(), body.needIds() == null ? List.of() : body.needIds());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/{needId}",
            methods = HttpMethod.DELETE,
            summary = "Take a line off an appointment",
            tags = {"Events"},
            pathParams = {
                @OpenApiParam(name = "eventId", type = Integer.class, required = true),
                @OpenApiParam(name = "needId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void delete(Context ctx) {
        needService.delete(managedNeed(ctx).id());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/{needId}/handovers",
            methods = HttpMethod.POST,
            summary = "Record that a piece went out for one date",
            description = "Where a loose claim becomes a firm one: the line gains the pieces that actually went.",
            tags = {"Events"},
            pathParams = {
                @OpenApiParam(name = "eventId", type = Integer.class, required = true),
                @OpenApiParam(name = "needId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = HandoverRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = EquipmentHandover[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void handOver(Context ctx) {
        StationSession session = StationSession.from(ctx);
        EquipmentNeed need = ownNeed(ctx);
        var body = ctx.bodyAsClass(HandoverRequest.class);
        if (body.itemIds() == null || body.itemIds().isEmpty()) {
            throw EquipmentRefusal.EQUIPMENT_HANDOVER_NAMES_NOTHING.raise();
        }
        try {
            ctx.status(HttpStatus.CREATED)
                    .json(body.itemIds().stream()
                            .map(itemId -> needService.handOver(
                                    need.id(),
                                    requiredDate(ctx),
                                    itemId,
                                    session.member().id()))
                            .toList());
        } catch (IllegalArgumentException e) {
            log.warn("A handover against line {} was refused", need.id(), e);
            throw EquipmentRefusal.EQUIPMENT_HANDOVER_NOT_SAVED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/handovers/{handoverId}",
            methods = HttpMethod.DELETE,
            summary = "Record that a piece came back",
            tags = {"Events"},
            pathParams = {
                @OpenApiParam(name = "eventId", type = Integer.class, required = true),
                @OpenApiParam(name = "handoverId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void handBack(Context ctx) {
        StationEvent event = ownEvent(ctx);
        if (!needService.handBack(pathInt(ctx, "handoverId"), event.id())) {
            throw EquipmentRefusal.EQUIPMENT_HANDOVER_NOT_HERE_TO_UNDO.raise();
        }
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * The date a request names in its query.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when it names none or something that is no date
     */
    static LocalDate requiredDate(Context ctx) {
        String raw = ctx.queryParam("date");
        if (raw == null || raw.isBlank()) throw EquipmentRefusal.EQUIPMENT_DATE_MISSING.raise();
        try {
            return LocalDate.parse(raw);
        } catch (RuntimeException e) {
            throw EquipmentRefusal.EQUIPMENT_DATE_NOT_A_DATE.raise(raw);
        }
    }

    /**
     * @param eventDate the one date the line speaks for, or {@code null} for the whole series
     */
    public record NeedRequest(
            @Nullable Integer itemId,
            @Nullable Integer artId,
            @Nullable Integer inventoryId,
            @Nullable Integer quantity,
            @Nullable Integer leadMinutes,
            @Nullable Integer trailMinutes,
            @Nullable LocalDate eventDate) {}

    public record NeedUpdate(Integer quantity, Integer leadMinutes, Integer trailMinutes) {}

    public record OrderRequest(List<Integer> needIds) {}

    public record HandoverRequest(List<Integer> itemIds) {}
}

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
import dev.chojo.ember.feature.equipment.entity.Reservation;
import dev.chojo.ember.feature.equipment.service.EquipmentReservationService;
import dev.chojo.ember.feature.equipment.service.EquipmentReservationService.ReservationRequest;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.KindOffers;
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

import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The station's own gear on the page that collects an appointment's equipment: what is free of it on a
 * date, and setting it aside for the appointment or giving it back.
 *
 * <p>The same people who collect gear from partners for an appointment reserve the station's own:
 * whoever may ask for gear and whoever manages lending. A reservation is reached only through its own
 * appointment, and the appointment only by somebody of its station who may see it.
 */
@Singleton
public class EquipmentReservationRoutes implements Routes {
    private final EquipmentReservationService reservations;
    private final EventCrudService eventService;
    private final EventVisibility visibility;

    @Inject
    public EquipmentReservationRoutes(
            EquipmentReservationService reservations, EventCrudService eventService, EventVisibility visibility) {
        this.reservations = reservations;
        this.eventService = eventService;
        this.visibility = visibility;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/events/{eventId}/equipment/own-offers",
                this::ownOffers,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.EVENTS,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/events/{eventId}/equipment/reservations",
                this::list,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.EVENTS,
                StationModule.INVENTORY_LENDING);
        routes.post(
                prefix + "/events/{eventId}/equipment/reservations",
                this::reserve,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.EVENTS,
                StationModule.INVENTORY_LENDING);
        routes.delete(
                prefix + "/events/{eventId}/equipment/reservations/{reservationId}",
                this::release,
                StationPermission.INVENTORY_LENDING_REQUEST,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.EVENTS,
                StationModule.INVENTORY_LENDING);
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

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/own-offers",
            methods = HttpMethod.GET,
            summary = "List the station's own gear free on one date of an appointment",
            description =
                    "Per kind and as whole sets, in the shape the partners' offers come in, counted over the appointment's date.",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = KindOffers.class)))
    private void ownOffers(Context ctx) {
        ctx.json(reservations.ownOffers(ownEvent(ctx), EquipmentNeedRoutes.requiredDate(ctx)));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/reservations",
            methods = HttpMethod.GET,
            summary = "List the own gear set aside for one date of an appointment",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Reservation[].class)))
    private void list(Context ctx) {
        ctx.json(reservations.reservations(ownEvent(ctx), EquipmentNeedRoutes.requiredDate(ctx)));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/reservations",
            methods = HttpMethod.POST,
            summary = "Set own gear aside for one date of an appointment",
            description =
                    "One offer or every part of a set, all or nothing. Each part is a number of a kind or of an inventory, or chosen pieces of one inventory, and may name the line it answers. For an appointment of a series the reservation is for the date given, otherwise for the whole appointment.",
            tags = {"Events"},
            pathParams = @OpenApiParam(name = "eventId", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "date", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ReservationRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = Reservation[].class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void reserve(Context ctx) {
        StationEvent event = ownEvent(ctx);
        var request = ctx.bodyAsClass(ReservationRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(reservations.reserve(
                        event,
                        EquipmentNeedRoutes.requiredDate(ctx),
                        Objects.requireNonNullElse(request.parts(), List.of())));
    }

    @OpenApi(
            path = "/api/v1/events/{eventId}/equipment/reservations/{reservationId}",
            methods = HttpMethod.DELETE,
            summary = "Give back own gear set aside for an appointment",
            tags = {"Events"},
            pathParams = {
                @OpenApiParam(name = "eventId", type = Integer.class, required = true),
                @OpenApiParam(name = "reservationId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void release(Context ctx) {
        reservations.release(ownEvent(ctx), pathInt(ctx, "reservationId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }
}

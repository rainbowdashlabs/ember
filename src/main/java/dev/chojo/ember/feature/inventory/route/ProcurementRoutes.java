/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.entity.ItemMovement;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.inventory.service.MovementGuards;
import dev.chojo.ember.feature.inventory.service.ProcurementService;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.StationMemberService;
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

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * Routes for procurement request management including creating, fulfilling,
 * and cancelling procurement requests for inventory items.
 */
@Singleton
public class ProcurementRoutes implements Routes {
    private final ProcurementService procurementService;
    private final StationMemberService memberService;
    private final MemberNameResolver names;
    private final InventoryService inventoryService;
    private final MemberIdentityFactory memberIdentityFactory;
    private final MovementGuards guards;

    @Inject
    public ProcurementRoutes(
            ProcurementService procurementService,
            StationMemberService memberService,
            MemberNameResolver names,
            InventoryService inventoryService,
            MemberIdentityFactory memberIdentityFactory,
            MovementGuards guards) {
        this.procurementService = procurementService;
        this.guards = guards;
        this.memberService = memberService;
        this.names = names;
        this.inventoryService = inventoryService;
        this.memberIdentityFactory = memberIdentityFactory;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/procurement",
                this::list,
                StationPermission.INVENTORY_PROCUREMENT,
                StationPermission.INVENTORY_READ,
                StationModule.INVENTORY_PROCUREMENT);
        routes.get(
                prefix + "/procurement/open",
                this::listOpen,
                StationPermission.INVENTORY_PROCUREMENT,
                StationPermission.INVENTORY_READ,
                StationModule.INVENTORY_PROCUREMENT);
        routes.post(
                prefix + "/procurement",
                this::create,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.put(
                prefix + "/procurement/{id}/fulfill",
                this::fulfill,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.post(
                prefix + "/procurement/{id}/issue-from-stock",
                this::issueFromStock,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.put(
                prefix + "/procurement/{id}/ordered",
                this::markOrdered,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.delete(
                prefix + "/procurement/{id}/ordered",
                this::markPlanned,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.delete(
                prefix + "/procurement/{id}",
                this::delete,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.post(
                prefix + "/movements/{id}/procure",
                this::procureForSwap,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
    }

    @OpenApi(
            path = "/api/v1/procurement",
            methods = HttpMethod.GET,
            summary = "List all procurement requests for the current station",
            tags = {"Procurement"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProcurementResponse[].class)))
    private void list(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var procurements = procurementService.findByStation(session.stationId());
        ctx.json(procurements.stream().map(this::toResponse).toList());
    }

    @OpenApi(
            path = "/api/v1/procurement/open",
            methods = HttpMethod.GET,
            summary = "List open (unfulfilled) procurement requests for the current station",
            tags = {"Procurement"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProcurementResponse[].class)))
    private void listOpen(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var procurements = procurementService.findOpen(session.stationId());
        ctx.json(procurements.stream().map(this::toResponse).toList());
    }

    @OpenApi(
            path = "/api/v1/procurement",
            methods = HttpMethod.POST,
            summary = "Create a procurement request",
            tags = {"Procurement"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CreateProcurementRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = ProcurementResponse.class)))
    private void create(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(CreateProcurementRequest.class);
        var procurement = procurementService.create(
                session.stationId(),
                request.inventoryId(),
                request.memberId(),
                request.sizeId(),
                request.notes(),
                request.owner(),
                request.replacesItemId());
        ctx.status(HttpStatus.CREATED).json(toResponse(procurement));
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/fulfill",
            methods = HttpMethod.PUT,
            summary = "Mark a procurement request as fulfilled, naming the new piece on the swap waiting for it",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void fulfill(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, procurementService::findById, Procurement::stationId);
        if (procurementService.fulfill(id, guards.actorOf(session.user(), null))) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw InventoryRefusal.PROCUREMENT_NOT_FULFILLED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/ordered",
            methods = HttpMethod.PUT,
            summary = "Mark a planned procurement as ordered",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void markOrdered(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, procurementService::findById, Procurement::stationId);
        procurementService.setOrdered(id, session.member().id());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/ordered",
            methods = HttpMethod.DELETE,
            summary = "Put an ordered procurement back to planned",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void markPlanned(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, procurementService::findById, Procurement::stationId);
        procurementService.setOrdered(id, null);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/issue-from-stock",
            methods = HttpMethod.POST,
            summary = "Settle a procurement request with a piece from storage by handing it out through a movement",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = IssueFromStockRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = IssueFromStockResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void issueFromStock(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, procurementService::findById, Procurement::stationId);
        var request = ctx.bodyAsClass(IssueFromStockRequest.class);
        var movement = procurementService.issueFromStock(id, request.itemId(), guards.actorOf(session.user(), null));
        ctx.status(HttpStatus.CREATED).json(new IssueFromStockResponse(movement.id()));
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}",
            methods = HttpMethod.DELETE,
            summary = "Delete a procurement request",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void delete(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, procurementService::findById, Procurement::stationId);
        if (procurementService.delete(id)) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw InventoryRefusal.PROCUREMENT_NOT_DELETED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/movements/{id}/procure",
            methods = HttpMethod.POST,
            summary = "Order the replacement a swap is waiting for, when nothing fitting is free in storage",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = ProcurementResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void procureForSwap(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var order = procurementService.createForSwap(session.stationId(), pathInt(ctx, "id"));
        ctx.status(HttpStatus.CREATED).json(toResponse(order));
    }

    /** The order as the API shows it. An order a cluster places for its own store names no member. */
    private ProcurementResponse toResponse(Procurement procurement) {
        Integer orderedBy = procurement.orderedBy();
        var member = procurement.memberId() == null
                ? null
                : memberService.findById(procurement.memberId()).orElse(null);
        String memberName = member != null ? Objects.requireNonNullElse(names.called(member.id()), "") : "";
        MemberIdentity memberIdentity =
                member != null ? memberIdentityFactory.local(member.stationId(), procurement.memberId()) : null;
        Inventory inventory =
                inventoryService.findById(procurement.inventoryId()).orElse(null);
        String inventoryName = inventory != null ? inventory.name() : "";
        String sizeLabel = null;
        if (procurement.sizeId() != null && inventory != null) {
            sizeLabel = inventoryService.findSizes(procurement.inventoryId()).stream()
                    .filter(s -> s.id() == procurement.sizeId())
                    .map(InventorySize::label)
                    .findFirst()
                    .orElse(null);
        }
        return new ProcurementResponse(
                procurement.id(),
                procurement.inventoryId(),
                inventoryName,
                procurement.memberId(),
                memberName,
                memberIdentity,
                procurement.sizeId(),
                sizeLabel,
                procurement.notes(),
                procurement.requestedAt(),
                procurement.fulfilledAt(),
                procurementService.stockFor(procurement).stream()
                        .map(item -> new StockPiece(item.id(), item.name(), item.internalId()))
                        .toList(),
                procurementService
                        .waitingSwapOf(procurement)
                        .map(ItemMovement::id)
                        .orElse(null),
                inventory != null
                        ? procurementService.ownerOf(procurement, inventory.inventoryType())
                        : procurementService.ownerOf(procurement),
                procurement.orderedAt(),
                orderedBy == null ? null : names.called(orderedBy),
                replacedPiece(procurement.replacesItemId()));
    }

    private @Nullable ReplacedPiece replacedPiece(@Nullable Integer itemId) {
        if (itemId == null) return null;
        return inventoryService
                .findItemById(itemId)
                .map(item -> new ReplacedPiece(item.id(), item.name(), item.internalId(), item.lostAt() != null))
                .orElse(null);
    }

    /**
     * @param memberId who it is for, or {@code null} for an order a cluster places for its own store
     * @param stock      the pieces lying free in storage that would answer this order, empty once it is
     *                   settled or when it is for nobody
     * @param movementId the swap waiting for this order to bring its replacement, or {@code null} for an
     *                   order of its own
     * @param owner      whose piece the order brings: the station's, or the association's, which is how a
     *                   request to an association outside Ember is noted down
     * @param orderedAt    when it was ordered, or {@code null} while it is only planned
     * @param orderedByName who marked it ordered, or {@code null}
     * @param replaces     the lost or damaged piece it replaces, or {@code null} for an order of its own or
     *                     once that piece is booked as replaced
     */
    public record ProcurementResponse(
            int id,
            int inventoryId,
            String inventoryName,
            @Nullable Integer memberId,
            String memberName,
            @Nullable MemberIdentity memberIdentity,
            @Nullable Integer sizeId,
            @Nullable String sizeLabel,
            String notes,
            Instant requestedAt,
            @Nullable Instant fulfilledAt,
            List<StockPiece> stock,
            @Nullable Integer movementId,
            ItemOwner owner,
            @Nullable Instant orderedAt,
            @Nullable String orderedByName,
            @Nullable ReplacedPiece replaces) {}

    /**
     * A lost or damaged piece an order replaces.
     *
     * @param lost whether it is lost; otherwise it is damaged
     */
    public record ReplacedPiece(
            int id, String name, @Nullable String internalId, boolean lost) {}

    /** A piece in storage that could be handed out against an order. */
    public record StockPiece(int id, String name, @Nullable String internalId) {}

    /** @param itemId the piece from storage to hand out */
    public record IssueFromStockRequest(int itemId) {}

    /** @param movementId the movement that now hands the piece out */
    public record IssueFromStockResponse(int movementId) {}

    /**
     * @param memberId who it is for, left out for an order a cluster places for its own store
     * @param owner    whose piece it brings; required for a mixed inventory, otherwise it follows the type
     * @param replacesItemId the lost or damaged piece of the same inventory it replaces, or {@code null}
     */
    public record CreateProcurementRequest(
            int inventoryId,
            @Nullable Integer memberId,
            @Nullable Integer sizeId,
            @Nullable String notes,
            @Nullable ItemOwner owner,
            @Nullable Integer replacesItemId) {}
}

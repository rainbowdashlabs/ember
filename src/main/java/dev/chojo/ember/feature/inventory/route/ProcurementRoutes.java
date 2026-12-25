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
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.finance.entity.BudgetLabel;
import dev.chojo.ember.feature.finance.entity.EventBudgetChoice;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceGuards;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.entity.ItemMovement;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.inventory.service.MovementGuards;
import dev.chojo.ember.feature.inventory.service.ProcurementInvoiceService;
import dev.chojo.ember.feature.inventory.service.ProcurementInvoiceService.LinkedInvoice;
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
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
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
    private final ProcurementInvoiceService procurementInvoices;
    private final FinanceInvoiceGuards invoiceGuards;

    @Inject
    public ProcurementRoutes(
            ProcurementService procurementService,
            StationMemberService memberService,
            MemberNameResolver names,
            InventoryService inventoryService,
            MemberIdentityFactory memberIdentityFactory,
            MovementGuards guards,
            ProcurementInvoiceService procurementInvoices,
            FinanceInvoiceGuards invoiceGuards) {
        this.procurementService = procurementService;
        this.procurementInvoices = procurementInvoices;
        this.invoiceGuards = invoiceGuards;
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
        routes.post(
                prefix + "/procurement/storage",
                this::createForStorage,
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
        routes.put(
                prefix + "/procurement/{id}/price",
                this::setPrice,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.put(
                prefix + "/procurement/invoice",
                this::linkInvoiceToAll,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
        routes.post(
                prefix + "/procurement/invoice",
                this::handInInvoiceForAll,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
        routes.put(
                prefix + "/procurement/{id}/invoice",
                this::linkInvoice,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
        routes.post(
                prefix + "/procurement/{id}/invoice",
                this::handInInvoice,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/procurement/{id}/invoice",
                this::unlinkInvoice,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.get(
                prefix + "/procurement/budget-choices",
                this::budgetChoices,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
        routes.put(
                prefix + "/procurement/{id}/budget",
                this::chooseBudget,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
        routes.get(
                prefix + "/procurement/reimbursement-choices",
                this::reimbursementChoices,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
        routes.put(
                prefix + "/procurement/{id}/reimbursement",
                this::linkReimbursement,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/procurement/{id}/reimbursement",
                this::unlinkReimbursement,
                StationPermission.INVENTORY_PROCUREMENT,
                StationModule.INVENTORY_PROCUREMENT);
        routes.get(
                prefix + "/finance/invoices/{id}/procurements",
                this::procurementsOfInvoice,
                StationPermission.INVENTORY_PROCUREMENT,
                StationPermission.INVENTORY_READ,
                StationModule.INVENTORY_PROCUREMENT,
                StationModule.FINANCE);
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
        ctx.json(responses(session, procurementService.findByStation(session.stationId())));
    }

    @OpenApi(
            path = "/api/v1/procurement/open",
            methods = HttpMethod.GET,
            summary = "List open (unfulfilled) procurement requests for the current station",
            tags = {"Procurement"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProcurementResponse[].class)))
    private void listOpen(Context ctx) {
        StationSession session = StationSession.from(ctx);
        ctx.json(responses(session, procurementService.findOpen(session.stationId())));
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
        ctx.status(HttpStatus.CREATED).json(toResponse(procurement, Shown.NONE));
    }

    @OpenApi(
            path = "/api/v1/procurement/storage",
            methods = HttpMethod.POST,
            summary = "Create procurements for storage, one per piece, from sizes, quantities and prices per piece",
            tags = {"Procurement"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CreateStorageProcurementRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = ProcurementResponse[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void createForStorage(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(CreateStorageProcurementRequest.class);
        var lines = Objects.requireNonNullElse(request.lines(), List.<StorageProcurementLine>of()).stream()
                .map(line -> new ProcurementService.StorageLine(line.sizeId(), line.quantity(), line.priceCents()))
                .toList();
        var created = procurementService.createForStorage(
                session.stationId(), request.inventoryId(), lines, request.notes(), request.owner());
        ctx.status(HttpStatus.CREATED)
                .json(created.stream()
                        .map(procurement -> toResponse(procurement, Shown.NONE))
                        .toList());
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
        ctx.status(HttpStatus.CREATED).json(toResponse(order, Shown.NONE));
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/price",
            methods = HttpMethod.PUT,
            summary = "Set what a procurement cost",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ProcurementPriceRequest.class)),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setPrice(Context ctx) {
        var procurement =
                requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), procurementService::findById, Procurement::stationId);
        var request = ctx.bodyAsClass(ProcurementPriceRequest.class);
        procurementInvoices.setPrice(procurement, request.priceCents());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/invoice",
            methods = HttpMethod.PUT,
            summary = "Name the incoming invoice a procurement was bought on, sharing its amount out as prices",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ProcurementInvoiceRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProcurementResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void linkInvoice(Context ctx) {
        var session = StationSession.from(ctx);
        var procurement =
                requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), procurementService::findById, Procurement::stationId);
        var request = ctx.bodyAsClass(ProcurementInvoiceRequest.class);
        procurementInvoices.link(session, procurement, request.invoiceId());
        ctx.json(reloaded(session, procurement.id()));
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/invoice",
            methods = HttpMethod.POST,
            summary =
                    "Hand in the invoice of a procurement: it goes into the finance inbox and the procurement names it",
            description = "Multipart: file, title (optional).",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(type = "multipart/form-data")),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = ProcurementResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void handInInvoice(Context ctx) {
        var session = StationSession.from(ctx);
        var procurement =
                requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), procurementService::findById, Procurement::stationId);
        procurementInvoices.handIn(session, procurement, ctx.uploadedFile("file"), ctx.formParam("title"));
        ctx.status(HttpStatus.CREATED).json(reloaded(session, procurement.id()));
    }

    @OpenApi(
            path = "/api/v1/procurement/invoice",
            methods = HttpMethod.PUT,
            summary = "Name one incoming invoice as the one several procurements were bought on, sharing its amount out"
                    + " as their prices",
            tags = {"Procurement"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ProcurementsInvoiceRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProcurementResponse[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void linkInvoiceToAll(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ProcurementsInvoiceRequest.class);
        var chosen = ownedProcurements(ctx, Objects.requireNonNullElse(request.procurementIds(), List.of()));
        procurementInvoices.linkAll(session, chosen, request.invoiceId());
        ctx.json(reloaded(session, chosen));
    }

    @OpenApi(
            path = "/api/v1/procurement/invoice",
            methods = HttpMethod.POST,
            summary = "Hand in one invoice for several procurements: it goes into the finance inbox once and every"
                    + " procurement names it",
            description = "Multipart: file, title (optional), procurementIds (comma separated).",
            tags = {"Procurement"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(type = "multipart/form-data")),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = ProcurementResponse[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void handInInvoiceForAll(Context ctx) {
        var session = StationSession.from(ctx);
        var chosen = ownedProcurements(ctx, idsOf(ctx.formParam("procurementIds")));
        procurementInvoices.handInAll(session, chosen, ctx.uploadedFile("file"), ctx.formParam("title"));
        ctx.status(HttpStatus.CREATED).json(reloaded(session, chosen));
    }

    /**
     * The procurements behind the given ids, each once, answering one that is not the caller's station's as though it
     * were not there.
     */
    private List<Procurement> ownedProcurements(Context ctx, List<Integer> ids) {
        return ids.stream()
                .distinct()
                .map(id -> requireOwnedOrNotFound(ctx, id, procurementService::findById, Procurement::stationId))
                .toList();
    }

    /** The ids of a comma separated form field, none where it is missing or blank. */
    private static List<Integer> idsOf(@Nullable String commaSeparated) {
        if (commaSeparated == null || commaSeparated.isBlank()) return List.of();
        try {
            return Arrays.stream(commaSeparated.split(","))
                    .map(String::trim)
                    .filter(part -> !part.isEmpty())
                    .map(Integer::valueOf)
                    .toList();
        } catch (NumberFormatException notAnId) {
            throw GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise();
        }
    }

    /** The procurements as the API shows them after a change, read again. */
    private List<ProcurementResponse> reloaded(StationSession session, List<Procurement> changed) {
        var reread = changed.stream()
                .map(procurement -> procurementService
                        .findById(procurement.id())
                        .orElseThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS::raise))
                .toList();
        return responses(session, reread);
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/invoice",
            methods = HttpMethod.DELETE,
            summary = "Let a procurement name no invoice any more; its price stays",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void unlinkInvoice(Context ctx) {
        var procurement =
                requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), procurementService::findById, Procurement::stationId);
        procurementInvoices.unlink(procurement);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/procurement/budget-choices",
            methods = HttpMethod.GET,
            summary = "The budgets the caller may order procurements against: those they own or read, of this financial"
                    + " year and later ones",
            tags = {"Procurement"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventBudgetChoice[].class)))
    private void budgetChoices(Context ctx) {
        ctx.json(procurementInvoices.budgetChoices(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/budget",
            methods = HttpMethod.PUT,
            summary = "Order a procurement against a budget the caller owns or reads, or against none",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ProcurementBudgetRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProcurementResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void chooseBudget(Context ctx) {
        var session = StationSession.from(ctx);
        var procurement =
                requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), procurementService::findById, Procurement::stationId);
        var request = ctx.bodyAsClass(ProcurementBudgetRequest.class);
        procurementInvoices.chooseBudget(session, procurement, request.budgetId());
        ctx.json(reloaded(session, procurement.id()));
    }

    @OpenApi(
            path = "/api/v1/procurement/reimbursement-choices",
            methods = HttpMethod.GET,
            summary = "The paid reimbursements the caller may name as what paid for the gear of a procurement",
            tags = {"Procurement"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = GearReimbursement[].class)))
    private void reimbursementChoices(Context ctx) {
        ctx.json(procurementInvoices.reimbursementChoices(StationSession.from(ctx)).stream()
                .map(GearReimbursement::of)
                .toList());
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/reimbursement",
            methods = HttpMethod.PUT,
            summary =
                    "Name the paid reimbursement that paid for a procurement's gear, sharing its amount out as prices",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ProcurementReimbursementRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProcurementResponse.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void linkReimbursement(Context ctx) {
        var session = StationSession.from(ctx);
        var procurement =
                requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), procurementService::findById, Procurement::stationId);
        var request = ctx.bodyAsClass(ProcurementReimbursementRequest.class);
        procurementInvoices.linkReimbursement(session, procurement, request.reimbursementId());
        ctx.json(reloaded(session, procurement.id()));
    }

    @OpenApi(
            path = "/api/v1/procurement/{id}/reimbursement",
            methods = HttpMethod.DELETE,
            summary = "Let a procurement name no reimbursement any more; its price stays",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void unlinkReimbursement(Context ctx) {
        var procurement =
                requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), procurementService::findById, Procurement::stationId);
        procurementInvoices.unlinkReimbursement(procurement);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}/procurements",
            methods = HttpMethod.GET,
            summary = "The procurements naming an invoice the caller reads, for those who see procurements",
            tags = {"Procurement"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceProcurement[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void procurementsOfInvoice(Context ctx) {
        var session = StationSession.from(ctx);
        var invoice = invoiceGuards.requireInvoice(session, pathInt(ctx, "id")).invoice();
        ctx.json(procurementInvoices.onInvoice(session.stationId(), invoice.id()).stream()
                .map(this::onInvoice)
                .toList());
    }

    private ProcurementResponse reloaded(StationSession session, int id) {
        var procurement = procurementService.findById(id).orElseThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS::raise);
        return responses(session, List.of(procurement)).getFirst();
    }

    private List<ProcurementResponse> responses(StationSession session, List<Procurement> procurements) {
        var shown = new Shown(
                procurementInvoices.financesOn(session),
                procurementInvoices.linkedInvoices(session),
                procurementInvoices.budgetLabels(session, procurements),
                procurementInvoices.reimbursementsPaid(session, procurements));
        return procurements.stream()
                .map(procurement -> toResponse(procurement, shown))
                .toList();
    }

    /**
     * What the finances show of the procurements in one answer.
     *
     * @param finances       whether the station keeps its finances, without which nothing of them is shown
     * @param invoices       the invoices they name, by id
     * @param budgets        the budgets they name that the caller reads, by id
     * @param reimbursements whether each reimbursement they name is paid, by id
     */
    private record Shown(
            boolean finances,
            Map<Integer, LinkedInvoice> invoices,
            Map<Integer, BudgetLabel> budgets,
            Map<Integer, Boolean> reimbursements) {
        static final Shown NONE = new Shown(false, Map.of(), Map.of(), Map.of());
    }

    private InvoiceProcurement onInvoice(Procurement procurement) {
        Integer memberId = procurement.memberId();
        return new InvoiceProcurement(
                procurement.id(),
                inventoryService
                        .findById(procurement.inventoryId())
                        .map(Inventory::name)
                        .orElse(""),
                sizeLabelOf(procurement),
                memberId == null ? "" : Objects.requireNonNullElse(names.called(memberId), ""),
                procurement.priceCents(),
                procurement.fulfilledAt() != null);
    }

    private @Nullable String sizeLabelOf(Procurement procurement) {
        Integer sizeId = procurement.sizeId();
        if (sizeId == null) return null;
        return inventoryService.findSizes(procurement.inventoryId()).stream()
                .filter(size -> size.id() == sizeId)
                .map(InventorySize::label)
                .findFirst()
                .orElse(null);
    }

    /**
     * The order as the API shows it. An order a cluster places for its own store names no member. Its invoice shows in
     * full only to a reader of that invoice; everybody else sees its state alone.
     */
    private ProcurementResponse toResponse(Procurement procurement, Shown shown) {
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
        String sizeLabel = inventory != null ? sizeLabelOf(procurement) : null;
        Integer invoiceId = procurement.invoiceId();
        var invoice = invoiceId == null ? null : shown.invoices().get(invoiceId);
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
                replacedPiece(procurement.replacesItemId()),
                procurement.priceCents(),
                invoice == null ? null : ProcurementInvoice.of(invoice),
                budgetOf(procurement, shown),
                reimbursementOf(procurement, shown));
    }

    /** The budget an order is ordered against, by name only for a reader of it; none while the finances are off. */
    private static @Nullable ProcurementBudget budgetOf(Procurement procurement, Shown shown) {
        Integer budgetId = procurement.budgetId();
        if (budgetId == null || !shown.finances()) return null;
        var label = shown.budgets().get(budgetId);
        return label == null
                ? ProcurementBudget.HIDDEN
                : new ProcurementBudget(true, label.budgetId(), label.name(), label.categoryName(), label.year());
    }

    /** Whether the reimbursement that paid for an order is paid; none while the finances are off. */
    private static @Nullable ProcurementReimbursement reimbursementOf(Procurement procurement, Shown shown) {
        Integer reimbursementId = procurement.reimbursementId();
        if (reimbursementId == null || !shown.finances()) return null;
        Boolean paid = shown.reimbursements().get(reimbursementId);
        return paid == null ? null : new ProcurementReimbursement(paid);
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
     * @param priceCents   what it cost in euro cents, or {@code null} while no price is known
     * @param invoice      the invoice it was bought on, or {@code null} while it names none
     * @param budget       the budget it is ordered against, or {@code null} for none and while the finances are off
     * @param reimbursement the reimbursement that paid for it, or {@code null} for none and while the finances are off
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
            @Nullable ReplacedPiece replaces,
            @Nullable Long priceCents,
            @Nullable ProcurementInvoice invoice,
            @Nullable ProcurementBudget budget,
            @Nullable ProcurementReimbursement reimbursement) {}

    /**
     * The budget an order is ordered against. Whoever does not read it in the budget plan learns only that one is
     * named.
     *
     * @param readable     whether the caller reads it, and so gets the rest
     * @param budgetId     the budget, or {@code null} for a caller who does not read it
     * @param name         its own name, empty where it goes by its category; {@code null} for a caller who does not read
     *                     it
     * @param categoryName the name of its category, or {@code null} for a caller who does not read it
     * @param year         its financial year, or {@code null} for a caller who does not read it
     */
    public record ProcurementBudget(
            boolean readable,
            @Nullable Integer budgetId,
            @Nullable String name,
            @Nullable String categoryName,
            @Nullable Integer year) {
        static final ProcurementBudget HIDDEN = new ProcurementBudget(false, null, null, null, null);
    }

    /**
     * The reimbursement of the member who bought an order's gear. Procurement readers learn whether it is paid and
     * nothing else, never its receipt.
     *
     * @param paid whether it is paid
     */
    public record ProcurementReimbursement(boolean paid) {}

    /**
     * A paid reimbursement offered as what paid for the gear of an order, to whoever may link it.
     *
     * @param id          the reimbursement
     * @param memberName  who laid the money out, as their receipt carries it
     * @param description what the money was laid out for
     * @param amountCents its amount in euro cents
     * @param paidOn      the day it was paid in full, or {@code null} where unknown
     */
    public record GearReimbursement(
            int id,
            String memberName,
            String description,
            long amountCents,
            @Nullable LocalDate paidOn) {
        static GearReimbursement of(FinanceReimbursement reimbursement) {
            return new GearReimbursement(
                    reimbursement.id(),
                    reimbursement.memberName(),
                    reimbursement.description(),
                    reimbursement.amountCents(),
                    reimbursement.paidOn());
        }
    }

    /** @param budgetId the budget to order it against, or {@code null} for none */
    public record ProcurementBudgetRequest(@Nullable Integer budgetId) {}

    /** @param reimbursementId the paid reimbursement that paid for its gear */
    public record ProcurementReimbursementRequest(int reimbursementId) {}

    /**
     * The invoice an order was bought on. Whoever does not read it in the finances sees its state only: everything
     * else is left out.
     *
     * @param status          where it stands; in the inbox it is handed in and not checked yet
     * @param procurements    how many orders name it, this one included
     * @param readable        whether the caller reads it, and so gets the rest
     * @param id              the invoice, or {@code null} for a caller who does not read it
     * @param invoiceNumber   the number printed on it, or {@code null} for a caller who does not read it
     * @param counterpartyName who it is from, or {@code null} for a caller who does not read it
     * @param amountCents     its gross amount, or {@code null} for a caller who does not read it or while unknown
     */
    public record ProcurementInvoice(
            InvoiceStatus status,
            int procurements,
            boolean readable,
            @Nullable Integer id,
            @Nullable String invoiceNumber,
            @Nullable String counterpartyName,
            @Nullable Long amountCents) {

        static ProcurementInvoice of(LinkedInvoice linked) {
            var invoice = linked.named().invoice();
            if (!linked.named().readable()) {
                return new ProcurementInvoice(invoice.status(), linked.procurements(), false, null, null, null, null);
            }
            return new ProcurementInvoice(
                    invoice.status(),
                    linked.procurements(),
                    true,
                    invoice.id(),
                    invoice.invoiceNumber(),
                    invoice.counterpartyName(),
                    invoice.amountCents());
        }
    }

    /**
     * An order as the invoice it was bought on lists it.
     *
     * @param memberName who it is for, empty for an order for the store
     * @param priceCents what it cost in euro cents, or {@code null} while no price is known
     * @param fulfilled  whether it was delivered
     */
    public record InvoiceProcurement(
            int id,
            String inventoryName,
            @Nullable String sizeLabel,
            String memberName,
            @Nullable Long priceCents,
            boolean fulfilled) {}

    /** @param priceCents what it cost in euro cents, or {@code null} when it is not known */
    public record ProcurementPriceRequest(@Nullable Long priceCents) {}

    /** @param invoiceId the incoming invoice it was bought on, open or paid */
    public record ProcurementInvoiceRequest(int invoiceId) {}

    /**
     * @param procurementIds the procurements that were bought on the invoice
     * @param invoiceId      the incoming invoice
     */
    public record ProcurementsInvoiceRequest(@Nullable List<Integer> procurementIds, int invoiceId) {}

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

    /**
     * @param inventoryId the inventory the pieces are for
     * @param notes       the note every procurement carries
     * @param owner       whose pieces they bring; required for a mixed inventory, otherwise it follows the type
     * @param lines       the sizes, quantities and prices per piece
     */
    public record CreateStorageProcurementRequest(
            int inventoryId,
            @Nullable String notes,
            @Nullable ItemOwner owner,
            @Nullable List<StorageProcurementLine> lines) {}

    /**
     * @param sizeId     the size, or {@code null} where the inventory has none
     * @param quantity   how many pieces, between 1 and 100
     * @param priceCents what one piece cost in euro cents, or {@code null} while no price is known
     */
    public record StorageProcurementLine(
            @Nullable Integer sizeId,
            int quantity,
            @Nullable Long priceCents) {}
}

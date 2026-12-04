/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.RouteSupport;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.inventory.entity.CheckItemRequest;
import dev.chojo.ember.feature.inventory.entity.CheckResult;
import dev.chojo.ember.feature.inventory.entity.EnrichedCheckDetail;
import dev.chojo.ember.feature.inventory.entity.InventoryCheck;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.ItemCheckHistoryEntry;
import dev.chojo.ember.feature.inventory.entity.ItemCorrection;
import dev.chojo.ember.feature.inventory.entity.ItemLastCheck;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.MemberCheckSummary;
import dev.chojo.ember.feature.inventory.service.InventoryCheckService;
import dev.chojo.ember.feature.inventory.service.InventoryCheckService.MemberCheckState;
import dev.chojo.ember.feature.inventory.service.InventoryContainerService;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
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

/**
 * Routes for inventory check operations including starting, locking, recording item checks,
 * and completing inventory checks with result summaries.
 */
@Singleton
public class InventoryCheckRoutes implements Routes {
    private final InventoryCheckService checkService;
    private final InventoryService inventoryService;
    private final InventoryContainerService containerService;
    private final StationMemberService memberService;
    private final MemberIdentityFactory memberIdentityFactory;

    @Inject
    public InventoryCheckRoutes(
            InventoryCheckService checkService,
            InventoryService inventoryService,
            InventoryContainerService containerService,
            StationMemberService memberService,
            MemberIdentityFactory memberIdentityFactory) {
        this.checkService = checkService;
        this.inventoryService = inventoryService;
        this.containerService = containerService;
        this.memberService = memberService;
        this.memberIdentityFactory = memberIdentityFactory;
    }

    /**
     * Asserts the given container belongs to the caller's station.
     */
    private void verifyContainerInStation(int containerId, StationSession session) {
        var container =
                containerService.findById(containerId).orElseThrow(InventoryRefusal.CONTAINER_NOT_HERE_ON_CHECK::raise);
        RouteSupport.requireSameStation(session.user(), container.stationId());
    }

    /**
     * Asserts the given item's inventory belongs to the caller's station.
     */
    private void verifyItemInStation(int itemId, StationSession session) {
        var item = inventoryService.findItemById(itemId).orElseThrow(InventoryRefusal.ITEM_NOT_HERE_ON_CHECK::raise);
        var inventory = inventoryService
                .findById(item.inventoryId())
                .orElseThrow(InventoryRefusal.INVENTORY_NOT_HERE_BEHIND_CHECKED_ITEM::raise);
        RouteSupport.requireSameStation(session.user(), inventory.stationId());
    }

    /**
     * Asserts the given inventory belongs to the caller's station.
     */
    private void verifyInventoryInStation(int inventoryId, StationSession session) {
        var inventory =
                inventoryService.findById(inventoryId).orElseThrow(InventoryRefusal.INVENTORY_NOT_HERE_ON_CHECK::raise);
        RouteSupport.requireSameStation(session.user(), inventory.stationId());
    }

    /**
     * Asserts the given member belongs to the caller's station.
     */
    private void verifyMemberInStation(int memberId, StationSession session) {
        var member = memberService.findById(memberId).orElseThrow(InventoryRefusal.MEMBER_NOT_HERE_ON_CHECK::raise);
        RouteSupport.requireSameStation(session.user(), member.stationId());
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/inventory-checks",
                this::overview,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.post(
                prefix + "/inventory-checks/{memberId}/start",
                this::startCheck,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.post(
                prefix + "/inventory-checks/{memberId}/complete",
                this::completeCheck,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.post(
                prefix + "/inventory-checks/{memberId}/cancel",
                this::cancelCheck,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.get(
                prefix + "/inventory-checks/{memberId}/last",
                this::lastCheck,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.put(
                prefix + "/inventory-checks/{memberId}/assign",
                this::assignItem,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.put(
                prefix + "/inventory-checks/{memberId}/unassign",
                this::unassignItem,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.post(
                prefix + "/inventory-checks/{memberId}/create-assign",
                this::createAndAssign,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.post(
                prefix + "/inventory-checks/{memberId}/correct",
                this::correctItem,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.get(
                prefix + "/inventory-checks/next",
                this::nextMember,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_MEMBER_CHECKS);
        routes.get(
                prefix + "/inventory-checks/container/{containerId}/expected",
                this::containerExpectedItems,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_CONTAINER_CHECKS);
        routes.get(
                prefix + "/inventory-checks/container/{containerId}/last-results",
                this::containerLastItemResults,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_CONTAINER_CHECKS);
        routes.get(
                prefix + "/inventory-checks/item/{itemId}/history",
                this::itemCheckHistory,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_CHECKS);
        routes.post(
                prefix + "/inventory-checks/container/{containerId}/complete",
                this::completeContainerCheck,
                StationPermission.INVENTORY_CHECK,
                StationModule.INVENTORY_CONTAINER_CHECKS);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/container/{containerId}/expected",
            methods = HttpMethod.GET,
            summary = "List the items expected inside a container for a check",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "containerId", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "deep", type = Boolean.class),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryItem[].class)))
    private void containerExpectedItems(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int containerId = pathInt(ctx, "containerId");
        verifyContainerInStation(containerId, session);
        boolean deep = "true".equalsIgnoreCase(ctx.queryParam("deep"));
        ctx.json(checkService.expectedContainerItems(containerId, deep));
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/container/{containerId}/last-results",
            methods = HttpMethod.GET,
            summary = "Latest check result per item currently in the container",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "containerId", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "deep", type = Boolean.class),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ItemLastCheck[].class)))
    private void containerLastItemResults(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int containerId = pathInt(ctx, "containerId");
        verifyContainerInStation(containerId, session);
        boolean deep = "true".equalsIgnoreCase(ctx.queryParam("deep"));
        ctx.json(checkService.lastCheckForContainerItems(containerId, deep));
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/item/{itemId}/history",
            methods = HttpMethod.GET,
            summary = "All recorded check results for a single item, newest-first",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "itemId", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = ItemCheckHistoryEntry[].class)))
    private void itemCheckHistory(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int itemId = pathInt(ctx, "itemId");
        verifyItemInStation(itemId, session);
        ctx.json(checkService.findCheckHistoryForItem(itemId));
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/container/{containerId}/complete",
            methods = HttpMethod.POST,
            summary = "Complete a container-scope inventory check",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "containerId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CompleteContainerCheckRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = InventoryCheck.class)))
    private void completeContainerCheck(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int containerId = pathInt(ctx, "containerId");
        verifyContainerInStation(containerId, session);
        var request = ctx.bodyAsClass(CompleteContainerCheckRequest.class);
        if (request.items() == null) {
            throw InventoryRefusal.CONTAINER_CHECK_WITHOUT_ITEMS.raise();
        }
        List<CheckItemRequest> items = request.items().stream()
                .map(i -> new CheckItemRequest(
                        i.itemId(), i.inventoryId(), i.result(), Objects.requireNonNullElse(i.note(), "")))
                .toList();
        var check = checkService.completeContainerCheck(
                session.stationId(), containerId, session.member().id(), request.deep(), items);
        ctx.status(HttpStatus.CREATED).json(check);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks",
            methods = HttpMethod.GET,
            summary = "Get inventory check overview for the current station",
            tags = {"Inventory Checks"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = EnrichedCheckSummary[].class)))
    private void overview(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var summaries = checkService.getCheckOverview(session.stationId());
        var enriched = summaries.stream()
                .map(s -> new EnrichedCheckSummary(s, memberIdentityFactory.local(session.stationId(), s.memberId())))
                .toList();
        ctx.json(enriched);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/{memberId}/start",
            methods = HttpMethod.POST,
            summary = "Start an inventory check for a member",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberCheckState.class)))
    private void startCheck(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        verifyMemberInStation(memberId, session);
        var state = checkService.startCheck(
                session.stationId(), memberId, session.member().id());
        ctx.json(state);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/{memberId}/complete",
            methods = HttpMethod.POST,
            summary = "Complete an inventory check for a member",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CompleteCheckRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = InventoryCheck.class)))
    private void completeCheck(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        verifyMemberInStation(memberId, session);
        var request = ctx.bodyAsClass(CompleteCheckRequest.class);

        if (request.items() == null || request.items().isEmpty()) {
            throw InventoryRefusal.MEMBER_CHECK_WITHOUT_ITEMS.raise();
        }

        List<CheckItemRequest> items = request.items().stream()
                .map(i -> new CheckItemRequest(
                        i.itemId(), i.inventoryId(), i.result(), Objects.requireNonNullElse(i.note(), "")))
                .toList();

        var check = checkService.completeCheck(
                session.stationId(), memberId, session.member().id(), items);
        ctx.status(HttpStatus.CREATED).json(check);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/{memberId}/cancel",
            methods = HttpMethod.POST,
            summary = "Cancel an inventory check for a member",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void cancelCheck(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        verifyMemberInStation(memberId, session);
        checkService.cancelCheck(memberId, session.member().id());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/{memberId}/last",
            methods = HttpMethod.GET,
            summary = "Get the last inventory check for a member",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = EnrichedCheckDetail.class)),
                @OpenApiResponse(status = "404")
            })
    private void lastCheck(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        verifyMemberInStation(memberId, session);
        var detail = checkService.lastCheckDetail(memberId);
        if (detail.isEmpty()) throw InventoryRefusal.NO_CHECK_YET_FOR_MEMBER.raise();
        ctx.json(detail.get());
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/{memberId}/assign",
            methods = HttpMethod.PUT,
            summary = "Assign an item during an inventory check",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AssignItemRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberCheckState.class)))
    private void assignItem(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        verifyMemberInStation(memberId, session);
        var request = ctx.bodyAsClass(AssignItemRequest.class);
        String memberName = NameParts.of(session.user().account()).called();
        Integer swappedOutItemId = request.oldItemId();
        inventoryService.requireOnStation(request.newItemId(), session.stationId());
        if (swappedOutItemId != null && swappedOutItemId > 0) {
            inventoryService.requireOnStation(swappedOutItemId, session.stationId());
            inventoryService.assignItem(swappedOutItemId, null, null);
        }
        inventoryService.assignItem(request.newItemId(), memberId, memberName);
        var state = checkService.startCheck(
                session.stationId(), memberId, session.member().id());
        ctx.json(state);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/{memberId}/unassign",
            methods = HttpMethod.PUT,
            summary = "Unassign an item during an inventory check",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = UnassignItemRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberCheckState.class)))
    private void unassignItem(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        verifyMemberInStation(memberId, session);
        var request = ctx.bodyAsClass(UnassignItemRequest.class);
        inventoryService.requireOnStation(request.itemId(), session.stationId());
        inventoryService.assignItem(request.itemId(), null, null, request.backToLastBox());
        var state = checkService.startCheck(
                session.stationId(), memberId, session.member().id());
        ctx.json(state);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/{memberId}/create-assign",
            methods = HttpMethod.POST,
            summary = "Create a new item and assign it during an inventory check",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CreateAndAssignRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = MemberCheckState.class)))
    private void createAndAssign(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        verifyMemberInStation(memberId, session);
        var request = ctx.bodyAsClass(CreateAndAssignRequest.class);
        String memberName = NameParts.of(session.user().account()).called();

        verifyInventoryInStation(request.inventoryId(), session);
        Integer oldItemId = request.oldItemId();
        if (oldItemId != null && oldItemId > 0) {
            inventoryService.requireOnStation(oldItemId, session.stationId());
            inventoryService.assignItem(oldItemId, null, null);
        }

        inventoryService.createAndHandOut(request.inventoryId(), request.sizeId(), memberId, memberName);

        var state = checkService.startCheck(
                session.stationId(), memberId, session.member().id());
        ctx.status(HttpStatus.CREATED).json(state);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/{memberId}/correct",
            methods = HttpMethod.POST,
            summary = "Correct which piece a member is recorded as holding",
            tags = {"Inventory Checks"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CorrectItemRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberCheckState.class)))
    private void correctItem(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int memberId = pathInt(ctx, "memberId");
        verifyMemberInStation(memberId, session);
        var request = ctx.bodyAsClass(CorrectItemRequest.class);
        verifyInventoryInStation(request.inventoryId(), session);

        checkService.correct(memberId, request.toCorrection());

        var state = checkService.startCheck(
                session.stationId(), memberId, session.member().id());
        ctx.json(state);
    }

    @OpenApi(
            path = "/api/v1/inventory-checks/next",
            methods = HttpMethod.GET,
            summary = "Get the next member for an inventory check",
            tags = {"Inventory Checks"},
            queryParams = @OpenApiParam(name = "currentMemberId", type = Integer.class),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = NextMemberResponse.class)))
    private void nextMember(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int currentMemberId =
                ctx.queryParamAsClass("currentMemberId", Integer.class).getOrDefault(0);
        boolean teamOnly = ctx.queryParamAsClass("teamOnly", Boolean.class).getOrDefault(false);
        var next = checkService.nextMember(session.stationId(), currentMemberId, teamOnly);
        ctx.json(new NextMemberResponse(next.orElse(null)));
    }

    public record EnrichedCheckSummary(
            int memberId,
            String firstName,
            String lastName,
            @Nullable Instant lastCheckedAt,
            @Nullable String checkerFirstName,
            @Nullable String checkerLastName,
            boolean locked,
            @Nullable Integer lockedBy,
            @Nullable String lockerFirstName,
            @Nullable String lockerLastName,
            StationUserType userType,
            MemberIdentity identity) {
        EnrichedCheckSummary(MemberCheckSummary s, MemberIdentity identity) {
            this(
                    s.memberId(),
                    s.firstName(),
                    s.lastName(),
                    s.lastCheckedAt(),
                    s.checkerFirstName(),
                    s.checkerLastName(),
                    s.locked(),
                    s.lockedBy(),
                    s.lockerFirstName(),
                    s.lockerLastName(),
                    s.userType(),
                    identity);
        }
    }

    public record CompleteCheckRequest(List<CheckItemResult> items) {}

    public record CompleteContainerCheckRequest(boolean deep, List<CheckItemResult> items) {}

    public record CheckItemResult(
            @Nullable Integer itemId,
            @Nullable Integer inventoryId,
            CheckResult result,
            @Nullable String note) {}

    public record AssignItemRequest(int newItemId, @Nullable Integer oldItemId) {}

    /**
     * Takes a piece back from the member being checked.
     *
     * @param itemId        the piece
     * @param backToLastBox what was answered about the box it lay in before it was handed out: yes puts
     *                      it there, no forgets that box, left out means nothing was asked
     */
    public record UnassignItemRequest(int itemId, @Nullable Boolean backToLastBox) {}

    public record CreateAndAssignRequest(
            int inventoryId,
            @Nullable Integer sizeId,
            @Nullable Integer oldItemId) {}

    /**
     * What a check found the member holding, as it arrives over the wire.
     *
     * @param inventoryId  the inventory both pieces sit in
     * @param oldItemId    the piece wrongly on the member's record, or {@code null} where they were
     *                     recorded as holding nothing
     * @param pickedItemId a piece from the free stock, or {@code null} to make a new one
     * @param sizeId       the size of a new piece
     * @param ownerKind    who owns a new piece, which only a mixed inventory has to be given
     * @param internalId   the number on a new piece
     * @param metadata     the inventory's own fields for a new piece
     */
    public record CorrectItemRequest(
            int inventoryId,
            @Nullable Integer oldItemId,
            @Nullable Integer pickedItemId,
            @Nullable Integer sizeId,
            @Nullable ItemOwner ownerKind,
            @Nullable String internalId,
            @Nullable InventoryItemMetadata metadata) {
        ItemCorrection toCorrection() {
            return new ItemCorrection(inventoryId, oldItemId, pickedItemId, sizeId, ownerKind, internalId, metadata);
        }
    }

    public record NextMemberResponse(@Nullable Integer memberId) {}
}

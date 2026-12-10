/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.InventoryShare;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.service.InventoryShareOverviewService;
import dev.chojo.ember.feature.lending.service.InventoryShareOverviewService.ShareDetail;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.InventoryShareService.ShareChange;
import dev.chojo.ember.feature.lending.service.InventoryShareService.ShareGroup;
import dev.chojo.ember.feature.lending.service.LendingOfferService;
import dev.chojo.ember.feature.lending.service.LendingOfferService.OfferProduct;
import dev.chojo.ember.feature.lending.service.LendingOfferService.OfferSummary;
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

import java.util.List;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * What this station puts on offer to its lending partners. Nothing is offered until one of these
 * rows allows it, and the narrowest row wins, so an inventory can go out with a single item kept back.
 */
@Singleton
public class InventoryShareRoutes implements Routes {

    private final InventoryShareService service;
    private final InventoryShareOverviewService overviewService;
    private final LendingOfferService offerService;

    @Inject
    public InventoryShareRoutes(
            InventoryShareService service,
            InventoryShareOverviewService overviewService,
            LendingOfferService offerService) {
        this.service = service;
        this.overviewService = overviewService;
        this.offerService = offerService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/lending/offer",
                this::offer,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/offer/summary",
                this::offerSummary,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/shares",
                this::listShares,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/shares/inventory/{inventoryId}",
                this::getInventoryShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                prefix + "/lending/shares/bulk",
                this::setSharesInBulk,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                prefix + "/lending/shares/inventory/{inventoryId}",
                this::setInventoryShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.delete(
                prefix + "/lending/shares/inventory/{inventoryId}",
                this::deleteInventoryShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/shares/art/{artId}",
                this::getArtShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                prefix + "/lending/shares/art/{artId}",
                this::setArtShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.delete(
                prefix + "/lending/shares/art/{artId}",
                this::deleteArtShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/shares/item/{itemId}",
                this::getItemShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                prefix + "/lending/shares/item/{itemId}",
                this::setItemShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.delete(
                prefix + "/lending/shares/item/{itemId}",
                this::deleteItemShare,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/offer",
            methods = HttpMethod.GET,
            summary =
                    "The station's own offer for one level, product by product, read as one borrower of it where asked",
            queryParams = {
                @OpenApiParam(
                        name = "audience",
                        type = LendingAudience.class,
                        description = "The level the rules are for, partners where it is missing"),
                @OpenApiParam(
                        name = "partnerId",
                        type = Integer.class,
                        description = "A partnership to read the partner offer through"),
                @OpenApiParam(
                        name = "viewAs",
                        type = Boolean.class,
                        description = "Read the offer of members or the public as one of them sees it")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = OfferProduct[].class)))
    private void offer(Context ctx) {
        var session = StationSession.from(ctx);
        String partner = ctx.queryParam("partnerId");
        Integer partnerId;
        try {
            partnerId = partner == null || partner.isBlank() ? null : Integer.valueOf(partner);
        } catch (NumberFormatException e) {
            throw FederationRefusal.LENDING_PARTNER_NOT_A_NUMBER.raise();
        }
        ctx.json(offerService.offer(
                session.stationId(),
                LendingAudienceParam.of(ctx),
                partnerId,
                Boolean.parseBoolean(ctx.queryParam("viewAs"))));
    }

    @OpenApi(
            path = "/api/v1/lending/offer/summary",
            methods = HttpMethod.GET,
            summary = "How many products the station offers, and how many lack a text or a photo",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = OfferSummary.class)))
    private void offerSummary(Context ctx) {
        ctx.json(offerService.summary(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/lending/shares",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ShareDetail[].class)))
    private void listShares(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(overviewService.overview(session.stationId(), LendingAudienceParam.of(ctx)));
    }

    @OpenApi(
            path = "/api/v1/lending/shares/inventory/{inventoryId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ShareSetting.class)))
    private void getInventoryShare(Context ctx) {
        var session = StationSession.from(ctx);
        int inventoryId = pathInt(ctx, "inventoryId");
        ctx.json(service.findForInventory(session.stationId(), LendingAudienceParam.of(ctx), inventoryId)
                .map(this::toSetting)
                .orElseGet(ShareSetting::unshared));
    }

    @OpenApi(
            path = "/api/v1/lending/shares/art/{artId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ShareSetting.class)))
    private void getArtShare(Context ctx) {
        var session = StationSession.from(ctx);
        int artId = pathInt(ctx, "artId");
        ctx.json(service.findForArt(session.stationId(), LendingAudienceParam.of(ctx), artId)
                .map(this::toSetting)
                .orElseGet(ShareSetting::unshared));
    }

    @OpenApi(
            path = "/api/v1/lending/shares/item/{itemId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.GET,
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ShareSetting.class)))
    private void getItemShare(Context ctx) {
        var session = StationSession.from(ctx);
        int itemId = pathInt(ctx, "itemId");
        ctx.json(service.findForItem(session.stationId(), LendingAudienceParam.of(ctx), itemId)
                .map(this::toSetting)
                .orElseGet(ShareSetting::unshared));
    }

    private ShareSetting toSetting(InventoryShare share) {
        return new ShareSetting(
                true,
                share.shareGrant(),
                share.shareScope(),
                service.findTargets(share.id()),
                service.findGroupTargets(share.id()));
    }

    @OpenApi(
            path = "/api/v1/lending/shares/inventory/{inventoryId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.PUT,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetShareRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ShareSetting.class)))
    private void setInventoryShare(Context ctx) {
        var session = StationSession.from(ctx);
        int inventoryId = pathInt(ctx, "inventoryId");
        var body = readBody(ctx);
        var share = service.setInventoryShare(
                session.stationId(),
                LendingAudienceParam.of(ctx),
                inventoryId,
                body.scope(),
                body.grant(),
                body.partnerIdList(),
                body.groups());
        ctx.json(toSetting(share));
    }

    @OpenApi(
            path = "/api/v1/lending/shares/art/{artId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.PUT,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetShareRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ShareSetting.class)))
    private void setArtShare(Context ctx) {
        var session = StationSession.from(ctx);
        int artId = pathInt(ctx, "artId");
        var body = readBody(ctx);
        var share = service.setArtShare(
                session.stationId(),
                LendingAudienceParam.of(ctx),
                artId,
                body.scope(),
                body.grant(),
                body.partnerIdList(),
                body.groups());
        ctx.json(toSetting(share));
    }

    @OpenApi(
            path = "/api/v1/lending/shares/item/{itemId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.PUT,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SetShareRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ShareSetting.class)))
    private void setItemShare(Context ctx) {
        var session = StationSession.from(ctx);
        int itemId = pathInt(ctx, "itemId");
        var body = readBody(ctx);
        var share = service.setItemShare(
                session.stationId(),
                LendingAudienceParam.of(ctx),
                itemId,
                body.scope(),
                body.grant(),
                body.partnerIdList(),
                body.groups());
        ctx.json(toSetting(share));
    }

    @OpenApi(
            path = "/api/v1/lending/shares/inventory/{inventoryId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteInventoryShare(Context ctx) {
        var session = StationSession.from(ctx);
        service.removeInventoryShare(session.stationId(), LendingAudienceParam.of(ctx), pathInt(ctx, "inventoryId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/lending/shares/art/{artId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteArtShare(Context ctx) {
        var session = StationSession.from(ctx);
        service.removeArtShare(session.stationId(), LendingAudienceParam.of(ctx), pathInt(ctx, "artId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/lending/shares/item/{itemId}",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.DELETE,
            responses = @OpenApiResponse(status = "204"))
    private void deleteItemShare(Context ctx) {
        var session = StationSession.from(ctx);
        service.removeItemShare(session.stationId(), LendingAudienceParam.of(ctx), pathInt(ctx, "itemId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/lending/shares/bulk",
            queryParams =
                    @OpenApiParam(
                            name = "audience",
                            type = LendingAudience.class,
                            description = "The level the rules are for, partners where it is missing"),
            methods = HttpMethod.PUT,
            summary = "Changes several offers at once: all are saved, or none where one is refused",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BulkShareRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void setSharesInBulk(Context ctx) {
        var body = ctx.bodyAsClass(BulkShareRequest.class);
        service.applyAll(StationSession.from(ctx).stationId(), LendingAudienceParam.of(ctx), body.changeList());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * Several offer changes at once.
     *
     * @param changes the changes, applied in order
     */
    public record BulkShareRequest(@Nullable List<ShareChange> changes) {
        /** The changes, none where the list is missing. */
        public List<ShareChange> changeList() {
            return changes != null ? changes : List.of();
        }
    }

    private SetShareRequest readBody(Context ctx) {
        var body = ctx.bodyAsClass(SetShareRequest.class);
        if (body.grant() == null) throw FederationRefusal.SHARE_GRANT_MISSING.raise();
        if (body.scope() == null) throw FederationRefusal.SHARE_SCOPE_MISSING.raise();
        return body;
    }

    /**
     * A sharing decision as written from the interface.
     *
     * @param grant      whether the gear goes on offer or is held back
     * @param scope      whether the row reaches every partner or the named ones
     * @param partnerIds the partners it names, read only when the scope is the narrow one
     * @param groups     the federation groups it targets, each with its own grant, read only when the scope is
     *                   the narrow one; absent for none
     */
    public record SetShareRequest(
            ShareGrant grant,
            ShareScope scope,
            List<Integer> partnerIds,
            @Nullable List<ShareGroup> groups) {
        public List<Integer> partnerIdList() {
            return partnerIds != null ? partnerIds : List.of();
        }
    }

    /**
     * What is currently set for one inventory or one item.
     *
     * @param groups the federation groups it targets, each with its grant
     */
    public record ShareSetting(
            boolean shared,
            @Nullable ShareGrant grant,
            @Nullable ShareScope scope,
            List<Integer> partnerIds,
            List<ShareGroup> groups) {
        static ShareSetting unshared() {
            return new ShareSetting(false, null, null, List.of(), List.of());
        }
    }
}

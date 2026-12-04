/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.auth.InstancePermission;
import dev.chojo.ember.api.auth.StepUpCategory;
import dev.chojo.ember.feature.inventory.service.InventoryIdSettings;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * The instance setting on ids of pieces, under {@code /api/v1/admin/inventory/ids}, for the instance's
 * administrators.
 */
@Singleton
public class InventoryIdAdminRoutes implements Routes {
    private final InventoryIdSettings settings;

    @Inject
    public InventoryIdAdminRoutes(InventoryIdSettings settings) {
        this.settings = settings;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/admin/inventory/ids", this::get, InstancePermission.ADMINISTRATOR);
        routes.put(
                prefix + "/admin/inventory/ids",
                this::update,
                InstancePermission.ADMINISTRATOR,
                StepUpCategory.INSTANCE_CONFIG);
    }

    @OpenApi(
            path = "/api/v1/admin/inventory/ids",
            methods = HttpMethod.GET,
            summary = "Get whether ids of pieces are unique across the instance, with the ids already taken twice",
            tags = {"Admin"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryIdSetting.class)))
    private void get(Context ctx) {
        ctx.json(current());
    }

    @OpenApi(
            path = "/api/v1/admin/inventory/ids",
            methods = HttpMethod.PUT,
            summary = "Set whether ids of pieces are unique across the instance",
            tags = {"Admin"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = InventoryIdSettingRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InventoryIdSetting.class)))
    private void update(Context ctx) {
        var request = ctx.bodyAsClass(InventoryIdSettingRequest.class);
        settings.setUniqueAcrossInstance(request.uniqueAcrossInstance());
        ctx.json(current());
    }

    private InventoryIdSetting current() {
        return new InventoryIdSetting(settings.uniqueAcrossInstance(), settings.idsTakenTwiceAcrossInstance());
    }

    /**
     * The instance setting on ids of pieces.
     *
     * @param uniqueAcrossInstance whether no id may appear twice across all stations and inventories
     * @param idsTakenTwice        how many ids more than one piece of the instance carries already, which
     *                             turning the setting on leaves in place
     */
    public record InventoryIdSetting(boolean uniqueAcrossInstance, int idsTakenTwice) {}

    /**
     * A change of the instance setting on ids of pieces.
     *
     * @param uniqueAcrossInstance whether no id may appear twice across all stations and inventories
     */
    public record InventoryIdSettingRequest(boolean uniqueAcrossInstance) {}
}

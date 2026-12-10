/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.entity.RentalField;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.service.RentalSettingsService;
import dev.chojo.ember.feature.lending.service.RentalSettingsService.FieldChange;
import dev.chojo.ember.feature.lending.service.RentalSettingsService.SettingsChange;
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

/** How a station rents gear out to the public, and the questions it asks its guests. */
@Singleton
public class LendingRentalRoutes implements Routes {

    private final RentalSettingsService service;

    @Inject
    public LendingRentalRoutes(RentalSettingsService service) {
        this.service = service;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/lending/rental";
        routes.get(
                base + "/settings",
                this::settings,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.put(
                base + "/settings",
                this::update,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.get(
                base + "/fields",
                this::fields,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.post(
                base + "/fields",
                this::addField,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.put(
                base + "/fields/order",
                this::reorder,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.put(
                base + "/fields/{fieldId}",
                this::updateField,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.delete(
                base + "/fields/{fieldId}",
                this::deleteField,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
    }

    @OpenApi(
            path = "/api/v1/lending/rental/settings",
            methods = HttpMethod.GET,
            summary = "How the station rents gear out to the public, and whether it can open the rental",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = SettingsView.class)))
    private void settings(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        ctx.json(new SettingsView(
                service.settings(stationId), service.canOpen(stationId), service.longestRetentionDays()));
    }

    @OpenApi(
            path = "/api/v1/lending/rental/settings",
            methods = HttpMethod.PUT,
            summary = "Writes how the station rents gear out to the public",
            description =
                    "Replaces every setting: a field left out takes its default, and a missing `enabled` closes the rental.",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SettingsChange.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = SettingsView.class)))
    private void update(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        var saved = service.update(stationId, ctx.bodyAsClass(SettingsChange.class));
        ctx.json(new SettingsView(saved, service.canOpen(stationId), service.longestRetentionDays()));
    }

    @OpenApi(
            path = "/api/v1/lending/rental/fields",
            methods = HttpMethod.GET,
            summary = "The questions the station asks every guest",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = RentalField[].class)))
    private void fields(Context ctx) {
        ctx.json(service.fields(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/lending/rental/fields",
            methods = HttpMethod.POST,
            summary = "Adds a question for guests",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FieldChange.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = RentalField.class)))
    private void addField(Context ctx) {
        var field = service.addField(StationSession.from(ctx).stationId(), ctx.bodyAsClass(FieldChange.class));
        ctx.status(HttpStatus.CREATED).json(field);
    }

    @OpenApi(
            path = "/api/v1/lending/rental/fields/{fieldId}",
            methods = HttpMethod.PUT,
            summary = "Rewrites a question for guests",
            pathParams = @OpenApiParam(name = "fieldId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FieldChange.class)),
            responses = @OpenApiResponse(status = "204"))
    private void updateField(Context ctx) {
        service.updateField(
                StationSession.from(ctx).stationId(), pathInt(ctx, "fieldId"), ctx.bodyAsClass(FieldChange.class));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/lending/rental/fields/{fieldId}",
            methods = HttpMethod.DELETE,
            summary = "Removes a question for guests",
            pathParams = @OpenApiParam(name = "fieldId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void deleteField(Context ctx) {
        service.deleteField(StationSession.from(ctx).stationId(), pathInt(ctx, "fieldId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/lending/rental/fields/order",
            methods = HttpMethod.PUT,
            summary = "Writes the order of the questions for guests",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FieldOrder.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reorder(Context ctx) {
        var order = ctx.bodyAsClass(FieldOrder.class);
        service.reorderFields(StationSession.from(ctx).stationId(), order.fieldIdList());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * The rental settings with whether the station can open the rental now.
     *
     * @param settings the settings
     * @param canOpen              whether the station can send mail, which opening needs
     * @param longestRetentionDays the most days the instance lets a station keep its guests
     */
    public record SettingsView(RentalSettings settings, boolean canOpen, int longestRetentionDays) {}

    /**
     * The questions for guests in their new order.
     *
     * @param fieldIds the questions, first first
     */
    public record FieldOrder(@Nullable List<Integer> fieldIds) {
        /** The questions, none where the list is missing. */
        public List<Integer> fieldIdList() {
            return fieldIds != null ? fieldIds : List.of();
        }
    }
}

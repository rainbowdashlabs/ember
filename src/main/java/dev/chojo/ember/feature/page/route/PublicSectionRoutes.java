/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.page.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.PageRefusal;
import dev.chojo.ember.feature.page.entity.PublicSection;
import dev.chojo.ember.feature.page.service.PublicSectionService;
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
import java.util.Locale;

/**
 * The built-in pages of the public site as the page list arranges them, and the one order they share with the
 * station's own top-level pages.
 *
 * <p>Reading them is open to whoever edits pages. Moving and renaming is for page managers, like moving a page.
 * Showing or hiding one sets a switch that was set elsewhere before, so it asks the permission that guards that
 * switch: general station settings for the blog, the calendar, the waiting list and the wiki, managing lending for
 * the rental. Each entry carries whether the caller may switch it, so the list can offer the switch only to them.
 *
 * <p>The paths sit under {@code /pages/site} so that none of them can be read as a page id.
 */
@Singleton
public class PublicSectionRoutes implements Routes {
    private final PublicSectionService sections;

    @Inject
    public PublicSectionRoutes(PublicSectionService sections) {
        this.sections = sections;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/pages/site/sections", this::list, StationPermission.PAGE_EDIT);
        routes.put(prefix + "/pages/site/order", this::reorder, StationPermission.PAGE_MANAGER);
        routes.put(prefix + "/pages/site/sections/{section}/title", this::rename, StationPermission.PAGE_MANAGER);
        routes.put(prefix + "/pages/site/sections/{section}/shown", this::setShown, StationPermission.PAGE_EDIT);
    }

    @OpenApi(
            path = "/api/v1/pages/site/sections",
            summary = "List the built-in pages of the public site",
            methods = HttpMethod.GET,
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = PublicSectionResponse[].class)))
    private void list(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(sections.sections(session.stationId()).stream()
                .map(entry -> new PublicSectionResponse(
                        entry.section(),
                        entry.title(),
                        entry.sortOrder(),
                        entry.shown(),
                        entry.hideable(),
                        entry.hideable() && session.hasPermission(switchPermission(entry.section()))))
                .toList());
    }

    @OpenApi(
            path = "/api/v1/pages/site/order",
            summary = "Put the top-level pages and built-in pages into one order",
            methods = HttpMethod.PUT,
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SiteOrderRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reorder(Context ctx) {
        var request = ctx.bodyAsClass(SiteOrderRequest.class);
        List<PublicSectionService.OrderEntry> order = request.entries() == null
                ? null
                : request.entries().stream()
                        .map(entry -> entry == null
                                ? null
                                : new PublicSectionService.OrderEntry(entry.pageId(), entry.section()))
                        .toList();
        sections.reorder(StationSession.from(ctx).stationId(), order);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/pages/site/sections/{section}/title",
            summary = "Give a built-in page of the public site its own name",
            methods = HttpMethod.PUT,
            pathParams = @OpenApiParam(name = "section", type = PublicSection.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SectionTitleRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void rename(Context ctx) {
        var request = ctx.bodyAsClass(SectionTitleRequest.class);
        sections.rename(StationSession.from(ctx).stationId(), section(ctx), request.title());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/pages/site/sections/{section}/shown",
            summary = "Show or hide a built-in page of the public site",
            methods = HttpMethod.PUT,
            pathParams = @OpenApiParam(name = "section", type = PublicSection.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SectionShownRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void setShown(Context ctx) {
        var session = StationSession.from(ctx);
        var section = section(ctx);
        if (!session.hasPermission(switchPermission(section))) {
            throw GeneralRefusal.ROUTE_PERMISSION_MISSING.raise();
        }
        var request = ctx.bodyAsClass(SectionShownRequest.class);
        Boolean shown = request.shown();
        if (shown == null) throw PageRefusal.PUBLIC_SECTION_SHOWN_MISSING.raise();
        sections.setShown(session.stationId(), section, shown);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    private static PublicSection section(Context ctx) {
        try {
            return PublicSection.valueOf(ctx.pathParam("section").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw PageRefusal.PUBLIC_SECTION_NOT_AVAILABLE.raise();
        }
    }

    /**
     * The permission that guards the switch a built-in page is shown or hidden by.
     */
    static StationPermission switchPermission(PublicSection section) {
        return section == PublicSection.RENTAL
                ? StationPermission.INVENTORY_LENDING_MANAGER
                : StationPermission.STATION_GENERAL;
    }

    /**
     * A built-in page as the page list shows it.
     *
     * @param section   which one
     * @param title     its own name, null for the default
     * @param sortOrder its place among the top-level pages
     * @param shown     whether it is on the public site
     * @param hideable  whether it can be hidden at all
     * @param canSwitch whether the caller may show or hide it
     */
    record PublicSectionResponse(
            PublicSection section,
            @Nullable String title,
            int sortOrder,
            boolean shown,
            boolean hideable,
            boolean canSwitch) {}

    /**
     * The new order of the top-level pages, top first.
     *
     * @param entries each a page or a built-in page
     */
    record SiteOrderRequest(List<SiteOrderEntry> entries) {}

    /**
     * One place in the order: a page by its id or a built-in page, never both.
     *
     * @param pageId  the page, or null
     * @param section the built-in page, or null
     */
    record SiteOrderEntry(
            @Nullable Integer pageId, @Nullable PublicSection section) {}

    /**
     * A built-in page's own name, empty for the default.
     *
     * @param title the name
     */
    record SectionTitleRequest(@Nullable String title) {}

    /**
     * Whether a built-in page is on the public site.
     *
     * @param shown whether it is
     */
    record SectionShownRequest(@Nullable Boolean shown) {}
}

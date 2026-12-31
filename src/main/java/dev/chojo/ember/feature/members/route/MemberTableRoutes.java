/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.entity.MemberTable;
import dev.chojo.ember.feature.members.entity.MemberTable.MemberTableHeader;
import dev.chojo.ember.feature.members.entity.MemberTableColumn;
import dev.chojo.ember.feature.members.entity.MemberTablePeople;
import dev.chojo.ember.feature.members.entity.MemberTablePreset;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.service.FieldAccess;
import dev.chojo.ember.feature.members.service.FieldReader;
import dev.chojo.ember.feature.members.service.MemberTablePresetService;
import dev.chojo.ember.feature.members.service.MemberTableRenderer;
import dev.chojo.ember.feature.members.service.MemberTableService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.util.CsvWriter;
import dev.chojo.ember.util.DocumentName;
import dev.chojo.ember.util.DocumentPeriod;
import dev.chojo.ember.util.DocumentWord;
import dev.chojo.ember.util.ExportedDocument;
import dev.chojo.ember.util.SafeContentDisposition;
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

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * The register as a table of chosen columns, and the selections a station has saved.
 *
 * <p>The people are named by whoever is asking, because they are looking at a list they were already
 * allowed to see. The columns are not: what a reader may read is worked out here from their own
 * permissions, so naming a question they may not see gets them a table without it rather than a
 * refusal or a column of blanks.
 *
 * <p>The export is open to whoever may export members, and to a caretaker for the fields their groups look
 * after, as {@link FieldAccess#exporterFor(StationSession)} decides.
 */
@Singleton
public class MemberTableRoutes implements Routes {
    private final MemberTableService tableService;
    private final MemberTableRenderer renderer;
    private final MemberTablePresetService presets;
    private final StationService stationService;
    private final FieldAccess fieldAccess;

    @Inject
    public MemberTableRoutes(
            MemberTableService tableService,
            MemberTableRenderer renderer,
            MemberTablePresetService presets,
            StationService stationService,
            FieldAccess fieldAccess) {
        this.fieldAccess = fieldAccess;
        this.tableService = tableService;
        this.renderer = renderer;
        this.presets = presets;
        this.stationService = stationService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/member-table/columns", this::offerableColumns, StationPermission.MEMBER_LIST);
        routes.get(prefix + "/member-table/presets", this::listPresets, StationPermission.MEMBER_LIST);
        routes.put(prefix + "/member-table/presets", this::savePreset, StationPermission.MEMBER_FIELDS);
        routes.delete(prefix + "/member-table/presets/{id}", this::deletePreset, StationPermission.MEMBER_FIELDS);
        routes.post(prefix + "/member-table", this::draw, StationPermission.MEMBER_LIST);
        routes.get(prefix + "/member-table/export/columns", this::exportableColumns, StationPermission.MEMBER_LIST);
        routes.post(prefix + "/member-table/export.csv", this::exportCsv, StationPermission.MEMBER_LIST);
        routes.post(prefix + "/member-table/export.pdf", this::exportPdf, StationPermission.MEMBER_LIST);
    }

    @OpenApi(
            path = "/api/v1/member-table/export/columns",
            methods = HttpMethod.GET,
            summary = "List the columns this reader may export, none where they may not export at all",
            tags = {"Member Table"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberTableHeader[].class)))
    private void exportableColumns(Context ctx) {
        ctx.json(fieldAccess
                .exporterFor(StationSession.from(ctx))
                .map(tableService::offerableColumns)
                .orElse(List.of()));
    }

    @OpenApi(
            path = "/api/v1/member-table/columns",
            methods = HttpMethod.GET,
            summary = "List the columns this reader may draw a member table with",
            tags = {"Member Table"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberTableHeader[].class)))
    private void offerableColumns(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(tableService.offerableColumns(FieldReader.onMemberScreens(session)));
    }

    @OpenApi(
            path = "/api/v1/member-table/presets",
            methods = HttpMethod.GET,
            summary = "List the saved column selections of the station",
            tags = {"Member Table"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberTablePreset[].class)))
    private void listPresets(Context ctx) {
        ctx.json(presets.list(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/member-table/presets",
            methods = HttpMethod.PUT,
            summary = "Save a column selection under a name",
            tags = {"Member Table"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SavePresetRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberTablePreset.class)))
    private void savePreset(Context ctx) {
        var session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(SavePresetRequest.class);
        ctx.json(presets.save(session.stationId(), req.name(), req.columns()));
    }

    @OpenApi(
            path = "/api/v1/member-table/presets/{id}",
            methods = HttpMethod.DELETE,
            summary = "Delete a saved column selection",
            tags = {"Member Table"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {@OpenApiResponse(status = "204"), @OpenApiResponse(status = "404")})
    private void deletePreset(Context ctx) {
        int id = pathInt(ctx, "id");
        requireOwnedOrNotFound(ctx, id, presets::findById, MemberTablePreset::stationId);
        presets.delete(id, StationSession.from(ctx).stationId());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/member-table",
            methods = HttpMethod.POST,
            summary = "Draw a member table of chosen people and columns",
            tags = {"Member Table"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = MemberTableRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberTable.class)))
    private void draw(Context ctx) {
        ctx.json(tableOf(ctx, FieldReader.onMemberScreens(StationSession.from(ctx))));
    }

    @OpenApi(
            path = "/api/v1/member-table/export.csv",
            methods = HttpMethod.POST,
            summary = "Export a member table as CSV",
            tags = {"Member Table"},
            queryParams = @OpenApiParam(name = "separator"),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = MemberTableRequest.class)),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = String.class, mimeType = "text/csv")))
    private void exportCsv(Context ctx) {
        var table = tableOf(ctx, exporterOf(ctx));
        var station = stationOf(ctx);
        ctx.contentType(ExportedDocument.CSV_TYPE);
        ctx.header("Content-Disposition", memberListName(station, "csv"));
        ctx.result(ExportedDocument.textBytes(
                renderer.toCsv(table, station, CsvWriter.Separator.of(ctx.queryParam("separator")))));
    }

    @OpenApi(
            path = "/api/v1/member-table/export.pdf",
            methods = HttpMethod.POST,
            summary = "Export a member table as PDF",
            tags = {"Member Table"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = MemberTableRequest.class)),
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = byte[].class, mimeType = "application/pdf")))
    private void exportPdf(Context ctx) {
        var table = tableOf(ctx, exporterOf(ctx));
        var station = stationOf(ctx);
        try {
            var pdf = renderer.toPdf(table, station, "Mitgliederliste", "", generatedBy(ctx));
            ctx.contentType("application/pdf");
            ctx.header("Content-Disposition", memberListName(station, "pdf"));
            ctx.result(pdf);
        } catch (Exception ignored) {
            throw MemberRefusal.MEMBER_TABLE_NOT_A_SHEET.raise();
        }
    }

    /** A member list is a snapshot, so the day it was taken is what distinguishes two of them. */
    private static String memberListName(Station station, String extension) {
        String language = StationFormat.languageOf(station);
        String filename = DocumentName.of(
                extension,
                DocumentWord.MEMBERS.in(language),
                DocumentPeriod.day(Instant.now(), StationFormat.timezoneOf(station)));
        return SafeContentDisposition.build(SafeContentDisposition.Disposition.ATTACHMENT, filename);
    }

    /** Whom the caller exports as, refused where they may not export anything. */
    private FieldReader exporterOf(Context ctx) {
        return fieldAccess
                .exporterFor(StationSession.from(ctx))
                .orElseThrow(GeneralRefusal.ROUTE_PERMISSION_MISSING::raise);
    }

    private MemberTable tableOf(Context ctx, FieldReader reader) {
        var req = ctx.bodyAsClass(MemberTableRequest.class);
        var people = MemberTablePeople.of(req.memberIds() == null ? List.of() : req.memberIds());
        return tableService.build(
                stationOf(ctx), people, MemberTablePresetService.wellFormed(req.columns()), reader, Map.of());
    }

    private Station stationOf(Context ctx) {
        return stationService
                .findById(StationSession.from(ctx).stationId())
                .orElseThrow(MemberRefusal.STATION_NOT_HERE_FOR_MEMBER_TABLE::raise);
    }

    private String generatedBy(Context ctx) {
        var account = UserSession.from(ctx).account();
        return account == null ? "" : NameParts.of(account).official();
    }

    /**
     * @param memberIds  who the table is about, named by the screen that is already showing them
     * @param columns    the columns asked for, which may name more than this reader may read
     */
    public record MemberTableRequest(List<Integer> memberIds, List<MemberTableColumn> columns) {}

    /** A selection to save under a name, writing over one saved under that name before. */
    public record SavePresetRequest(String name, List<MemberTableColumn> columns) {}
}

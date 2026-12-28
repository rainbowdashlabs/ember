/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.account.service.SetupMail;
import dev.chojo.ember.feature.members.entity.ProfileAuthor;
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.service.FieldAccess;
import dev.chojo.ember.feature.members.service.FieldReader;
import dev.chojo.ember.feature.members.service.MemberImportRows;
import dev.chojo.ember.feature.members.service.MemberImportService;
import dev.chojo.ember.feature.members.service.MemberImportService.ColumnMapping;
import dev.chojo.ember.util.WrittenDay;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Routes for importing members from CSV files with configurable column mappings.
 */
@Singleton
public class MemberImportRoutes implements Routes {
    private static final int MAX_CSV_BYTES = 2 * 1024 * 1024;

    private final MemberImportService importService;
    private final FieldAccess fieldAccess;

    @Inject
    public MemberImportRoutes(MemberImportService importService, FieldAccess fieldAccess) {
        this.importService = importService;
        this.fieldAccess = fieldAccess;
    }

    private static void validateCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            throw MemberRefusal.IMPORT_FILE_MISSING.raise();
        }
        if (csv.getBytes(StandardCharsets.UTF_8).length > MAX_CSV_BYTES) {
            throw MemberRefusal.IMPORT_FILE_TOO_LARGE.raise();
        }
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(prefix + "/members/import/parse", this::parse, StationPermission.MEMBER_LIST);
        routes.post(prefix + "/members/import/preview", this::preview, StationPermission.MEMBER_EDIT);
        routes.post(prefix + "/members/import", this::importMembers, StationPermission.MEMBER_EDIT);
        routes.post(prefix + "/members/import-team/preview", this::previewTeam, StationPermission.MEMBER_EDIT);
        routes.post(prefix + "/members/import-team", this::importTeamMembers, StationPermission.MEMBER_EDIT);
        routes.get(prefix + "/members/import-update/fields", this::updateFields, StationPermission.MEMBER_LIST);
        routes.post(prefix + "/members/import-update/preview", this::previewUpdate, StationPermission.MEMBER_LIST);
        routes.post(prefix + "/members/import-update", this::importUpdate, StationPermission.MEMBER_LIST);
    }

    @OpenApi(
            path = "/api/v1/members/import/parse",
            methods = HttpMethod.POST,
            summary = "Parse CSV and return headers + rows",
            tags = {"Member Import"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CsvRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = MemberImportService.ParseResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void parse(Context ctx) {
        var request = ctx.bodyAsClass(CsvRequest.class);
        validateCsv(request.csv());
        ctx.json(importService.parseCsv(request.csv(), request.separator()));
    }

    @OpenApi(
            path = "/api/v1/members/import/preview",
            methods = HttpMethod.POST,
            summary = "Preview a CSV member import with column mappings",
            tags = {"Member Import"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ImportRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = MemberImportService.PreviewResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void preview(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ImportRequest.class);
        validateCsv(request.csv());
        ctx.json(importService.preview(
                session.stationId(),
                request.csv(),
                request.separator(),
                WrittenDay.Format.of(request.dateFormat()),
                request.mappings(),
                request.ignoredRows(),
                session));
    }

    @OpenApi(
            path = "/api/v1/members/import",
            methods = HttpMethod.POST,
            summary = "Import members from CSV with column mappings",
            tags = {"Member Import"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ImportRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "201",
                        content = @OpenApiContent(from = MemberImportService.ImportResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void importMembers(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ImportRequest.class);
        validateCsv(request.csv());
        ctx.status(HttpStatus.CREATED)
                .json(importService.importMembers(
                        session.stationId(),
                        request.csv(),
                        request.separator(),
                        WrittenDay.Format.of(request.dateFormat()),
                        request.mappings(),
                        request.ignoredRows(),
                        options(session, request)));
    }

    @OpenApi(
            path = "/api/v1/members/import-team/preview",
            methods = HttpMethod.POST,
            summary = "Preview a CSV team member import with column mappings",
            tags = {"Member Import"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ImportRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = MemberImportService.PreviewResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void previewTeam(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ImportRequest.class);
        validateCsv(request.csv());
        ctx.json(importService.preview(
                session.stationId(),
                request.csv(),
                request.separator(),
                WrittenDay.Format.of(request.dateFormat()),
                request.mappings(),
                request.ignoredRows(),
                session));
    }

    @OpenApi(
            path = "/api/v1/members/import-team",
            methods = HttpMethod.POST,
            summary = "Import team members from CSV with column mappings",
            tags = {"Member Import"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ImportRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "201",
                        content = @OpenApiContent(from = MemberImportService.TeamImportResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void importTeamMembers(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ImportRequest.class);
        validateCsv(request.csv());
        ctx.status(HttpStatus.CREATED)
                .json(importService.importTeamMembers(
                        session.stationId(),
                        request.csv(),
                        request.separator(),
                        WrittenDay.Format.of(request.dateFormat()),
                        request.mappings(),
                        request.ignoredRows(),
                        options(session, request)));
    }

    @OpenApi(
            path = "/api/v1/members/import-update/preview",
            methods = HttpMethod.POST,
            summary = "Preview an import of values into existing members",
            tags = {"Member Import"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ImportRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = MemberImportService.PreviewResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void previewUpdate(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ImportRequest.class);
        validateCsv(request.csv());
        ctx.json(importService.previewUpdate(
                session.stationId(),
                request.csv(),
                request.separator(),
                WrittenDay.Format.of(request.dateFormat()),
                request.mappings(),
                request.ignoredRows(),
                scopeOf(session)));
    }

    @OpenApi(
            path = "/api/v1/members/import-update",
            methods = HttpMethod.POST,
            summary = "Import values into existing members",
            tags = {"Member Import"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ImportRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = MemberImportService.UpdateImportResult.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void importUpdate(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(ImportRequest.class);
        validateCsv(request.csv());
        var scope = scopeOf(session);
        var rows = request.rows();
        var held = session.user().permissions();
        var options = new MemberImportService.ImportOptions(
                rows == null ? List.of() : rows,
                Boolean.TRUE.equals(request.overwrite()),
                SetupMail.LATER,
                ProfileAuthor.member(session.member()),
                scope.editsMembers()
                        ? ProfileWriter.station(true, held)
                        : ProfileWriter.caretaker(scope.fieldIds(), held));
        ctx.json(importService.importUpdate(
                session.stationId(),
                request.csv(),
                request.separator(),
                WrittenDay.Format.of(request.dateFormat()),
                request.mappings(),
                request.ignoredRows(),
                options,
                scope));
    }

    @OpenApi(
            path = "/api/v1/members/import-update/fields",
            methods = HttpMethod.GET,
            summary = "What an import of values may write for the caller",
            tags = {"Member Import"},
            responses = {@OpenApiResponse(status = "200", content = @OpenApiContent(from = UpdateFields.class))})
    private void updateFields(Context ctx) {
        var scope = scopeOf(StationSession.from(ctx));
        ctx.json(new UpdateFields(
                scope.editsMembers(), scope.fieldIds().stream().sorted().toList()));
    }

    /**
     * What an import of values may write for the caller.
     *
     * @param editsMembers whether they edit members, which opens the join date and the group to the import
     * @param fieldIds     the fields of other members they write; empty where they have nothing to import
     */
    public record UpdateFields(boolean editsMembers, List<Integer> fieldIds) {}

    /**
     * What an import of values may write for this importer: every field of every member for whoever edits members,
     * otherwise the fields their groups look after with writing, each only of the members it is asked of.
     */
    private MemberImportService.UpdateScope scopeOf(StationSession session) {
        var reader = FieldReader.onMemberScreens(session);
        boolean readsRegister = session.hasPermission(StationPermission.MEMBER_READ);
        if (session.hasPermission(StationPermission.MEMBER_EDIT)) {
            return new MemberImportService.UpdateScope(true, readsRegister, fieldAccess.editableFieldIds(reader), null);
        }
        return new MemberImportService.UpdateScope(
                false,
                readsRegister,
                fieldAccess.caredFieldIds(reader, true),
                fieldAccess.caredFieldIdsByMember(reader, true));
    }

    /**
     * How the import writes beyond the file: the choices per row, changes to existing members recorded against the
     * importer, who writes as the member management the route requires, and the importer's reach for people outside
     * the station they may invite by name, which the same right opens to them.
     */
    private static MemberImportService.ImportOptions options(StationSession session, ImportRequest request) {
        var rows = request.rows();
        return new MemberImportService.ImportOptions(
                rows == null ? List.of() : rows,
                Boolean.TRUE.equals(request.overwrite()),
                SetupMail.of(request.sendSetupMail()),
                ProfileAuthor.member(session.member()),
                ProfileWriter.station(true, session.user().permissions()),
                session);
    }

    public record CsvRequest(String csv, String separator) {}

    /**
     * @param ignoredRows   the rows struck out in the preview, by their place in the file, counted from
     *                      the first row after the heading. Absent where nothing was struck out.
     * @param sendSetupMail whether the setup mails leave with the accounts. Absent means they do,
     *                      which is what an import has always done. Ignored by the preview
     *                      routes, which write nothing and send nothing.
     * @param dateFormat    the order the days in the file are written in, whatever their separator:
     *                      {@code auto}, {@code day-month-year}, {@code month-day-year} or
     *                      {@code year-month-day}. Absent or unknown is {@code auto}, which works the
     *                      order out for each date column from all of its values.
     * @param rows          what was chosen per row in the preview, by the row's place in the file. A row without
     *                      a choice takes the default the preview showed; a row the preview showed without one
     *                      refuses the import. Ignored by the preview routes.
     * @param overwrite     whether an update replaces answers and the join date a member already has. Absent means
     *                      it only fills what is empty. Ignored by the preview routes.
     */
    public record ImportRequest(
            String csv,
            String separator,
            List<ColumnMapping> mappings,
            List<Integer> ignoredRows,
            Boolean sendSetupMail,
            @Nullable String dateFormat,
            @Nullable List<MemberImportRows.RowChoice> rows,
            @Nullable Boolean overwrite) {}
}

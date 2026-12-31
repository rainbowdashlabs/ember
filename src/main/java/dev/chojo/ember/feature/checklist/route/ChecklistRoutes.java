/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.checklist.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.ChecklistRefusal;
import dev.chojo.ember.feature.checklist.entity.Checklist;
import dev.chojo.ember.feature.checklist.entity.ChecklistCell;
import dev.chojo.ember.feature.checklist.entity.ChecklistCellNoteHistory;
import dev.chojo.ember.feature.checklist.entity.ChecklistColumn;
import dev.chojo.ember.feature.checklist.entity.ChecklistEntry;
import dev.chojo.ember.feature.checklist.entity.ChecklistSummary;
import dev.chojo.ember.feature.checklist.service.ChecklistExportService;
import dev.chojo.ember.feature.checklist.service.ChecklistService;
import dev.chojo.ember.feature.checklist.service.ChecklistService.ColumnSpec;
import dev.chojo.ember.feature.checklist.service.ChecklistService.FilterSpec;
import dev.chojo.ember.feature.checklist.service.ChecklistService.OccurrenceSpec;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.restriction.Restriction;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.util.CsvWriter;
import dev.chojo.ember.util.ExportedDocument;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * HTTP routes for the checklist feature. Read endpoints require CHECKLIST_READ; every
 * write endpoint requires CHECKLIST_MANAGE.
 */
@Singleton
public class ChecklistRoutes implements Routes {
    private static final Logger log = LoggerFactory.getLogger(ChecklistRoutes.class);

    private final FinanceDuesService duesService;
    private final ModuleAvailability modules;
    private final ChecklistService checklistService;
    private final ChecklistExportService exportService;
    private final MemberNameResolver memberNameResolver;
    private final EventCrudService eventCrudService;
    private final EventRestrictionService eventRestrictionService;

    @Inject
    public ChecklistRoutes(
            ChecklistService checklistService,
            ChecklistExportService exportService,
            MemberNameResolver memberNameResolver,
            EventCrudService eventCrudService,
            EventRestrictionService eventRestrictionService,
            FinanceDuesService duesService,
            ModuleAvailability modules) {
        this.duesService = duesService;
        this.modules = modules;
        this.checklistService = checklistService;
        this.exportService = exportService;
        this.memberNameResolver = memberNameResolver;
        this.eventCrudService = eventCrudService;
        this.eventRestrictionService = eventRestrictionService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/checklist", this::list, StationPermission.CHECKLIST_READ);
        routes.post(prefix + "/checklist", this::create, StationPermission.CHECKLIST_MANAGE);
        routes.get(prefix + "/checklist/{id}", this::get, StationPermission.CHECKLIST_READ);
        routes.patch(prefix + "/checklist/{id}", this::update, StationPermission.CHECKLIST_MANAGE);
        routes.delete(prefix + "/checklist/{id}", this::delete, StationPermission.CHECKLIST_MANAGE);

        routes.post(prefix + "/checklist/{id}/refresh", this::refresh, StationPermission.CHECKLIST_MANAGE);
        routes.post(prefix + "/checklist/{id}/column", this::addColumn, StationPermission.CHECKLIST_MANAGE);
        routes.patch(
                prefix + "/checklist/{id}/column/{columnId}", this::updateColumn, StationPermission.CHECKLIST_MANAGE);
        routes.put(
                prefix + "/checklist/{id}/column/{columnId}/dues-plan",
                this::tieColumn,
                StationPermission.CHECKLIST_MANAGE);
        routes.delete(
                prefix + "/checklist/{id}/column/{columnId}", this::deleteColumn, StationPermission.CHECKLIST_MANAGE);
        routes.put(
                prefix + "/checklist/{id}/columns/reorder", this::reorderColumns, StationPermission.CHECKLIST_MANAGE);

        routes.post(prefix + "/checklist/{id}/entry", this::addMembers, StationPermission.CHECKLIST_MANAGE);
        routes.delete(
                prefix + "/checklist/{id}/entry/{entryId}", this::deleteEntry, StationPermission.CHECKLIST_MANAGE);

        routes.put(
                prefix + "/checklist/{id}/entry/{entryId}/column/{columnId}",
                this::writeCell,
                StationPermission.CHECKLIST_MANAGE);
        routes.get(
                prefix + "/checklist/{id}/entry/{entryId}/column/{columnId}/note-history",
                this::noteHistory,
                StationPermission.CHECKLIST_READ);
        routes.post(
                prefix + "/checklist/{id}/column/{columnId}/bulk",
                this::bulkSetColumn,
                StationPermission.CHECKLIST_MANAGE);

        routes.get(prefix + "/checklist/{id}/export.csv", this::exportCsv, StationPermission.CHECKLIST_READ);
        routes.get(prefix + "/checklist/{id}/export.pdf", this::exportPdf, StationPermission.CHECKLIST_READ);
    }

    @OpenApi(
            path = "/api/v1/checklist",
            methods = HttpMethod.GET,
            summary = "List checklists for the current station",
            tags = {"Checklist"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = ChecklistSummaryResponse[].class)))
    private void list(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var summaries = checklistService.findSummaries(session.stationId());
        ctx.json(summaries.stream().map(this::toSummaryResponse).toList());
    }

    @OpenApi(
            path = "/api/v1/checklist",
            methods = HttpMethod.POST,
            summary = "Create a checklist with columns and materialise the member set",
            tags = {"Checklist"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CreateRequest.class)),
            responses =
                    @OpenApiResponse(status = "201", content = @OpenApiContent(from = ChecklistDetailResponse.class)))
    private void create(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(CreateRequest.class);
        if (request.name() == null || request.name().isBlank()) {
            throw ChecklistRefusal.CHECKLIST_NEEDS_A_NAME.raise();
        }
        if (request.columns() == null || request.columns().isEmpty()) {
            throw ChecklistRefusal.CHECKLIST_NEEDS_A_COLUMN.raise();
        }
        var columnSpecs = request.columns().stream()
                .map(c -> new ColumnSpec(requireLabel(c.label()), c.description() == null ? "" : c.description()))
                .toList();
        RestrictionMode mode = resolveMode(request.restriction());
        FilterSpec filterSpec = toFilterSpec(request.restriction());
        OccurrenceSpec occurrence = resolveOccurrence(session, request.source());
        var checklist = checklistService.create(
                session.stationId(),
                request.name(),
                request.description() == null ? "" : request.description(),
                mode,
                columnSpecs,
                filterSpec,
                occurrence,
                session.member().id());
        ctx.status(HttpStatus.CREATED).json(buildDetail(checklist));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}",
            methods = HttpMethod.GET,
            summary = "Fetch a checklist with columns, alive entries, cells, and filter",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = ChecklistDetailResponse.class)))
    private void get(Context ctx) {
        var checklist = loadOwned(ctx);
        ctx.json(buildDetail(checklist));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}",
            methods = HttpMethod.PATCH,
            summary = "Update a checklist's metadata and/or restriction filter (does not refresh)",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = UpdateRequest.class)),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = ChecklistDetailResponse.class)))
    private void update(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var checklist = loadOwned(ctx);
        var request = ctx.bodyAsClass(UpdateRequest.class);
        String name = request.name() != null ? request.name() : checklist.name();
        if (name.isBlank()) throw ChecklistRefusal.CHECKLIST_RENAME_NEEDS_A_NAME.raise();
        String description = request.description() != null ? request.description() : checklist.description();
        OccurrenceSpec occurrence = resolveOccurrence(session, request.source());
        if (occurrence != null && request.restriction() != null) {
            throw ChecklistRefusal.CHECKLIST_FOLLOWS_ONE_THING.raise();
        }
        RestrictionMode mode = request.restriction() != null ? resolveMode(request.restriction()) : checklist.mode();
        FilterSpec filterSpec = request.restriction() != null ? toFilterSpec(request.restriction()) : null;
        var updated = checklistService.update(checklist.id(), name, description, mode, filterSpec);
        if (occurrence != null) {
            updated = checklistService.followOccurrence(updated.id(), occurrence);
        }
        ctx.json(buildDetail(updated));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}",
            methods = HttpMethod.DELETE,
            summary = "Cascade-delete a checklist",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void delete(Context ctx) {
        var checklist = loadOwned(ctx);
        checklistService.delete(checklist.id());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/refresh",
            methods = HttpMethod.POST,
            summary = "Additively pull in any newly-matching members",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = RefreshResponse.class)))
    private void refresh(Context ctx) {
        var checklist = loadOwned(ctx);
        var result = checklistService.refresh(checklist.id());
        ctx.json(new RefreshResponse(result.added(), result.alreadyPresent()));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/column",
            methods = HttpMethod.POST,
            summary = "Append a column to a checklist",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ColumnCreateRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = ColumnResponse.class)))
    private void addColumn(Context ctx) {
        var checklist = loadOwned(ctx);
        var request = ctx.bodyAsClass(ColumnCreateRequest.class);
        var column = checklistService.addColumn(
                checklist.id(), requireLabel(request.label()), request.description(), request.position());
        ctx.status(HttpStatus.CREATED).json(toColumnResponse(column));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/column/{columnId}",
            methods = HttpMethod.PATCH,
            summary = "Update a checklist column",
            tags = {"Checklist"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "columnId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ColumnUpdateRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ColumnResponse.class)))
    private void updateColumn(Context ctx) {
        var checklist = loadOwned(ctx);
        var column = loadColumn(ctx, checklist);
        var request = ctx.bodyAsClass(ColumnUpdateRequest.class);
        String label = request.label() != null ? requireLabel(request.label()) : column.label();
        String description = request.description() != null ? request.description() : column.description();
        int position = request.position() != null ? request.position() : column.position();
        var updated = checklistService.updateColumn(column.id(), label, description, position);
        ctx.json(toColumnResponse(updated));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/column/{columnId}/dues-plan",
            methods = HttpMethod.PUT,
            summary = "Tie a column to a payment request whose payments tick it, or untie it",
            tags = {"Checklist"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "columnId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ColumnTieRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ColumnResponse.class)))
    private void tieColumn(Context ctx) {
        var session = StationSession.from(ctx);
        var checklist = loadOwned(ctx);
        var column = loadColumn(ctx, checklist);
        var request = ctx.bodyAsClass(ColumnTieRequest.class);
        Integer planId = request.duesPlanId();
        if (planId != null && !mayFollow(session, checklist, planId)) {
            throw ChecklistRefusal.CHECKLIST_DUES_PLAN_NOT_HERE.raise();
        }
        ctx.json(toColumnResponse(checklistService.tieColumn(column, planId)));
    }

    /**
     * Whether a column of the checklist may follow a payment request: finances run at the station, the checklist
     * follows an appointment date, and the plan asks a fee for that very date, or the fee of the event group the
     * appointment is a part of, on an account the caller reads. A plan
     * out of reach is refused like one that does not exist, so its existence is not given away.
     */
    private boolean mayFollow(StationSession session, Checklist checklist, int planId) {
        Integer eventId = checklist.sourceEventId();
        LocalDate date = checklist.sourceEventDate();
        if (eventId == null || date == null) return false;
        if (!modules.isOn(session.stationId(), StationModule.FINANCE)) return false;
        return duesService.plansFollowingWithGroup(session, eventId, date).stream()
                .anyMatch(plan -> plan.id() == planId);
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/column/{columnId}",
            methods = HttpMethod.DELETE,
            summary = "Drop a column and all its cells",
            tags = {"Checklist"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "columnId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void deleteColumn(Context ctx) {
        var checklist = loadOwned(ctx);
        var column = loadColumn(ctx, checklist);
        checklistService.deleteColumn(column.id());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/columns/reorder",
            methods = HttpMethod.PUT,
            summary = "Rewrite the position of every column of the checklist",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ReorderColumnsRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void reorderColumns(Context ctx) {
        var checklist = loadOwned(ctx);
        var request = ctx.bodyAsClass(ReorderColumnsRequest.class);
        if (request.orderedIds() == null || request.orderedIds().isEmpty()) {
            throw ChecklistRefusal.CHECKLIST_COLUMN_ORDER_MISSING.raise();
        }
        try {
            checklistService.reorderColumns(checklist.id(), request.orderedIds());
        } catch (IllegalArgumentException e) {
            throw ChecklistRefusal.CHECKLIST_COLUMN_ORDER_INCOMPLETE.raise();
        }
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/entry",
            methods = HttpMethod.POST,
            summary = "Manually place members on a checklist or restore previously removed ones",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AddMembersRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AddMembersResponse.class)))
    private void addMembers(Context ctx) {
        var checklist = loadOwned(ctx);
        var request = ctx.bodyAsClass(AddMembersRequest.class);
        if (request.memberIds() == null || request.memberIds().isEmpty()) {
            throw ChecklistRefusal.CHECKLIST_NAMES_NO_MEMBERS.raise();
        }
        var validIds = checklistService.membersOfStation(request.memberIds(), checklist.stationId());
        var result = checklistService.addMembers(checklist.id(), validIds);
        ctx.json(new AddMembersResponse(result.added(), result.restored(), result.skipped()));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/entry/{entryId}",
            methods = HttpMethod.DELETE,
            summary = "Soft-delete a member's row (refresh will not bring it back)",
            tags = {"Checklist"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "entryId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void deleteEntry(Context ctx) {
        var checklist = loadOwned(ctx);
        var entry = loadEntry(ctx, checklist);
        checklistService.softDeleteEntry(entry.id());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/entry/{entryId}/column/{columnId}",
            methods = HttpMethod.PUT,
            summary = "Upsert a single cell (boolean state plus optional note)",
            tags = {"Checklist"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "entryId", type = Integer.class, required = true),
                @OpenApiParam(name = "columnId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CellWriteRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CellResponse.class)))
    private void writeCell(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var checklist = loadOwned(ctx);
        var entry = loadEntry(ctx, checklist);
        var column = loadColumn(ctx, checklist);
        if (column.tied()) throw ChecklistRefusal.CHECKLIST_COLUMN_TIED.raise();
        var request = ctx.bodyAsClass(CellWriteRequest.class);
        var result = checklistService.writeCell(
                entry.id(),
                column.id(),
                request.checked(),
                request.note(),
                session.member().id());
        ctx.json(toCellResponse(result.cell()));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/entry/{entryId}/column/{columnId}/note-history",
            methods = HttpMethod.GET,
            summary = "Fetch the note-history log for a single cell",
            tags = {"Checklist"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "entryId", type = Integer.class, required = true),
                @OpenApiParam(name = "columnId", type = Integer.class, required = true)
            },
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = NoteHistoryEntryResponse[].class)))
    private void noteHistory(Context ctx) {
        var checklist = loadOwned(ctx);
        var entry = loadEntry(ctx, checklist);
        var column = loadColumn(ctx, checklist);
        var rows = checklistService.findNoteHistory(entry.id(), column.id());
        ctx.json(rows.stream().map(this::toNoteHistoryResponse).toList());
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/column/{columnId}/bulk",
            methods = HttpMethod.POST,
            summary = "Bulk set the boolean state on one column across the listed entries",
            tags = {"Checklist"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "columnId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BulkSetRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BulkSetResponse.class)))
    private void bulkSetColumn(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var checklist = loadOwned(ctx);
        var column = loadColumn(ctx, checklist);
        if (column.tied()) throw ChecklistRefusal.CHECKLIST_COLUMN_TIED.raise();
        var request = ctx.bodyAsClass(BulkSetRequest.class);
        if (request.entryIds() == null) {
            throw ChecklistRefusal.CHECKLIST_NAMES_NO_ROWS.raise();
        }
        var validEntryIds = checklistService.rowsOfChecklist(request.entryIds(), checklist.id());
        int updated = checklistService.bulkSetColumn(
                column.id(), validEntryIds, request.checked(), session.member().id());
        ctx.json(new BulkSetResponse(updated));
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/export.csv",
            methods = HttpMethod.GET,
            summary = "Download the matrix as a CSV file",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200"))
    private void exportCsv(Context ctx) {
        var checklist = loadOwned(ctx);
        var csv = exportService.exportCsv(checklist.id(), CsvWriter.Separator.of(ctx.queryParam("separator")));
        ctx.contentType(ExportedDocument.CSV_TYPE);
        ctx.header("Content-Disposition", csv.contentDisposition());
        ctx.result(csv.bytes());
    }

    @OpenApi(
            path = "/api/v1/checklist/{id}/export.pdf",
            methods = HttpMethod.GET,
            summary = "Download the matrix as a printable PDF",
            tags = {"Checklist"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200"))
    private void exportPdf(Context ctx) {
        UserSession session = UserSession.from(ctx);
        var checklist = loadOwned(ctx);
        var account = session.account();
        String generatedBy = NameParts.of(account).official();
        try {
            var pdf = exportService.exportPdf(checklist.id(), generatedBy);
            ctx.contentType("application/pdf");
            ctx.header("Content-Disposition", pdf.contentDisposition());
            ctx.result(pdf.bytes());
        } catch (IOException e) {
            log.error("Failed to render checklist PDF for {}", checklist.id(), e);
            throw ChecklistRefusal.CHECKLIST_PDF_NOT_MADE.raise();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Rendering the PDF of checklist {} was interrupted", checklist.id(), e);
            throw ChecklistRefusal.CHECKLIST_PDF_INTERRUPTED.raise();
        }
    }

    private Checklist loadOwned(Context ctx) {
        int id = pathInt(ctx, "id");
        return requireOwnedOrNotFound(ctx, id, checklistService::findById, Checklist::stationId);
    }

    private ChecklistColumn loadColumn(Context ctx, Checklist checklist) {
        int columnId = pathInt(ctx, "columnId");
        var column =
                checklistService.findColumn(columnId).orElseThrow(ChecklistRefusal.CHECKLIST_COLUMN_NOT_HERE::raise);
        if (column.checklistId() != checklist.id()) {
            throw ChecklistRefusal.CHECKLIST_COLUMN_ON_ANOTHER_LIST.raise();
        }
        return column;
    }

    private ChecklistEntry loadEntry(Context ctx, Checklist checklist) {
        int entryId = pathInt(ctx, "entryId");
        var entry = checklistService.findEntry(entryId).orElseThrow(ChecklistRefusal.CHECKLIST_ROW_NOT_HERE::raise);
        if (entry.checklistId() != checklist.id()) {
            throw ChecklistRefusal.CHECKLIST_ROW_ON_ANOTHER_LIST.raise();
        }
        return entry;
    }

    /**
     * The whole list for its screen. A list that follows nothing has nothing to measure its rows
     * against, so every row counts as inside its filter rather than none.
     */
    private ChecklistDetailResponse buildDetail(Checklist checklist) {
        var columns = checklistService.findColumns(checklist.id());
        var aliveEntries = checklistService.findEntries(checklist.id(), false);
        var cells = checklistService.findCells(checklist.id());
        var filter = checklistService.findFilterRows(checklist.id());
        var membership = checklistService.resolveMembership(checklist);
        var entryResponses = aliveEntries.stream()
                .map(entry -> {
                    String name = memberNameResolver.called(entry.memberId());
                    boolean inFilter =
                            !membership.following() || membership.memberIds().contains(entry.memberId());
                    return new EntryResponse(
                            entry.id(),
                            entry.memberId(),
                            name != null ? name : ("#" + entry.memberId()),
                            entry.addedAt(),
                            entry.deletedAt(),
                            inFilter);
                })
                .toList();
        return new ChecklistDetailResponse(
                checklist.id(),
                checklist.name(),
                checklist.description(),
                checklist.mode(),
                checklist.createdAt(),
                checklist.createdBy(),
                checklist.lastRefreshedAt(),
                columns.stream().map(this::toColumnResponse).toList(),
                entryResponses,
                cells.stream().map(this::toCellResponse).toList(),
                toRestrictionResponse(filter, checklist.mode()),
                toSourceResponse(checklist));
    }

    /**
     * What the list follows, so the screen can show it. Absent means the list follows its filter, or
     * the appointment it used to follow has been deleted and it now follows nothing.
     */
    private @Nullable SourceOccurrenceResponse toSourceResponse(Checklist checklist) {
        if (!checklist.followsEvent()) return null;
        String eventName = eventCrudService
                .findById(checklist.sourceEventId())
                .map(StationEvent::name)
                .orElse(null);
        return new SourceOccurrenceResponse(checklist.sourceEventId(), checklist.sourceEventDate(), eventName);
    }

    /**
     * Turns a requested occurrence into one the caller is actually allowed to name.
     *
     * <p>Three things have to hold, and a picker that only ever offers what it should still cannot
     * be the place they are checked: the appointment exists at this station, the reader may know it
     * exists at all, and a date came with it. Without the date the reference would resolve to every
     * occurrence there has ever been.
     */
    private OccurrenceSpec resolveOccurrence(StationSession session, SourceOccurrenceRequest request) {
        if (request == null || request.eventId() == null) return null;
        LocalDate date = parseDate(request.date());
        if (date == null) throw ChecklistRefusal.CHECKLIST_OCCURRENCE_DAY_MISSING.raise();
        var event = eventCrudService
                .findById(request.eventId())
                .filter(e -> e.stationId() == session.stationId())
                .orElseThrow(ChecklistRefusal.CHECKLIST_APPOINTMENT_NOT_HERE::raise);
        if (!eventRestrictionService.canView(
                event.id(), session.member().id(), session.user().permissions())) {
            throw ChecklistRefusal.CHECKLIST_APPOINTMENT_NOT_YOURS_TO_FOLLOW.raise();
        }
        return new OccurrenceSpec(event.id(), date);
    }

    private static @Nullable LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw ChecklistRefusal.CHECKLIST_DAY_NOT_A_DATE.raise(raw.trim());
        }
    }

    private ChecklistSummaryResponse toSummaryResponse(ChecklistSummary summary) {
        return new ChecklistSummaryResponse(
                summary.id(),
                summary.name(),
                summary.description(),
                summary.memberCount(),
                summary.columnCount(),
                summary.lastRefreshedAt(),
                summary.createdAt());
    }

    private ColumnResponse toColumnResponse(ChecklistColumn column) {
        return new ColumnResponse(
                column.id(),
                column.position(),
                column.label(),
                column.description(),
                column.duesPlanId(),
                column.feeTieCleared());
    }

    private CellResponse toCellResponse(ChecklistCell cell) {
        return new CellResponse(
                cell.id(),
                cell.entryId(),
                cell.columnId(),
                cell.checked(),
                cell.note(),
                cell.updatedAt(),
                cell.updatedBy());
    }

    private NoteHistoryEntryResponse toNoteHistoryResponse(ChecklistCellNoteHistory history) {
        Integer changedBy = history.changedBy();
        String changedByName = changedBy != null ? memberNameResolver.called(changedBy) : null;
        return new NoteHistoryEntryResponse(
                history.id(), history.oldNote(), history.newNote(), changedBy, changedByName, history.changedAt());
    }

    private RestrictionResponse toRestrictionResponse(List<Restriction> filter, RestrictionMode mode) {
        var userTypes = filter.stream()
                .map(Restriction::userType)
                .filter(Objects::nonNull)
                .toList();
        var groupIds = filter.stream()
                .map(Restriction::groupId)
                .filter(Objects::nonNull)
                .toList();
        var tagIds =
                filter.stream().map(Restriction::tagId).filter(Objects::nonNull).toList();
        var memberIds = filter.stream()
                .map(Restriction::memberId)
                .filter(Objects::nonNull)
                .toList();
        return new RestrictionResponse(userTypes, groupIds, tagIds, memberIds, mode);
    }

    private static FilterSpec toFilterSpec(@Nullable RestrictionRequest req) {
        if (req == null) return FilterSpec.empty();
        var userTypes = req.userTypes() != null ? req.userTypes() : List.<StationUserType>of();
        var groupIds = req.groupIds() != null ? req.groupIds() : List.<Integer>of();
        var tagIds = req.tagIds() != null ? req.tagIds() : List.<Integer>of();
        var memberIds = req.memberIds() != null ? req.memberIds() : List.<Integer>of();
        return new FilterSpec(userTypes, groupIds, tagIds, memberIds);
    }

    private static RestrictionMode resolveMode(@Nullable RestrictionRequest req) {
        if (req == null) return RestrictionMode.AND;
        return Objects.requireNonNullElse(req.mode(), RestrictionMode.AND);
    }

    private static String requireLabel(String label) {
        if (label == null || label.isBlank()) {
            throw ChecklistRefusal.CHECKLIST_COLUMN_NEEDS_A_LABEL.raise();
        }
        return label.trim();
    }

    /**
     * Compact summary returned by the list endpoint.
     */
    public record ChecklistSummaryResponse(
            int id,
            String name,
            String description,
            int memberCount,
            int columnCount,
            @Nullable Instant lastRefreshedAt,
            Instant createdAt) {}

    /**
     * Full detail payload returned by the detail and create endpoints.
     */
    public record ChecklistDetailResponse(
            int id,
            String name,
            String description,
            RestrictionMode mode,
            Instant createdAt,
            @Nullable Integer createdBy,
            @Nullable Instant lastRefreshedAt,
            List<ColumnResponse> columns,
            List<EntryResponse> entries,
            List<CellResponse> cells,
            RestrictionResponse restriction,
            @Nullable SourceOccurrenceResponse source) {}

    /**
     * The appointment occurrence a list follows, or {@code null} when it follows its filter or has
     * stopped following anything.
     *
     * @param eventId   the appointment
     * @param eventDate the one date whose sign-ups it follows
     * @param eventName the appointment's name, so the header can show it without a second request
     */
    public record SourceOccurrenceResponse(
            Integer eventId, LocalDate eventDate, @Nullable String eventName) {}

    /**
     * One column of a checklist.
     *
     * @param duesPlanId    the dues plan whose payments tick the column, or null for a column ticked by hand
     * @param feeTieCleared whether the column lost its tie to a dues plan as the checklist moved to another date
     */
    public record ColumnResponse(
            int id,
            int position,
            String label,
            String description,
            @Nullable Integer duesPlanId,
            boolean feeTieCleared) {}

    /**
     * The payment request a column follows.
     *
     * @param duesPlanId the dues plan whose payments tick the column, or null to tick it by hand again
     */
    public record ColumnTieRequest(@Nullable Integer duesPlanId) {}

    public record EntryResponse(
            int id,
            int memberId,
            String memberName,
            Instant addedAt,
            @Nullable Instant deletedAt,
            boolean inFilter) {}

    public record CellResponse(
            int id,
            int entryId,
            int columnId,
            boolean checked,
            @Nullable String note,
            Instant updatedAt,
            @Nullable Integer updatedBy) {}

    public record NoteHistoryEntryResponse(
            int id,
            @Nullable String oldNote,
            @Nullable String newNote,
            @Nullable Integer changedBy,
            @Nullable String changedByName,
            Instant changedAt) {}

    public record RestrictionResponse(
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            List<Integer> tagIds,
            List<Integer> memberIds,
            RestrictionMode mode) {}

    public record CreateRequest(
            String name,
            String description,
            List<ColumnSpecRequest> columns,
            RestrictionRequest restriction,
            SourceOccurrenceRequest source) {}

    public record UpdateRequest(
            String name, String description, RestrictionRequest restriction, SourceOccurrenceRequest source) {}

    /**
     * Names the appointment occurrence a list should follow. Sending one replaces the filter; a
     * request that sends a filter instead stops the list following anything.
     */
    public record SourceOccurrenceRequest(Integer eventId, String date) {}

    public record ColumnSpecRequest(String label, String description) {}

    public record ColumnCreateRequest(String label, String description, Integer position) {}

    public record ColumnUpdateRequest(String label, String description, Integer position) {}

    public record ReorderColumnsRequest(List<Integer> orderedIds) {}

    public record RestrictionRequest(
            List<StationUserType> userTypes,
            List<Integer> groupIds,
            List<Integer> tagIds,
            List<Integer> memberIds,
            @Nullable RestrictionMode mode) {}

    public record AddMembersRequest(List<Integer> memberIds) {}

    public record AddMembersResponse(int added, int restored, int skipped) {}

    public record RefreshResponse(int added, int alreadyPresent) {}

    public record CellWriteRequest(
            boolean checked, @Nullable String note) {}

    public record BulkSetRequest(List<Integer> entryIds, boolean checked) {}

    public record BulkSetResponse(int updated) {}
}

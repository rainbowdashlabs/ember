/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.BoardRefusal;
import dev.chojo.ember.feature.board.entity.AccessData;
import dev.chojo.ember.feature.board.entity.Board;
import dev.chojo.ember.feature.board.entity.BoardFieldConfig;
import dev.chojo.ember.feature.board.entity.BoardFieldDefinition;
import dev.chojo.ember.feature.board.entity.BoardLabel;
import dev.chojo.ember.feature.board.entity.BoardLane;
import dev.chojo.ember.feature.board.entity.BoardShareMode;
import dev.chojo.ember.feature.board.entity.LaneData;
import dev.chojo.ember.feature.board.entity.LanePreset;
import dev.chojo.ember.feature.board.entity.TicketLabelMapping;
import dev.chojo.ember.feature.board.service.BoardService;
import dev.chojo.ember.feature.board.service.FederatedBoardService;
import dev.chojo.ember.feature.board.service.SharedBoardChangeService;
import dev.chojo.ember.feature.members.entity.MemberCompletion;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.FieldTypes;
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
import tools.jackson.databind.JsonNode;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Local board endpoints: board CRUD, lanes, custom fields, access restrictions, labels and the
 * federation sharing configuration. The federated proxy and server-to-server surfaces of the same
 * domain live in {@link FederatedBoardRoutes} and {@link RemoteBoardRoutes}.
 */
@SuppressWarnings("DefaultAnnotationParam")
@Singleton
public class BoardRoutes implements Routes {

    private final BoardService boardService;
    private final FederatedBoardService federatedBoardService;
    private final SharedBoardChangeService sharedBoardChanges;
    private final StationMemberService memberService;
    private final MemberIdentityFactory memberIdentityFactory;
    private final BoardRouteGuards guards;

    @Inject
    public BoardRoutes(
            BoardService boardService,
            FederatedBoardService federatedBoardService,
            SharedBoardChangeService sharedBoardChanges,
            StationMemberService memberService,
            MemberIdentityFactory memberIdentityFactory,
            BoardRouteGuards guards) {
        this.boardService = boardService;
        this.federatedBoardService = federatedBoardService;
        this.sharedBoardChanges = sharedBoardChanges;
        this.memberService = memberService;
        this.memberIdentityFactory = memberIdentityFactory;
        this.guards = guards;
    }

    private static String randomColor() {
        var colors =
                new String[] {"#ef4444", "#f59e0b", "#22c55e", "#3b82f6", "#8b5cf6", "#ec4899", "#14b8a6", "#f97316"};
        return colors[new Random().nextInt(colors.length)];
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/boards", this::list, StationPermission.BOARD_USE);
        routes.post(prefix + "/boards", this::create, StationPermission.BOARD_EDIT);
        routes.get(prefix + "/boards/{boardKey}", this::get, StationPermission.BOARD_USE);
        routes.put(prefix + "/boards/{boardKey}", this::update, StationPermission.BOARD_EDIT);
        routes.delete(prefix + "/boards/{boardKey}", this::delete, StationPermission.BOARD_MANAGER);
        routes.get(prefix + "/boards/{boardKey}/can-edit", this::canEdit, StationPermission.BOARD_USE);
        routes.get(prefix + "/boards/{boardKey}/lanes", this::getLanes, StationPermission.BOARD_USE);
        routes.put(prefix + "/boards/{boardKey}/lanes", this::setLanes, StationPermission.BOARD_EDIT);
        routes.get(prefix + "/boards/{boardKey}/fields", this::getFields, StationPermission.BOARD_USE);
        routes.put(prefix + "/boards/{boardKey}/fields", this::setFields, StationPermission.BOARD_EDIT);
        routes.get(prefix + "/boards/{boardKey}/access/view", this::getViewAccess, StationPermission.BOARD_EDIT);
        routes.put(prefix + "/boards/{boardKey}/access/view", this::setViewAccess, StationPermission.BOARD_EDIT);
        routes.get(prefix + "/boards/{boardKey}/access/edit", this::getEditAccess, StationPermission.BOARD_EDIT);
        routes.put(prefix + "/boards/{boardKey}/access/edit", this::setEditAccess, StationPermission.BOARD_EDIT);
        routes.post(prefix + "/boards/{boardKey}/backlog", this::enableBacklog, StationPermission.BOARD_EDIT);
        routes.delete(prefix + "/boards/{boardKey}/backlog", this::disableBacklog, StationPermission.BOARD_EDIT);
        routes.get(prefix + "/boards/{boardKey}/labels", this::getLabels, StationPermission.BOARD_USE);
        routes.post(prefix + "/boards/{boardKey}/labels", this::createLabel, StationPermission.BOARD_EDIT);
        routes.put(prefix + "/boards/{boardKey}/labels/{labelId}", this::updateLabel, StationPermission.BOARD_EDIT);
        routes.delete(prefix + "/boards/{boardKey}/labels/{labelId}", this::deleteLabel, StationPermission.BOARD_EDIT);
        routes.get(prefix + "/boards/{boardKey}/ticket-labels", this::getAllTicketLabels, StationPermission.BOARD_USE);
        routes.get(prefix + "/boards/{boardKey}/members", this::listBoardMembers, StationPermission.BOARD_USE);
        routes.get(
                prefix + "/boards/{boardKey}/assignable-members",
                this::listAssignableMembers,
                StationPermission.BOARD_USE);
        routes.get(
                prefix + "/boards/{boardKey}/federation", this::getFederationConfig, StationPermission.BOARD_FEDERATE);
        routes.put(
                prefix + "/boards/{boardKey}/federation", this::setFederationConfig, StationPermission.BOARD_FEDERATE);
    }

    private Board resolveBoard(Context ctx, int stationId) {
        return guards.resolveBoard(ctx, stationId);
    }

    private int resolveBoardId(Context ctx, int stationId) {
        return guards.resolveBoardId(ctx, stationId);
    }

    @OpenApi(
            path = "/api/v1/boards",
            methods = HttpMethod.GET,
            summary = "List boards visible to the current user",
            tags = {"Boards"},
            queryParams = @OpenApiParam(name = "visible", type = Boolean.class),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Board[].class)))
    private void list(Context ctx) {
        StationSession session = StationSession.from(ctx);
        boolean visibleOnly = "true".equals(ctx.queryParam("visible"));
        if (session.hasPermission(StationPermission.BOARD_MANAGER) && !visibleOnly) {
            ctx.json(boardService.findByStation(session.stationId()));
        } else {
            ctx.json(boardService.findVisibleBoards(
                    session.stationId(), session.member().id()));
        }
    }

    @OpenApi(
            path = "/api/v1/boards",
            methods = HttpMethod.POST,
            summary = "Create a new board",
            tags = {"Boards"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CreateBoardRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = Board.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void create(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var req = ctx.bodyAsClass(CreateBoardRequest.class);
        if (req.name() == null || req.name().isBlank()) throw BoardRefusal.BOARD_NEEDS_A_NAME.raise();
        if (req.shortKey() == null || req.shortKey().isBlank()) throw BoardRefusal.BOARD_NEEDS_A_SHORT_KEY.raise();
        Board board;
        if (req.preset() != null) {
            board = boardService.createWithPreset(
                    session.stationId(), req.name(), req.description(), req.shortKey(), req.preset());
        } else {
            board = boardService.create(session.stationId(), req.name(), req.description(), req.shortKey());
        }
        ctx.status(HttpStatus.CREATED).json(board);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}",
            methods = HttpMethod.GET,
            summary = "Get a board by short key",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = Board.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void get(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var board = resolveBoard(ctx, session.stationId());
        boolean isManager = session.hasPermission(StationPermission.BOARD_MANAGER);
        if (!boardService.canView(board.id(), session.member().id(), isManager))
            throw BoardRefusal.BOARD_NOT_YOURS_TO_OPEN.raise();
        ctx.json(board);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/can-edit",
            methods = HttpMethod.GET,
            summary = "Check if the current user can edit a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CanEditResponse.class)))
    private void canEdit(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        boolean isManager = session.hasPermission(StationPermission.BOARD_MANAGER);
        boolean editable = boardService.canEdit(id, session.member().id(), isManager);
        ctx.json(new CanEditResponse(editable));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}",
            methods = HttpMethod.PUT,
            summary = "Update a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = UpdateBoardRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = Board.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void update(Context ctx) {
        StationSession session = StationSession.from(ctx);
        var board = resolveBoard(ctx, session.stationId());
        var req = ctx.bodyAsClass(UpdateBoardRequest.class);
        sharedBoardChanges.updateBoard(board.id(), req.name(), req.description(), req.hideDoneAfterDays());
        boardService.findById(board.id()).ifPresentOrElse(ctx::json, () -> {
            throw BoardRefusal.BOARD_NOT_HERE_AFTER_CHANGE.raise();
        });
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}",
            methods = HttpMethod.DELETE,
            summary = "Delete a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void delete(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        if (boardService.delete(id)) {
            ctx.status(HttpStatus.NO_CONTENT);
        } else {
            throw BoardRefusal.BOARD_NOT_DELETED.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/lanes",
            methods = HttpMethod.GET,
            summary = "Get lanes for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BoardLane[].class)))
    private void getLanes(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        ctx.json(boardService.findLanes(id));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/lanes",
            methods = HttpMethod.PUT,
            summary = "Replace lanes for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LaneRequest[].class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = BoardLane[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setLanes(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var req = ctx.bodyAsClass(LaneRequest[].class);
        boardService.replaceLanes(
                id,
                Arrays.stream(req)
                        .map(l -> new LaneData(l.id(), l.name(), l.color()))
                        .toList());
        ctx.json(boardService.findLanes(id));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/fields",
            methods = HttpMethod.GET,
            summary = "Get custom fields for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = BoardFieldDefinition[].class)))
    private void getFields(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        ctx.json(boardService.findFields(id));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/fields",
            methods = HttpMethod.PUT,
            summary = "Replace custom fields for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FieldRequest[].class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = BoardFieldDefinition[].class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setFields(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var req = ctx.bodyAsClass(FieldRequest[].class);
        boardService.replaceFields(
                id, Arrays.stream(req).map(f -> f.definition(id)).toList());
        ctx.json(boardService.findFields(id));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/access/view",
            methods = HttpMethod.GET,
            summary = "Get view access restrictions for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccessData.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void getViewAccess(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var access = boardService.getViewAccess(id);
        ctx.json(access);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/access/view",
            methods = HttpMethod.PUT,
            summary = "Set view access restrictions for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AccessRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccessRequest.class)))
    private void setViewAccess(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var req = ctx.bodyAsClass(AccessRequest.class);
        boardService.setViewAccess(
                id,
                req.userTypes() != null ? req.userTypes() : List.of(),
                req.groupIds() != null ? req.groupIds() : List.of(),
                req.tagIds() != null ? req.tagIds() : List.of());
        ctx.status(HttpStatus.OK).json(req);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/access/edit",
            methods = HttpMethod.GET,
            summary = "Get edit access restrictions for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccessData.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void getEditAccess(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var access = boardService.getEditAccess(id);
        ctx.json(access);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/access/edit",
            methods = HttpMethod.PUT,
            summary = "Set edit access restrictions for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AccessRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccessRequest.class)))
    private void setEditAccess(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var req = ctx.bodyAsClass(AccessRequest.class);
        boardService.setEditAccess(
                id,
                req.userTypes() != null ? req.userTypes() : List.of(),
                req.groupIds() != null ? req.groupIds() : List.of(),
                req.tagIds() != null ? req.tagIds() : List.of());
        ctx.status(HttpStatus.OK).json(req);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/backlog",
            methods = HttpMethod.POST,
            summary = "Enable backlog lane for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = BoardLane.class)))
    private void enableBacklog(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var lane = boardService.enableBacklog(id);
        ctx.status(HttpStatus.CREATED).json(lane);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/backlog",
            methods = HttpMethod.DELETE,
            summary = "Disable backlog lane for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void disableBacklog(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        boardService.disableBacklog(id);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/labels",
            methods = HttpMethod.GET,
            summary = "Get labels for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BoardLabel[].class)))
    private void getLabels(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        ctx.json(boardService.findLabels(id));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/labels",
            methods = HttpMethod.POST,
            summary = "Create a label for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LabelRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = BoardLabel.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void createLabel(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var req = ctx.bodyAsClass(LabelRequest.class);
        if (req.name() == null || req.name().isBlank()) throw BoardRefusal.BOARD_LABEL_NEEDS_A_NAME.raise();
        var label = boardService.createLabel(id, req.name().trim(), req.color() != null ? req.color() : randomColor());
        ctx.status(HttpStatus.CREATED).json(label);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/labels/{labelId}",
            methods = HttpMethod.PUT,
            summary = "Update a label",
            tags = {"Boards"},
            pathParams = {
                @OpenApiParam(name = "boardKey", type = String.class, required = true),
                @OpenApiParam(name = "labelId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LabelRequest.class)),
            responses = @OpenApiResponse(status = "200"))
    private void updateLabel(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int boardId = resolveBoardId(ctx, session.stationId());
        int labelId = ctx.pathParamAsClass("labelId", Integer.class).get();
        if (boardService.findLabels(boardId).stream().noneMatch(l -> l.id() == labelId)) {
            throw BoardRefusal.BOARD_LABEL_NOT_HERE_ON_CHANGE.raise();
        }
        var req = ctx.bodyAsClass(LabelRequest.class);
        boardService.updateLabel(labelId, req.name(), req.color());
        ctx.status(HttpStatus.OK);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/labels/{labelId}",
            methods = HttpMethod.DELETE,
            summary = "Delete a label",
            tags = {"Boards"},
            pathParams = {
                @OpenApiParam(name = "boardKey", type = String.class, required = true),
                @OpenApiParam(name = "labelId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void deleteLabel(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int boardId = resolveBoardId(ctx, session.stationId());
        int labelId = ctx.pathParamAsClass("labelId", Integer.class).get();
        if (boardService.findLabels(boardId).stream().noneMatch(l -> l.id() == labelId)) {
            throw BoardRefusal.BOARD_LABEL_NOT_HERE_ON_DELETE.raise();
        }
        boardService.deleteLabel(labelId);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/ticket-labels",
            methods = HttpMethod.GET,
            summary = "Get all ticket-label assignments for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = TicketLabelMapping[].class)))
    private void getAllTicketLabels(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        ctx.json(boardService.findAllTicketLabels(id));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/members",
            methods = HttpMethod.GET,
            summary = "List the station's members, for rendering the names a board shows",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberCompletion[].class)))
    private void listBoardMembers(Context ctx) {
        StationSession session = StationSession.from(ctx);
        resolveBoardId(ctx, session.stationId());
        ctx.json(memberIdentityFactory.enrichCompletions(memberService.findCompletions(session.stationId())));
    }

    /**
     * Whom a ticket on this board may be handed to. Narrower than the station's members, which the
     * board still needs in full to put a name on whoever is already on a ticket.
     */
    @OpenApi(
            path = "/api/v1/boards/{boardKey}/assignable-members",
            methods = HttpMethod.GET,
            summary = "List members that may be assigned tickets on this board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberCompletion[].class)))
    private void listAssignableMembers(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int boardId = resolveBoardId(ctx, session.stationId());
        var allowed = boardService.findMembersWhoMayEdit(boardId, session.stationId());
        ctx.json(memberIdentityFactory.enrichCompletions(memberService.findCompletions(session.stationId()).stream()
                .filter(completion -> allowed.contains(completion.id()))
                .toList()));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/federation",
            methods = HttpMethod.GET,
            summary = "Get federation sharing configuration for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = FederationConfigResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void getFederationConfig(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var targets = federatedBoardService.findShareTargets(id).stream()
                .map(t -> new FederationTargetResponse(t.partnerId(), t.shareMode(), t.requiredUserType()))
                .toList();
        var groups = federatedBoardService.findShareGroupTargets(id).stream()
                .map(t -> new FederationGroupTargetResponse(t.groupUid(), t.shareMode(), t.requiredUserType()))
                .toList();
        var editUserTypes = federatedBoardService.findFederatedEditUserTypes(id);
        ctx.json(new FederationConfigResponse(targets, groups, editUserTypes));
    }

    @OpenApi(
            path = "/api/v1/boards/{boardKey}/federation",
            methods = HttpMethod.PUT,
            summary = "Set federation sharing configuration for a board",
            tags = {"Boards"},
            pathParams = @OpenApiParam(name = "boardKey", type = String.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FederationConfigRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = OkResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setFederationConfig(Context ctx) {
        StationSession session = StationSession.from(ctx);
        int id = resolveBoardId(ctx, session.stationId());
        var req = ctx.bodyAsClass(FederationConfigRequest.class);
        var configs = (req.targets() != null ? req.targets() : List.<FederationTargetRequest>of())
                .stream()
                        .map(t -> new FederatedBoardService.PartnerShareConfig(
                                t.partnerId(),
                                t.shareMode(),
                                t.requiredUserType() != null ? t.requiredUserType() : StationUserType.MEMBER))
                        .toList();
        var requestedGroups = req.groups();
        var groups = requestedGroups == null
                ? null
                : requestedGroups.stream()
                        .map(group -> new FederatedBoardService.GroupShare(
                                group.groupUid(), group.shareMode(), group.requiredUserType()))
                        .toList();
        sharedBoardChanges.configureSharing(
                session.stationId(),
                id,
                configs,
                groups,
                req.editUserTypes() != null ? req.editUserTypes() : List.of());
        ctx.status(HttpStatus.OK).json(new OkResponse(true));
    }

    public record CreateBoardRequest(String name, String description, String shortKey, LanePreset preset) {}

    public record UpdateBoardRequest(String name, String description, int hideDoneAfterDays) {}

    /**
     * @param id    the lane this one replaces, or {@code null} for a new lane
     * @param color the lane's colour, or {@code null} for none
     */
    public record LaneRequest(
            @Nullable Integer id, String name, @Nullable String color) {}

    /**
     * @param config the field's settings as an object. Which record they are follows from the field
     *               type beside them, so they are bound once that is known rather than while the
     *               request is read.
     */
    public record FieldRequest(String name, FieldType fieldType, JsonNode config) {
        /**
         * The field this request describes, as the board keeps it.
         *
         * @param boardId the board it is for
         * @throws io.javalin.http.HttpResponseException for a type a board does not offer
         */
        public BoardFieldDefinition definition(int boardId) {
            if (!FieldTypes.BOARD.contains(fieldType)) throw BoardRefusal.BOARD_FIELD_TYPE_NOT_OFFERED.raise();
            return new BoardFieldDefinition(0, boardId, name, fieldType, BoardFieldConfig.parse(fieldType, config), 0);
        }
    }

    public record LabelRequest(String name, String color) {}

    public record AccessRequest(List<StationUserType> userTypes, List<Integer> groupIds, List<Integer> tagIds) {}

    public record FederationTargetRequest(int partnerId, BoardShareMode shareMode, StationUserType requiredUserType) {}

    public record FederationTargetResponse(int partnerId, BoardShareMode shareMode, StationUserType requiredUserType) {}

    /**
     * A federation group a board is shared with, with the access its member stations get.
     *
     * @param groupUid         the group, one the station is a member of
     * @param shareMode        whether the group's members read the board or also work on it; absent for reading
     * @param requiredUserType the user type a member of a group station needs to see the board; absent for every
     *                         member
     */
    public record FederationGroupTargetRequest(
            UUID groupUid,
            @Nullable BoardShareMode shareMode,
            @Nullable StationUserType requiredUserType) {}

    /**
     * A federation group a board is shared with.
     *
     * @param groupUid         the group
     * @param shareMode        whether the group's members read the board or also work on it
     * @param requiredUserType the user type a member of a group station needs to see the board
     */
    public record FederationGroupTargetResponse(
            UUID groupUid, BoardShareMode shareMode, StationUserType requiredUserType) {}

    /**
     * Whom a board is to be shared with.
     *
     * @param groups the federation groups, each one the station is a member of; absent for none
     */
    public record FederationConfigRequest(
            List<FederationTargetRequest> targets,
            @Nullable List<FederationGroupTargetRequest> groups,
            List<StationUserType> editUserTypes) {}

    /**
     * Whom a board is shared with.
     *
     * @param groups the federation groups it is shared with
     */
    public record FederationConfigResponse(
            List<FederationTargetResponse> targets,
            List<FederationGroupTargetResponse> groups,
            List<StationUserType> editUserTypes) {}

    record CanEditResponse(boolean canEdit) {}

    record OkResponse(boolean ok) {}
}

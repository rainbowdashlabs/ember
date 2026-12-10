/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.LogoUploads;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StepUpCategory;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.StationRefusal;
import dev.chojo.ember.feature.federation.entity.InviteCodeResponse;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.service.GroupDiscoveryService;
import dev.chojo.ember.feature.federationgroup.service.StationGroupService;
import dev.chojo.ember.feature.federationgroup.transport.GroupHandovers;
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

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * The federation groups of the signed-in station: its groups and requests to join, creating and joining groups,
 * a group's page, leaving and marking members as not to be paired, the managers' screens, the logo of a group
 * hosted here, and the groups discovery lists.
 *
 * <p>Every member of a member station reads its groups, as it reads what partners share. Every change, and every
 * managers' screen, needs {@link StationPermission#STATION_FEDERATION}; whether the station manages the group is
 * decided where the group is hosted.
 */
@Singleton
public class FederationGroupRoutes implements Routes {
    private static final String GROUPS = "/federation/groups";
    private static final String GROUP = GROUPS + "/{uid}";

    private final StationGroupService groups;

    @Inject
    public FederationGroupRoutes(StationGroupService groups) {
        this.groups = groups;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        var read = StationPermission.LOGIN;
        var manage = StationPermission.STATION_FEDERATION;
        var stepUp = StepUpCategory.FEDERATION;
        routes.get(prefix + GROUPS, this::overview, read);
        routes.post(prefix + GROUPS, this::create, manage, stepUp);
        routes.get(prefix + "/federation/group-refs", this::refs, read);
        routes.post(prefix + "/federation/group-codes", this::join, manage, stepUp);
        routes.get(prefix + "/federation/group-discovery", this::discover, manage);
        routes.post(prefix + "/federation/group-discovery", this::askFromDiscovery, manage, stepUp);
        routes.get(prefix + GROUP, this::detail, read);
        routes.delete(prefix + GROUP, this::dissolve, manage, stepUp);
        routes.post(prefix + GROUP + "/leave", this::leave, manage, stepUp);
        routes.put(prefix + GROUP + "/settings", this::settings, manage, stepUp);
        routes.post(prefix + GROUP + "/handover", this::handOver, manage, stepUp);
        routes.put(prefix + GROUP + "/members/{stationUid}/not-paired", this::notPaired, manage, stepUp);
        routes.put(prefix + GROUP + "/members/{stationUid}/role", this::role, manage, stepUp);
        routes.delete(prefix + GROUP + "/members/{stationUid}", this::remove, manage, stepUp);
        routes.get(prefix + GROUP + "/requests", this::requests, manage);
        routes.post(prefix + GROUP + "/requests/{id}/accept", this::accept, manage, stepUp);
        routes.post(prefix + GROUP + "/requests/{id}/decline", this::decline, manage, stepUp);
        routes.get(prefix + GROUP + "/invites", this::invites, manage);
        routes.post(prefix + GROUP + "/invites", this::issueInvite, manage, stepUp);
        routes.delete(prefix + GROUP + "/invites/{id}", this::withdrawInvite, manage, stepUp);
        routes.get(prefix + GROUP + "/bans", this::bans, manage);
        routes.delete(prefix + GROUP + "/bans/{stationUid}", this::liftBan, manage, stepUp);
        routes.get(prefix + GROUP + "/logo", this::logo, read);
        routes.put(prefix + GROUP + "/logo", this::uploadLogo, manage);
        routes.delete(prefix + GROUP + "/logo", this::removeLogo, manage);
    }

    /**
     * A group or invite code a station entered.
     *
     * @param code    the code
     * @param message what it writes to the managers
     */
    public record FederationGroupCodeRequest(
            @Nullable String code, @Nullable String message) {}

    /**
     * A group of the discovery page the station asks to join.
     *
     * @param groupUid the group
     * @param instance the fingerprint of the instance whose entry it chose, or {@code null} for a group hosted here
     * @param message  what it writes to the managers
     */
    public record FederationGroupDiscoveryJoin(
            @Nullable UUID groupUid,
            @Nullable String instance,
            @Nullable String message) {}

    /**
     * Whether a member is marked as not to be paired with.
     *
     * @param notPaired whether the two are not to be paired
     */
    public record FederationGroupNotPairedRequest(boolean notPaired) {}

    /**
     * A member's new role.
     *
     * @param role the role
     */
    public record FederationGroupRoleRequest(@Nullable GroupRole role) {}

    /**
     * The managing station that is to host the group.
     *
     * @param stationUid the station
     */
    public record FederationGroupHandOverRequest(@Nullable UUID stationUid) {}

    @OpenApi(
            path = "/api/v1/federation/groups",
            methods = HttpMethod.GET,
            summary = "List the station's federation groups and its requests to join",
            tags = {"Federation Groups"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = StationGroupService.StationFederationGroups.class)))
    private void overview(Context ctx) {
        ctx.json(groups.overview(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/federation/group-refs",
            methods = HttpMethod.GET,
            summary = "List the station's federation groups by name, for filters",
            tags = {"Federation Groups"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = StationGroupService.FederationGroupRef[].class)))
    private void refs(Context ctx) {
        ctx.json(groups.refs(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/federation/groups",
            methods = HttpMethod.POST,
            summary = "Create a federation group hosted by the station",
            tags = {"Federation Groups"},
            requestBody =
                    @OpenApiRequestBody(
                            content = @OpenApiContent(from = StationGroupService.FederationGroupSettings.class)),
            responses = {
                @OpenApiResponse(
                        status = "201",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupDetail.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void create(Context ctx) {
        var settings = ctx.bodyAsClass(StationGroupService.FederationGroupSettings.class);
        ctx.status(HttpStatus.CREATED)
                .json(groups.create(StationSession.from(ctx).stationId(), settings));
    }

    @OpenApi(
            path = "/api/v1/federation/group-codes",
            methods = HttpMethod.POST,
            summary = "Join a federation group with an invite code, or ask to join it with a group code",
            tags = {"Federation Groups"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FederationGroupCodeRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupJoinOutcome.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void join(Context ctx) {
        var request = ctx.bodyAsClass(FederationGroupCodeRequest.class);
        String code = Objects.requireNonNullElse(request.code(), "");
        String message = Objects.requireNonNullElse(request.message(), "");
        ctx.json(groups.join(StationSession.from(ctx).stationId(), code, message));
    }

    @OpenApi(
            path = "/api/v1/federation/group-discovery",
            methods = HttpMethod.GET,
            summary = "List the federation groups discovery shows the station",
            tags = {"Federation Groups"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = GroupDiscoveryService.DiscoveredGroup[].class)))
    private void discover(Context ctx) {
        ctx.json(groups.discover(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/federation/group-discovery",
            methods = HttpMethod.POST,
            summary = "Ask to join a federation group discovery shows",
            tags = {"Federation Groups"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FederationGroupDiscoveryJoin.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupJoinOutcome.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void askFromDiscovery(Context ctx) {
        var request = ctx.bodyAsClass(FederationGroupDiscoveryJoin.class);
        UUID groupUid = request.groupUid();
        if (groupUid == null) throw FederationRefusal.GROUP_NOT_IN_DISCOVERY.raise();
        String message = Objects.requireNonNullElse(request.message(), "");
        ctx.json(groups.askFromDiscovery(StationSession.from(ctx).stationId(), groupUid, request.instance(), message));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}",
            methods = HttpMethod.GET,
            summary = "Get a federation group the station is a member of",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupDetail.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void detail(Context ctx) {
        ctx.json(groups.detail(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid")));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}",
            methods = HttpMethod.DELETE,
            summary = "Dissolve a federation group the station manages",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void dissolve(Context ctx) {
        groups.dissolve(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/leave",
            methods = HttpMethod.POST,
            summary = "Leave a federation group",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void leave(Context ctx) {
        groups.leave(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/settings",
            methods = HttpMethod.PUT,
            summary = "Change the settings of a federation group the station manages",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            requestBody =
                    @OpenApiRequestBody(
                            content = @OpenApiContent(from = StationGroupService.FederationGroupSettings.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupDetail.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void settings(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        UUID groupUid = pathUuid(ctx, "uid");
        groups.updateSettings(stationId, groupUid, ctx.bodyAsClass(StationGroupService.FederationGroupSettings.class));
        ctx.json(groups.detail(stationId, groupUid));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/handover",
            methods = HttpMethod.POST,
            summary = "Hand the host role of a federation group to another managing station",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FederationGroupHandOverRequest.class)),
            responses = {
                @OpenApiResponse(status = "204", description = "The new host took the group"),
                @OpenApiResponse(
                        status = "202",
                        description = "The new host has not answered yet; the handover is sent again until it does"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void handOver(Context ctx) {
        UUID newHost = ctx.bodyAsClass(FederationGroupHandOverRequest.class).stationUid();
        if (newHost == null) throw FederationRefusal.GROUP_STATION_MISSING.raise();
        var outcome = groups.handOver(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"), newHost);
        ctx.status(outcome == GroupHandovers.HandOver.PENDING ? HttpStatus.ACCEPTED : HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/members/{stationUid}/not-paired",
            methods = HttpMethod.PUT,
            summary = "Mark another member of a federation group as not to be paired with, or take the mark back",
            tags = {"Federation Groups"},
            pathParams = {
                @OpenApiParam(name = "uid", type = UUID.class, required = true),
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FederationGroupNotPairedRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupDetail.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void notPaired(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        UUID groupUid = pathUuid(ctx, "uid");
        boolean notPaired =
                ctx.bodyAsClass(FederationGroupNotPairedRequest.class).notPaired();
        groups.setNotPaired(stationId, groupUid, pathUuid(ctx, "stationUid"), notPaired);
        ctx.json(groups.detail(stationId, groupUid));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/members/{stationUid}/role",
            methods = HttpMethod.PUT,
            summary = "Make a member of a federation group a manager, or a manager a plain member",
            tags = {"Federation Groups"},
            pathParams = {
                @OpenApiParam(name = "uid", type = UUID.class, required = true),
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FederationGroupRoleRequest.class)),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupDetail.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void role(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        UUID groupUid = pathUuid(ctx, "uid");
        GroupRole role = ctx.bodyAsClass(FederationGroupRoleRequest.class).role();
        if (role == null) throw FederationRefusal.GROUP_ROLE_MISSING.raise();
        groups.setRole(stationId, groupUid, pathUuid(ctx, "stationUid"), role);
        ctx.json(groups.detail(stationId, groupUid));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/members/{stationUid}",
            methods = HttpMethod.DELETE,
            summary = "Remove a member from a federation group, which bans it until a manager lets it back",
            tags = {"Federation Groups"},
            pathParams = {
                @OpenApiParam(name = "uid", type = UUID.class, required = true),
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void remove(Context ctx) {
        groups.remove(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"), pathUuid(ctx, "stationUid"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/requests",
            methods = HttpMethod.GET,
            summary = "List the requests waiting at a federation group the station manages",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupRequestView[].class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void requests(Context ctx) {
        ctx.json(groups.requests(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid")));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/requests/{id}/accept",
            methods = HttpMethod.POST,
            summary = "Let a station that asked into a federation group",
            tags = {"Federation Groups"},
            pathParams = {
                @OpenApiParam(name = "uid", type = UUID.class, required = true),
                @OpenApiParam(name = "id", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void accept(Context ctx) {
        groups.accept(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"), pathInt(ctx, "id"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/requests/{id}/decline",
            methods = HttpMethod.POST,
            summary = "Turn away a station that asked to join a federation group",
            tags = {"Federation Groups"},
            pathParams = {
                @OpenApiParam(name = "uid", type = UUID.class, required = true),
                @OpenApiParam(name = "id", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void decline(Context ctx) {
        groups.decline(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"), pathInt(ctx, "id"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/invites",
            methods = HttpMethod.GET,
            summary = "List the open invites of a federation group the station manages",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupInvite[].class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void invites(Context ctx) {
        ctx.json(groups.invites(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid")));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/invites",
            methods = HttpMethod.POST,
            summary = "Issue an invite code that admits one station to a federation group",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = InviteCodeResponse.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void issueInvite(Context ctx) {
        String code = groups.issueInvite(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"));
        ctx.status(HttpStatus.CREATED).json(new InviteCodeResponse(code));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/invites/{id}",
            methods = HttpMethod.DELETE,
            summary = "Withdraw an invite of a federation group before anybody used it",
            tags = {"Federation Groups"},
            pathParams = {
                @OpenApiParam(name = "uid", type = UUID.class, required = true),
                @OpenApiParam(name = "id", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void withdrawInvite(Context ctx) {
        groups.withdrawInvite(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"), pathInt(ctx, "id"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/bans",
            methods = HttpMethod.GET,
            summary = "List the stations removed from a federation group the station manages",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(
                        status = "200",
                        content = @OpenApiContent(from = StationGroupService.FederationGroupBan[].class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void bans(Context ctx) {
        ctx.json(groups.bans(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid")));
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/bans/{stationUid}",
            methods = HttpMethod.DELETE,
            summary = "Let a removed station back into a federation group",
            tags = {"Federation Groups"},
            pathParams = {
                @OpenApiParam(name = "uid", type = UUID.class, required = true),
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void liftBan(Context ctx) {
        groups.liftBan(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"), pathUuid(ctx, "stationUid"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/logo",
            methods = HttpMethod.GET,
            summary = "Get the logo of a federation group hosted here, for its members",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            queryParams = @OpenApiParam(name = "size", type = Integer.class),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/*")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void logo(Context ctx) {
        int size = ctx.queryParamAsClass("size", Integer.class).getOrDefault(0);
        var logo = groups.logo(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"), size);
        ctx.contentType(logo.contentType());
        ctx.result(logo.data());
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/logo",
            methods = HttpMethod.PUT,
            summary = "Upload the logo of a federation group hosted here (max 2MB, image only)",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void uploadLogo(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        UUID groupUid = pathUuid(ctx, "uid");
        try (var content = LogoUploads.require(ctx.uploadedFile("logo")).content()) {
            groups.storeLogo(stationId, groupUid, content.readAllBytes());
        } catch (IOException e) {
            throw StationRefusal.LOGO_NOT_READ.raise();
        }
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/federation/groups/{uid}/logo",
            methods = HttpMethod.DELETE,
            summary = "Remove the logo of a federation group hosted here",
            tags = {"Federation Groups"},
            pathParams = @OpenApiParam(name = "uid", type = UUID.class, required = true),
            responses = {
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void removeLogo(Context ctx) {
        groups.removeLogo(StationSession.from(ctx).stationId(), pathUuid(ctx, "uid"));
        ctx.status(HttpStatus.NO_CONTENT);
    }
}

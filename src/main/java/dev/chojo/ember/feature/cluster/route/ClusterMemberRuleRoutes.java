/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.cluster.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.ClusterPermission;
import dev.chojo.ember.api.refusal.ClusterRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.cluster.entity.Cluster;
import dev.chojo.ember.feature.cluster.service.ClusterMemberManagementService;
import dev.chojo.ember.feature.cluster.service.ClusterService;
import dev.chojo.ember.feature.members.entity.RuleField;
import dev.chojo.ember.feature.members.entity.RuleNode;
import dev.chojo.ember.feature.members.entity.RuleOperatorOption;
import dev.chojo.ember.feature.members.route.MemberRuleRoutes.MemberRuleMatch;
import dev.chojo.ember.feature.members.route.MemberRuleRoutes.MemberRuleRequest;
import dev.chojo.ember.feature.members.service.MemberRuleEditService;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * The rule an association's member list is filtered by: what the builder offers there and which members of the
 * association's stations a rule matches. Both answer to the right the list itself answers to.
 */
@Singleton
public class ClusterMemberRuleRoutes implements Routes {
    private final ClusterService clusterService;
    private final ClusterMemberManagementService managementService;
    private final MemberRuleEditService ruleEdits;

    @Inject
    public ClusterMemberRuleRoutes(
            ClusterService clusterService,
            ClusterMemberManagementService managementService,
            MemberRuleEditService ruleEdits) {
        this.clusterService = clusterService;
        this.managementService = managementService;
        this.ruleEdits = ruleEdits;
    }

    /**
     * What an association's member list filter offers.
     *
     * @param operators every operator a check can use, per subject and field type
     * @param maxDepth  how deep a rule may go
     * @param maxChecks how many checks a rule may hold
     * @param fields    the association's fields a check can read
     */
    public record ClusterRuleCatalog(
            List<RuleOperatorOption> operators, int maxDepth, int maxChecks, List<RuleField> fields) {}

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/cluster/members/manage/rule-catalog",
                this::catalog,
                ClusterPermission.CLUSTER_MEMBER_MANAGER);
        routes.post(prefix + "/cluster/members/manage/match", this::match, ClusterPermission.CLUSTER_MEMBER_MANAGER);
    }

    @OpenApi(
            path = "/api/v1/cluster/members/manage/rule-catalog",
            methods = HttpMethod.GET,
            summary = "What a filter of the association's member list can check, and how large it may grow",
            tags = {"Cluster"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ClusterRuleCatalog.class)))
    private void catalog(Context ctx) {
        Cluster cluster = requireActive(ctx);
        ctx.json(new ClusterRuleCatalog(
                MemberRuleEditService.operators(),
                MemberRuleEditService.MAX_DEPTH,
                MemberRuleEditService.MAX_CHECKS,
                ruleEdits.associationFields(cluster.id())));
    }

    @OpenApi(
            path = "/api/v1/cluster/members/manage/match",
            methods = HttpMethod.POST,
            summary = "Which of today's members of the association's stations a rule matches",
            tags = {"Cluster"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = MemberRuleRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberRuleMatch.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void match(Context ctx) {
        Cluster cluster = requireActive(ctx);
        var request = ctx.bodyAsClass(MemberRuleRequest.class);
        if (request == null || request.rule() == null) throw MemberRefusal.RULE_NEEDS_A_BLOCK.raise();
        RuleNode rule = request.rule();
        var stations = managementService.reachableStations(cluster.id());
        ctx.json(new MemberRuleMatch(ruleEdits.matchAcrossAssociation(cluster.id(), stations, rule)));
    }

    private Cluster requireActive(Context ctx) {
        Integer clusterId = UserSession.from(ctx).clusterId();
        if (clusterId == null) throw ClusterRefusal.NO_CLUSTER_CHOSEN_FOR_MEMBER_MANAGEMENT.raise();
        return clusterService
                .findById(clusterId)
                .orElseThrow(ClusterRefusal.CLUSTER_NOT_HERE_FOR_MEMBER_MANAGEMENT::raise);
    }
}

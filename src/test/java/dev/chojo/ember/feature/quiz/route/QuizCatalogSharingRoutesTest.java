/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.quiz.service.QuizCatalogArchiveService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogTransferService;
import dev.chojo.ember.feature.quiz.service.QuizFederationService;
import dev.chojo.ember.feature.quiz.service.QuizImportService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Sharing a catalog with partners and federation groups over HTTP: the scope, partners and groups reach the service. */
class QuizCatalogSharingRoutesTest {
    private static final int STATION = 3;

    private final QuizFederationService federation = mock(QuizFederationService.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizCatalogRoutes(
            mock(QuizCatalogService.class),
            mock(QuizQuestionService.class),
            federation,
            mock(QuizImportService.class),
            mock(QuizCatalogTransferService.class),
            mock(QuizCatalogArchiveService.class),
            mock(QuizRouteGuards.class),
            mock(QuizTrainingService.class),
            mock(QuizStatisticsService.class)));

    @Test
    void aCatalogIsSharedWithTheGroupsGivenAndAGroupNotJoinedIsRefused() {
        var joined = UUID.randomUUID();
        var foreign = UUID.randomUUID();
        doThrow(FederationRefusal.SHARE_GROUP_NOT_JOINED.raise())
                .when(federation)
                .setShared(eq(STATION), eq(6), eq(true), eq(ShareScope.SPECIFIC), anyList(), eq(List.of(foreign)));

        harness.run((server, client) -> {
            var sharer = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_SHARE));
            assertEquals(
                    204,
                    client.put(PREFIX + "/quiz/catalogs/5/sharing", groupsBody(joined), sharer)
                            .code());
            verify(federation).setShared(STATION, 5, true, ShareScope.SPECIFIC, List.of(4), List.of(joined));
            assertEquals(
                    FederationRefusal.SHARE_GROUP_NOT_JOINED,
                    refusalOf(client.put(PREFIX + "/quiz/catalogs/6/sharing", groupsBody(foreign), sharer)));

            assertEquals(
                    204,
                    client.put(PREFIX + "/quiz/catalogs/7/sharing", body("{\"shared\": true}"), sharer)
                            .code());
            verify(federation).setShared(STATION, 7, true, null, null, null);
        });
    }

    private static JsonNode groupsBody(UUID group) {
        return body(
                "{\"shared\": true, \"scope\": \"SPECIFIC\", \"partnerIds\": [4], \"groupUids\": [\"" + group + "\"]}");
    }
}

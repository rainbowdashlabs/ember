/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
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

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A catalog editor opens a catalog to the public website with its other settings, and a request without the flag keeps it. */
class QuizCatalogPublicRenderRouteTest {
    private static final int STATION = 3;

    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizCatalogRoutes(
            catalogs,
            mock(QuizQuestionService.class),
            mock(QuizFederationService.class),
            mock(QuizImportService.class),
            mock(QuizCatalogTransferService.class),
            mock(QuizCatalogArchiveService.class),
            mock(QuizRouteGuards.class),
            mock(QuizTrainingService.class),
            mock(QuizStatisticsService.class)));

    @Test
    void theFlagIsSetOnlyWhenSent() {
        when(catalogs.updateCatalog(anyInt(), any(), any(), anyBoolean(), any(), any()))
                .thenReturn(true);
        var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));

        harness.request(client -> client.put(
                PREFIX + "/quiz/catalogs/5", body("{\"name\": \"Grundlagen\", \"publicRender\": true}"), editor));
        harness.request(client -> client.put(PREFIX + "/quiz/catalogs/6", body("{\"name\": \"Grundlagen\"}"), editor));
        verify(catalogs).setPublicRender(5, true);
        verify(catalogs, never()).setPublicRender(eq(6), anyBoolean());
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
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

import java.time.Instant;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizCatalogRoutes(
            catalogs,
            mock(QuizQuestionService.class),
            mock(QuizFederationService.class),
            mock(QuizImportService.class),
            mock(QuizCatalogTransferService.class),
            mock(QuizCatalogArchiveService.class),
            guards,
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

    @Test
    void aNewCatalogCanStartOpenAndItsDetailShowsTheFlag() {
        var open = catalog(7, true);
        when(catalogs.createCatalog(anyInt(), any(), any(), anyBoolean(), any(), any()))
                .thenReturn(catalog(7, false));
        when(catalogs.findCatalog(7)).thenReturn(Optional.of(open));
        when(guards.requireOwnedCatalog(any(), eq(7))).thenReturn(open);
        var editor = harness.as(
                TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT, StationPermission.TEST_CATALOG_VIEW));

        var created = json(harness.request(client -> client.post(
                PREFIX + "/quiz/catalogs", body("{\"name\": \"Grundlagen\", \"publicRender\": true}"), editor)));
        var detail = json(harness.request(client -> client.get(PREFIX + "/quiz/catalogs/7", editor)));

        verify(catalogs).setPublicRender(7, true);
        assertTrue(created.path("publicRender").asBoolean());
        assertTrue(detail.path("publicRender").asBoolean());
    }

    private static QuizCatalog catalog(int id, boolean publicRender) {
        return new QuizCatalog(
                id,
                STATION,
                "Grundlagen",
                "",
                false,
                publicRender,
                CatalogMetadata.none(),
                DifficultyRange.ANY,
                Instant.EPOCH,
                Instant.EPOCH);
    }
}

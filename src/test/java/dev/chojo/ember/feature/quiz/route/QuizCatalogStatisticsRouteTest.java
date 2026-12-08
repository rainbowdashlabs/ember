/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.quiz.service.QuizCatalogArchiveService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogService;
import dev.chojo.ember.feature.quiz.service.QuizCatalogTransferService;
import dev.chojo.ember.feature.quiz.service.QuizFederationService;
import dev.chojo.ember.feature.quiz.service.QuizImportService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.QuestionStatistics;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.TrainingTally;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.WrongEntry;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The statistics of a catalog hold what members wrote in tests, so only its own editors and viewers read them. */
class QuizCatalogStatisticsRouteTest {
    private static final int STATION = 3;

    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final QuizStatisticsService statistics = mock(QuizStatisticsService.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizCatalogRoutes(
            mock(QuizCatalogService.class),
            mock(QuizQuestionService.class),
            mock(QuizFederationService.class),
            mock(QuizImportService.class),
            mock(QuizCatalogTransferService.class),
            mock(QuizCatalogArchiveService.class),
            guards,
            mock(QuizTrainingService.class),
            statistics));

    @Test
    void onlyViewersOfTheOwnCatalogReadItsStatistics() {
        when(statistics.catalogStatistics(5))
                .thenReturn(List.of(new QuestionStatistics(
                        7,
                        null,
                        3,
                        3,
                        0.5,
                        List.of(),
                        List.of(new WrongEntry("1", "20 Meter", 2)),
                        new TrainingTally(1, 0, 0))));
        when(guards.requireOwnedCatalog(any(), eq(9))).thenThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise());

        harness.run((server, client) -> {
            var viewer = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_VIEW));
            var read = json(client.get(PREFIX + "/quiz/catalogs/5/statistics", viewer));
            assertEquals(
                    "20 Meter",
                    read.get(0).path("wrongEntries").get(0).path("text").asString());
            assertEquals(
                    GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                    refusalOf(client.get(PREFIX + "/quiz/catalogs/9/statistics", viewer)));
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.get(PREFIX + "/quiz/catalogs/5/statistics", member).code());
        });
        verify(statistics, never()).catalogStatistics(9);
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.knowledgebase.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileSummary;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KbAuthorNameService;
import dev.chojo.ember.feature.knowledgebase.service.KbBrowseService;
import dev.chojo.ember.feature.knowledgebase.service.KbBulkService;
import dev.chojo.ember.feature.knowledgebase.service.KbContentService;
import dev.chojo.ember.feature.knowledgebase.service.KbFilePictureService;
import dev.chojo.ember.feature.knowledgebase.service.KbIconService;
import dev.chojo.ember.feature.knowledgebase.service.KbImageService;
import dev.chojo.ember.feature.knowledgebase.service.KbMoveService;
import dev.chojo.ember.feature.knowledgebase.service.KbPdfExportService;
import dev.chojo.ember.feature.knowledgebase.service.KbPresentationService;
import dev.chojo.ember.feature.knowledgebase.service.KbTrashService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService.FederatedSearchResult;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeBaseSearchRouteTest {
    @Test
    void aPartnersMatchCarriesTheGroupsItReachedTheStationThrough() {
        var group = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        var federation = mock(KnowledgeBaseFederationService.class);
        var file = new KbFileSummary(5, 2, null, "Knoten", "", KbFileType.MARKDOWN, Instant.EPOCH, false);
        when(federation.searchFederatedKb(anyInt(), anyString(), any()))
                .thenReturn(List.of(new FederatedSearchResult(file, "Knoten", "FF Nordstadt", "nord", List.of(group))));
        var harness = RouteHarness.serving(new KnowledgeBaseRoutes(
                mock(KnowledgeBaseService.class),
                mock(KbContentService.class),
                mock(KbAccessService.class),
                mock(KbPresentationService.class),
                mock(KbAuthorNameService.class),
                federation,
                mock(KbIconService.class),
                mock(KbImageService.class),
                mock(KbFilePictureService.class),
                mock(KbPdfExportService.class),
                mock(KbMoveService.class),
                mock(KbBulkService.class),
                mock(KbTrashService.class),
                mock(KbBrowseService.class)));

        var answer = harness.request(client ->
                client.get(PREFIX + "/kb/search?q=Knoten", harness.as(TestSessions.member(3, StationPermission.USER))));

        var match = json(answer).path(0);
        assertEquals("nord", match.path("sourceStationUid").asString());
        assertEquals(group.toString(), match.path("viaGroups").path(0).asString());
        verify(federation).searchFederatedKb(anyInt(), anyString(), eq(StationUserType.MEMBER));
    }
}

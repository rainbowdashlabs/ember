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
import dev.chojo.ember.api.refusal.KnowledgeBaseRefusal;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.route.RemoteKnowledgeBaseRoutes.RemoteKbFile;
import dev.chojo.ember.feature.knowledgebase.service.KbFavouriteService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A partner's wiki file over HTTP: every way of reading it hands the reader's user type to the check. */
class FederatedKnowledgeBaseRoutesTest {
    private static final int STATION = 4;
    private static final UUID PARTNER = UUID.fromString("0000000a-0000-0000-0000-00000000000b");
    private static final RemoteKbFile FILE = new RemoteKbFile(
            7,
            PARTNER,
            "Einsatzleitung",
            "",
            KbFileType.MARKDOWN,
            "text/markdown",
            0,
            null,
            null,
            Instant.EPOCH,
            Instant.EPOCH,
            null,
            List.of());

    private final KnowledgeBaseFederationService federation = mock(KnowledgeBaseFederationService.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FederatedKnowledgeBaseRoutes(federation, mock(KbFavouriteService.class)));

    private String file(String rest) {
        return PREFIX + "/federated/" + PARTNER + "/kb/files/7" + rest;
    }

    @Test
    void theFileAndItsTextAreAskedForWithTheReadersUserType() {
        when(federation.getFederatedKbFile(STATION, PARTNER, 7, StationUserType.MEMBER))
                .thenReturn(FILE);
        when(federation.getFederatedKbFileContent(STATION, PARTNER, 7, StationUserType.MEMBER))
                .thenReturn("Abschnitte bilden");

        harness.run((server, client) -> {
            var reader = harness.as(TestSessions.member(STATION, StationPermission.USER));
            var opened = json(client.get(file(""), reader));
            assertEquals("Einsatzleitung", opened.path("name").asString(), opened.toString());
            var content = json(client.get(file("/content"), reader));
            assertEquals("Abschnitte bilden", content.path("content").asString(), content.toString());
        });

        verify(federation).getFederatedKbFile(STATION, PARTNER, 7, StationUserType.MEMBER);
        verify(federation).getFederatedKbFileContent(STATION, PARTNER, 7, StationUserType.MEMBER);
    }

    @Test
    void theCommentsOfAFileTheReaderMayNotOpenAreRefused() {
        when(federation.getFederatedKbFile(STATION, PARTNER, 7, StationUserType.MEMBER))
                .thenThrow(KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN.raise());

        harness.run((server, client) -> {
            assertEquals(
                    KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN,
                    refusalOf(client.get(file("/comments"), harness.as(TestSessions.member(STATION)))));
            assertEquals(
                    KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN,
                    refusalOf(client.post(
                            file("/comments"),
                            body("{\"content\": \"Gut so\"}"),
                            harness.as(TestSessions.member(STATION)))));
        });

        verify(federation, never()).listFederatedComments(anyInt(), any(), anyInt());
        verify(federation, never())
                .createFederatedComment(anyInt(), any(), anyInt(), any(), any(), any(), eq("Gut so"));
    }
}

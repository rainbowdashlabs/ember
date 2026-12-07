/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.ClusterPermission;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.feature.generator.entity.LetterEdgePart;
import dev.chojo.ember.feature.generator.service.LetterEdgeService;
import dev.chojo.ember.feature.generator.service.LetterEdgeService.LetterEdgeRequest;
import dev.chojo.ember.feature.generator.service.LetterEdgeService.LetterEdgeResponse;
import dev.chojo.ember.owner.Owner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The header and footer routes over HTTP: a station's need the right to edit its templates, an association's
 * the association's, and each hands the owner from the session to the service.
 */
class LetterEdgeRoutesTest {
    private static final Owner.Station STATION = new Owner.Station(3);
    private static final Owner.Association ASSOCIATION = new Owner.Association(7);
    private static final LetterEdgeResponse EDGE = new LetterEdgeResponse(
            5,
            LetterEdgePart.HEADER,
            "Standard",
            List.of(),
            null,
            null,
            null,
            true,
            false,
            2,
            Instant.EPOCH,
            UUID.randomUUID());

    private LetterEdgeService edges;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        edges = mock(LetterEdgeService.class);
        when(edges.list(any())).thenReturn(List.of(EDGE));
        when(edges.create(any(), any(), anyInt())).thenReturn(EDGE);
        when(edges.update(any(), anyInt(), any(), anyInt())).thenReturn(EDGE);
        harness = RouteHarness.serving(new LetterEdgeRoutes(edges));
    }

    @Test
    void anEditorOfTheStationsTemplatesKeepsItsVariants() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            assertEquals(200, client.get(PREFIX + "/letter-edges", editor).code());
            assertEquals(
                    201,
                    client.post(PREFIX + "/letter-edges", body("{\"part\": \"FOOTER\", \"name\": \"Fuß\"}"), editor)
                            .code());
            assertEquals(
                    200,
                    client.put(PREFIX + "/letter-edges/5", body("{\"name\": \"Neu\", \"isDefault\": true}"), editor)
                            .code());
            assertEquals(
                    204, client.delete(PREFIX + "/letter-edges/5", null, editor).code());
        });

        verify(edges).list(STATION);
        var created = ArgumentCaptor.forClass(LetterEdgeRequest.class);
        verify(edges).create(eq(STATION), created.capture(), anyInt());
        assertEquals(LetterEdgePart.FOOTER, created.getValue().part());
        var changed = ArgumentCaptor.forClass(LetterEdgeRequest.class);
        verify(edges).update(eq(STATION), eq(5), changed.capture(), anyInt());
        assertEquals(true, changed.getValue().isDefault());
        verify(edges).delete(STATION, 5);
    }

    @Test
    void theAssociationsVariantsTakeTheAssociationFromTheSession() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.clusterMember(7, ClusterPermission.CLUSTER_DOCUMENT_TEMPLATE_EDIT));
            assertEquals(
                    200, client.get(PREFIX + "/cluster/letter-edges", editor).code());
            assertEquals(
                    201,
                    client.post(
                                    PREFIX + "/cluster/letter-edges",
                                    body("{\"part\": \"HEADER\", \"name\": \"K\"}"),
                                    editor)
                            .code());
            assertEquals(
                    200,
                    client.put(PREFIX + "/cluster/letter-edges/5", body("{\"name\": \"K\"}"), editor)
                            .code());
            assertEquals(
                    204,
                    client.delete(PREFIX + "/cluster/letter-edges/5", null, editor)
                            .code());
        });

        verify(edges).list(ASSOCIATION);
        verify(edges).create(eq(ASSOCIATION), any(), anyInt());
        verify(edges).update(eq(ASSOCIATION), eq(5), any(), anyInt());
        verify(edges).delete(ASSOCIATION, 5);
    }

    @Test
    void aVariantOfAnotherOwnerIsNotFound() {
        doThrow(DocumentRefusal.LETTER_EDGE_NOT_HERE.raise()).when(edges).delete(ASSOCIATION, 9);
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.clusterMember(7, ClusterPermission.CLUSTER_DOCUMENT_TEMPLATE_EDIT));
            assertEquals(
                    404,
                    client.delete(PREFIX + "/cluster/letter-edges/9", null, editor)
                            .code());
        });
    }

    @Test
    void neitherTheOtherRightNorAReaderReachesThem() {
        harness.run((server, client) -> {
            var station = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            var reader = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_READ));
            var association =
                    harness.as(TestSessions.clusterMember(7, ClusterPermission.CLUSTER_DOCUMENT_TEMPLATE_EDIT));
            assertEquals(403, client.get(PREFIX + "/letter-edges", reader).code());
            assertEquals(
                    403, client.get(PREFIX + "/cluster/letter-edges", station).code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/cluster/letter-edges/5", body("{}"), station)
                            .code());
            assertEquals(
                    403,
                    client.delete(PREFIX + "/letter-edges/5", null, association).code());
        });
    }
}

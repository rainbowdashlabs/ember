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
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.service.LetterPageDefaultService;
import dev.chojo.ember.feature.generator.service.LetterPageDefaultService.LetterPageDefault;
import dev.chojo.ember.owner.Owner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The page a new letter template starts with, over HTTP: a station's needs the right to edit its templates, an
 * association's the association's, and each hands the owner from the session to the service.
 */
class LetterPageDefaultRoutesTest {
    private static final Owner.Station STATION = new Owner.Station(3);
    private static final Owner.Association ASSOCIATION = new Owner.Association(7);
    private static final String PAGE = "{\"marginTopMm\": 20, \"marginBottomMm\": 12, \"marginLeftMm\": 25,"
            + " \"marginRightMm\": 20, \"fontSizePt\": 11, \"headerGapMm\": 10, \"footerGapMm\": 6}";

    private LetterPageDefaultService defaults;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        defaults = mock(LetterPageDefaultService.class);
        when(defaults.pageOf(any())).thenReturn(new LetterPageDefault(LetterPage.defaults(), List.of()));
        when(defaults.save(any(), any(), anyInt())).thenReturn(new LetterPageDefault(LetterPage.defaults(), List.of()));
        harness = RouteHarness.serving(new LetterPageDefaultRoutes(defaults));
    }

    @Test
    void anEditorOfTheStationsTemplatesKeepsItsPage() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            assertEquals(
                    200, client.get(PREFIX + "/letter-page-default", editor).code());
            assertEquals(
                    200,
                    client.put(PREFIX + "/letter-page-default", body(PAGE), editor)
                            .code());
        });

        verify(defaults).pageOf(STATION);
        var sent = ArgumentCaptor.forClass(LetterPage.class);
        verify(defaults).save(eq(STATION), sent.capture(), anyInt());
        assertEquals(25, sent.getValue().marginLeftMm());
        assertEquals(10, sent.getValue().headerGapMm());
    }

    @Test
    void theAssociationsPageTakesTheAssociationFromTheSession() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.clusterMember(7, ClusterPermission.CLUSTER_DOCUMENT_TEMPLATE_EDIT));
            assertEquals(
                    200,
                    client.get(PREFIX + "/cluster/letter-page-default", editor).code());
            assertEquals(
                    200,
                    client.put(PREFIX + "/cluster/letter-page-default", body(PAGE), editor)
                            .code());
        });

        verify(defaults).pageOf(ASSOCIATION);
        verify(defaults).save(eq(ASSOCIATION), any(), anyInt());
    }

    /** Writing the station's templates is no right to the association's page, and the other way round. */
    @Test
    void eachRightReachesOnlyItsOwnersPage() {
        harness.run((server, client) -> {
            var station = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            var association =
                    harness.as(TestSessions.clusterMember(7, ClusterPermission.CLUSTER_DOCUMENT_TEMPLATE_EDIT));
            assertEquals(
                    403,
                    client.get(PREFIX + "/cluster/letter-page-default", station).code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/cluster/letter-page-default", body(PAGE), station)
                            .code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/letter-page-default", body(PAGE), association)
                            .code());
        });

        verifyNoInteractions(defaults);
    }

    @Test
    void aReaderWithoutTheRightReachesNeither() {
        harness.run((server, client) -> {
            var reader = harness.as(TestSessions.member(3, StationPermission.LOGIN));
            assertEquals(
                    403,
                    client.put(PREFIX + "/letter-page-default", body(PAGE), reader)
                            .code());
            assertEquals(
                    403, client.get(PREFIX + "/letter-page-default", reader).code());
            assertEquals(
                    403,
                    client.get(PREFIX + "/cluster/letter-page-default", reader).code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/cluster/letter-page-default", body(PAGE), reader)
                            .code());
        });

        verifyNoInteractions(defaults);
    }
}

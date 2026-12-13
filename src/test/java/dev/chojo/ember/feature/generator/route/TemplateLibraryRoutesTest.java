/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentGenerationService;
import dev.chojo.ember.feature.generator.service.DocumentGeneratorService.PreviewResponse;
import dev.chojo.ember.feature.generator.service.TemplateLibraryService;
import dev.chojo.ember.feature.generator.service.TemplateLibraryService.LibraryEntry;
import dev.chojo.ember.owner.Owner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The library routes over HTTP: only an editor of templates reaches them, the station comes from the session, and
 * whether the caller sets up the finances is read from their permissions.
 */
class TemplateLibraryRoutesTest {
    private static final Owner.Station OWNER = new Owner.Station(3);

    private TemplateLibraryService library;
    private DocumentGenerationService generation;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        library = mock(TemplateLibraryService.class);
        when(library.entries(eq(OWNER), anyBoolean()))
                .thenReturn(List.of(new LibraryEntry(
                        "rental-agreement", "Mietvertrag", TemplateFinanceKind.RENTAL_AGREEMENT, true, false)));
        when(library.load(eq(OWNER), anyString(), anyInt(), anyBoolean()))
                .thenReturn(DocumentTemplateRoutesTest.TEMPLATE);
        generation = mock(DocumentGenerationService.class);
        when(generation.previewLibrary(any(), anyInt(), anyString()))
                .thenReturn(new PreviewResponse("JVBERi0=", List.of(), List.of(), null));
        harness = RouteHarness.serving(new TemplateLibraryRoutes(library, generation));
    }

    @Test
    void anEditorOfTemplatesListsAndLoads() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            assertEquals(
                    "rental-agreement",
                    json(client.get(PREFIX + "/document-template-library", editor))
                            .get(0)
                            .path("key")
                            .asString());
            assertEquals(
                    201,
                    client.post(PREFIX + "/document-template-library/rental-agreement", "", editor)
                            .code());
            assertEquals(
                    "JVBERi0=",
                    json(client.post(PREFIX + "/document-template-library/invoice/preview", "", editor))
                            .path("pdfBase64")
                            .asString());
        });
        verify(generation).previewLibrary(any(), anyInt(), eq("invoice"));
        verify(library).entries(OWNER, false);
        verify(library).load(eq(OWNER), eq("rental-agreement"), eq(TestSessions.ACCOUNT_ID), eq(false));
    }

    @Test
    void theFinanceManagerLoadsAsSuch() {
        harness.run((server, client) -> {
            var keeper = harness.as(TestSessions.member(
                    3, StationPermission.DOCUMENT_TEMPLATE_EDIT, StationPermission.FINANCE_MANAGER));
            assertEquals(
                    201,
                    client.post(PREFIX + "/document-template-library/invoice", "", keeper)
                            .code());
        });
        verify(library).load(eq(OWNER), eq("invoice"), eq(TestSessions.ACCOUNT_ID), eq(true));
    }

    @Test
    void withoutTemplateEditingNothingIsReached() {
        harness.run((server, client) -> {
            var member = harness.as(TestSessions.member(3, StationPermission.FINANCE_MANAGER));
            assertEquals(
                    403,
                    client.get(PREFIX + "/document-template-library", member).code());
            assertEquals(
                    403,
                    client.post(PREFIX + "/document-template-library/invoice", "", member)
                            .code());
            assertEquals(
                    403,
                    client.post(PREFIX + "/document-template-library/invoice/preview", "", member)
                            .code());
        });
        verify(library, never()).load(eq(OWNER), anyString(), anyInt(), anyBoolean());
    }
}

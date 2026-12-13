/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateKind;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.entity.TemplateSigning;
import dev.chojo.ember.feature.generator.service.DocumentTemplateCopyService;
import dev.chojo.ember.feature.generator.service.DocumentTemplateCopyService.DocumentTemplateCopy;
import dev.chojo.ember.feature.generator.service.DocumentTemplateRequest;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService.DocumentTemplateResponse;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService.PlaceholderCatalogueResponse;
import dev.chojo.ember.feature.generator.service.LetterImportService;
import dev.chojo.ember.feature.generator.service.PdfTemplateService;
import dev.chojo.ember.feature.generator.service.TemplateStationUseService;
import dev.chojo.ember.feature.generator.service.TemplateStationUseService.TemplateUseRequest;
import dev.chojo.ember.feature.generator.service.TemplateStationUseService.TemplateUseResponse;
import dev.chojo.ember.feature.generator.service.WordFormImportService;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.owner.Owner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The template routes over HTTP: only an editor of templates reaches them, and each hands the
 * station from the session to the service.
 */
class DocumentTemplateRoutesTest {
    private static final Owner.Station OWNER = new Owner.Station(3);
    static final DocumentTemplateResponse TEMPLATE = new DocumentTemplateResponse(
            8,
            "Bescheinigung",
            DocumentTemplateKind.LETTER,
            "t",
            "f",
            List.of(),
            false,
            false,
            false,
            false,
            false,
            30,
            RestrictionAudience.empty(),
            DocumentLanguage.DE,
            null,
            null,
            List.of(),
            List.of(),
            List.of(),
            LetterPage.defaults(),
            null,
            List.of(),
            List.of(),
            1,
            Instant.EPOCH,
            null,
            TemplateSigning.startingWith(false),
            List.of(),
            null,
            null,
            TemplateFinanceKind.NONE);

    private DocumentTemplateService service;
    private PdfTemplateService pdfs;
    private TemplateStationUseService uses;
    private DocumentTemplateCopyService copies;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        service = mock(DocumentTemplateService.class);
        when(service.list(any(), anyBoolean())).thenReturn(List.of());
        when(service.requireOwned(OWNER, 8)).thenReturn(template(8));
        when(service.detail(any(), anyInt())).thenReturn(TEMPLATE);
        when(service.create(any(), any(), anyInt(), anyBoolean())).thenReturn(TEMPLATE);
        when(service.update(any(), anyInt(), any(), anyInt(), anyBoolean())).thenReturn(TEMPLATE);
        when(service.setArchived(any(), anyInt(), anyBoolean(), anyInt(), anyBoolean()))
                .thenReturn(TEMPLATE);
        when(service.catalogue(any()))
                .thenReturn(new PlaceholderCatalogueResponse(
                        List.of(), List.of(), List.of(), List.of(), DocumentLanguage.DE, List.of()));
        pdfs = mock(PdfTemplateService.class);
        uses = mock(TemplateStationUseService.class);
        copies = mock(DocumentTemplateCopyService.class);
        harness = RouteHarness.serving(new DocumentTemplateRoutes(
                service, mock(LetterImportService.class), pdfs, uses, copies, mock(WordFormImportService.class)));
    }

    static DocumentTemplate template(int id) {
        return new DocumentTemplate(
                id,
                OWNER,
                DocumentTemplateKind.LETTER,
                "Bescheinigung",
                "t",
                "f",
                List.of(),
                false,
                false,
                false,
                false,
                false,
                30,
                RestrictionMode.AND,
                DocumentLanguage.DE,
                null,
                null,
                1,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                TemplateSigning.startingWith(false));
    }

    /** How signed documents are kept and sent travels with the template, and so does a statement. */
    @Test
    void theSigningSettingsAndAStatementReachTheService() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            assertEquals(
                    200,
                    client.put(PREFIX + "/document-templates/8", body("""
                                    {"name": "Neu", "signing": {"retentionMonths": null, "copyAttached": true},
                                     "body": [{"sortOrder": 0, "cells": [{"sortOrder": 0, "contentType": "SIGNATURE",
                                       "content": "", "config": {"signer": "ANY_GUARDIAN",
                                                                 "statement": "Wir stimmen zu."}}]}]}"""), editor)
                            .code());
            assertTrue(json(client.get(PREFIX + "/document-templates/8", editor))
                    .path("signing")
                    .has("copyAttached"));
        });

        var request = ArgumentCaptor.forClass(DocumentTemplateRequest.class);
        verify(service).update(eq(OWNER), eq(8), request.capture(), anyInt(), anyBoolean());
        assertEquals(new TemplateSigning(null, true), request.getValue().signing());
        assertEquals(
                "Wir stimmen zu.",
                request.getValue()
                        .body()
                        .getFirst()
                        .cells()
                        .getFirst()
                        .config()
                        .path("statement")
                        .asString());
    }

    @Test
    void anEditorOfTemplatesReadsAndWritesThem() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            assertEquals(
                    200,
                    client.get(PREFIX + "/document-templates?archived=true", editor)
                            .code());
            assertEquals(
                    200, client.get(PREFIX + "/document-placeholders", editor).code());
            assertEquals(
                    "Samstag, 03.10.",
                    json(client.post(
                                    PREFIX + "/document-placeholders/date-format",
                                    body("{\"pattern\": \"TTTT, TT.MM.\", \"language\": \"DE\", \"clock\": false}"),
                                    editor))
                            .path("example")
                            .asString());
            assertEquals(
                    "Bescheinigung",
                    json(client.get(PREFIX + "/document-templates/8", editor))
                            .path("name")
                            .asString());
            assertEquals(
                    201,
                    client.post(PREFIX + "/document-templates", body("""
                                    {"name": "Neu", "legal": true, "language": "EN",
                                     "body": [{"sortOrder": 0, "cells": [{"sortOrder": 0, "contentType": "MARKDOWN",
                                       "content": "Nur zur Probe", "config": {},
                                       "restriction": {"userTypes": ["TRIAL"], "groupIds": [], "tagIds": [],
                                                       "memberIds": [], "mode": "AND"}}]}]}"""), editor)
                            .code());
            assertEquals(
                    200,
                    client.put(PREFIX + "/document-templates/8", body("{\"name\": \"Neu\"}"), editor)
                            .code());
            assertEquals(
                    200,
                    client.post(PREFIX + "/document-templates/8/archive", null, editor)
                            .code());
            assertEquals(
                    200,
                    client.post(PREFIX + "/document-templates/8/restore", null, editor)
                            .code());
        });

        verify(service).list(OWNER, true);
        var request = ArgumentCaptor.forClass(DocumentTemplateRequest.class);
        verify(service).create(eq(OWNER), request.capture(), anyInt(), anyBoolean());
        assertEquals("Neu", request.getValue().name());
        assertEquals(true, request.getValue().legal());
        assertEquals(DocumentLanguage.EN, request.getValue().language());
        var cell = request.getValue().body().getFirst().cells().getFirst();
        assertEquals("Nur zur Probe", cell.content());
        assertEquals(List.of(StationUserType.TRIAL), cell.restriction().userTypes());
        verify(service).setArchived(eq(OWNER), eq(8), eq(true), anyInt(), eq(false));
        verify(service).setArchived(eq(OWNER), eq(8), eq(false), anyInt(), eq(false));
    }

    /** The PDF of a PDF template goes up as a file and comes back as one, to its editors only. */
    @Test
    void anEditorOfTemplatesUploadsAndReadsThePdf() {
        byte[] pdf = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        when(pdfs.upload(eq(OWNER), eq(8), any(), anyInt())).thenReturn(TEMPLATE);
        when(pdfs.current(OWNER, 8)).thenReturn(Optional.of(new PdfTemplateService.Download("form.pdf", pdf)));
        when(service.requireOwned(OWNER, 9)).thenReturn(template(9));
        when(pdfs.current(OWNER, 9)).thenReturn(Optional.empty());

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            var filer = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_EDIT_MEMBER));
            assertEquals(
                    200,
                    client.request(
                                    PREFIX + "/document-templates/8/pdf",
                                    editor.andThen(TestUploads.multipart("form.pdf", pdf)))
                            .code());
            var download = client.get(PREFIX + "/document-templates/8/pdf", editor);
            assertEquals(200, download.code());
            assertEquals("%PDF-1.7", download.body().string());
            assertEquals(
                    DocumentRefusal.DOCUMENT_TEMPLATE_PDF_MISSING,
                    refusalOf(client.get(PREFIX + "/document-templates/9/pdf", editor)));
            assertEquals(
                    403, client.get(PREFIX + "/document-templates/8/pdf", filer).code());
        });

        verify(pdfs).upload(eq(OWNER), eq(8), any(), anyInt());
    }

    /** A station sets how it uses a template of its association, for its own station only. */
    @Test
    void anEditorOfTemplatesSetsHowTheStationUsesAnAssociationsTemplate() {
        var use = new TemplateUseResponse(
                12,
                "Verbandsbrief",
                DocumentTemplateKind.LETTER,
                false,
                true,
                30,
                true,
                RestrictionAudience.empty(),
                null,
                null);
        when(uses.useOf(3, 12)).thenReturn(use);
        when(uses.setUse(eq(3), eq(12), any())).thenReturn(use);

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            var filer = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_EDIT_MEMBER));
            assertTrue(json(client.get(PREFIX + "/document-templates/12/use", editor))
                    .path("offered")
                    .asBoolean());
            assertEquals(
                    200,
                    client.put(PREFIX + "/document-templates/12/use", body("{\"selfService\": true}"), editor)
                            .code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/document-templates/12/use", body("{\"selfService\": true}"), filer)
                            .code());
        });

        var request = ArgumentCaptor.forClass(TemplateUseRequest.class);
        verify(uses).setUse(eq(3), eq(12), request.capture());
        assertTrue(request.getValue().selfService());
    }

    /**
     * A template, the station's own or one of its association, is copied for the station of the session
     * under the name the screen worded, and only by an editor of templates.
     */
    @Test
    void anEditorOfTemplatesCopiesATemplateForTheStation() {
        when(copies.duplicate(eq(OWNER), eq(12), any(), anyInt(), anyBoolean()))
                .thenReturn(new DocumentTemplateCopy(TEMPLATE, List.of("Hausschrift"), 1));

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_TEMPLATE_EDIT));
            var filer = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_EDIT_MEMBER));
            var copied = client.post(
                    PREFIX + "/document-templates/12/duplicate", body("{\"name\": \"Kopie von Brief\"}"), editor);
            assertEquals(201, copied.code());
            var answer = json(copied);
            assertEquals(8, answer.path("template").path("id").asInt());
            assertEquals("Hausschrift", answer.path("fontsOutOfReach").path(0).asString());
            assertEquals(1, answer.path("picturesOutOfReach").asInt());
            assertEquals(
                    403,
                    client.post(PREFIX + "/document-templates/12/duplicate", body("{}"), filer)
                            .code());
        });

        verify(copies).duplicate(eq(OWNER), eq(12), eq("Kopie von Brief"), anyInt(), eq(false));
    }

    /** Filing documents for members is not the same as writing the templates they come from. */
    @Test
    void aFilerOfMemberDocumentsWritesNoTemplate() {
        harness.run((server, client) -> {
            var filer = harness.as(TestSessions.member(3, StationPermission.DOCUMENT_EDIT_MEMBER));
            assertEquals(403, client.get(PREFIX + "/document-templates", filer).code());
            assertEquals(
                    403,
                    client.post(PREFIX + "/document-templates", body("{}"), filer)
                            .code());
        });
    }

    @Test
    void theDocumentManagerWritesTemplatesAndTheEditorOfTemplatesReachesNoMember() {
        assertTrue(StationPermission.DOCUMENT_MANAGER.allChildren().contains(StationPermission.DOCUMENT_TEMPLATE_EDIT));
        assertFalse(StationPermission.DOCUMENT_TEMPLATE_EDIT
                .allChildren()
                .contains(StationPermission.DOCUMENT_READ_MEMBER));
    }
}

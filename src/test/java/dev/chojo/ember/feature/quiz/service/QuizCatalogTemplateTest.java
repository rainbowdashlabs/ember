/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.CatalogTransfer;
import dev.chojo.ember.feature.quiz.entity.CatalogTransfer.CatalogTransferInfo;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizCatalogTemplate;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.QuizImportService.CsvDraftQuestion;
import dev.chojo.ember.feature.quiz.service.QuizImportService.CsvMappings;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The example files are documentation that has to stay true. Reading them back through the
 * importer is what keeps them honest: an example that drifted away from the format fails here
 * rather than teaching somebody the wrong shape.
 */
class QuizCatalogTemplateTest {

    private static final int STATION_ID = 7;

    private QuizCatalogService catalogService;
    private QuizQuestionService questionService;
    private QuizCatalogTransferService transferService;
    private QuizImportService importService;

    @BeforeEach
    void setUp() {
        catalogService = mock(QuizCatalogService.class);
        questionService = mock(QuizQuestionService.class);
        transferService = new QuizCatalogTransferService(
                catalogService,
                questionService,
                new QuizArchivePictures(
                        new QuizImportStaging(Path.of("build", "quiz-import-staging-test"), Clock.systemUTC()),
                        null,
                        null,
                        mock(StorageQuotaService.class),
                        new Api()));
        when(questionService.createQuestion(any())).thenReturn(mock(QuizQuestion.class));
        importService = new QuizImportService();

        when(catalogService.findCategories(anyInt())).thenReturn(List.of());
        when(catalogService.createCategory(anyInt(), anyString(), anyString(), anyInt()))
                .thenAnswer(invocation -> new QuizCategory(100, STATION_ID, invocation.getArgument(1), "", 0));
        when(catalogService.createCatalog(anyInt(), anyString(), anyString(), anyBoolean(), any(), any()))
                .thenAnswer(invocation -> new QuizCatalog(
                        55,
                        STATION_ID,
                        invocation.getArgument(1),
                        invocation.getArgument(2),
                        invocation.getArgument(3),
                        false,
                        invocation.getArgument(4),
                        invocation.getArgument(5),
                        Instant.EPOCH,
                        Instant.EPOCH));
    }

    @Test
    void everyTemplateIsShipped() {
        for (var template : QuizCatalogTemplate.values()) {
            assertTrue(template.read().length() > 0, template + " is missing from the build");
        }
    }

    @Test
    void theFormatIsResolvedFromTheRequestInEitherCase() {
        assertEquals(QuizCatalogTemplate.JSON, QuizCatalogTemplate.byFormat("json"));
        assertEquals(QuizCatalogTemplate.CSV, QuizCatalogTemplate.byFormat("CSV"));
        assertNull(QuizCatalogTemplate.byFormat("xlsx"));
        assertNull(QuizCatalogTemplate.byFormat(null));
    }

    @Test
    void theCatalogFileTemplateImportsWithoutAComplaint() {
        var transfer = transferService.read(Json.MAPPER.readTree(QuizCatalogTemplate.JSON.read()));

        var outcome = transferService.importInto(STATION_ID, transfer);

        assertEquals(List.of(), outcome.problems(), "the shipped example must import as it stands");
        assertNotNull(outcome.catalog());
    }

    /** The example is meant to show every type, so a type missing from it is a gap in the docs. */
    @Test
    void theCatalogFileTemplateShowsEveryQuestionType() {
        var transfer = transferService.read(Json.MAPPER.readTree(QuizCatalogTemplate.JSON.read()));

        var shown = transfer.questions().stream()
                .map(question -> QuizQuestionType.valueOf(question.quizQuestionType()))
                .distinct()
                .sorted()
                .toList();

        assertEquals(List.of(QuizQuestionType.values()).stream().sorted().toList(), shown);
    }

    @Test
    void theSheetTemplateDraftsAndThenImports() {
        var draft = importService.draft(QuizCatalogTemplate.CSV.read(), templateMappings());

        assertEquals(8, draft.questions().size());
        var transfer = new CatalogTransfer(
                CatalogTransfer.FORMAT_VERSION,
                new CatalogTransferInfo("Aus der Vorlage", "", false, CatalogMetadata.none(), null),
                draft.categories(),
                draft.questions().stream().map(CsvDraftQuestion::question).toList());

        var outcome = transferService.importInto(STATION_ID, transfer);

        assertEquals(List.of(), outcome.problems(), "the shipped sheet must survive drafting and importing");
    }

    /** The kinds of question a sheet cannot carry, because they need pictures. */
    private static final Set<QuizQuestionType> SHEET_LESS_TYPES =
            Set.of(QuizQuestionType.IMAGE_LABEL, QuizQuestionType.IMAGE_MATCH);

    /** The sheet is meant to show every type a sheet can carry. */
    @Test
    void theSheetTemplateShowsEveryQuestionType() {
        var draft = importService.draft(QuizCatalogTemplate.CSV.read(), templateMappings());

        var shown = draft.questions().stream()
                .map(question -> QuizQuestionType.valueOf(question.question().quizQuestionType()))
                .distinct()
                .sorted()
                .toList();

        var sheetTypes = Stream.of(QuizQuestionType.values())
                .filter(type -> !SHEET_LESS_TYPES.contains(type))
                .sorted()
                .toList();
        assertEquals(sheetTypes, shown);
    }

    /** The mapping the format panel asks people to use for the example sheet. */
    private static CsvMappings templateMappings() {
        return new CsvMappings(
                "Frage",
                "Antwort",
                "Kategorie",
                "Typ",
                "Punkte",
                "Hinweis",
                "Bild",
                "Falsch",
                "ProAntwort",
                "Anzahl",
                "Geordnet",
                ",",
                ";",
                null);
    }
}

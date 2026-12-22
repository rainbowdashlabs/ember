/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.knowledgebase.entity.KbFile;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizSourceRef;
import dev.chojo.ember.feature.quiz.repository.QuizSourceRefRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A question keeps the wiki passages it was saved with; foreign documents and sources out of shape are refused. */
class QuizSourceRefServiceTest extends RepositoryTestBase {
    private static final UUID PARTNER = UUID.fromString("0000000a-0000-0000-0000-00000000000b");

    private static Station station;
    private static Station otherStation;
    private static StationMember member;
    private static int catalogId;
    private static QuizSourceRefService service;
    private static KnowledgeBaseService wiki;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizSourceStation");
        otherStation = stationRepo.create("QuizSourceOtherStation");
        member = stationMemberRepo.create(
                station.id(),
                accountRepo.create("quiz-source@test.com", "Quelle", "Prüfer").id());
        catalogId = quizCatalogRepo
                .create(station.id(), "Quellen", "", false, CatalogMetadata.none(), null)
                .id();
        wiki = mock(KnowledgeBaseService.class);
        service = new QuizSourceRefService(
                new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo), new QuizSourceRefRepository(), wiki);
    }

    private static CreateQuestionCommand trueFalse(String title) {
        return CreateQuestionCommand.builder(catalogId, QuizQuestionType.TRUE_FALSE, title)
                .configJson("{\"correctAnswer\":true}")
                .source(QuizQuestionSource.AI_GENERATED)
                .build();
    }

    private static KbFile fileAt(int stationId, int id) {
        return knowledgeBaseRepo.createFile(
                stationId, null, "Doc " + id, "", KbFileType.MARKDOWN, "text/markdown", 0, null, member.id());
    }

    @Test
    void aQuestionIsCreatedWithItsSourcesInOrder() {
        var file = fileAt(station.id(), 1);
        when(wiki.findFile(file.id())).thenReturn(Optional.of(file));
        var own = new QuizSourceRef(file.id(), null, null, "Merkblatt", 3, null, "Ein Satz aus dem Merkblatt.");
        var shared = new QuizSourceRef(null, PARTNER, 8, "Hydranten", null, "Nachbarwache", "Ein Satz der Partner.");

        var question = service.create(station.id(), trueFalse("Mit Quellen?"), List.of(own, shared));

        assertEquals(List.of(own, shared), service.sourcesOf(question.id()));
        assertTrue(service.sourcesOf(question.id()).getLast().shared());
        assertEquals(
                "- Merkblatt: \"Ein Satz aus dem Merkblatt.\"\n- Hydranten: \"Ein Satz der Partner.\"",
                service.passagesOf(question.id()));
    }

    @Test
    void aQuestionWithoutSourcesHasNone() {
        var question = service.create(station.id(), trueFalse("Ohne Quellen?"), null);

        assertTrue(service.sourcesOf(question.id()).isEmpty());
        assertEquals("", service.passagesOf(question.id()));
    }

    @Test
    void aDeletedDocumentLeavesItsTitleAndPassage() {
        var file = fileAt(station.id(), 2);
        when(wiki.findFile(file.id())).thenReturn(Optional.of(file));
        var question = service.create(
                station.id(),
                trueFalse("Gelöscht?"),
                List.of(new QuizSourceRef(file.id(), null, null, "Weg", 1, null, "Was einmal da stand.")));

        knowledgeBaseRepo.purgeFile(file.id());

        var kept = service.sourcesOf(question.id()).getFirst();
        assertNull(kept.fileId());
        assertEquals("Weg", kept.title());
        assertEquals("Was einmal da stand.", kept.excerpt());
    }

    @Test
    void aDocumentInTheTrashIsReadWithoutALinkAndComesBackWithIt() {
        var file = fileAt(station.id(), 4);
        when(wiki.findFile(file.id())).thenReturn(Optional.of(file));
        var question = service.create(
                station.id(),
                trueFalse("Papierkorb?"),
                List.of(new QuizSourceRef(file.id(), null, null, "Im Korb", 1, null, "Ein Satz im Korb.")));

        knowledgeBaseRepo.softDeleteFile(file.id(), member.id());
        assertNull(service.sourcesOf(question.id()).getFirst().fileId());

        knowledgeBaseRepo.restoreFile(file.id(), false);
        assertEquals(file.id(), service.sourcesOf(question.id()).getFirst().fileId());
    }

    @Test
    void aMissingOwnDocumentIsRefused() {
        when(wiki.findFile(999_999)).thenReturn(Optional.empty());

        assertRefused(
                QuizRefusal.QUIZ_SOURCE_DOCUMENT_NOT_HERE,
                () -> service.create(
                        station.id(),
                        trueFalse("Fehlt?"),
                        List.of(new QuizSourceRef(999_999, null, null, "Fehlt", null, null, "Ein Satz."))));
    }

    @Test
    void aDocumentOfAnotherStationIsRefusedBeforeTheQuestionIsCreated() {
        var foreign = fileAt(otherStation.id(), 3);
        when(wiki.findFile(foreign.id())).thenReturn(Optional.of(foreign));
        int before = quizCatalogRepo.findQuestions(catalogId).size();

        assertRefused(
                QuizRefusal.QUIZ_SOURCE_DOCUMENT_NOT_HERE,
                () -> service.create(
                        station.id(),
                        trueFalse("Fremd?"),
                        List.of(new QuizSourceRef(foreign.id(), null, null, "Fremd", null, null, "Ein Satz."))));
        assertEquals(before, quizCatalogRepo.findQuestions(catalogId).size());
    }

    @Test
    void sourcesOutOfShapeAreRefused() {
        var both = new QuizSourceRef(4, PARTNER, 8, "Beides", null, null, "Ein Satz.");
        var neither = new QuizSourceRef(null, null, null, "Nichts", null, null, "Ein Satz.");
        var halfPartner = new QuizSourceRef(null, PARTNER, null, "Halb", null, null, "Ein Satz.");
        var noTitle = new QuizSourceRef(null, PARTNER, 8, " ", null, null, "Ein Satz.");
        var longExcerpt = new QuizSourceRef(null, PARTNER, 8, "Lang", null, null, "x".repeat(601));
        var noExcerpt = new QuizSourceRef(null, PARTNER, 8, "Leer", null, null, " ");
        var longTitle = new QuizSourceRef(null, PARTNER, 8, "t".repeat(301), null, null, "Ein Satz.");

        for (var source : List.of(both, neither, halfPartner, noTitle, longExcerpt, noExcerpt, longTitle)) {
            assertRefused(
                    QuizRefusal.QUIZ_SOURCE_NOT_FITTING,
                    () -> service.create(station.id(), trueFalse("Form?"), List.of(source)));
        }
        var noTitleAtAll = new QuizSourceRef(null, PARTNER, 8, null, null, null, "Ein Satz.");
        var noExcerptAtAll = new QuizSourceRef(null, PARTNER, 8, "Titel", null, null, null);
        for (var source : Arrays.asList(noTitleAtAll, noExcerptAtAll, null)) {
            assertRefused(
                    QuizRefusal.QUIZ_SOURCE_NOT_FITTING,
                    () -> service.create(station.id(), trueFalse("Leer?"), Arrays.asList(source)));
        }
        var partner = new QuizSourceRef(null, PARTNER, 8, "Viele", null, null, "Ein Satz.");
        assertRefused(
                QuizRefusal.QUIZ_SOURCE_NOT_FITTING,
                () -> service.create(station.id(), trueFalse("Viele?"), Collections.nCopies(11, partner)));
    }
}

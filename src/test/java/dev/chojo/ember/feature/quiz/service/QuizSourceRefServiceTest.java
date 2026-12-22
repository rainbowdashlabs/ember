/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.KnowledgeBaseRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.knowledgebase.entity.KbFile;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizSourceRef;
import dev.chojo.ember.feature.quiz.repository.QuizSourceRefRepository;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A question keeps the wiki passages it was saved with; foreign documents and sources out of shape are refused, and a
 * reader sees only the passages of documents they may open now.
 */
class QuizSourceRefServiceTest extends RepositoryTestBase {
    private static final UUID PARTNER = UUID.fromString("0000000a-0000-0000-0000-00000000000b");

    private static Station station;
    private static Station otherStation;
    private static StationMember member;
    private static StationMember reader;
    private static int catalogId;
    private static QuizSourceRefService service;
    private static KnowledgeBaseService wiki;
    private static KbAccessService access;
    private static KnowledgeBaseFederationService partners;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizSourceStation");
        otherStation = stationRepo.create("QuizSourceOtherStation");
        member = stationMemberRepo.create(
                station.id(),
                accountRepo.create("quiz-source@test.com", "Quelle", "Prüfer").id());
        reader = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("quiz-source-reader@test.com", "Quelle", "Leser")
                        .id());
        catalogId = quizCatalogRepo
                .create(station.id(), "Quellen", "", false, CatalogMetadata.none(), null)
                .id();
        wiki = mock(KnowledgeBaseService.class);
        partners = mock(KnowledgeBaseFederationService.class);
        access = new KbAccessService(knowledgeBaseRepo, memberGroupRepo, userTagRepo, privateTags);
        service = new QuizSourceRefService(
                new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo),
                new QuizSourceRefRepository(),
                wiki,
                access,
                partners);
    }

    @BeforeEach
    void partnersShareWithEverybody() {
        reset(partners);
        when(partners.getFederatedKbFile(anyInt(), any(), anyInt(), any())).thenReturn(null);
    }

    /** A member who manages the wiki, and so may open every document of the station. */
    private static StationSession manager() {
        return stationSession(member, StationPermission.KNOWLEDGE_MANAGER);
    }

    private static CreateQuestionCommand trueFalse(String title) {
        return CreateQuestionCommand.builder(catalogId, QuizQuestionType.TRUE_FALSE, title)
                .configJson("{\"correctAnswer\":true}")
                .source(QuizQuestionSource.AI_GENERATED)
                .build();
    }

    private static KbFile fileAt(int stationId, int id) {
        var file = knowledgeBaseRepo.createFile(
                stationId, null, "Doc " + id, "", KbFileType.MARKDOWN, "text/markdown", 0, null, member.id());
        when(wiki.findFile(file.id())).thenReturn(Optional.of(file));
        return file;
    }

    @Test
    void aQuestionIsCreatedWithItsSourcesInOrder() {
        var file = fileAt(station.id(), 1);
        var own = new QuizSourceRef(file.id(), null, null, "Merkblatt", 3, null, "Ein Satz aus dem Merkblatt.");
        var shared = new QuizSourceRef(null, PARTNER, 8, "Hydranten", null, "Nachbarwache", "Ein Satz der Partner.");

        var question = service.create(station.id(), trueFalse("Mit Quellen?"), List.of(own, shared));

        var read = service.sourcesFor(manager(), question.id());
        assertEquals(List.of(own, shared), read.sources());
        assertEquals(0, read.hidden());
        assertTrue(read.sources().getLast().shared());
        assertEquals(
                "- Merkblatt: \"Ein Satz aus dem Merkblatt.\"\n- Hydranten: \"Ein Satz der Partner.\"",
                service.passagesOf(manager(), question.id()));
    }

    @Test
    void aQuestionWithoutSourcesHasNone() {
        var question = service.create(station.id(), trueFalse("Ohne Quellen?"), null);

        assertTrue(service.sourcesFor(manager(), question.id()).sources().isEmpty());
        assertEquals("", service.passagesOf(manager(), question.id()));
    }

    @Test
    void aPassageOfADocumentTheReaderMayNotOpenStaysHidden() {
        var open = fileAt(station.id(), 5);
        var closed = fileAt(station.id(), 6);
        access.setRestrictions(
                null,
                closed.id(),
                new RestrictionSelection(
                        List.of(StationUserType.MANAGER), List.of(), List.of(), List.of(), RestrictionMode.AND));
        var question = service.create(
                station.id(),
                trueFalse("Geheim?"),
                List.of(
                        new QuizSourceRef(open.id(), null, null, "Offen", 1, null, "Steht für alle da."),
                        new QuizSourceRef(closed.id(), null, null, "Führung", 1, null, "Nur für die Führung.")));
        var plain = stationSession(reader, StationPermission.TEST_CATALOG_VIEW);

        var read = service.sourcesFor(plain, question.id());

        assertEquals(
                List.of("Offen"),
                read.sources().stream().map(QuizSourceRef::title).toList());
        assertEquals(1, read.hidden());
        assertEquals("- Offen: \"Steht für alle da.\"", service.passagesOf(plain, question.id()));
        assertEquals(2, service.sourcesFor(manager(), question.id()).sources().size());
    }

    @Test
    void aRestrictedDocumentInTheTrashStaysHidden() {
        var closed = fileAt(station.id(), 7);
        access.setRestrictions(
                null,
                closed.id(),
                new RestrictionSelection(
                        List.of(StationUserType.MANAGER), List.of(), List.of(), List.of(), RestrictionMode.AND));
        var question = service.create(
                station.id(),
                trueFalse("Im Korb geheim?"),
                List.of(new QuizSourceRef(closed.id(), null, null, "Führung", 1, null, "Nur für die Führung.")));

        knowledgeBaseRepo.softDeleteFile(closed.id(), member.id());

        var plain = stationSession(reader, StationPermission.TEST_CATALOG_VIEW);
        assertEquals(1, service.sourcesFor(plain, question.id()).hidden());
        assertEquals("", service.passagesOf(plain, question.id()));
        var managed = service.sourcesFor(manager(), question.id()).sources().getFirst();
        assertNull(managed.fileId());
        assertEquals("Führung", managed.title());
    }

    @Test
    void onePartnerDocumentIsAskedOncePerReading() {
        var question = service.create(
                station.id(),
                trueFalse("Zweimal?"),
                List.of(
                        new QuizSourceRef(null, PARTNER, 11, "Doppelt", null, "Nachbarwache", "Erster Satz dazu."),
                        new QuizSourceRef(null, PARTNER, 11, "Doppelt", null, "Nachbarwache", "Zweiter Satz dazu.")));

        assertEquals(2, service.sourcesFor(manager(), question.id()).sources().size());

        verify(partners, times(1)).getFederatedKbFile(anyInt(), eq(PARTNER), eq(11), any());
    }

    @Test
    void aPartnerPassageFollowsWhatThePartnerAllowsTheReader() {
        var question = service.create(
                station.id(),
                trueFalse("Partner?"),
                List.of(
                        new QuizSourceRef(null, PARTNER, 8, "Geteilt", null, "Nachbarwache", "Für alle geteilt."),
                        new QuizSourceRef(null, PARTNER, 9, "Team", null, "Nachbarwache", "Nur für das Team.")));
        when(partners.getFederatedKbFile(anyInt(), eq(PARTNER), eq(9), any()))
                .thenThrow(KnowledgeBaseRefusal.KB_ENTRY_NOT_YOURS_TO_OPEN.raise());

        var read = service.sourcesFor(manager(), question.id());

        assertEquals(
                List.of("Geteilt"),
                read.sources().stream().map(QuizSourceRef::title).toList());
        assertEquals(1, read.hidden());
    }

    @Test
    void aPartnerThatCannotBeAskedHidesItsPassage() {
        var question = service.create(
                station.id(),
                trueFalse("Offline?"),
                List.of(new QuizSourceRef(null, PARTNER, 10, "Fern", null, "Nachbarwache", "Ein Satz von fern.")));
        when(partners.getFederatedKbFile(anyInt(), eq(PARTNER), eq(10), any()))
                .thenThrow(new IllegalStateException("unreachable"));

        assertEquals(1, service.sourcesFor(manager(), question.id()).hidden());
    }

    @Test
    void aDeletedDocumentLeavesItsTitleAndPassage() {
        var file = fileAt(station.id(), 2);
        var question = service.create(
                station.id(),
                trueFalse("Gelöscht?"),
                List.of(new QuizSourceRef(file.id(), null, null, "Weg", 1, null, "Was einmal da stand.")));

        knowledgeBaseRepo.purgeFile(file.id());

        var kept = service.sourcesFor(stationSession(reader), question.id())
                .sources()
                .getFirst();
        assertNull(kept.fileId());
        assertEquals("Weg", kept.title());
        assertEquals("Was einmal da stand.", kept.excerpt());
    }

    @Test
    void aDocumentInTheTrashIsReadWithoutALinkAndComesBackWithIt() {
        var file = fileAt(station.id(), 4);
        var question = service.create(
                station.id(),
                trueFalse("Papierkorb?"),
                List.of(new QuizSourceRef(file.id(), null, null, "Im Korb", 1, null, "Ein Satz im Korb.")));

        knowledgeBaseRepo.softDeleteFile(file.id(), member.id());
        assertNull(service.sourcesFor(manager(), question.id())
                .sources()
                .getFirst()
                .fileId());

        knowledgeBaseRepo.restoreFile(file.id(), false);
        assertEquals(
                file.id(),
                service.sourcesFor(manager(), question.id())
                        .sources()
                        .getFirst()
                        .fileId());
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

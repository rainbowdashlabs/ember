/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicQuizServiceTest {
    private static final UUID STATION = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID PICTURE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final MediaContent IMAGE = new MediaContent(new byte[] {1, 2}, "image/webp");

    private QuizCatalogRepository catalogs;
    private StationRepository stations;
    private PublicQuizService service;
    private final ModuleAvailability modules = mock(ModuleAvailability.class);
    private final QuizQuestionImageService images = mock(QuizQuestionImageService.class);
    private final QuizQuestionPictureService pictures = mock(QuizQuestionPictureService.class);

    @BeforeEach
    void setup() {
        catalogs = mock(QuizCatalogRepository.class);
        stations = mock(StationRepository.class);
        service = new PublicQuizService(catalogs, stations, modules, images, pictures);
        var station = mock(Station.class);
        when(station.id()).thenReturn(3);
        when(stations.findByUid(STATION)).thenReturn(Optional.of(station));
    }

    @Test
    void thePublicCatalogsOfTheStationAreListedBareOfEverythingElse() {
        var catalog = mock(QuizCatalog.class);
        when(catalog.id()).thenReturn(1);
        when(catalog.name()).thenReturn("Knoten");
        when(catalog.description()).thenReturn("d");
        when(catalogs.findPublicByStation(3)).thenReturn(List.of(catalog));

        assertEquals(List.of(new PublicQuizService.PublicQuizCatalog(1, "Knoten", "d")), service.catalogs(STATION));
    }

    @Test
    void aRandomQuestionComesFromTheNamedCatalogs() {
        var question = mock(QuizQuestion.class);
        when(question.id()).thenReturn(9);
        when(question.quizQuestionType()).thenReturn(QuizQuestionType.values()[0]);
        when(question.title()).thenReturn("Welcher Knoten?");
        when(catalogs.findRandomPublicQuestion(3, List.of(1, 2))).thenReturn(Optional.of(question));

        var picked = service.randomQuestion(STATION, List.of(1, 2));

        assertEquals(9, picked.id());
        assertEquals("Welcher Knoten?", picked.title());
    }

    @Test
    void nothingToPickFromOrNoStationIsRefused() {
        when(catalogs.findRandomPublicQuestion(anyInt(), any())).thenReturn(Optional.empty());

        assertEquals(
                QuizRefusal.PUBLIC_QUIZ_CATALOGS_EMPTY,
                assertThrows(RefusalResponse.class, () -> service.randomQuestion(STATION, List.of()))
                        .refusal());
        assertEquals(
                QuizRefusal.PUBLIC_QUIZ_NO_QUESTION_HERE,
                assertThrows(RefusalResponse.class, () -> service.randomQuestion(STATION, List.of(1)))
                        .refusal());
        assertEquals(
                QuizRefusal.PUBLIC_QUIZ_STATION_NOT_HERE,
                assertThrows(RefusalResponse.class, () -> service.catalogs(UUID.randomUUID()))
                        .refusal());
    }

    /** A station whose quiz is switched off has no public quiz. */
    @Test
    void aSwitchedOffQuizHasNoPublicSide() {
        when(modules.disabledAt(3)).thenReturn(Set.of(StationModule.QUIZ));

        assertEquals(
                QuizRefusal.PUBLIC_QUIZ_STATION_NOT_HERE,
                assertThrows(RefusalResponse.class, () -> service.catalogs(STATION))
                        .refusal());
    }

    /**
     * Puts question 9 into catalog 1, owned by the given station and public or not as given.
     */
    private void questionInCatalog(int stationId, boolean publicRender) {
        var question = mock(QuizQuestion.class);
        when(question.id()).thenReturn(9);
        when(question.catalogId()).thenReturn(1);
        when(catalogs.findQuestionById(9)).thenReturn(Optional.of(question));
        var catalog = mock(QuizCatalog.class);
        when(catalog.id()).thenReturn(1);
        when(catalog.stationId()).thenReturn(stationId);
        when(catalog.publicRender()).thenReturn(publicRender);
        when(catalogs.findById(1)).thenReturn(Optional.of(catalog));
    }

    private static void assertPictureNotHere(Executable call) {
        assertEquals(
                QuizRefusal.QUIZ_PICTURE_NOT_HERE,
                assertThrows(RefusalResponse.class, call).refusal());
    }

    /** The main picture of a question in a public catalog of the station is served. */
    @Test
    void theMainPictureOfAPublicQuestionIsServed() {
        questionInCatalog(3, true);
        when(images.read(3, 9, 512)).thenReturn(Optional.of(IMAGE));

        assertSame(IMAGE, service.questionImage(service.resolvePictureStation(STATION), 9, 512));
    }

    /** A question whose catalog is not public keeps its picture to itself. */
    @Test
    void theMainPictureOfANonPublicQuestionIsRefused() {
        questionInCatalog(3, false);
        when(images.read(anyInt(), anyInt(), anyInt())).thenReturn(Optional.of(IMAGE));

        assertPictureNotHere(() -> service.questionImage(service.resolvePictureStation(STATION), 9, 0));
    }

    /** A public question of another station is not reachable through this station's address. */
    @Test
    void theMainPictureOfAnotherStationsQuestionIsRefused() {
        questionInCatalog(4, true);
        when(images.read(anyInt(), anyInt(), anyInt())).thenReturn(Optional.of(IMAGE));

        assertPictureNotHere(() -> service.questionImage(service.resolvePictureStation(STATION), 9, 0));
    }

    /** A missing question, a question without a picture and an unknown station end alike. */
    @Test
    void everyMissOfTheMainPictureEndsAlike() {
        questionInCatalog(3, true);
        when(images.read(3, 9, 0)).thenReturn(Optional.empty());

        assertPictureNotHere(() -> service.questionImage(service.resolvePictureStation(STATION), 9, 0));
        assertPictureNotHere(() -> service.questionImage(service.resolvePictureStation(STATION), 10, 0));
        assertPictureNotHere(() -> service.resolvePictureStation(UUID.randomUUID()));
    }

    /** A station whose quiz is switched off serves no question pictures. */
    @Test
    void aSwitchedOffQuizServesNoPictures() {
        questionInCatalog(3, true);
        when(images.read(3, 9, 0)).thenReturn(Optional.of(IMAGE));
        when(modules.disabledAt(3)).thenReturn(Set.of(StationModule.QUIZ));

        assertPictureNotHere(() -> service.resolvePictureStation(STATION));
    }

    /** A further picture of a question in a public catalog of the station is served. */
    @Test
    void aFurtherPictureOfAPublicQuestionIsServed() {
        questionInCatalog(3, true);
        when(pictures.findInStation(PICTURE, 3))
                .thenReturn(Optional.of(new QuizQuestionPicture(5, 9, PICTURE, Instant.EPOCH)));
        when(pictures.read(3, PICTURE, 256)).thenReturn(Optional.of(IMAGE));

        assertSame(IMAGE, service.questionPicture(service.resolvePictureStation(STATION), PICTURE, 256));
    }

    /** A further picture of a question in a catalog that is not public is refused. */
    @Test
    void aFurtherPictureOfANonPublicQuestionIsRefused() {
        questionInCatalog(3, false);
        when(pictures.findInStation(PICTURE, 3))
                .thenReturn(Optional.of(new QuizQuestionPicture(5, 9, PICTURE, Instant.EPOCH)));
        when(pictures.read(anyInt(), any(), anyInt())).thenReturn(Optional.of(IMAGE));

        assertPictureNotHere(() -> service.questionPicture(service.resolvePictureStation(STATION), PICTURE, 0));
    }

    /**
     * A picture key that belongs to no question of this station, such as one of another station, is
     * refused, as is a picture of this station whose question sits in another station's catalog.
     */
    @Test
    void aFurtherPictureOutsideTheStationIsRefused() {
        when(pictures.findInStation(PICTURE, 3)).thenReturn(Optional.empty());
        when(pictures.read(anyInt(), any(), anyInt())).thenReturn(Optional.of(IMAGE));

        assertPictureNotHere(() -> service.questionPicture(service.resolvePictureStation(STATION), PICTURE, 0));

        questionInCatalog(4, true);
        when(pictures.findInStation(PICTURE, 3))
                .thenReturn(Optional.of(new QuizQuestionPicture(5, 9, PICTURE, Instant.EPOCH)));

        assertPictureNotHere(() -> service.questionPicture(service.resolvePictureStation(STATION), PICTURE, 0));
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.media.MediaLayoutFixtures;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.backend.local.LocalStorageBackend;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * A catalog leaves as an archive with its pictures and arrives with them, every further picture under a
 * key of its own; a plain catalog file still reads, and an archive with something that is no picture is
 * refused before anything is kept.
 */
class QuizCatalogArchiveServiceTest extends RepositoryTestBase {
    private static Station source;
    private static Station target;
    private static QuizQuestionImageService imageService;
    private static QuizQuestionPictureService pictureService;
    private static QuizQuestionService questionService;
    private static QuizCatalogTransferService transferService;
    private static QuizCatalogArchiveService archives;
    private static QuizCatalogArchiveService smallArchives;

    @BeforeAll
    static void setup() throws IOException {
        source = stationRepo.create("QuizArchiveSource");
        target = stationRepo.create("QuizArchiveTarget");
        var backend = new LocalStorageBackend(Files.createTempDirectory("quiz-archive"));
        var images = new ImageVariants(new StorageService(new StorageBackendResolver(backend), backend));
        imageService = new QuizQuestionImageService(images, stationRepo);
        pictureService = new QuizQuestionPictureService(quizQuestionPictureRepo, images, stationRepo);
        questionService = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        var catalogService = new QuizCatalogService(quizCatalogRepo);
        var staging = new QuizImportStaging(Files.createTempDirectory("quiz-staging"), Clock.systemUTC());
        var api = new Api();
        var quota = mock(StorageQuotaService.class);
        transferService = new QuizCatalogTransferService(
                catalogService,
                questionService,
                new QuizArchivePictures(staging, imageService, pictureService, quota, api));
        archives = new QuizCatalogArchiveService(
                transferService, questionService, imageService, pictureService, staging, quota, api);
        smallArchives = new QuizCatalogArchiveService(
                transferService, questionService, imageService, pictureService, staging, quota, api, 64);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(source.id());
        stationRepo.delete(target.id());
    }

    @Test
    void aCatalogTravelsWithItsPicturesAndItsFurtherPicturesGetNewKeys() throws IOException {
        var catalog = quizCatalogRepo.create(source.id(), "Archiv", "", true, CatalogMetadata.none(), null);
        var question = quizCatalogRepo.createQuestion(
                catalog.id(),
                null,
                QuizQuestionType.IMAGE_TEXT,
                "Was ist das?",
                "",
                "uploaded",
                1.0,
                false,
                "{\"answer\":\"Hydrant\"}",
                0);
        byte[] picture = MediaLayoutFixtures.picture("picture.webp");
        imageService.store(source.id(), question.id(), picture, 0);
        var further = pictureService.add(source.id(), question.id(), picture, 0);

        byte[] archive = archives.export(catalog);

        var names = entryNames(archive);
        assertTrue(names.contains(QuizCatalogArchiveService.CATALOG_ENTRY));
        assertEquals(3, names.size(), "the catalog, the main picture and the further picture");

        var staged = archives.stage(target.id(), archive);
        assertNotNull(staged.stagingId());
        assertEquals(2, staged.pictures().size());
        var entry = staged.catalog().questions().getFirst();
        assertNotNull(archives.stagedPicture(staged.stagingId(), target.id(), entry.image()));

        var imported = archives.importInto(target.id(), staged.catalog(), staged.stagingId())
                .catalog();
        assertNotNull(imported);
        var refusedAgain =
                assertThrows(RefusalResponse.class, () -> archives.requireStaging(staged.stagingId(), target.id()));
        assertEquals(QuizRefusal.QUIZ_IMPORT_STAGING_GONE, refusedAgain.refusal(), "the staging goes once used");
        var copy = questionService.findQuestions(imported.id()).getFirst();
        assertEquals("uploaded", copy.imageUrl());
        assertTrue(imageService.exists(target.id(), copy.id()), "the main picture arrived");
        var arrived = pictureService.list(copy.id());
        assertEquals(1, arrived.size(), "the further picture arrived");
        assertNotEquals(further.key(), arrived.getFirst().key(), "the copy has a key of its own");
    }

    @Test
    void aStagedPictureIsReadOnlyByTheStationThatStagedIt() throws IOException {
        byte[] picture = MediaLayoutFixtures.picture("picture.webp");
        var staged = archives.stage(target.id(), archiveWith("pictures/a.webp", picture));

        var refused = assertThrows(
                RefusalResponse.class,
                () -> archives.stagedPicture(staged.stagingId(), source.id(), "pictures/a.webp"));
        assertEquals(QuizRefusal.QUIZ_IMPORT_STAGING_GONE, refused.refusal());
        var importRefused =
                assertThrows(RefusalResponse.class, () -> archives.requireStaging(staged.stagingId(), source.id()));
        assertEquals(QuizRefusal.QUIZ_IMPORT_STAGING_GONE, importRefused.refusal());
    }

    @Test
    void aPlainCatalogFileIsReadWithoutAStaging() {
        String file = """
                {"formatVersion":1,"catalog":{"name":"Klartext"},"questions":[]}""";

        var staged = archives.stage(target.id(), file.getBytes(StandardCharsets.UTF_8));

        assertNull(staged.stagingId());
        assertEquals("Klartext", staged.catalog().catalog().name());
    }

    @Test
    void anArchiveWithSomethingThatIsNoPictureIsRefused() {
        byte[] notAPicture = "no picture".getBytes(StandardCharsets.UTF_8);

        var refused = assertThrows(
                RefusalResponse.class, () -> archives.stage(target.id(), archiveWith("pictures/a.webp", notAPicture)));

        assertEquals(QuizRefusal.QUIZ_ARCHIVE_PICTURE_NOT_TAKEN, refused.refusal());
    }

    @Test
    void anArchiveWithoutACatalogFileIsRefused() throws IOException {
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("readme.txt"));
            zip.write("nothing".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }

        var refused = assertThrows(RefusalResponse.class, () -> archives.stage(target.id(), out.toByteArray()));

        assertEquals(QuizRefusal.QUIZ_ARCHIVE_NOT_READ, refused.refusal());
    }

    /** An archive unpacking to more than the limit is refused before it is read to the end. */
    @Test
    void anArchiveUnpackingBeyondTheLimitIsRefused() throws IOException {
        byte[] picture = MediaLayoutFixtures.picture("picture.webp");

        var refused = assertThrows(
                RefusalResponse.class, () -> smallArchives.stage(target.id(), archiveWith("pictures/a.webp", picture)));

        assertEquals(QuizRefusal.QUIZ_ARCHIVE_TOO_LARGE, refused.refusal());
    }

    /**
     * An import whose staging is gone imports the questions without their pictures, and no question
     * keeps a picture flag it has no picture for.
     */
    @Test
    void anImportWhoseStagingIsGoneArrivesWithoutPictures() throws IOException {
        byte[] picture = MediaLayoutFixtures.picture("picture.webp");
        var staged = archives.stage(target.id(), archiveWith("pictures/a.webp", picture));
        archives.release(staged.stagingId());

        var imported = transferService
                .importInto(target.id(), staged.catalog(), staged.stagingId())
                .catalog();

        assertNotNull(imported);
        var question = questionService.findQuestions(imported.id()).getFirst();
        assertNull(question.imageUrl());
        assertTrue(pictureService.list(question.id()).isEmpty());
    }

    /** A station keeps one staging: staging a second archive lets go of the first. */
    @Test
    void stagingASecondArchiveLetsGoOfTheFirst() throws IOException {
        byte[] picture = MediaLayoutFixtures.picture("picture.webp");
        var first = archives.stage(target.id(), archiveWith("pictures/a.webp", picture));
        var second = archives.stage(target.id(), archiveWith("pictures/a.webp", picture));

        var refused =
                assertThrows(RefusalResponse.class, () -> archives.requireStaging(first.stagingId(), target.id()));
        assertEquals(QuizRefusal.QUIZ_IMPORT_STAGING_GONE, refused.refusal());
        archives.requireStaging(second.stagingId(), target.id());
    }

    private static byte[] archiveWith(String pictureFile, byte[] picture) throws IOException {
        String catalog = """
                {"formatVersion":2,"catalog":{"name":"Bilder"},"questions":[
                  {"quizQuestionType":"IMAGE_TEXT","title":"Was ist das?","description":"",
                   "config":{"answer":"Hydrant"},"image":"%s"}]}""".formatted(pictureFile);
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(QuizCatalogArchiveService.CATALOG_ENTRY));
            zip.write(catalog.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry(pictureFile));
            zip.write(picture);
            zip.closeEntry();
        }
        return out.toByteArray();
    }

    private static Set<String> entryNames(byte[] archive) throws IOException {
        var names = new HashSet<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) names.add(entry.getName());
        }
        return names;
    }
}

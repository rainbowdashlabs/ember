/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.image.ImageFormat;
import dev.chojo.ember.feature.media.image.MediaTypes;
import dev.chojo.ember.feature.quiz.entity.CatalogTransfer;
import dev.chojo.ember.feature.quiz.entity.CatalogTransfer.CatalogTransferPicture;
import dev.chojo.ember.feature.quiz.entity.CatalogTransfer.CatalogTransferQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.service.QuizCatalogTransferService.ImportOutcome;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * A catalog together with its pictures as one compressed archive: {@value #CATALOG_ENTRY} holds the
 * catalog file, and every picture its questions name sits under {@value #PICTURE_FOLDER}.
 *
 * <p>An uploaded file is read here, on the server. A plain catalog file is read as it always was. An
 * archive hands back its catalog to be looked over and changed, and its pictures are staged until the
 * import is confirmed. Only pictures a question names are kept, each one checked like an upload, and an
 * archive that unpacks to more than {@link #MAX_UNPACKED_BYTES} is refused before it fills the disk.
 */
@Singleton
public class QuizCatalogArchiveService {
    /** The catalog file inside an archive. */
    static final String CATALOG_ENTRY = "catalog.json";
    /** The folder the pictures sit in inside an archive. */
    static final String PICTURE_FOLDER = "pictures/";
    /** The longest side a picture is written at, the largest the questions show. */
    static final int EXPORT_SIDE = 1024;
    /** The most an archive may unpack to, whatever it weighs packed. */
    static final long MAX_UNPACKED_BYTES = 200L * 1024 * 1024;
    /** The most the catalog file inside an archive may weigh. */
    static final long MAX_CATALOG_BYTES = 20L * 1024 * 1024;

    private static final byte[] ZIP_SIGNATURE = {'P', 'K', 3, 4};

    private final QuizCatalogTransferService transferService;
    private final QuizQuestionService questionService;
    private final QuizQuestionImageService imageService;
    private final QuizQuestionPictureService pictureService;
    private final QuizImportStaging staging;
    private final StorageQuotaService quotaService;
    private final Api apiConfig;
    private final long maxUnpackedBytes;

    @Inject
    public QuizCatalogArchiveService(
            QuizCatalogTransferService transferService,
            QuizQuestionService questionService,
            QuizQuestionImageService imageService,
            QuizQuestionPictureService pictureService,
            QuizImportStaging staging,
            StorageQuotaService quotaService,
            Api apiConfig) {
        this(
                transferService,
                questionService,
                imageService,
                pictureService,
                staging,
                quotaService,
                apiConfig,
                MAX_UNPACKED_BYTES);
    }

    QuizCatalogArchiveService(
            QuizCatalogTransferService transferService,
            QuizQuestionService questionService,
            QuizQuestionImageService imageService,
            QuizQuestionPictureService pictureService,
            QuizImportStaging staging,
            StorageQuotaService quotaService,
            Api apiConfig,
            long maxUnpackedBytes) {
        this.transferService = transferService;
        this.questionService = questionService;
        this.imageService = imageService;
        this.pictureService = pictureService;
        this.staging = staging;
        this.quotaService = quotaService;
        this.apiConfig = apiConfig;
        this.maxUnpackedBytes = maxUnpackedBytes;
    }

    /**
     * Writes a catalog with its pictures as an archive.
     *
     * @param catalog the catalog
     * @return the archive's bytes
     */
    public byte[] export(QuizCatalog catalog) {
        var questions = questionService.findQuestions(catalog.id());
        var transfer = transferService.export(catalog, questions);
        var picturesByQuestion = pictureService.listByCatalog(catalog.id());
        var files = new LinkedHashMap<String, byte[]>();
        var entries = new ArrayList<CatalogTransferQuestion>();
        for (int i = 0; i < questions.size(); i++) {
            var question = questions.get(i);
            var entry = transfer.questions().get(i);
            String mainName = "question-" + (i + 1);
            String image = imageService
                    .read(catalog.stationId(), question.id(), EXPORT_SIDE)
                    .map(picture -> keep(files, mainName, picture))
                    .orElse(null);
            var pictures = new ArrayList<CatalogTransferPicture>();
            for (var picture : picturesByQuestion.getOrDefault(question.id(), List.of())) {
                pictureService
                        .read(catalog.stationId(), picture.key(), EXPORT_SIDE)
                        .map(content -> keep(files, picture.key().toString(), content))
                        .ifPresent(file -> pictures.add(
                                new CatalogTransferPicture(picture.key().toString(), file)));
            }
            entries.add(withPictures(entry, image, pictures));
        }
        var archived =
                new CatalogTransfer(transfer.formatVersion(), transfer.catalog(), transfer.categories(), entries);
        return zip(archived, files);
    }

    /**
     * Reads an uploaded catalog file or archive. The pictures of an archive are staged for the station.
     *
     * @param stationId the station importing
     * @param upload    the uploaded file
     * @return the catalog to look over, with the staging its pictures wait in
     */
    public StagedCatalog stage(int stationId, byte[] upload) {
        if (!isArchive(upload)) {
            return new StagedCatalog(null, transferService.read(parse(upload)), List.of());
        }
        var unpacked = unzip(upload);
        byte[] catalogFile = unpacked.remove(CATALOG_ENTRY);
        if (catalogFile == null) throw QuizRefusal.QUIZ_ARCHIVE_NOT_READ.raise();
        var transfer = transferService.read(parse(catalogFile));
        var pictures = new LinkedHashMap<String, byte[]>();
        long mainBytes = 0;
        long furtherBytes = 0;
        for (var question : transfer.questions()) {
            String image = question.image();
            if (image != null) mainBytes += take(unpacked, image, pictures);
            for (var picture : question.picturesOrNone()) furtherBytes += take(unpacked, picture.file(), pictures);
        }
        quotaService.checkQuota(stationId, StorageCategory.IMAGE_QUIZ_QUESTION, mainBytes);
        quotaService.checkQuota(stationId, StorageCategory.IMAGE_QUIZ_QUESTION_PICTURE, furtherBytes);
        UUID stagingId = pictures.isEmpty() ? null : staging.stage(stationId, pictures);
        return new StagedCatalog(stagingId, transfer, List.copyOf(pictures.keySet()));
    }

    /**
     * A staged picture for the station that staged it.
     */
    public MediaContent stagedPicture(UUID stagingId, int stationId, String file) {
        byte[] data = staging.read(stagingId, stationId, file).orElseThrow(QuizRefusal.QUIZ_IMPORT_STAGING_GONE::raise);
        var format = ImageFormat.sniff(data).orElseThrow(QuizRefusal.QUIZ_IMPORT_STAGING_GONE::raise);
        return new MediaContent(data, format.mimeType());
    }

    /**
     * Creates the catalog a file describes in one transaction, with the pictures of its staging, and
     * lets go of the staging once the catalog stands. A picture that cannot be stored, or that would go
     * past the station's quota, undoes the whole import.
     *
     * @param stagingId the staging of the archive, null for a plain catalog file
     * @return the created catalog, or the problems that stopped anything from being created
     */
    public ImportOutcome importInto(int stationId, CatalogTransfer transfer, @Nullable UUID stagingId) {
        requireStaging(stagingId, stationId);
        var outcome = Transactions.call(() -> transferService.importInto(stationId, transfer, stagingId));
        if (outcome.catalog() != null) release(stagingId);
        return outcome;
    }

    /**
     * Adds the questions of a file to an existing catalog in one transaction, with the pictures of its
     * staging, and lets go of the staging once they stand.
     *
     * @param stagingId the staging of the archive, null for a plain catalog file
     * @return the catalog, or the problems that stopped anything from being added
     */
    public ImportOutcome appendTo(QuizCatalog catalog, CatalogTransfer transfer, @Nullable UUID stagingId) {
        requireStaging(stagingId, catalog.stationId());
        var outcome = Transactions.call(() -> transferService.appendTo(catalog, transfer, stagingId));
        if (outcome.catalog() != null) release(stagingId);
        return outcome;
    }

    /**
     * Refuses an import naming a staging that is not the station's or no longer kept.
     */
    public void requireStaging(@Nullable UUID stagingId, int stationId) {
        if (stagingId != null && !staging.isKeptFor(stagingId, stationId)) {
            throw QuizRefusal.QUIZ_IMPORT_STAGING_GONE.raise();
        }
    }

    /**
     * Lets go of a staging once its import is done.
     */
    public void release(@Nullable UUID stagingId) {
        if (stagingId != null) staging.drop(stagingId);
    }

    /**
     * Keeps a picture a question names, once, refusing the archive when it is no picture taken here.
     *
     * @return the bytes it adds, nothing when the archive does not hold it or it was kept already
     */
    private long take(Map<String, byte[]> unpacked, String file, Map<String, byte[]> pictures) {
        if (pictures.containsKey(file)) return 0;
        byte[] data = unpacked.get(file);
        if (data == null) return 0;
        if (ImageFormat.sniff(data).isEmpty()) throw QuizRefusal.QUIZ_ARCHIVE_PICTURE_NOT_TAKEN.raise();
        pictures.put(file, data);
        return data.length;
    }

    private static String keep(Map<String, byte[]> files, String name, MediaContent picture) {
        String file = PICTURE_FOLDER + name + "." + MediaTypes.extensionFor(picture.contentType());
        files.put(file, picture.data());
        return file;
    }

    private static CatalogTransferQuestion withPictures(
            CatalogTransferQuestion entry, @Nullable String image, List<CatalogTransferPicture> pictures) {
        return new CatalogTransferQuestion(
                entry.categoryKey(),
                entry.quizQuestionType(),
                entry.title(),
                entry.description(),
                image != null ? QuizCatalogTransferService.UPLOADED_PICTURE : null,
                entry.points(),
                entry.autoPoints(),
                entry.config(),
                entry.position(),
                image,
                pictures.isEmpty() ? null : List.copyOf(pictures),
                entry.source(),
                entry.difficulty(),
                entry.explanation());
    }

    private static boolean isArchive(byte[] upload) {
        if (upload.length < ZIP_SIGNATURE.length) return false;
        for (int i = 0; i < ZIP_SIGNATURE.length; i++) {
            if (upload[i] != ZIP_SIGNATURE[i]) return false;
        }
        return true;
    }

    private static JsonNode parse(byte[] file) {
        try {
            return Json.MAPPER.readTree(file);
        } catch (RuntimeException e) {
            throw QuizRefusal.QUIZ_CATALOG_FILE_NOT_READ.raise();
        }
    }

    private static byte[] zip(CatalogTransfer transfer, Map<String, byte[]> files) {
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(CATALOG_ENTRY));
            zip.write(Json.MAPPER.writerWithDefaultPrettyPrinter().writeValueAsBytes(transfer));
            zip.closeEntry();
            for (var file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue());
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /**
     * Unpacks the catalog file and the pictures of an archive. Anything else in it is skipped unread, a
     * picture heavier than an upload may be is refused as soon as it crosses that weight, and the whole
     * stops at {@link #maxUnpackedBytes}.
     */
    private Map<String, byte[]> unzip(byte[] archive) {
        var entries = new HashMap<String, byte[]>();
        long unpacked = 0;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                boolean catalogFile = CATALOG_ENTRY.equals(name);
                if (entry.isDirectory() || (!catalogFile && !name.startsWith(PICTURE_FOLDER))) continue;
                long limit = catalogFile ? MAX_CATALOG_BYTES : apiConfig.maxImageSizeBytes();
                byte[] data = readBounded(zip, limit, maxUnpackedBytes - unpacked, catalogFile);
                unpacked += data.length;
                entries.put(name, data);
            }
        } catch (IOException | IllegalArgumentException e) {
            throw QuizRefusal.QUIZ_ARCHIVE_NOT_READ.raise();
        }
        return entries;
    }

    private static byte[] readBounded(InputStream in, long entryLimit, long left, boolean catalogFile)
            throws IOException {
        var out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            long size = out.size() + (long) read;
            if (size > left) throw QuizRefusal.QUIZ_ARCHIVE_TOO_LARGE.raise();
            if (size > entryLimit) {
                throw (catalogFile ? QuizRefusal.QUIZ_ARCHIVE_TOO_LARGE : QuizRefusal.QUIZ_ARCHIVE_PICTURE_NOT_TAKEN)
                        .raise();
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /**
     * An uploaded catalog, read and waiting to be confirmed.
     *
     * @param stagingId the staging its pictures wait in, null when it brought none
     * @param catalog   the catalog to look over and send back with the import
     * @param pictures  the file names of the staged pictures, which the preview shows them by
     */
    public record StagedCatalog(@Nullable UUID stagingId, CatalogTransfer catalog, List<String> pictures) {}
}

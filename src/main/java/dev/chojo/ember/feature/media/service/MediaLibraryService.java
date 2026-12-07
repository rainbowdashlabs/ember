/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.media.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.MediaLibraryRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.entity.StationFile;
import dev.chojo.ember.feature.media.entity.StationFileFolder;
import dev.chojo.ember.feature.media.entity.StationFileTag;
import dev.chojo.ember.feature.media.image.AcceptedFormats;
import dev.chojo.ember.feature.media.image.ImageProfile;
import dev.chojo.ember.feature.media.image.MediaTypes;
import dev.chojo.ember.feature.media.repository.MediaFileRepository;
import dev.chojo.ember.feature.media.repository.MediaMetaRepository;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.util.PixelBudget;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The station media library: uploading into it, browsing it, organising it, and clearing out
 * what nothing points at any more.
 *
 * <p>Two things about it are worth knowing before reading further.
 *
 * <p><b>Uploads are deduplicated per station by content hash.</b> Uploading bytes the station
 * already holds returns the existing file and records the uploader against it, rather than
 * storing a second copy. That is why ownership is a set: without it, the second member to upload
 * the same picture would be handed a file owned by somebody else and would not see the thing they
 * just uploaded.
 *
 * <p><b>Ownership scopes the browser, never delivery.</b> A member holding none of the content
 * permissions sees only what they uploaded themselves, but an image inside a ticket description
 * has to render for everyone who may read that ticket. Ownership answers "what may I pick from",
 * never "what may I see on a page".
 */
@Singleton
public class MediaLibraryService {
    /**
     * What stands in for a station identifier in a file address when the file belongs to the
     * instance rather than to a station. The delivery route takes it literally, so a picture from
     * the instance library is addressed the way a station's is and nothing reading the address
     * needs to know the difference.
     */
    public static final String INSTANCE_SCOPE = "instance";

    private static final Logger log = LoggerFactory.getLogger(MediaLibraryService.class);

    private final MediaFileRepository fileRepository;
    private final MediaMetaRepository metaRepository;
    private final MediaStorageService storage;
    private final ImageVariants images;
    private final MediaReferenceRegistry references;
    private final StorageQuotaService quotaService;

    @Inject
    public MediaLibraryService(
            MediaFileRepository fileRepository,
            MediaMetaRepository metaRepository,
            MediaStorageService storage,
            ImageVariants images,
            MediaReferenceRegistry references,
            StorageQuotaService quotaService) {
        this.fileRepository = fileRepository;
        this.metaRepository = metaRepository;
        this.storage = storage;
        this.images = images;
        this.references = references;
        this.quotaService = quotaService;
    }

    /**
     * Stores a file for the station, or returns the one it already holds when the bytes are
     * identical. Either way {@code memberId} is recorded as an uploader, so a dedup hit still
     * puts the file into that member's own list. A dedup hit stores the bytes again, in case a crashed
     * migration left the row without them.
     *
     * <p>An image declaring more pixels than {@link PixelBudget#MAX_PIXELS} is refused before
     * anything is stored, since making its variants would have to unpack every one of them.
     *
     * @param stationId the station whose library takes it, or {@code null} for the instance's own.
     *                  An instance file counts against no station's quota, because there is no
     *                  station to count it against
     * @param pageId    the page the upload came from, or {@code null} for a station-wide upload
     * @param memberId  the member uploading, or {@code null} when no member is in play (imports,
     *                  seeding, and anything the instance uploads)
     * @param declaredType the type the upload declared, or {@code null} where it declared none, which
     *                  is stored as {@link MediaTypes#UNTYPED}
     */
    public StationFile upload(
            @Nullable Integer stationId,
            @Nullable Integer pageId,
            @Nullable Integer memberId,
            String fileName,
            @Nullable String declaredType,
            byte[] data)
            throws IOException {
        String mimeType = Objects.requireNonNullElse(declaredType, MediaTypes.UNTYPED);
        boolean isImage = mimeType.startsWith("image/");
        if (isImage) PixelBudget.requireWithin(data);
        if (stationId != null) {
            if (isImage) {
                quotaService.checkImageSize(stationId, data.length);
            } else {
                quotaService.checkFileSize(stationId, data.length);
            }
        }
        String contentHash = MediaStorageService.hash(data);

        var existing = fileRepository.findByStationAndHash(stationId, contentHash);
        if (existing.isPresent()) {
            storage.store(stationId, contentHash, data, mimeType);
            recordUploader(existing.get().id(), memberId);
            return existing.get();
        }

        if (stationId != null) {
            quotaService.checkQuota(stationId, StorageCategory.MEDIA_FILES, data.length);
        }
        var file = fileRepository.create(pageId, stationId, contentHash, fileName, mimeType, data.length);
        storage.store(stationId, contentHash, data, mimeType);
        var at = storage.locate(stationId, contentHash);
        images.addSizes(at.scope(), at.category(), at.key(), data, mimeType);
        if (stationId != null) {
            quotaService.trackDelta(stationId, StorageCategory.MEDIA_FILES, data.length, 1);
        }
        recordUploader(file.id(), memberId);
        log.info("Media file {} uploaded to station {} ({} bytes)", file.id(), stationId, data.length);
        return file;
    }

    /**
     * The best-fit variant of a file for the given requested width and {@code Accept} header.
     * Non-image files always return the original.
     */
    public Optional<MediaContent> readVariant(
            @Nullable Integer stationId,
            String contentHash,
            @Nullable Integer requestedWidth,
            @Nullable String acceptHeader) {
        if (contentHash == null || contentHash.isBlank()) return Optional.empty();
        var at = storage.locate(stationId, contentHash);
        return images.read(
                ImageProfile.LIBRARY,
                at.scope(),
                at.category(),
                at.key(),
                requestedWidth == null ? 0 : requestedWidth,
                AcceptedFormats.fromAcceptHeader(acceptHeader));
    }

    /**
     * The picture of a file, for a list that shows what it holds rather than naming it.
     *
     * <p>An image is its own picture and a document with pages is its first one. Anything else has
     * none, and answers so rather than handing back the file under that name.
     */
    public Optional<MediaContent> readPicture(
            @Nullable Integer stationId, String contentHash, String mimeType, @Nullable Integer requestedWidth) {
        if (contentHash == null || contentHash.isBlank()) return Optional.empty();
        var at = storage.locate(stationId, contentHash);
        return images.picture(
                at.scope(), at.category(), at.key(), mimeType, requestedWidth == null ? 0 : requestedWidth);
    }

    /** The same, for a caller holding only the hash, which is how the delivery routes address a file. */
    public Optional<MediaContent> readPicture(
            @Nullable Integer stationId, String contentHash, @Nullable Integer requestedWidth) {
        if (contentHash == null || contentHash.isBlank()) return Optional.empty();
        return fileRepository
                .findByStationAndHash(stationId, contentHash)
                .flatMap(file -> readPicture(stationId, contentHash, file.mimeType(), requestedWidth));
    }

    /**
     * Draws the first page of every PDF in every library again, with its sizes, for pages drawn before
     * they were drawn as finely as they are now. The original stays as it is; a file that cannot be read
     * is logged and skipped.
     *
     * @return how many files were read and drawn again
     */
    public int redrawPages() {
        int redrawn = 0;
        for (var file : fileRepository.findPdfs()) {
            var content = original(file.stationId(), file.contentHash());
            if (content.isEmpty()) {
                log.warn("Media file {} could not be read back to draw its page again", file.id());
                continue;
            }
            var at = storage.locate(file.stationId(), file.contentHash());
            images.addSizes(at.scope(), at.category(), at.key(), content.get().data(), file.mimeType());
            redrawn++;
        }
        return redrawn;
    }

    /**
     * Reads a file by station and content hash, which is how the delivery routes address it.
     */
    public Optional<MediaContent> read(@Nullable Integer stationId, String contentHash) {
        if (contentHash == null || contentHash.isBlank()) return Optional.empty();
        if (fileRepository.findByStationAndHash(stationId, contentHash).isEmpty()) return Optional.empty();
        return original(stationId, contentHash);
    }

    public Optional<MediaContent> readById(int fileId) {
        var file = fileRepository.findById(fileId).orElse(null);
        if (file == null || file.contentHash() == null) return Optional.empty();
        return original(file.stationId(), file.contentHash());
    }

    private Optional<MediaContent> original(@Nullable Integer stationId, String contentHash) {
        var at = storage.locate(stationId, contentHash);
        return images.read(ImageProfile.LIBRARY, at.scope(), at.category(), at.key(), 0);
    }

    public Optional<StationFile> findFile(int fileId) {
        return fileRepository.findById(fileId);
    }

    /**
     * The file a content hash names in a library.
     *
     * @param stationId   the station whose library to look in, or {@code null} for the instance's
     * @param contentHash the hash the file is addressed by
     * @return the file, or empty where that library holds none by this hash
     */
    public Optional<StationFile> findByHash(@Nullable Integer stationId, String contentHash) {
        return fileRepository.findByStationAndHash(stationId, contentHash);
    }

    /**
     * The whole library, for a member who holds one of the content permissions.
     *
     * @param stationId the station whose library to list, or null for the instance's own
     * @param reader    the reader's permissions, which decide which kept back files belong in the answer
     */
    public List<FileListing> listLibrary(@Nullable Integer stationId, Collection<StationPermission> reader) {
        return decorate(stationId, withoutKeptBack(stationId, fileRepository.findByStation(stationId), reader));
    }

    /**
     * Only what this member uploaded, for everybody else. A flat list, because organising station
     * media stays with the people who hold a content permission - that is what makes this
     * ownership light.
     *
     * @param reader the reader's permissions, which decide which kept back files belong in the answer
     */
    public List<FileListing> listOwnUploads(int stationId, int memberId, Collection<StationPermission> reader) {
        return decorate(
                stationId, withoutKeptBack(stationId, fileRepository.findByUploader(stationId, memberId), reader));
    }

    /**
     * Whether these bytes are kept back from a reader: handed out only by owners keeping them internal, none
     * of whose internal permissions the reader holds.
     *
     * <p>Asked at the library door as well as at the owner, because a file the owner leaves out of
     * its list must not be reachable by knowing the hash of its bytes.
     *
     * @param stationId   the station whose library holds the file
     * @param contentHash the hash the file is addressed by
     * @param reader      the reader's permissions
     */
    public boolean keptBackFrom(@Nullable Integer stationId, String contentHash, Collection<StationPermission> reader) {
        return shut(references.keptBackFrom(stationId, contentHash), reader);
    }

    private List<StationFile> withoutKeptBack(
            @Nullable Integer stationId, List<StationFile> files, Collection<StationPermission> reader) {
        if (stationId == null) return files;
        Map<Integer, Set<StationPermission>> keptBack = references.keptBackFiles(stationId);
        if (keptBack.isEmpty()) return files;
        return files.stream()
                .filter(file -> !shut(keptBack.getOrDefault(file.id(), Set.of()), reader))
                .toList();
    }

    /** Whether a file kept back by these openers stays shut to a reader holding none of them. */
    private static boolean shut(Set<StationPermission> openers, Collection<StationPermission> reader) {
        return !openers.isEmpty() && openers.stream().noneMatch(reader::contains);
    }

    /**
     * The files with their tags, first uploader and whether anything uses them. Use is read from a
     * station's content, so the instance's files never claim to be unused.
     */
    private List<FileListing> decorate(@Nullable Integer stationId, List<StationFile> files) {
        Set<Integer> unused = stationId == null ? Set.of() : findUnusedFileIds(stationId);
        var ids = files.stream().map(StationFile::id).toList();
        var tagAssignments = metaRepository.findTagAssignments(ids);
        var uploaders = fileRepository.findFirstUploaders(ids);
        return files.stream()
                .map(f -> new FileListing(
                        f,
                        !unused.contains(f.id()),
                        tagAssignments.getOrDefault(f.id(), Set.of()),
                        uploaders.get(f.id())))
                .toList();
    }

    /**
     * Removes the file, its bytes and every uploader row. This is the manager's delete.
     *
     * <p>A file some entry hands out as an attachment is refused rather than deleted, and the
     * refusal shows how many entries would break. The database enforces the same thing a second
     * time through {@code ON DELETE RESTRICT}, which makes an attached file the only sort that
     * survives a bug in the reference registry.
     */
    public boolean deleteFile(int fileId) {
        var file = fileRepository.findById(fileId).orElse(null);
        if (file == null) return false;
        int handedOut = references.handedOutBy(fileId);
        if (handedOut > 0) {
            throw MediaLibraryRefusal.MEDIA_FILE_STILL_ATTACHED.raise(RefusalDetail.count(handedOut));
        }
        boolean deleted = fileRepository.delete(fileId);
        if (deleted) {
            if (file.contentHash() != null) {
                storage.delete(file.stationId(), file.contentHash());
            }
            Integer stationId = file.stationId();
            if (stationId != null) {
                quotaService.onFileDeleted(stationId, StorageCategory.MEDIA_FILES, file.fileSize());
            }
            log.info("Media file {} deleted from station {}", fileId, file.stationId());
        }
        return deleted;
    }

    /**
     * The "I uploaded the wrong picture" escape for a member without a content permission: their
     * uploader row goes, and the file goes with it only when the set empties and nothing
     * references it. Deleting bytes cannot be a per-owner act, so it must not let one member take
     * away an image another has already put into a ticket. An instance file has no uploader, so it
     * never comes this way.
     *
     * @return whether the member had uploaded the file at all
     */
    public boolean releaseUpload(int fileId, int memberId) {
        var file = fileRepository.findById(fileId).orElse(null);
        if (file == null) return false;
        if (!fileRepository.removeUploader(fileId, memberId)) return false;
        if (fileRepository.hasAnyUploader(fileId)) return true;
        Integer stationId = file.stationId();
        if (stationId != null && isReferenced(file, references.collect(stationId))) return true;
        deleteFile(fileId);
        return true;
    }

    public boolean mayRelease(int fileId, int memberId) {
        return fileRepository.hasUploader(fileId, memberId);
    }

    /**
     * The files nothing points at any more. A file somebody claims as their upload is never in
     * this set: an image may outlive the first place it was used, and taking it away from the
     * member who brought it in is the worse of the two mistakes.
     */
    public Set<Integer> findUnusedFileIds(int stationId) {
        Set<String> referenced = references.collect(stationId);
        Set<Integer> owned = new HashSet<>(fileRepository.findOwnedFileIds(stationId));
        Set<Integer> unused = new HashSet<>();
        for (var file : fileRepository.findByStation(stationId)) {
            if (owned.contains(file.id())) continue;
            if (!isReferenced(file, referenced)) unused.add(file.id());
        }
        return unused;
    }

    /**
     * Deletes every unreferenced file in the station and returns how many went. Only ever invoked
     * when a manager explicitly asks for it.
     */
    public int pruneUnusedFiles(int stationId) {
        Set<Integer> unused = findUnusedFileIds(stationId);
        int removed = 0;
        for (var file : fileRepository.findByStation(stationId)) {
            if (!unused.contains(file.id())) continue;
            if (file.contentHash() != null) {
                storage.delete(file.stationId(), file.contentHash());
            }
            fileRepository.delete(file.id());
            quotaService.onFileDeleted(stationId, StorageCategory.MEDIA_FILES, file.fileSize());
            removed++;
        }
        log.info("Pruned {} unused media files from station {}", removed, stationId);
        return removed;
    }

    private boolean isReferenced(StationFile file, Set<String> referenced) {
        return (file.contentHash() != null && referenced.contains(file.contentHash()))
                || referenced.contains(String.valueOf(file.id()));
    }

    public boolean updateFileMeta(int stationId, int fileId, @Nullable String altText, @Nullable String description) {
        var existing = fileRepository.findById(fileId).orElse(null);
        if (existing == null || !Integer.valueOf(stationId).equals(existing.stationId())) {
            log.warn("Metadata update for media file {} skipped: not a file of station {}", fileId, stationId);
            return false;
        }
        boolean updated = fileRepository.updateMeta(fileId, altText, description);
        if (updated) log.info("Media file {} was given new alt text and description", fileId);
        else log.warn("Metadata update for media file {} affected zero rows", fileId);
        return updated;
    }

    public boolean moveFileToFolder(int stationId, int fileId, @Nullable Integer folderId) {
        var file = fileRepository.findById(fileId).orElse(null);
        if (file == null || !Integer.valueOf(stationId).equals(file.stationId())) return false;
        boolean moved = metaRepository.moveFileToFolder(fileId, folderId);
        if (moved) {
            log.info("Media file {} moved to folder {} in station {}", fileId, folderId, stationId);
        }
        return moved;
    }

    public StationFileFolder createFolder(int stationId, @Nullable Integer parentId, String name, int sortOrder) {
        var folder = metaRepository.createFolder(stationId, parentId, name, sortOrder);
        log.info("Media folder {} created in station {}", folder.id(), stationId);
        return folder;
    }

    public List<StationFileFolder> listFolders(int stationId) {
        return metaRepository.findFoldersByStation(stationId);
    }

    public boolean updateFolder(int stationId, int folderId, @Nullable Integer parentId, String name, int sortOrder) {
        var folder = metaRepository.findFolder(folderId).orElse(null);
        if (folder == null || folder.stationId() != stationId) return false;
        boolean updated = metaRepository.updateFolder(folderId, parentId, name, sortOrder);
        if (updated) {
            log.info("Media folder {} updated in station {}", folderId, stationId);
        }
        return updated;
    }

    public boolean deleteFolder(int stationId, int folderId) {
        var folder = metaRepository.findFolder(folderId).orElse(null);
        if (folder == null || folder.stationId() != stationId) return false;
        boolean deleted = metaRepository.deleteFolder(folderId);
        if (deleted) {
            log.info("Media folder {} deleted from station {}", folderId, stationId);
        }
        return deleted;
    }

    public StationFileTag createTag(int stationId, String name, @Nullable String color) {
        var tag = metaRepository.createTag(stationId, name, color);
        log.info("Media tag {} created in station {}", tag.id(), stationId);
        return tag;
    }

    public List<StationFileTag> listTags(int stationId) {
        return metaRepository.findTagsByStation(stationId);
    }

    public boolean updateTag(int stationId, int tagId, String name, @Nullable String color) {
        var tag = metaRepository.findTag(tagId).orElse(null);
        if (tag == null || tag.stationId() != stationId) return false;
        boolean updated = metaRepository.updateTag(tagId, name, color);
        if (updated) {
            log.info("Media tag {} updated in station {}", tagId, stationId);
        }
        return updated;
    }

    public boolean deleteTag(int stationId, int tagId) {
        var tag = metaRepository.findTag(tagId).orElse(null);
        if (tag == null || tag.stationId() != stationId) return false;
        boolean deleted = metaRepository.deleteTag(tagId);
        if (deleted) {
            log.info("Media tag {} deleted from station {}", tagId, stationId);
        }
        return deleted;
    }

    public boolean assignTag(int stationId, int fileId, int tagId) {
        var file = fileRepository.findById(fileId).orElse(null);
        var tag = metaRepository.findTag(tagId).orElse(null);
        if (file == null
                || !Objects.equals(file.stationId(), stationId)
                || tag == null
                || tag.stationId() != stationId) {
            return false;
        }
        metaRepository.assignTag(fileId, tagId);
        log.info("Media file {} was tagged {}", fileId, tagId);
        return true;
    }

    public boolean unassignTag(int stationId, int fileId, int tagId) {
        var file = fileRepository.findById(fileId).orElse(null);
        if (file == null || !Objects.equals(file.stationId(), stationId)) return false;
        boolean unassigned = metaRepository.unassignTag(fileId, tagId);
        if (unassigned) log.info("Media file {} lost the tag {}", fileId, tagId);
        return unassigned;
    }

    private void recordUploader(int fileId, @Nullable Integer memberId) {
        if (memberId == null) return;
        fileRepository.addUploader(fileId, memberId);
    }

    /**
     * A file as the browser shows it.
     *
     * @param inUse      whether anything in the station points at the file
     * @param uploadedBy the member who first brought the file in, or {@code null} for a file that
     *                   predates uploader tracking
     */
    public record FileListing(
            StationFile file,
            boolean inUse,
            Set<Integer> tagIds,
            @Nullable Integer uploadedBy) {}
}

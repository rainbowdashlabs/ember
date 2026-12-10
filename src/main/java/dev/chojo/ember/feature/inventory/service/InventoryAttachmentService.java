/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentLevel;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentOwner;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.repository.InventoryAttachmentRepository;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The documents of inventories, their kinds and their pieces, and the one place that decides what a reader gets.
 *
 * <p>A document is a file of the media library of the station that keeps the inventory; for an association's
 * inventory that is its home station. Writing documents is for the station that keeps the inventory.
 *
 * <p>Reading follows the inventory: whoever reads the inventory reads its open documents, and those who edit it
 * ({@link StationPermission#INVENTORY_EDIT}) also the internal ones. A piece shows its own documents, then its
 * kind's, then its inventory's. A station that holds a piece of another station or of its association reads the
 * piece's open documents, never the internal ones, which stay with the keeper; so does the member a piece is handed
 * to. The lists and the downloads ask the same questions, so they cannot disagree.
 */
@Singleton
public class InventoryAttachmentService {
    private static final Logger log = LoggerFactory.getLogger(InventoryAttachmentService.class);

    private final InventoryAttachmentRepository repository;
    private final InventoryService inventories;
    private final MediaLibraryService media;

    @Inject
    public InventoryAttachmentService(
            InventoryAttachmentRepository repository, InventoryService inventories, MediaLibraryService media) {
        this.repository = repository;
        this.inventories = inventories;
        this.media = media;
    }

    /**
     * Whether a reader holding these permissions may be handed what an inventory keeps internal.
     *
     * @param permissions the reader's permissions, already expanded
     */
    public static boolean readsInternal(Collection<StationPermission> permissions) {
        return permissions.contains(StationPermission.INVENTORY_EDIT);
    }

    /**
     * A document file a reader may be handed, with the station whose media library holds it.
     *
     * @param attachment the document
     * @param libraryId  the station keeping the inventory, whose library the file is in
     */
    public record ReadableFile(InventoryAttachment attachment, int libraryId) {}

    /**
     * The documents of an inventory or a kind of the station, as the reader may have them.
     *
     * @param stationId   the station asking
     * @param inventoryId the inventory the address names
     * @param owner       the inventory itself or one of its kinds
     * @param permissions the reader's permissions, already expanded
     * @return the documents in their order
     */
    public List<InventoryAttachment> list(
            int stationId, int inventoryId, InventoryAttachmentOwner owner, Collection<StationPermission> permissions) {
        requireOwnerAt(stationId, inventoryId, owner);
        return visible(repository.findByOwner(owner), readsInternal(permissions));
    }

    /**
     * How many documents each kind of an inventory has, as the reader sees them.
     *
     * @param stationId   the station asking
     * @param inventoryId the inventory
     * @param permissions the reader's permissions, already expanded
     * @return the count by kind, leaving out the kinds without documents
     */
    public Map<Integer, Integer> kindCounts(int stationId, int inventoryId, Collection<StationPermission> permissions) {
        requireOwnerAt(stationId, inventoryId, InventoryAttachmentOwner.inventory(inventoryId));
        return repository.countsByKind(inventoryId, readsInternal(permissions));
    }

    /**
     * The documents a piece shows to a station that keeps or holds it: its own, its kind's and its inventory's.
     *
     * @param stationId   the station asking
     * @param itemId      the piece
     * @param permissions the reader's permissions, already expanded
     * @return the documents, the piece's first
     */
    public List<InventoryAttachment> listForPiece(
            int stationId, int itemId, Collection<StationPermission> permissions) {
        return shownToStation(stationId, itemId, permissions).documents();
    }

    /**
     * The open documents of a piece handed to a member, for their own gear.
     *
     * @param memberId the member
     * @param itemId   the piece
     * @return the documents, the piece's first
     */
    public List<InventoryAttachment> listForMember(int memberId, int itemId) {
        return shownToMember(memberId, itemId).documents();
    }

    /**
     * The file behind a document of an inventory or a kind of the station, where the reader may be handed it.
     *
     * @param stationId    the station asking
     * @param inventoryId  the inventory the address names
     * @param owner        the inventory itself or one of its kinds
     * @param attachmentId the document
     * @param permissions  the reader's permissions, already expanded
     * @return the document and where its file is
     */
    public ReadableFile readable(
            int stationId,
            int inventoryId,
            InventoryAttachmentOwner owner,
            int attachmentId,
            Collection<StationPermission> permissions) {
        Inventory inventory = requireOwnerAt(stationId, inventoryId, owner);
        var attachment = repository
                .findById(attachmentId)
                .filter(found -> found.owner().equals(owner))
                .filter(found -> !found.internal() || readsInternal(permissions))
                .orElseThrow(InventoryRefusal.DOCUMENT_NOT_HERE::raise);
        return new ReadableFile(attachment, inventory.stationId());
    }

    /**
     * The file behind a document a piece shows to a station that keeps or holds it.
     *
     * @param stationId    the station asking
     * @param itemId       the piece
     * @param attachmentId the document: the piece's, its kind's or its inventory's
     * @param permissions  the reader's permissions, already expanded
     * @return the document and where its file is
     */
    public ReadableFile readableOfPiece(
            int stationId, int itemId, int attachmentId, Collection<StationPermission> permissions) {
        return shownToStation(stationId, itemId, permissions).readable(attachmentId);
    }

    /**
     * The file behind an open document of a piece handed to a member.
     *
     * @param memberId     the member
     * @param itemId       the piece
     * @param attachmentId the document: the piece's, its kind's or its inventory's
     * @return the document and where its file is
     */
    public ReadableFile readableOfMember(int memberId, int itemId, int attachmentId) {
        return shownToMember(memberId, itemId).readable(attachmentId);
    }

    /**
     * Hangs a file of the station's media library on an inventory, a kind or a piece the station keeps, last
     * among its documents.
     *
     * @param stationId   the station asking
     * @param inventoryId the inventory the address names
     * @param owner       the inventory, one of its kinds or one of its pieces
     * @param fileId      the file
     * @param label       the name it is shown by, or null for the file name
     * @param internal    whether only those who edit the inventory see it
     * @return the document as written
     */
    public InventoryAttachment attach(
            int stationId,
            int inventoryId,
            InventoryAttachmentOwner owner,
            int fileId,
            @Nullable String label,
            boolean internal) {
        requireOwnerAt(stationId, inventoryId, owner);
        var file = media.findFile(fileId).orElseThrow(InventoryRefusal.DOCUMENT_FILE_NOT_HERE::raise);
        if (!Objects.equals(file.stationId(), stationId)) throw InventoryRefusal.DOCUMENT_FILE_NOT_HERE.raise();
        var attachment = repository.attach(owner, fileId, blankToNull(label), internal);
        log.info("File {} hung on {} {} of station {}", fileId, owner.level(), owner.id(), stationId);
        return attachment;
    }

    /**
     * Writes the label of a document, whether it is internal, whether lending partners see it and whether members
     * and the public see it. Making a document internal takes it out of both; asking to show an internal document
     * or one of a whole inventory in lending is refused.
     *
     * @param stationId       the station asking
     * @param inventoryId     the inventory the address names
     * @param owner           the inventory, one of its kinds or one of its pieces
     * @param attachmentId    the document
     * @param label           the name it is shown by, or null for the file name
     * @param internal        whether only those who edit the inventory see it, or null to keep it
     * @param sharedInLending whether lending partners see it, or null to keep it
     * @param sharedPublicly  whether members and the public see it, or null to keep it
     */
    public void update(
            int stationId,
            int inventoryId,
            InventoryAttachmentOwner owner,
            int attachmentId,
            @Nullable String label,
            @Nullable Boolean internal,
            @Nullable Boolean sharedInLending,
            @Nullable Boolean sharedPublicly) {
        var attachment = requireDocumentOf(stationId, inventoryId, owner, attachmentId);
        boolean keptInternal = Objects.requireNonNullElse(internal, attachment.internal());
        boolean lent = Boolean.TRUE.equals(sharedInLending);
        boolean shown = Boolean.TRUE.equals(sharedPublicly);
        if ((lent || shown) && (keptInternal || owner.level() == InventoryAttachmentLevel.INVENTORY)) {
            throw InventoryRefusal.DOCUMENT_NOT_LENDABLE.raise();
        }
        boolean shared = sharedInLending == null ? attachment.sharedInLending() : lent;
        boolean shownPublicly = sharedPublicly == null ? attachment.sharedPublicly() : shown;
        repository.update(attachmentId, blankToNull(label), keptInternal, shared, shownPublicly);
    }

    /**
     * The documents lending partners see of the given kinds and pieces: open ones marked for lending.
     *
     * @param kindIds  the kinds on offer
     * @param pieceIds the pieces on offer one by one
     * @return the documents, kind documents first
     */
    public List<InventoryAttachment> lendable(Collection<Integer> kindIds, Collection<Integer> pieceIds) {
        return repository.findLendable(kindIds, pieceIds, false);
    }

    /**
     * The documents members and the public see of the given kinds and pieces: open ones marked public.
     *
     * @param kindIds  the kinds on offer
     * @param pieceIds the pieces on offer one by one
     * @return the documents, kind documents first
     */
    public List<InventoryAttachment> shownPublicly(Collection<Integer> kindIds, Collection<Integer> pieceIds) {
        return repository.findLendable(kindIds, pieceIds, true);
    }

    /**
     * The open documents of the given kinds and pieces, whatever they are marked for: what somebody holding them
     * on a loan reads.
     *
     * @param kindIds  the kinds
     * @param pieceIds the pieces
     * @return the documents that are not internal, kind documents first
     */
    public List<InventoryAttachment> openOf(Collection<Integer> kindIds, Collection<Integer> pieceIds) {
        return repository.findOpen(kindIds, pieceIds);
    }

    /**
     * Writes the order of an owner's documents.
     *
     * @param stationId     the station asking
     * @param inventoryId   the inventory the address names
     * @param owner         the inventory, one of its kinds or one of its pieces
     * @param attachmentIds its documents in their new order
     */
    public void reorder(int stationId, int inventoryId, InventoryAttachmentOwner owner, List<Integer> attachmentIds) {
        requireOwnerAt(stationId, inventoryId, owner);
        repository.reorder(owner, attachmentIds);
    }

    /**
     * Takes a document off its owner, leaving the file in the library.
     *
     * @param stationId    the station asking
     * @param inventoryId  the inventory the address names
     * @param owner        the inventory, one of its kinds or one of its pieces
     * @param attachmentId the document
     */
    public void detach(int stationId, int inventoryId, InventoryAttachmentOwner owner, int attachmentId) {
        requireDocumentOf(stationId, inventoryId, owner, attachmentId);
        repository.detach(owner, attachmentId);
    }

    /**
     * The inventory a piece belongs to, for an address that names only the piece.
     *
     * @param itemId the piece
     * @return its inventory
     */
    public int inventoryOfPiece(int itemId) {
        return inventories
                .findItemById(itemId)
                .map(InventoryItem::inventoryId)
                .orElseThrow(InventoryRefusal.DOCUMENT_OWNER_NOT_HERE::raise);
    }

    /**
     * The inventory of the station an owner belongs to, refusing an owner of another station or of another
     * inventory than the address names.
     */
    private Inventory requireOwnerAt(int stationId, int inventoryId, InventoryAttachmentOwner owner) {
        int ownerInventory = repository.inventoryOf(owner).orElseThrow(InventoryRefusal.DOCUMENT_OWNER_NOT_HERE::raise);
        if (ownerInventory != inventoryId) throw InventoryRefusal.DOCUMENT_OWNER_NOT_HERE.raise();
        return inventories
                .findById(inventoryId)
                .filter(inventory -> inventory.stationId() == stationId)
                .orElseThrow(InventoryRefusal.DOCUMENT_OWNER_NOT_HERE::raise);
    }

    private InventoryAttachment requireDocumentOf(
            int stationId, int inventoryId, InventoryAttachmentOwner owner, int attachmentId) {
        requireOwnerAt(stationId, inventoryId, owner);
        return repository
                .findById(attachmentId)
                .filter(found -> found.owner().equals(owner))
                .orElseThrow(InventoryRefusal.DOCUMENT_NOT_HERE::raise);
    }

    /**
     * The documents a piece shows to a station that keeps or holds it. Only the station keeping its inventory
     * reads the internal ones, with the right to edit it; a station that only holds the piece reads the open ones.
     */
    private PieceDocuments shownToStation(int stationId, int itemId, Collection<StationPermission> permissions) {
        inventories.requireOnStation(itemId, stationId);
        int keeper = keeperOf(itemId);
        boolean withInternal = readsInternal(permissions) && keeper == stationId;
        return new PieceDocuments(visible(repository.findForPiece(itemId), withInternal), keeper);
    }

    /** The open documents of a piece handed to a member. */
    private PieceDocuments shownToMember(int memberId, int itemId) {
        var item = inventories
                .findItemById(itemId)
                .filter(found -> Objects.equals(found.assignedTo(), memberId))
                .orElseThrow(InventoryRefusal.DOCUMENT_OWNER_NOT_HERE::raise);
        int keeper = inventories
                .findById(item.inventoryId())
                .map(Inventory::stationId)
                .orElseThrow(InventoryRefusal.DOCUMENT_OWNER_NOT_HERE::raise);
        return new PieceDocuments(visible(repository.findForPiece(itemId), false), keeper);
    }

    private int keeperOf(int itemId) {
        return inventories
                .findById(inventoryOfPiece(itemId))
                .map(Inventory::stationId)
                .orElseThrow(InventoryRefusal.DOCUMENT_OWNER_NOT_HERE::raise);
    }

    /**
     * What a piece shows to one reader, and the station keeping it, whose library its files are in.
     *
     * @param documents the documents the reader is shown
     * @param keeper    the station keeping the piece's inventory
     */
    private record PieceDocuments(List<InventoryAttachment> documents, int keeper) {
        ReadableFile readable(int attachmentId) {
            return documents.stream()
                    .filter(found -> found.id() == attachmentId)
                    .findFirst()
                    .map(found -> new ReadableFile(found, keeper))
                    .orElseThrow(InventoryRefusal.DOCUMENT_NOT_HERE::raise);
        }
    }

    private static List<InventoryAttachment> visible(List<InventoryAttachment> attachments, boolean withInternal) {
        return attachments.stream()
                .filter(attachment -> withInternal || !attachment.internal())
                .toList();
    }

    private static @Nullable String blankToNull(@Nullable String label) {
        return label == null || label.isBlank() ? null : label.strip();
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.entity.ItemLoss;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.ItemLossRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Books lost and damaged pieces as replaced. The piece goes into the loss book with who had it, what it was
 * and what happened to it, and is then deleted, so it leaves every list, count and stock figure while the
 * book keeps how much a member has lost.
 *
 * <p>A piece is booked by hand, or when the procurement replacing it is delivered or settled from stock.
 */
@Singleton
public class ItemLossService {
    private static final Logger log = LoggerFactory.getLogger(ItemLossService.class);

    private final InventoryRepository inventoryRepository;
    private final InventoryService inventoryService;
    private final ItemLossRepository lossRepository;
    private final InventoryPictureService pictureService;
    private final MemberNameResolver names;

    @Inject
    public ItemLossService(
            InventoryRepository inventoryRepository,
            InventoryService inventoryService,
            ItemLossRepository lossRepository,
            InventoryPictureService pictureService,
            MemberNameResolver names) {
        this.inventoryRepository = inventoryRepository;
        this.inventoryService = inventoryService;
        this.lossRepository = lossRepository;
        this.pictureService = pictureService;
        this.names = names;
    }

    /**
     * The piece, where the station may replace it: written down in one of its inventories, lost or damaged,
     * and free to delete.
     *
     * @param stationId       the station
     * @param itemId          the piece
     * @param actingClusterId the body the caller answers for, or {@code null} when they act as the station
     * @return the piece
     * @throws RefusalResponse when the piece is not the station's, is in order, or may not be deleted
     */
    public InventoryItem requireReplaceable(int stationId, int itemId, @Nullable Integer actingClusterId) {
        InventoryItem item = inventoryRepository
                .findItemById(itemId)
                .filter(found -> inventoryRepository
                        .findById(found.inventoryId())
                        .map(Inventory::stationId)
                        .filter(owner -> owner == stationId)
                        .isPresent())
                .orElseThrow(InventoryRefusal.REPLACED_PIECE_NOT_HERE::raise);
        if (item.lostAt() == null && item.defectAt() == null) {
            throw InventoryRefusal.REPLACED_PIECE_IN_ORDER.raise();
        }
        inventoryService.requireDeletable(itemId, actingClusterId);
        return item;
    }

    /**
     * Books a lost or damaged piece as replaced by hand, for a replacement that came without a procurement.
     *
     * @param stationId       the station
     * @param itemId          the piece
     * @param memberId        who books it
     * @param actingClusterId the body the caller answers for, or {@code null} when they act as the station
     * @return the entry in the loss book
     */
    public ItemLoss markReplaced(int stationId, int itemId, int memberId, @Nullable Integer actingClusterId) {
        return Transactions.call(
                () -> book(stationId, requireReplaceable(stationId, itemId, actingClusterId), null, memberId));
    }

    /**
     * Books the piece an order replaces, once its replacement has arrived. A piece that can no longer be
     * booked, because it was found again, repaired or put on a movement meanwhile, stays as it is: the
     * delivery is what counts.
     *
     * @param stationId     the station of the order
     * @param itemId        the piece the order replaces
     * @param procurementId the order
     * @param memberId      who recorded the delivery, or {@code null}
     */
    public void settleReplaced(int stationId, int itemId, int procurementId, @Nullable Integer memberId) {
        InventoryItem item;
        try {
            item = requireReplaceable(stationId, itemId, null);
        } catch (RefusalResponse refused) {
            log.info("Procurement {} delivered, piece {} left as it is: {}", procurementId, itemId, refused.refusal());
            return;
        }
        book(stationId, item, procurementId, memberId);
    }

    /**
     * What a member of the station has lost and got replaced, the latest first.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the member's entries in the loss book
     */
    public List<ItemLoss> lossesOf(int stationId, int memberId) {
        return lossRepository.findByMember(stationId, memberId);
    }

    private ItemLoss book(
            int stationId, InventoryItem item, @Nullable Integer procurementId, @Nullable Integer memberId) {
        String inventoryName = inventoryRepository
                .findById(item.inventoryId())
                .map(Inventory::name)
                .orElse("");
        Integer holder = item.assignedTo();
        List<String> pictureKeys = pictureService.keysOfItem(item.id());
        var entry = lossRepository.book(
                new ItemLossRepository.NewLoss(
                        stationId,
                        item.inventoryId(),
                        inventoryName,
                        holder,
                        holder == null ? null : names.called(holder),
                        item.name(),
                        item.internalId(),
                        sizeLabelOf(item),
                        item.lostAt(),
                        item.defectAt(),
                        notesOf(item),
                        procurementId),
                memberId);
        inventoryRepository.deleteItem(item.id());
        Transactions.afterCommit(() -> pictureService.removeFiles(stationId, pictureKeys));
        log.info("Booked item {} as replaced (entry {}, procurement {})", item.id(), entry.id(), procurementId);
        return entry;
    }

    /** The loss note and the damage note of a piece, both where it was damaged and then lost. */
    private static @Nullable String notesOf(InventoryItem item) {
        String notes = Stream.of(
                        item.lostAt() != null ? item.lostNote() : null,
                        item.defectAt() != null ? item.defectNote() : null)
                .filter(Objects::nonNull)
                .filter(note -> !note.isBlank())
                .collect(Collectors.joining("\n"));
        return notes.isEmpty() ? null : notes;
    }

    private @Nullable String sizeLabelOf(InventoryItem item) {
        Integer sizeId = item.sizeId();
        if (sizeId == null) return null;
        return inventoryRepository.findSizesByIds(List.of(sizeId)).stream()
                .findFirst()
                .map(InventorySize::label)
                .orElse(null);
    }
}

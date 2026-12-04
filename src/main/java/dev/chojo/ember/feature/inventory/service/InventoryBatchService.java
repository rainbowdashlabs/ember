/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.inventory.entity.InventoryFieldDefinition;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.ItemFieldValues;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;

/**
 * Changes to several pieces of one inventory at once: their place, one field value, or their ids.
 *
 * <p>Every change runs in one transaction. What makes the whole request wrong (a piece of another
 * inventory, a box of another station, a field not every piece has, a value the field does not take)
 * refuses it before anything is written. What only stands in the way of one piece, such as a piece out
 * with a partner that cannot be put in a box, or one somebody else owns, leaves that piece as it is and
 * counts it as skipped.
 */
@Singleton
public class InventoryBatchService {
    private static final Logger log = LoggerFactory.getLogger(InventoryBatchService.class);

    private final InventoryService inventoryService;
    private final InventoryContainerService containerService;
    private final InventoryFieldDefinitionService fieldService;

    @Inject
    public InventoryBatchService(
            InventoryService inventoryService,
            InventoryContainerService containerService,
            InventoryFieldDefinitionService fieldService) {
        this.inventoryService = inventoryService;
        this.containerService = containerService;
        this.fieldService = fieldService;
    }

    /**
     * The fields every one of the pieces has after the three-level rule, with the same type, which are
     * the ones a value can be set for at once. Where two pieces describe the same key differently, the first piece's
     * description is shown; the value is still checked against each piece's own on saving.
     *
     * @param inventoryId the inventory the pieces are of
     * @param itemIds     the pieces
     * @return the shared fields in the order the first piece shows them
     */
    public List<InventoryFieldDefinition> commonFields(int inventoryId, List<Integer> itemIds) {
        List<Integer> pieces = requirePieces(inventoryId, itemIds);
        List<InventoryFieldDefinition> shared = null;
        for (int id : pieces) {
            InventoryItem item = inventoryService.findItemById(id).orElseThrow(InventoryRefusal.ITEM_NOT_HERE::raise);
            List<InventoryFieldDefinition> fields = fieldService.resolveForItem(item);
            if (shared == null) {
                shared = fields;
                continue;
            }
            Set<String> keys =
                    fields.stream().map(InventoryBatchService::typedKey).collect(Collectors.toSet());
            shared = shared.stream()
                    .filter(field -> keys.contains(typedKey(field)))
                    .toList();
        }
        return shared == null ? List.of() : shared;
    }

    /**
     * Puts the pieces into one box, or takes them out of their boxes with {@code null}.
     *
     * @param stationId   the station the inventory and the box belong to
     * @param inventoryId the inventory the pieces are of
     * @param itemIds     the pieces
     * @param containerId the box, or {@code null} for no place
     * @return how many pieces were set and how many were skipped
     */
    public PieceBatchResult place(
            int stationId, int inventoryId, List<Integer> itemIds, @Nullable Integer containerId) {
        List<Integer> pieces = requirePieces(inventoryId, itemIds);
        if (containerId != null) {
            containerService
                    .findById(containerId)
                    .filter(container -> container.stationId() == stationId)
                    .orElseThrow(InventoryRefusal.ITEM_NOT_FOR_THIS_CONTAINER::raise);
        }
        PieceBatchResult result = each(pieces, id -> containerService.setItemContainer(id, containerId));
        log.info(
                "Placed {} piece(s) of inventory {} in container {}, skipped {}",
                result.set(),
                inventoryId,
                containerId,
                result.skipped());
        return result;
    }

    /**
     * Sets one field value on every piece, or empties it with {@code null}. Values under other keys stay.
     *
     * @param inventoryId     the inventory the pieces are of
     * @param itemIds         the pieces
     * @param key             the field, which every piece has to have
     * @param value           the value, or {@code null} to empty the field
     * @param actingClusterId the association the caller acts for, or {@code null}
     * @return how many pieces were set and how many were skipped
     */
    public PieceBatchResult setField(
            int inventoryId,
            List<Integer> itemIds,
            String key,
            ItemFieldValues.@Nullable FieldValue value,
            @Nullable Integer actingClusterId) {
        List<Integer> pieces = requirePieces(inventoryId, itemIds);
        PieceBatchResult result = Transactions.call(() -> {
            int set = 0;
            int skipped = 0;
            for (int id : pieces) {
                if (!ownedByCaller(id, actingClusterId)) {
                    skipped++;
                    continue;
                }
                if (inventoryService.setFieldValue(id, key, value)) set++;
                else skipped++;
            }
            return new PieceBatchResult(set, skipped);
        });
        log.info(
                "Set field {} on {} piece(s) of inventory {}, skipped {}",
                key,
                result.set(),
                inventoryId,
                result.skipped());
        return result;
    }

    /**
     * Takes the ids of the pieces away. A piece without an id, or one somebody else owns, counts as
     * skipped.
     *
     * @param inventoryId     the inventory the pieces are of
     * @param itemIds         the pieces
     * @param actingClusterId the association the caller acts for, or {@code null}
     * @return how many ids were cleared and how many pieces were skipped
     */
    public PieceBatchResult clearIds(int inventoryId, List<Integer> itemIds, @Nullable Integer actingClusterId) {
        List<Integer> pieces = requirePieces(inventoryId, itemIds);
        PieceBatchResult result =
                each(pieces, id -> ownedByCaller(id, actingClusterId) && inventoryService.clearInternalId(id));
        log.info(
                "Cleared the ids of {} piece(s) of inventory {}, skipped {}",
                result.set(),
                inventoryId,
                result.skipped());
        return result;
    }

    /** A field's key together with its type, so two kinds' fields of one key but another type differ. */
    private static String typedKey(InventoryFieldDefinition field) {
        return field.key() + ":" + field.fieldType();
    }

    /**
     * The pieces, each named once, after checking that there is at least one and that each is of the
     * inventory.
     */
    private List<Integer> requirePieces(int inventoryId, List<Integer> itemIds) {
        if (itemIds == null || itemIds.isEmpty()) throw InventoryRefusal.BATCH_NOTHING_SELECTED.raise();
        List<Integer> pieces = List.copyOf(new LinkedHashSet<>(itemIds));
        for (int id : pieces) {
            boolean ofInventory = inventoryService
                    .findItemById(id)
                    .map(InventoryItem::inventoryId)
                    .filter(owner -> owner == inventoryId)
                    .isPresent();
            if (!ofInventory) throw InventoryRefusal.BATCH_PIECE_NOT_IN_INVENTORY.raise();
        }
        return pieces;
    }

    /**
     * Applies one change to every piece in one transaction. A piece the change is refused for, or that
     * it does not change, counts as skipped.
     */
    private static PieceBatchResult each(List<Integer> pieces, IntPredicate change) {
        return Transactions.call(() -> {
            int set = 0;
            int skipped = 0;
            for (int id : pieces) {
                try {
                    if (change.test(id)) set++;
                    else skipped++;
                } catch (RefusalResponse refused) {
                    skipped++;
                }
            }
            return new PieceBatchResult(set, skipped);
        });
    }

    /** Whether the caller may describe the piece, which partners' and the association's pieces may not be. */
    private boolean ownedByCaller(int itemId, @Nullable Integer actingClusterId) {
        try {
            inventoryService.requirePresentable(itemId, actingClusterId);
            return true;
        } catch (RefusalResponse refused) {
            return false;
        }
    }

    /**
     * What a change to several pieces did.
     *
     * @param set     the pieces it changed
     * @param skipped the pieces it left as they were
     */
    public record PieceBatchResult(int set, int skipped) {}
}

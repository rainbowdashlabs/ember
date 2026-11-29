/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventorySet;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Makes, changes and removes the sets of an inventory.
 *
 * <p>A set bundles gear of its own inventory only, and only in an inventory of different things: an
 * inventory of copies has no kinds to bundle. A part is a kind in a number, or a single piece of no kind;
 * a piece of a kind is part of a set through its kind, the way partner stations see it counted.
 */
@Singleton
public class InventorySetService {
    private static final Logger log = LoggerFactory.getLogger(InventorySetService.class);

    private final InventorySetRepository setRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final InventoryPictureService pictureService;

    @Inject
    public InventorySetService(
            InventorySetRepository setRepository,
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            InventoryPictureService pictureService) {
        this.setRepository = setRepository;
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
        this.pictureService = pictureService;
    }

    /**
     * The sets of an inventory, in their order.
     *
     * @param inventoryId the inventory
     * @return the sets with their parts
     */
    public List<InventorySet> findByInventory(int inventoryId) {
        return setRepository.findByInventory(inventoryId);
    }

    /**
     * A set of an inventory.
     *
     * @param inventoryId the inventory the set has to be in
     * @param setId       the set
     * @return the set
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when it is not in that inventory
     */
    public InventorySet require(int inventoryId, int setId) {
        return setRepository
                .findById(setId)
                .filter(set -> set.inventoryId() == inventoryId)
                .orElseThrow(InventoryRefusal.SET_NOT_HERE::raise);
    }

    /**
     * Makes a set.
     *
     * @param inventory   the inventory whose gear it bundles
     * @param name        its name
     * @param description its description in Markdown, empty for none
     * @param position    its sort position
     * @param parts       what one set holds
     * @return the set as made
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the inventory holds copies, the name is blank or a
     *                                                     part does not fit
     */
    public InventorySet create(
            Inventory inventory,
            String name,
            @Nullable String description,
            int position,
            List<InventorySetPart> parts) {
        requireDifferentThings(inventory);
        var set = setRepository.create(
                inventory.id(),
                requireName(name),
                Objects.requireNonNullElse(description, ""),
                position,
                requireParts(inventory, parts));
        log.info("Made set {} in inventory {}", set.id(), inventory.id());
        return set;
    }

    /**
     * Changes a set's name, description, position and parts at once.
     *
     * @param inventory   the inventory the set is in
     * @param setId       the set
     * @param name        its name
     * @param description its description in Markdown, empty for none
     * @param position    its sort position
     * @param parts       what one set holds now
     * @return the set as it now stands
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the set is not in that inventory, the name is blank
     *                                                     or a part does not fit
     */
    public InventorySet update(
            Inventory inventory,
            int setId,
            String name,
            @Nullable String description,
            int position,
            List<InventorySetPart> parts) {
        require(inventory.id(), setId);
        return setRepository
                .update(
                        setId,
                        requireName(name),
                        Objects.requireNonNullElse(description, ""),
                        position,
                        requireParts(inventory, parts))
                .orElseThrow(InventoryRefusal.SET_NOT_HERE::raise);
    }

    /**
     * Removes a set and its photo. The gear it bundled stays as it is.
     *
     * @param stationId   the station whose inventory it is
     * @param inventoryId the inventory the set is in
     * @param setId       the set
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the set is not in that inventory
     */
    public void delete(int stationId, int inventoryId, int setId) {
        InventorySet set = require(inventoryId, setId);
        setRepository.delete(setId);
        if (set.pictureKey() != null) pictureService.removeFiles(stationId, List.of(set.pictureKey()));
        log.info("Removed set {} from inventory {}", setId, inventoryId);
    }

    private static void requireDifferentThings(Inventory inventory) {
        if (inventory.homogeneous()) throw InventoryRefusal.SET_IN_INVENTORY_OF_COPIES.raise();
    }

    private static String requireName(@Nullable String name) {
        if (name == null || name.isBlank()) throw InventoryRefusal.SET_NAME_MISSING.raise();
        return name.strip();
    }

    private List<InventorySetPart> requireParts(Inventory inventory, @Nullable List<InventorySetPart> parts) {
        requireDifferentThings(inventory);
        if (parts == null || parts.isEmpty()) throw InventoryRefusal.SET_WITHOUT_PARTS.raise();
        Set<Integer> kinds = artRepository.findByInventory(inventory.id()).stream()
                .map(InventoryArt::id)
                .collect(Collectors.toSet());
        var seen = new HashSet<List<Integer>>();
        for (var part : parts) {
            if (part == null) throw InventoryRefusal.SET_PART_NOT_IN_INVENTORY.raise();
            Integer artId = part.artId();
            Integer itemId = part.itemId();
            if ((artId == null) == (itemId == null)) throw InventoryRefusal.SET_PART_NOT_IN_INVENTORY.raise();
            if (part.quantity() < 1 || (itemId != null && part.quantity() != 1)) {
                throw InventoryRefusal.SET_PART_QUANTITY.raise();
            }
            if (artId != null && !kinds.contains(artId)) throw InventoryRefusal.SET_PART_NOT_IN_INVENTORY.raise();
            if (itemId != null) requireSinglePiece(inventory, itemId);
            if (!seen.add(Arrays.asList(artId, itemId))) throw InventoryRefusal.SET_PART_TWICE.raise();
        }
        return List.copyOf(parts);
    }

    private void requireSinglePiece(Inventory inventory, int itemId) {
        var piece = inventoryRepository
                .findItemById(itemId)
                .filter(item -> item.inventoryId() == inventory.id())
                .orElseThrow(InventoryRefusal.SET_PART_NOT_IN_INVENTORY::raise);
        if (piece.artId() != null) throw InventoryRefusal.SET_PIECE_OF_A_KIND.raise();
    }
}

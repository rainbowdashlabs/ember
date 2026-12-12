/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.inventory.entity.Glyph;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The shelves the demo's lending seeders put up: an inventory with its kinds and loose pieces, and the drawn pictures
 * of the beer tables and benches every demo station and its partner keep.
 */
final class DemoShelves {
    private static final Logger log = LoggerFactory.getLogger(DemoShelves.class);

    /** What a beer table is called on every demo shelf. */
    static final String BEER_TABLE = "Biertisch";

    /** What a beer bench is called on every demo shelf. */
    static final String BEER_BENCH = "Bierbank";

    private final InventoryRepository inventories;
    private final InventoryArtRepository arts;
    private final InventoryPictureService pictures;

    DemoShelves(InventoryRepository inventories, InventoryArtRepository arts, InventoryPictureService pictures) {
        this.inventories = inventories;
        this.arts = arts;
        this.pictures = pictures;
    }

    /**
     * One piece on a shelf without a kind.
     *
     * @param internalId  what it is called on the label, or {@code null}
     * @param name        what it is
     * @param description what borrowers read about it, in Markdown
     */
    record Stock(@Nullable String internalId, String name, String description) {}

    /**
     * A kind on a shelf, with the labels of its pieces, which are all called after it.
     *
     * @param name        what it is called
     * @param note        the station's own short note
     * @param description what borrowers read about it, in Markdown
     * @param internalIds the labels of its pieces
     */
    record Kind(String name, String note, String description, List<String> internalIds) {}

    /** The labels {@code pattern} gives the numbers {@code from} to {@code to}. */
    static List<String> ids(String pattern, int from, int to) {
        return IntStream.rangeClosed(from, to).mapToObj(pattern::formatted).toList();
    }

    /**
     * An inventory of a station, made once, with its kinds and the pieces that have none.
     *
     * <p>A shelf of that name already there is kept as it is: made again it would be a second shelf with the same
     * name, which the database refuses and nobody meant. A shelf of several kinds or loose pieces is mixed, so its
     * pieces are distinguished.
     */
    Inventory shelf(int stationId, String name, String description, Glyph glyph, List<Kind> kinds, List<Stock> loose) {
        var existing = inventories.findByStation(stationId).stream()
                .filter(inventory -> name.equals(inventory.name()))
                .findFirst();
        if (existing.isPresent()) return existing.get();

        boolean homogeneous = kinds.size() <= 1 && loose.isEmpty();
        var inventory = inventories.create(stationId, name, InventoryType.INTERNAL, false, homogeneous, glyph);
        inventories.setDescription(inventory.id(), description);
        int position = 10;
        for (Kind kind : kinds) {
            var art = arts.create(inventory.id(), kind.name(), kind.note(), position, Glyph.NONE);
            arts.setDescription(art.id(), kind.description());
            position += 10;
            var pieces = kind.internalIds().stream()
                    .map(label -> inventories
                            .createItem(inventory.id(), label, kind.name(), null, null)
                            .id())
                    .toList();
            arts.setArt(art.id(), pieces);
        }
        for (Stock item : loose) {
            var piece = inventories.createItem(inventory.id(), item.internalId(), item.name(), null, null);
            inventories.setItemDescription(piece.id(), item.description());
        }
        return inventory;
    }

    /**
     * @param shelf a shelf of beer tables and benches
     * @return its kind of tables
     */
    InventoryArt tables(Inventory shelf) {
        return arts.findByName(shelf.id(), BEER_TABLE).orElseThrow();
    }

    /**
     * @param shelf a shelf of beer tables and benches
     * @return its kind of benches
     */
    InventoryArt benches(Inventory shelf) {
        return arts.findByName(shelf.id(), BEER_BENCH).orElseThrow();
    }

    /**
     * Stores the drawn pictures of a beer table shelf: the shelf, the table, the bench and, where there is one, the
     * set. A picture that cannot be stored leaves its row without one, which the catalog shows with the shelf's symbol
     * instead.
     *
     * @param stationId the station keeping the shelf
     * @param shelf     the shelf
     * @param setId     the set of one table and two benches, or {@code null} for none
     */
    void beerPictures(int stationId, Inventory shelf, @Nullable Integer setId) {
        try {
            pictures.storeForInventory(stationId, shelf.id(), DemoLendingPictures.set(), 0);
            pictures.storeForArt(stationId, shelf.id(), tables(shelf).id(), DemoLendingPictures.table(), 0);
            pictures.storeForArt(stationId, shelf.id(), benches(shelf).id(), DemoLendingPictures.bench(), 0);
            if (setId != null) pictures.storeForSet(stationId, shelf.id(), setId, DemoLendingPictures.set(), 0);
        } catch (Exception e) {
            log.warn("Failed to store the pictures of the demo beer tables and benches", e);
        }
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.feature.equipment.entity.Recommendation;
import dev.chojo.ember.feature.equipment.repository.EquipmentRecommendationRepository;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.service.LendingCatalogService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Borrowing as a browser rather than a search.
 *
 * <p>Pick a thing, get shown what goes with it, keep adding, ask for the lot in one go. Nothing is
 * taken and nothing is held while the list is assembled: borrowing takes nothing from anybody until
 * the other station agrees, so a hold would need a timeout and a cleanup and would protect nothing.
 *
 * <p>What that costs is one honest step at the end. Before the list is sent, what it asks for is
 * counted again, and anything that has moved is shown rather than quietly dropped: two of the four
 * blue ones are no longer free, ask anyway or adjust.
 */
@Singleton
public class EquipmentBrowseService {
    private static final Logger log = LoggerFactory.getLogger(EquipmentBrowseService.class);

    private static final int RECOMMENDATION_LIMIT = 12;

    private final EquipmentRecommendationRepository recommendationRepository;
    private final LendingCatalogService catalog;

    @Inject
    public EquipmentBrowseService(
            EquipmentRecommendationRepository recommendationRepository, LendingCatalogService catalog) {
        this.recommendationRepository = recommendationRepository;
        this.catalog = catalog;
    }

    /**
     * What goes with a piece somebody has just picked.
     *
     * <p>Everything carrying a word that piece carries comes first, across the inventories, then the
     * other pieces filed beside it. Words win where both apply, because a word is what somebody wrote
     * down on purpose and a shelf is where a thing happened to be put.
     *
     * @param stationId the station whose gear it is
     * @param itemId    the piece that was picked
     * @return the recommendations
     */
    public List<Recommendation> recommendationsFor(int stationId, int itemId) {
        return recommendationRepository.forItem(stationId, itemId, RECOMMENDATION_LIMIT);
    }

    /**
     * Counts a collected list again against what the partners have free over its days.
     *
     * <p>Only the products on the list are asked about, each once. A line naming a kind counts that kind;
     * a line naming none counts the copies of an inventory of one thing, or the free single pieces of an
     * inventory of different things. A product the partner no longer offers, or cannot answer for,
     * counts as nothing free. The answer names what each line would still find and whether that differs
     * from what the collector asked for, so the send screen can show what changed instead of silently
     * sending less.
     *
     * @param stationId the station collecting
     * @param from      the first day the gear is needed
     * @param to        the last day
     * @param lines     the list as it stands
     * @return one answer per line, in the order given
     */
    public List<LineCheck> recheck(int stationId, LocalDate from, LocalDate to, List<CollectedLine> lines) {
        var asked = new LinkedHashMap<UUID, List<Integer>>();
        for (var line : lines) {
            asked.computeIfAbsent(line.owningStationId(), uid -> new ArrayList<>())
                    .add(line.inventoryId());
        }
        var products = new HashMap<ProductKey, RemoteProduct>();
        asked.forEach((lender, inventoryIds) -> productsOf(stationId, lender, inventoryIds, from, to)
                .forEach(product -> products.put(new ProductKey(lender, product.inventoryId()), product)));
        var checked = new ArrayList<LineCheck>(lines.size());
        for (var line : lines) {
            var product = Optional.ofNullable(products.get(new ProductKey(line.owningStationId(), line.inventoryId())));
            int free = product.map(found -> freeFor(found, line.artId(), line.itemId()))
                    .orElse(0);
            checked.add(new LineCheck(line, Math.min(line.quantity(), free), free < line.quantity()));
        }
        return checked;
    }

    private List<RemoteProduct> productsOf(
            int stationId, UUID lender, List<Integer> inventoryIds, LocalDate from, LocalDate to) {
        try {
            return catalog.findProductsOf(
                    stationId, lender, inventoryIds.stream().distinct().toList(), from, to);
        } catch (RuntimeException e) {
            log.warn("The products of {} could not be counted again for a collected list", lender, e);
            return List.of();
        }
    }

    /**
     * What a product has free for one line: the single piece it names, one or none, the kind it names, or
     * the copies or single pieces where it names neither.
     */
    static int freeFor(RemoteProduct product, @Nullable Integer artId, @Nullable Integer itemId) {
        if (itemId != null) {
            return product.pieces().stream().anyMatch(piece -> piece.itemId() == itemId && piece.free()) ? 1 : 0;
        }
        if (artId != null) return product.kind(artId).map(RemoteKind::free).orElse(0);
        var copies = product.kind(null);
        if (copies.isPresent()) return copies.get().free();
        return (int) product.pieces().stream().filter(RemotePiece::free).count();
    }

    private record ProductKey(UUID stationId, int inventoryId) {}

    /**
     * How many requests a collected list turns into.
     *
     * <p>A request has a single owning station, so a list spanning three stations is three requests.
     * The split is visible while collecting and the send button shows how many it will make, because a
     * list that quietly became three letters is a list nobody can follow up.
     *
     * @param lines the list as it stands
     * @return how many requests will go out
     */
    public int requestCount(List<CollectedLine> lines) {
        return (int)
                lines.stream().map(CollectedLine::owningStationId).distinct().count();
    }

    /**
     * One line of a collected list, as it stands before anything has been sent.
     *
     * @param owningStationId the station the gear belongs to, which may be on another instance
     * @param inventoryId     the inventory it is filed in
     * @param artId           the kind asked for, or {@code null} for a count out of the whole inventory
     * @param quantity        how many pieces
     * @param needId          the line of an appointment's needs this would fill, or {@code null}
     * @param itemId          the single piece asked for, as a picked set names its pieces, or {@code null}
     */
    public record CollectedLine(
            UUID owningStationId,
            int inventoryId,
            @Nullable Integer artId,
            int quantity,
            @Nullable Integer needId,
            @Nullable Integer itemId) {}

    /**
     * What one collected line would still find.
     *
     * @param available how many pieces it would get now
     * @param changed   whether that is fewer than it asked for
     */
    public record LineCheck(CollectedLine line, int available, boolean changed) {}
}

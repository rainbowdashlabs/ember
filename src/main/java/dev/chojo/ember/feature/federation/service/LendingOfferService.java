/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.feature.federation.entity.InventoryShare;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.SharePolicy;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.ItemPresentation;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The lending station's own offer, product by product, as the offer page shows it: every inventory
 * the station holds pieces of that it may lend, its kinds, and in an inventory of different things
 * each piece, with the share rule written at that level, the text and photo partners read, and where a
 * partner is named, what that partner is offered. Sharing is read through the same policy that answers
 * partners; whether a piece is free on a given day is the catalog's question, not the offer's.
 */
@Singleton
public class LendingOfferService {
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final InventoryShareService shareService;
    private final LendingService lendingService;

    @Inject
    public LendingOfferService(
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            InventoryShareService shareService,
            LendingService lendingService) {
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
        this.shareService = shareService;
        this.lendingService = lendingService;
    }

    /**
     * The station's offer, every inventory with pieces it may lend, in the station's order. The stock,
     * the kinds and the piece texts of every inventory are read once for the station.
     *
     * @param stationId the lending station
     * @param partnerId a partnership to read the offer through, or {@code null} for none
     * @return one product per inventory
     */
    public List<OfferProduct> offer(int stationId, @Nullable Integer partnerId) {
        var lendable = lendingService.lendableBy(stationId);
        SharePolicy policy = partnerId == null ? null : shareService.policyForPartnership(stationId, partnerId);
        var targets = shareService.findTargetsByStation(stationId);
        var shares = shareService.findShares(stationId);
        var rules = Rules.of(shares, id -> targets.getOrDefault(id, List.of()));
        SharePolicy anyPartner = SharePolicy.of(shares, share -> true);
        var presentations = inventoryRepository.findItemPresentationsByStation(stationId);
        return lendableStock(stationId).stream()
                .map(stock -> product(stock, presentations, rules, anyPartner, policy))
                .toList();
    }

    /**
     * What a station may lend, inventory by inventory in its order, before anything about sharing: the
     * pieces of its stock that are its own to lend and not damaged, and the kinds that have at least one of them, with
     * how many. The offer page and the lending calendar both draw their rows from it, read once.
     *
     * @param stationId the lending station
     * @return one entry per inventory with something to lend
     */
    public List<LendableInventory> lendableStock(int stationId) {
        var lendable = lendingService.lendableBy(stationId);
        var stock = inventoryRepository.findStockByStation(stationId);
        var kinds = artRepository.findByStation(stationId).stream()
                .collect(Collectors.groupingBy(InventoryArt::inventoryId));
        var result = new ArrayList<LendableInventory>();
        for (Inventory inventory : inventoryRepository.findByStation(stationId)) {
            var pieces = stock.getOrDefault(inventory.id(), List.of()).stream()
                    .filter(lendable)
                    .filter(piece -> !piece.damaged())
                    .toList();
            if (pieces.isEmpty()) continue;
            Map<Integer, Integer> perKind = pieces.stream()
                    .filter(piece -> piece.artId() != null)
                    .collect(Collectors.groupingBy(InventoryItem::artId, Collectors.summingInt(piece -> 1)));
            var withPieces = kinds.getOrDefault(inventory.id(), List.of()).stream()
                    .filter(kind -> perKind.containsKey(kind.id()))
                    .toList();
            result.add(new LendableInventory(inventory, pieces, withPieces, perKind));
        }
        return result;
    }

    /**
     * One inventory as a station may lend from it.
     *
     * @param inventory the inventory
     * @param pieces    its pieces the station may lend, never empty
     * @param kinds     its kinds with at least one of those pieces, in the inventory's order
     * @param perKind   how many of those pieces each kind has, by kind id
     */
    public record LendableInventory(
            Inventory inventory, List<InventoryItem> pieces, List<InventoryArt> kinds, Map<Integer, Integer> perKind) {}

    /**
     * The figures the lending overview shows of the station's offer, counted as the offer page's
     * filters count them.
     *
     * @param stationId the lending station
     * @return how many products are offered, and how many lack a text or a photo
     */
    public OfferSummary summary(int stationId) {
        var products = offer(stationId, null);
        return new OfferSummary(
                (int) products.stream().filter(OfferProduct::offered).count(),
                (int) products.stream()
                        .filter(product -> product.description().isBlank())
                        .count(),
                (int) products.stream()
                        .filter(product -> Objects.requireNonNullElse(product.pictureKey(), "")
                                .isBlank())
                        .count());
    }

    private OfferProduct product(
            LendableInventory stock,
            Map<Integer, ItemPresentation> presentations,
            Rules rules,
            SharePolicy anyPartner,
            @Nullable SharePolicy policy) {
        Inventory inventory = stock.inventory();
        List<InventoryItem> pieces = stock.pieces();
        var kinds = stock.kinds().stream()
                .map(art -> new OfferKind(
                        art.id(),
                        art.name(),
                        art.description(),
                        art.pictureKey(),
                        stock.perKind().get(art.id()),
                        rules.forArt(art.id()),
                        policy == null ? null : anyAllowed(policy, pieces, art.id())))
                .toList();
        List<OfferPiece> offeredPieces =
                inventory.homogeneous() ? List.of() : pieces(pieces, presentations, rules, policy);
        return new OfferProduct(
                inventory.id(),
                inventory.name(),
                inventory.description(),
                inventory.pictureKey(),
                inventory.icon(),
                inventory.color(),
                inventory.homogeneous(),
                pieces.size(),
                rules.forInventory(inventory.id()),
                pieces.stream().anyMatch(piece -> allows(anyPartner, piece)),
                policy == null ? null : pieces.stream().anyMatch(piece -> allows(policy, piece)),
                kinds,
                offeredPieces);
    }

    private List<OfferPiece> pieces(
            List<InventoryItem> pieces,
            Map<Integer, ItemPresentation> presentations,
            Rules rules,
            @Nullable SharePolicy policy) {
        return pieces.stream()
                .map(piece -> {
                    var presentation = presentations.get(piece.id());
                    return new OfferPiece(
                            piece.id(),
                            piece.name(),
                            piece.internalId(),
                            piece.artId(),
                            presentation == null ? "" : presentation.description(),
                            presentation == null ? null : presentation.pictureKey(),
                            rules.forItem(piece.id()),
                            policy == null ? null : allows(policy, piece));
                })
                .toList();
    }

    private static boolean anyAllowed(SharePolicy policy, List<InventoryItem> pieces, int artId) {
        return pieces.stream()
                .filter(piece -> Objects.equals(piece.artId(), artId))
                .anyMatch(piece -> allows(policy, piece));
    }

    private static boolean allows(SharePolicy policy, InventoryItem piece) {
        return policy.allows(piece.inventoryId(), piece.artId(), piece.id());
    }

    /**
     * The share rules of a station, by the level they are written at, as the offer page shows each
     * level's own rule. Which rule decides for a piece is {@link SharePolicy}'s question.
     */
    private record Rules(
            Map<Integer, OfferShare> inventories, Map<Integer, OfferShare> arts, Map<Integer, OfferShare> items) {

        static Rules of(List<InventoryShare> shares, Function<Integer, List<Integer>> targets) {
            var inventories = new HashMap<Integer, OfferShare>();
            var arts = new HashMap<Integer, OfferShare>();
            var items = new HashMap<Integer, OfferShare>();
            for (var share : shares) {
                var rule = new OfferShare(share.shareGrant(), share.shareScope(), targets.apply(share.id()));
                if (share.itemId() != null) items.put(share.itemId(), rule);
                else if (share.artId() != null) arts.put(share.artId(), rule);
                else if (share.inventoryId() != null) inventories.put(share.inventoryId(), rule);
            }
            return new Rules(inventories, arts, items);
        }

        @Nullable
        OfferShare forInventory(int inventoryId) {
            return inventories.get(inventoryId);
        }

        @Nullable
        OfferShare forArt(int artId) {
            return arts.get(artId);
        }

        @Nullable
        OfferShare forItem(int itemId) {
            return items.get(itemId);
        }
    }

    /**
     * A share rule written at one level.
     *
     * @param partnerIds the partnerships it names, where its scope is specific partners
     */
    public record OfferShare(ShareGrant grant, ShareScope scope, List<Integer> partnerIds) {}

    /**
     * The figures of a station's offer the lending overview shows.
     *
     * @param offered       the products some partner is offered something of
     * @param noDescription the products without a text
     * @param noPicture     the products without a photo
     */
    public record OfferSummary(int offered, int noDescription, int noPicture) {}

    /**
     * One inventory as a product of the offer.
     *
     * @param pieceCount how many pieces of it the station holds and may lend
     * @param share      the rule written for the inventory, or {@code null} for none
     * @param offered    whether some piece of it is offered to some partner by its narrowest rule
     * @param visible    whether the partner read through is offered anything of it, or {@code null};
     *                   what is out today, blocked or on a movement is offered all the same and only
     *                   missing from the catalog while it is
     * @param pieces     each piece, in an inventory of different things; empty for one of copies
     */
    public record OfferProduct(
            int inventoryId,
            String name,
            String description,
            @Nullable String pictureKey,
            @Nullable String icon,
            @Nullable String color,
            boolean homogeneous,
            int pieceCount,
            @Nullable OfferShare share,
            boolean offered,
            @Nullable Boolean visible,
            List<OfferKind> kinds,
            List<OfferPiece> pieces) {}

    /**
     * One kind of a product.
     *
     * @param share   the rule written for the kind, or {@code null} where it follows the product
     * @param visible whether the partner read through sees any piece of it, or {@code null}
     */
    public record OfferKind(
            int artId,
            String name,
            String description,
            @Nullable String pictureKey,
            int pieceCount,
            @Nullable OfferShare share,
            @Nullable Boolean visible) {}

    /**
     * One piece of a product of different things.
     *
     * @param artId      the kind it belongs to, or {@code null}
     * @param pictureKey its own photo, or {@code null} where it shows its kind's or inventory's
     * @param share      the rule written for the piece, or {@code null} where it follows its kind
     * @param visible    whether the partner read through sees it, or {@code null}
     */
    public record OfferPiece(
            int itemId,
            String name,
            @Nullable String internalId,
            @Nullable Integer artId,
            String description,
            @Nullable String pictureKey,
            @Nullable OfferShare share,
            @Nullable Boolean visible) {}
}

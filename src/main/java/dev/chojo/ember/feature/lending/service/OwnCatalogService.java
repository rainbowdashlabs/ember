/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductDays;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductQuery;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.EmptyReason;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductDetail;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductList;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductSummary;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.entity.CatalogTerms;
import dev.chojo.ember.feature.lending.entity.DocumentFile;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.service.LendingTermsService.Resolved;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The station's own gear as its members see it in the catalog: what is shared at the members' level, counted the
 * way partners see theirs, with the members' prices and the most one request may ask for.
 *
 * <p>Only rules of the members' level decide what is shown; a rule for partner stations or the public never
 * reaches a member. Counts are the real ones, since members are the station's own people; the maximum per request
 * caps what a member can put in their list, not what the catalog shows.
 */
@Singleton
public class OwnCatalogService {
    private final LendingCatalog catalog;
    private final InventoryShareService shares;
    private final LendingTermsService terms;
    private final StationRepository stations;
    private final InventoryPictureService pictures;
    private final LendingCatalogDocuments catalogDocuments;
    private final MediaLibraryService media;
    private final InventoryRepository inventory;

    @Inject
    public OwnCatalogService(
            LendingCatalog catalog,
            InventoryShareService shares,
            LendingTermsService terms,
            StationRepository stations,
            InventoryPictureService pictures,
            LendingCatalogDocuments catalogDocuments,
            MediaLibraryService media,
            InventoryRepository inventory) {
        this.catalog = catalog;
        this.shares = shares;
        this.terms = terms;
        this.stations = stations;
        this.pictures = pictures;
        this.catalogDocuments = catalogDocuments;
        this.media = media;
        this.inventory = inventory;
    }

    private SharePolicy policy(int stationId) {
        return shares.policyFor(stationId, LendingAudience.MEMBERS);
    }

    private Resolved membersTerms(int stationId) {
        return terms.termsFor(stationId, LendingAudience.MEMBERS);
    }

    /**
     * What the station offers its members, one product per inventory with something free, each with the terms of
     * the product.
     *
     * @param stationId the station
     * @param query     a search over names and descriptions, or {@code null}
     * @param dateFrom  the first day the gear is wanted, or {@code null} for today
     * @param dateTo    the last day, or {@code null} for the first one
     * @return the products, best search match first, and why none came back where none did
     */
    public ProductList products(
            int stationId, @Nullable String query, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        requireDays(dateFrom, dateTo);
        var answer = catalog.products(stationId, policy(stationId), query, dateFrom, dateTo);
        Station station = stations.findById(stationId).orElseThrow();
        Resolved resolved = membersTerms(stationId);
        var products = new ArrayList<ProductSummary>();
        for (var product : answer.products()) {
            var own = resolved.of(product.inventoryId(), null, null)
                    .map(found -> List.of(CatalogTerms.of(null, null, found)))
                    .orElse(List.of());
            products.add(new ProductSummary(station.uid(), station.name(), null, product, own));
        }
        if (!products.isEmpty()) return new ProductList(products, null);
        return new ProductList(
                products, answer.offersAnything() ? EmptyReason.NOTHING_FREE : EmptyReason.NOTHING_SHARED);
    }

    /**
     * Refuses days whose last comes before the first before anything is counted, as the partner catalog does.
     *
     * @throws RefusalResponse when the last day comes before the first
     */
    private static void requireDays(@Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        LendingCatalog.Window.of(dateFrom, dateTo);
    }

    /**
     * One product as a member's page shows it, with the terms of the product, each kind and each single piece.
     *
     * @param stationId   the station
     * @param inventoryId the inventory
     * @param dateFrom    the first day the gear is wanted, or {@code null} for today
     * @param dateTo      the last day, or {@code null} for the first one
     * @return the product
     * @throws RefusalResponse when the inventory offers the members nothing
     */
    public ProductDetail product(
            int stationId, int inventoryId, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        var product = catalog.product(stationId, policy(stationId), inventoryId, dateFrom, dateTo);
        Station station = stations.findById(stationId).orElseThrow();
        return new ProductDetail(
                station.uid(), station.name(), null, product, termsOf(membersTerms(stationId), product));
    }

    /**
     * The terms of every row of a product that has any: the product itself, each kind, each piece listed under its
     * kind and each single piece, the most specific terms applying.
     */
    static List<CatalogTerms> termsOf(Resolved resolved, RemoteProduct product) {
        int inventoryId = product.inventoryId();
        var rows = new ArrayList<CatalogTerms>();
        resolved.of(inventoryId, null, null).ifPresent(found -> rows.add(CatalogTerms.of(null, null, found)));
        for (var kind : product.kinds()) {
            if (kind.artId() != null) {
                resolved.of(inventoryId, kind.artId(), null)
                        .ifPresent(found -> rows.add(CatalogTerms.of(kind.artId(), null, found)));
            }
            for (var piece : kind.listedPieces()) {
                resolved.of(inventoryId, kind.artId(), piece.itemId())
                        .ifPresent(found -> rows.add(CatalogTerms.of(null, piece.itemId(), found)));
            }
        }
        for (var piece : product.pieces()) {
            resolved.of(inventoryId, null, piece.itemId())
                    .ifPresent(found -> rows.add(CatalogTerms.of(null, piece.itemId(), found)));
        }
        return List.copyOf(rows);
    }

    /**
     * What is free of a product on each day of a month, for the members.
     *
     * @param stationId   the station
     * @param inventoryId the inventory
     * @param month       the month as {@code 2030-06}
     * @param itemId      the single piece asked about, or {@code null} for the whole product
     * @return one entry per day of the month
     * @throws RefusalResponse when the month is no month, or the inventory or piece offers the members nothing
     */
    public RemoteProductDays days(int stationId, int inventoryId, @Nullable String month, @Nullable Integer itemId) {
        return catalog.days(stationId, policy(stationId), inventoryId, LendingCatalog.month(month), itemId);
    }

    /**
     * A photo of gear the members are offered right now.
     *
     * @param stationId  the station
     * @param pictureKey the key the catalog showed
     * @param size       the side wanted, {@code 0} for the photo as kept
     * @return the photo
     * @throws RefusalResponse when the members are offered nothing the photo shows
     */
    public MediaContent picture(int stationId, String pictureKey, int size) {
        if (!catalog.isPictureOffered(stationId, policy(stationId), pictureKey)) {
            throw FederationRefusal.LENDING_PICTURE_NOT_OFFERED.raise();
        }
        try {
            return pictures.readByKey(stationId, pictureKey, size);
        } catch (RefusalResponse e) {
            throw FederationRefusal.LENDING_PICTURE_NOT_OFFERED.raise();
        }
    }

    /**
     * The documents of a product the members see in the catalog: those marked public of its kinds and pieces.
     *
     * @param stationId   the station
     * @param inventoryId the product
     * @return the documents, kind documents first
     * @throws RefusalResponse when the product offers the members nothing
     */
    public List<InventoryAttachment> documents(int stationId, int inventoryId) {
        return catalogDocuments.documents(stationId, policy(stationId), LendingAudience.MEMBERS, inventoryId);
    }

    /**
     * One of those documents with its file.
     *
     * @throws RefusalResponse when the product offers the members nothing, or the document is none they see
     */
    public DocumentFile document(int stationId, int inventoryId, int documentId) {
        var document = documents(stationId, inventoryId).stream()
                .filter(found -> found.id() == documentId)
                .findFirst()
                .orElseThrow(FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED::raise);
        var file = media.read(stationId, document.contentHash())
                .orElseThrow(FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED::raise);
        return new DocumentFile(file, document.fileName());
    }

    /**
     * Several products at once over the same days, by inventory, for checking a member's list. An inventory the
     * members are no longer offered is left out.
     *
     * @param stationId    the station
     * @param inventoryIds the inventories
     * @param dateFrom     the first day, or {@code null} for today
     * @param dateTo       the last day, or {@code null} for the first one
     * @return the products on offer, by inventory
     */
    public Map<Integer, RemoteProduct> productsOf(
            int stationId, List<Integer> inventoryIds, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        var batch = catalog.productBatch(
                stationId, policy(stationId), new RemoteProductQuery(inventoryIds, dateFrom, dateTo));
        return batch.products().stream()
                .collect(Collectors.toMap(RemoteProduct::inventoryId, Function.identity(), (a, b) -> a));
    }

    /**
     * The most one request of a member may ask for of what a line names, or {@code null} where the members' terms
     * set no limit.
     *
     * @param stationId   the station
     * @param inventoryId the inventory
     * @param artId       the kind, or {@code null}
     * @param itemId      the piece, or {@code null}
     * @return the limit, or {@code null}
     */
    public @Nullable Integer maxPerRequest(
            int stationId, int inventoryId, @Nullable Integer artId, @Nullable Integer itemId) {
        return termsOf(membersTerms(stationId), inventoryId, artId, itemId)
                .map(found -> found.maxPerRequest())
                .orElse(null);
    }

    /** The members' terms of the station, resolved once for several lines. */
    public Resolved membersTermsOf(int stationId) {
        return membersTerms(stationId);
    }

    /**
     * The terms that apply to what a line names. A line naming one piece carries no kind, and the piece is looked up
     * for its own kind, so the piece takes the kind's terms where it has none of its own.
     *
     * @param resolved    the terms of the level
     * @param inventoryId the inventory, or {@code null}
     * @param artId       the kind, or {@code null}
     * @param itemId      the piece, or {@code null}
     * @return the terms, empty where none apply
     */
    public Optional<LendingTerms> termsOf(
            Resolved resolved, @Nullable Integer inventoryId, @Nullable Integer artId, @Nullable Integer itemId) {
        return resolved.of(inventoryId, kindOf(artId, itemId), itemId);
    }

    /**
     * The kind a line counts or its piece belongs to.
     *
     * @param artId  the kind the line names, or {@code null}
     * @param itemId the piece the line names, or {@code null}
     * @return the kind, or {@code null} where neither names one
     */
    public @Nullable Integer kindOf(@Nullable Integer artId, @Nullable Integer itemId) {
        if (artId != null || itemId == null) return artId;
        return inventory.findItemById(itemId).map(InventoryItem::artId).orElse(null);
    }
}

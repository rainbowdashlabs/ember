/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductBatch;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductDays;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductQuery;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductSummary;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProducts;
import dev.chojo.ember.feature.federation.share.ReceivedGroups;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.federation.transport.FederationServer;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.PathParams;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.lending.entity.CatalogTerms;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LendingCatalog;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The lending catalog between stations: asking partners for their catalogs, and answering a partner's questions
 * through {@link LendingCatalog} under the policy the station shares with that partner.
 */
@Singleton
public class LendingCatalogService implements FederationServer {
    private static final Logger log = LoggerFactory.getLogger(LendingCatalogService.class);

    private final LendingCatalog catalog;
    private final FederatedLendingService federatedLending;
    private final InventoryShareService shareService;
    private final StationRepository stationRepository;
    private final FederationService federationService;
    private final FederationTransport transport;
    private final FederationFanout fanout;

    private final LendingPeriods periods;

    @Inject
    public LendingCatalogService(
            LendingCatalog catalog,
            FederatedLendingService federatedLending,
            InventoryShareService shareService,
            StationRepository stationRepository,
            FederationService federationService,
            FederationTransport transport,
            FederationFanout fanout,
            LendingPeriods periods) {
        this.catalog = catalog;
        this.periods = periods;
        this.federatedLending = federatedLending;
        this.shareService = shareService;
        this.stationRepository = stationRepository;
        this.federationService = federationService;
        this.transport = transport;
        this.fanout = fanout;
    }

    /** Registers the questions a partner asks of the lending catalog. */
    @Override
    public void serveOn(FederationEndpoints endpoints) {
        endpoints.serve(
                RemoteLendingRoutes.GET_PRODUCTS,
                (partner, params, body) -> serveProducts(
                        partner,
                        params.query("q").orElse(null),
                        LendingDays.parse(params.query("from").orElse(null)),
                        LendingDays.parse(params.query("to").orElse(null))));
        endpoints.serve(
                RemoteLendingRoutes.GET_PRODUCT,
                (partner, params, body) -> serveProduct(
                        partner,
                        params.integer("inventoryId"),
                        LendingDays.parse(params.query("from").orElse(null)),
                        LendingDays.parse(params.query("to").orElse(null))));
        endpoints.<RemoteProductQuery, RemoteProductBatch>serve(
                RemoteLendingRoutes.PRODUCT_BATCH, (partner, params, body) -> serveProductBatch(partner, body));
        endpoints.serve(
                RemoteLendingRoutes.GET_PRODUCT_DAYS,
                (partner, params, body) -> serveProductDays(
                        partner,
                        params.integer("inventoryId"),
                        LendingCatalog.month(params.query("month").orElse(null)),
                        piece(params)));
    }

    public RemoteProducts serveProducts(
            ServingPartner partner, @Nullable String query, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        return catalog.products(partner.servingStationId(), policyOf(partner), query, dateFrom, dateTo);
    }

    public RemoteProduct serveProduct(
            ServingPartner partner, int inventoryId, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        return catalog.product(partner.servingStationId(), policyOf(partner), inventoryId, dateFrom, dateTo)
                .withLongestDays(periods.stationDays(partner.servingStationId()));
    }

    public RemoteProductBatch serveProductBatch(ServingPartner partner, RemoteProductQuery query) {
        int days = periods.stationDays(partner.servingStationId());
        return new RemoteProductBatch(
                catalog.productBatch(partner.servingStationId(), policyOf(partner), query).products().stream()
                        .map(product -> product.withLongestDays(days))
                        .toList());
    }

    public RemoteProductDays serveProductDays(
            ServingPartner partner, int inventoryId, YearMonth month, @Nullable Integer itemId) {
        return catalog.days(partner.servingStationId(), policyOf(partner), inventoryId, month, itemId);
    }

    /**
     * Whether a photo belongs to something the partner station sees in the catalog.
     *
     * @param partner    the partnership the question arrived on
     * @param pictureKey the key asked for
     * @return whether the photo may be sent
     */
    public boolean isPictureOffered(ServingPartner partner, String pictureKey) {
        return catalog.isPictureOffered(partner.servingStationId(), policyOf(partner), pictureKey);
    }

    /**
     * What the serving station shares with the partner a call arrived from.
     *
     * @param partner the partnership the call arrived on
     * @return the partner's policy
     */
    public SharePolicy policyOf(ServingPartner partner) {
        return shareService.policyFor(partner.servingStationId(), partner.askingStationUid());
    }

    /**
     * What every lending partner of a station offers it, one product per inventory: best search match
     * first where something was searched for, nearest first otherwise and among equal matches.
     *
     * @param stationId the asking station
     * @param query     a search over names and descriptions, or {@code null}
     * @param dateFrom  the first day the gear is wanted, or {@code null}
     * @param dateTo    the last day, or {@code null}
     * @return the products, and why none came back where none did
     */
    public ProductList findProducts(
            int stationId, @Nullable String query, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        LendingCatalog.Window.of(dateFrom, dateTo);
        var partners = federationService.findPartners(stationId).stream()
                .filter(partner -> partner.status() == FederationPartner.FederationStatus.ACTIVE)
                .filter(federatedLending::lendsWith)
                .toList();
        var answers = fanout.fanOut(partners, partner -> List.of(productsAt(partner, query, dateFrom, dateTo)))
                .items();
        Station local = stationRepository.findById(stationId).orElse(null);
        var products = new ArrayList<ProductSummary>();
        boolean anyOffer = false;
        for (var answer : answers) {
            anyOffer |= answer.offers().offersAnything();
            Double distance =
                    federatedLending.distanceKm(local, answer.partner().partnerStationId());
            for (var product : answer.offers().products()) {
                products.add(new ProductSummary(
                        answer.partner().partnerStationId(), answer.stationName(), distance, product, List.of()));
            }
        }
        Comparator<ProductSummary> nearest =
                Comparator.comparing(ProductSummary::distanceKm, Comparator.nullsLast(Comparator.naturalOrder()));
        boolean searched = query != null && !query.isBlank();
        Comparator<ProductSummary> best = Comparator.comparingDouble((ProductSummary summary) ->
                        LendingCatalog.trustedRank(summary.product().rank()))
                .reversed();
        products.sort(searched ? best.thenComparing(nearest) : nearest);
        if (!products.isEmpty()) return new ProductList(products, null);
        return new ProductList(products, anyOffer ? EmptyReason.NOTHING_FREE : EmptyReason.NOTHING_SHARED);
    }

    /**
     * What every lending partner has free per kind over some days: one row per kind with something free,
     * and one for the free single pieces of a product. The counts are the catalog's, for the same days.
     * Beside them stand the partners' sets with a whole set free, each with its parts, which the
     * appointment gear page turns into lines of those kinds and pieces.
     *
     * @param stationId the asking station
     * @param dateFrom  the first day, or {@code null} for today
     * @param dateTo    the last day, or {@code null} for the first
     * @return the rows, nearest partner first, and why there are none where there are none
     */
    public KindOffers findKindOffers(int stationId, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        var offers = new ArrayList<KindOffer>();
        var setOffers = new ArrayList<SetOffer>();
        var products = findProducts(stationId, null, dateFrom, dateTo);
        var asked = new LinkedHashMap<UUID, List<Integer>>();
        for (var summary : products.products()) {
            asked.computeIfAbsent(summary.stationId(), uid -> new ArrayList<>())
                    .add(summary.product().inventoryId());
        }
        var partners = asked.keySet().stream()
                .map(uid -> federatedLending.lendingPartnerOf(stationId, uid))
                .filter(Objects::nonNull)
                .toList();
        Map<ProductRef, RemoteProduct> answered = new HashMap<>();
        for (var answer : fanout.fanOut(
                        partners, partner -> batchAt(partner, asked.get(partner.partnerStationId()), dateFrom, dateTo))
                .answers()) {
            for (var product : answer.items()) {
                answered.put(new ProductRef(answer.partner().partnerStationId(), product.inventoryId()), product);
            }
        }
        for (var summary : products.products()) {
            RemoteProduct product = answered.get(
                    new ProductRef(summary.stationId(), summary.product().inventoryId()));
            if (product == null) continue;
            collectOffers(summary.stationId(), summary.stationName(), product, offers, setOffers);
        }
        if (!offers.isEmpty() || !products.products().isEmpty()) return new KindOffers(offers, setOffers, null);
        return new KindOffers(offers, setOffers, products.emptyReason());
    }

    /**
     * The rows one product of a station adds to the kind offers: one per kind with something free, one
     * for the free single pieces, and one per set with a whole set free.
     *
     * @param stationUid  the station the product is of
     * @param stationName what that station is called
     * @param product     the product, counted for the days asked about
     * @param offers      where the kind rows go
     * @param setOffers   where the set rows go
     */
    public static void collectOffers(
            UUID stationUid,
            String stationName,
            RemoteProduct product,
            List<KindOffer> offers,
            List<SetOffer> setOffers) {
        for (var kind : product.kinds()) {
            if (kind.free() <= 0) continue;
            offers.add(new KindOffer(
                    product.inventoryId(),
                    product.name(),
                    kind.artId(),
                    kind.artId() == null ? null : kind.name(),
                    stationUid,
                    stationName,
                    kind.free(),
                    kind.pictureKey(),
                    kind.icon(),
                    kind.color(),
                    kind.artId() == null && product.pieces().isEmpty()));
        }
        int singles = (int) product.pieces().stream().filter(RemotePiece::free).count();
        if (singles > 0) {
            offers.add(new KindOffer(
                    product.inventoryId(),
                    product.name(),
                    null,
                    null,
                    stationUid,
                    stationName,
                    singles,
                    product.pictureKey(),
                    product.icon(),
                    product.color(),
                    false));
        }
        for (var set : product.sets()) {
            if (set.free() <= 0) continue;
            setOffers.add(new SetOffer(
                    product.inventoryId(),
                    product.name(),
                    set.setId(),
                    set.name(),
                    stationUid,
                    stationName,
                    set.free(),
                    set.pictureKey() != null ? set.pictureKey() : product.pictureKey(),
                    set.parts()));
        }
    }

    /**
     * One product of a lending partner.
     *
     * @param stationId         the asking station
     * @param partnerStationUid the partner station
     * @param inventoryId       the partner's inventory
     * @param dateFrom          the first day the gear is wanted, or {@code null}
     * @param dateTo            the last day, or {@code null}
     * @return the product with the partner's name and distance
     */
    public ProductDetail findProduct(
            int stationId,
            UUID partnerStationUid,
            int inventoryId,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo) {
        LendingCatalog.Window.of(dateFrom, dateTo);
        FederationPartner partner = lendingPartner(stationId, partnerStationUid);
        var request = withDays(RemoteLendingRoutes.GET_PRODUCT.at(String.valueOf(inventoryId)), dateFrom, dateTo);
        RemoteProduct served = transport.get(partner, request, RemoteProduct.class);
        RemoteProduct product =
                served.withViaGroups(ReceivedGroups.of(partner.id()).keep(served.viaGroups()));
        Station local = stationRepository.findById(stationId).orElse(null);
        return new ProductDetail(
                partnerStationUid,
                FederationDisplayNames.partnerName(stationRepository, partner, "?"),
                federatedLending.distanceKm(local, partnerStationUid),
                product,
                List.of(),
                product.longestDays());
    }

    /**
     * Several products of one lending partner in one question, over the same days. An inventory the
     * partner does not offer any more is left out of the answer.
     *
     * @param stationId         the asking station
     * @param partnerStationUid the partner station
     * @param inventoryIds      the partner's inventories
     * @param dateFrom          the first day the gear is wanted, or {@code null}
     * @param dateTo            the last day, or {@code null}
     * @return the products on offer
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the partner does not lend to the station
     */
    public List<RemoteProduct> findProductsOf(
            int stationId,
            UUID partnerStationUid,
            List<Integer> inventoryIds,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo) {
        LendingCatalog.Window.of(dateFrom, dateTo);
        FederationPartner partner = lendingPartner(stationId, partnerStationUid);
        return batchAt(partner, inventoryIds, dateFrom, dateTo);
    }

    private List<RemoteProduct> batchAt(
            FederationPartner partner,
            List<Integer> inventoryIds,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo) {
        var accepted = ReceivedGroups.of(partner.id());
        return transport
                .send(
                        partner,
                        RemoteLendingRoutes.PRODUCT_BATCH.at(),
                        new RemoteProductQuery(inventoryIds, dateFrom, dateTo),
                        RemoteProductBatch.class)
                .products()
                .stream()
                .map(product -> product.withViaGroups(accepted.keep(product.viaGroups())))
                .toList();
    }

    private record ProductRef(UUID stationUid, int inventoryId) {}

    /**
     * What is free of a partner's product on each day of a month.
     *
     * @param stationId         the asking station
     * @param partnerStationUid the partner station
     * @param inventoryId       the partner's inventory
     * @param month             the month, as {@code yyyy-MM}
     * @param itemId            one single piece, or {@code null} for the whole product
     * @return one entry per day
     */
    public RemoteProductDays findProductDays(
            int stationId, UUID partnerStationUid, int inventoryId, @Nullable String month, @Nullable Integer itemId) {
        YearMonth asked = LendingCatalog.month(month);
        FederationPartner partner = lendingPartner(stationId, partnerStationUid);
        var request = RemoteLendingRoutes.GET_PRODUCT_DAYS
                .at(String.valueOf(inventoryId))
                .query("month", asked.toString());
        if (itemId != null) request = request.query("itemId", itemId);
        return transport.get(partner, request, RemoteProductDays.class);
    }

    private PartnerProducts productsAt(
            FederationPartner partner,
            @Nullable String query,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo) {
        var request = RemoteLendingRoutes.GET_PRODUCTS.at();
        if (query != null && !query.isBlank()) request = request.query("q", query);
        RemoteProducts answer = transport.get(partner, withDays(request, dateFrom, dateTo), RemoteProducts.class);
        var accepted = ReceivedGroups.of(partner.id());
        var kept = new RemoteProducts(
                answer.products().stream()
                        .map(product -> product.withViaGroups(accepted.keep(product.viaGroups())))
                        .toList(),
                answer.offersAnything());
        return new PartnerProducts(partner, FederationDisplayNames.partnerName(stationRepository, partner, "?"), kept);
    }

    private static FederationRequest withDays(
            FederationRequest request, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        var asked = dateFrom == null ? request : request.query("from", dateFrom);
        return dateTo == null ? asked : asked.query("to", dateTo);
    }

    private FederationPartner lendingPartner(int stationId, UUID partnerStationUid) {
        FederationPartner partner = federatedLending.lendingPartnerOf(stationId, partnerStationUid);
        if (partner == null) throw FederationRefusal.LENDING_PARTNER_DOES_NOT_LEND.raise();
        return partner;
    }

    private static @Nullable Integer piece(PathParams params) {
        try {
            return params.query("itemId")
                    .filter(value -> !value.isBlank())
                    .map(Integer::valueOf)
                    .orElse(null);
        } catch (NumberFormatException e) {
            throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
        }
    }

    private record PartnerProducts(FederationPartner partner, String stationName, RemoteProducts offers) {}

    /**
     * One product of a partner as the catalog lists it.
     *
     * @param stationId   the partner station
     * @param stationName what the partner station is called
     * @param distanceKm  how far away it is, or {@code null} where either station gives no location
     * @param product     the product
     * @param terms       the terms the product is lent on, empty for a partner station, which borrows without
     */
    public record ProductSummary(
            UUID stationId,
            String stationName,
            @Nullable Double distanceKm,
            RemoteProductSummary product,
            List<CatalogTerms> terms) {}

    /**
     * The catalog's answer, with the reason an empty one is empty.
     *
     * @param products    what the partners offer, best match or nearest first
     * @param emptyReason why nothing came back, or {@code null} when something did
     */
    public record ProductList(
            List<ProductSummary> products, @Nullable EmptyReason emptyReason) {}

    /**
     * The kind offers, with the reason an empty answer is empty.
     *
     * @param offers      the rows
     * @param emptyReason why there are none, or {@code null} where there are some
     */
    public record KindOffers(
            List<KindOffer> offers,
            List<SetOffer> sets,
            @Nullable EmptyReason emptyReason) {}

    /**
     * One set of a lending partner with a whole set free over the days asked about.
     *
     * @param inventoryId    the partner's inventory the set is of
     * @param inventoryName  what that inventory is called
     * @param setId          the partner's set
     * @param name           what the set is called
     * @param stationId      the partner station
     * @param stationName    what the partner station is called
     * @param availableCount how many whole sets are free
     * @param pictureKey     the photo it is shown with, the set's before the inventory's, or {@code null}
     * @param parts          what one set holds
     */
    public record SetOffer(
            int inventoryId,
            String inventoryName,
            int setId,
            String name,
            UUID stationId,
            String stationName,
            int availableCount,
            @Nullable String pictureKey,
            List<RemoteLendingRoutes.RemoteSetPart> parts) {}

    /**
     * What one partner has free of one kind of a product over the days asked about, as collecting an
     * appointment's needs lists it.
     *
     * @param inventoryId    the partner's inventory
     * @param inventoryName  what it is called
     * @param artId          the kind, or {@code null} for the copies of an inventory of one thing or the
     *                       single pieces of an inventory of different things
     * @param artName        what the kind is called, or {@code null}
     * @param stationId      the partner station
     * @param stationName    what the partner station is called
     * @param availableCount how many are free
     * @param pictureKey     the photo it is shown with at the partner, the kind's before the inventory's, or
     *                       {@code null}
     * @param icon           the icon it is drawn with, or {@code null}
     * @param color          the colour of that icon, or {@code null}
     * @param homogeneous    whether the partner's inventory holds one thing in many copies
     */
    public record KindOffer(
            int inventoryId,
            String inventoryName,
            @Nullable Integer artId,
            @Nullable String artName,
            UUID stationId,
            String stationName,
            int availableCount,
            @Nullable String pictureKey,
            @Nullable String icon,
            @Nullable String color,
            boolean homogeneous) {}

    /**
     * One product of a partner as its page shows it.
     *
     * @param stationId   the partner station
     * @param stationName what the partner station is called
     * @param distanceKm  how far away it is, or {@code null}
     * @param product     the product
     * @param terms       the terms of the product, of each kind and of each single piece that has any; empty for a
     *                    partner station, which borrows without
     * @param longestDays how many days one loan of the station may last at most, where a row's terms set no bound of
     *                    their own; {@code null} from a partner that does not send it yet
     */
    public record ProductDetail(
            UUID stationId,
            String stationName,
            @Nullable Double distanceKm,
            RemoteProduct product,
            List<CatalogTerms> terms,
            @Nullable Integer longestDays) {}

    /**
     * The two situations an empty catalog answer can mean. It shows nothing finer on purpose: which
     * inventories a station holds back is its own business, and naming them would defeat the point
     * of holding them back.
     */
    public enum EmptyReason {
        /** No partner offers this station anything at all. */
        NOTHING_SHARED,
        /** Something is offered, but nothing of it is free in the window that was asked for. */
        NOTHING_FREE
    }
}

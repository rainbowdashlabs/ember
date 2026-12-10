/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.equipment.entity.ClaimSnapshot;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteAddress;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteDay;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteDayCount;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductBatch;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductDays;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductQuery;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductSummary;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProducts;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSet;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSetPart;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSetTile;
import dev.chojo.ember.feature.federation.share.ReceivedGroups;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.federation.transport.FederationServer;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.PathParams;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryMatch;
import dev.chojo.ember.feature.inventory.entity.InventorySet;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.entity.ItemPresentation;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.inventory.entity.ResolvedTarget;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryFieldDefinitionService;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.lending.service.LoanService.OfferedStock;
import dev.chojo.ember.feature.notifications.service.NotificationText;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Markdown;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The lending catalog: what a station offers its partners, one product per inventory, and asking partners
 * for theirs.
 *
 * <p>A product counts its pieces by the rules a request is checked against. Without days it counts what
 * is free on the shelf today. With days it also leaves out the pieces a claim names (another request, a
 * handover, a block) and never counts more than the claims over those days leave of a kind. Pieces with
 * a kind are counted per kind, an inventory of copies is one count, and the pieces without a kind of an
 * inventory of different things are lent one by one.
 *
 * <p>Every question reads the claims and the blocks of the days it is about once and counts in memory,
 * because a catalog search reaches every partner at once and a calendar covers a whole month.
 *
 * <p>What is counted always starts from what is free on the shelf today. A piece out on loan today but
 * back before the days asked about is not offered yet.
 */
@Singleton
public class LendingCatalogService implements FederationServer {
    private static final Logger log = LoggerFactory.getLogger(LendingCatalogService.class);

    /** The start of a description a tile shows, short enough for two lines. */
    static final int TEASER_LENGTH = 200;

    /** The highest rank a search produces: one for a name hit plus at most one for the text match. */
    static final double MAX_RANK = 2.0;

    private final LoanService loans;
    private final FederatedLendingService federatedLending;
    private final InventoryShareService shareService;
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final StationRepository stationRepository;
    private final EquipmentAvailabilityService availability;
    private final FederationService federationService;
    private final FederationTransport transport;
    private final FederationFanout fanout;
    private final InventorySetRepository setRepository;
    private final InventoryFieldDefinitionService fieldService;

    @Inject
    public LendingCatalogService(
            LoanService loans,
            FederatedLendingService federatedLending,
            InventoryShareService shareService,
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            StationRepository stationRepository,
            EquipmentAvailabilityService availability,
            FederationService federationService,
            FederationTransport transport,
            FederationFanout fanout,
            InventorySetRepository setRepository,
            InventoryFieldDefinitionService fieldService) {
        this.loans = loans;
        this.federatedLending = federatedLending;
        this.shareService = shareService;
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
        this.stationRepository = stationRepository;
        this.availability = availability;
        this.federationService = federationService;
        this.transport = transport;
        this.fanout = fanout;
        this.setRepository = setRepository;
        this.fieldService = fieldService;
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
                        month(params.query("month").orElse(null)),
                        piece(params)));
    }

    /**
     * What this station offers the asking partner, one product per inventory with something free.
     *
     * @param partner  the partnership the question arrived on
     * @param query    a search over names and descriptions, or {@code null}
     * @param dateFrom the first day the gear is wanted, or {@code null} for today's stock
     * @param dateTo   the last day, or {@code null} for the first one
     * @return the products, best search match first
     */
    public RemoteProducts serveProducts(
            ServingPartner partner, @Nullable String query, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        int stationId = partner.servingStationId();
        SharePolicy policy = shareService.policyFor(stationId, partner.askingStationUid());
        if (!policy.offersAnything()) return new RemoteProducts(List.of(), false);
        var stocks = new ArrayList<>(loans.offeredStock(stationId, policy, null, query));
        Counter counter = counter(stationId, Window.of(dateFrom, dateTo))
                .asking(stocks, stocks.isEmpty() ? List.of() : artRepository.findByStation(stationId));
        stocks.sort(Comparator.comparingDouble(LendingCatalogService::rankOf).reversed());
        Map<Integer, List<InventorySet>> sets = stocks.isEmpty()
                ? Map.of()
                : setRepository.findByStation(stationId).stream()
                        .collect(Collectors.groupingBy(InventorySet::inventoryId));
        var products = new ArrayList<RemoteProductSummary>();
        for (var stock : stocks) {
            Inventory inventory = stock.inventory();
            Split split = Split.of(stock);
            int free = 0;
            for (var row : split.counted().entrySet()) {
                free += counter.count(target(inventory.id(), row.getKey()), row.getValue());
            }
            for (var piece : split.singles()) {
                if (counter.free(piece)) free++;
            }
            if (free == 0) continue;
            var tiles = new ArrayList<RemoteSetTile>();
            for (var set : OfferedSet.of(sets.getOrDefault(inventory.id(), List.of()), split)) {
                int wholeSets = counter.sets(inventory.id(), set);
                if (wholeSets > 0) {
                    tiles.add(new RemoteSetTile(
                            set.set().id(),
                            set.set().name(),
                            teaser(set.set().description()),
                            set.set().pictureKey(),
                            wholeSets));
                }
            }
            products.add(new RemoteProductSummary(
                    inventory.id(),
                    inventory.name(),
                    teaser(inventory.description()),
                    inventory.pictureKey(),
                    inventory.icon(),
                    inventory.color(),
                    split.counted().size(),
                    split.singles().size(),
                    free,
                    matchedNames(stock),
                    rankOf(stock),
                    tiles,
                    viaGroups(policy, stock)));
        }
        return new RemoteProducts(products, true);
    }

    /**
     * The federation groups the rules offering the pieces of a product are aimed at that hold the pair, each once.
     */
    private static List<UUID> viaGroups(SharePolicy policy, OfferedStock stock) {
        return stock.pieces().stream()
                .flatMap(piece -> policy.viaGroups(piece.inventoryId(), piece.artId(), piece.id()).stream())
                .distinct()
                .sorted()
                .toList();
    }

    /**
     * One product as its page shows it: the description, where the gear is, every kind on offer with
     * what is free of it, and every single piece with whether it is free.
     *
     * @param partner     the partnership the question arrived on
     * @param inventoryId the inventory
     * @param dateFrom    the first day the gear is wanted, or {@code null} for today
     * @param dateTo      the last day, or {@code null} for the first one
     * @return the product
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the inventory offers the partner nothing
     */
    public RemoteProduct serveProduct(
            ServingPartner partner, int inventoryId, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        int stationId = partner.servingStationId();
        SharePolicy policy = shareService.policyFor(stationId, partner.askingStationUid());
        OfferedStock stock = requireOffered(policy, stationId, inventoryId);
        return product(
                stock,
                counter(stationId, Window.of(dateFrom, dateTo)),
                addressOf(stationId),
                artRepository.findByInventory(inventoryId),
                inventoryRepository.findItemPresentations(inventoryId).stream()
                        .collect(Collectors.toMap(ItemPresentation::itemId, Function.identity())),
                setRepository.findByInventory(inventoryId),
                sharedValues(localeOf(stationId), inventoryId),
                viaGroups(policy, stock));
    }

    /**
     * Several products at once over the same days, each as {@link #serveProduct} shows it, with the
     * claims and the address read once. An inventory not on offer is left out rather than refused.
     *
     * @param partner the partnership the question arrived on
     * @param query   the inventories and the days
     * @return the products on offer, in the order asked
     */
    public RemoteProductBatch serveProductBatch(ServingPartner partner, RemoteProductQuery query) {
        int stationId = partner.servingStationId();
        Window window = Window.of(query.from(), query.to());
        List<Integer> ids = query.inventoryIds();
        var asked = ids == null
                ? new LinkedHashSet<Integer>()
                : ids.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        SharePolicy policy = shareService.policyFor(stationId, partner.askingStationUid());
        if (!policy.offersAnything() || asked.isEmpty()) return new RemoteProductBatch(List.of());
        Map<Integer, OfferedStock> offered = loans.offeredStock(stationId, policy, null, null).stream()
                .filter(stock -> asked.contains(stock.inventory().id()))
                .collect(Collectors.toMap(stock -> stock.inventory().id(), Function.identity(), (a, b) -> a));
        var kinds = artRepository.findByStation(stationId);
        Counter counter = counter(stationId, window).asking(offered.values(), kinds);
        var kindsByInventory = kinds.stream().collect(Collectors.groupingBy(InventoryArt::inventoryId));
        Map<Integer, ItemPresentation> presentations =
                offered.isEmpty() ? Map.of() : inventoryRepository.findItemPresentationsByStation(stationId);
        @Nullable RemoteAddress address = addressOf(stationId);
        Map<Integer, List<InventorySet>> setsByInventory = offered.isEmpty()
                ? Map.of()
                : setRepository.findByStation(stationId).stream()
                        .collect(Collectors.groupingBy(InventorySet::inventoryId));
        Locale locale = localeOf(stationId);
        var products = new ArrayList<RemoteProduct>();
        for (int inventoryId : asked) {
            OfferedStock stock = offered.get(inventoryId);
            if (stock == null) continue;
            products.add(product(
                    stock,
                    counter,
                    address,
                    kindsByInventory.getOrDefault(inventoryId, List.of()),
                    presentations,
                    setsByInventory.getOrDefault(inventoryId, List.of()),
                    sharedValues(locale, inventoryId),
                    viaGroups(policy, stock)));
        }
        return new RemoteProductBatch(products);
    }

    /**
     * The values a lending station shows of an inventory's fields, written in its locale.
     *
     * @param locale      the lending station's locale
     * @param inventoryId the inventory
     * @return the values
     */
    private SharedFieldValues sharedValues(Locale locale, int inventoryId) {
        return SharedFieldValues.of(fieldService.findByInventory(inventoryId), locale);
    }

    private Locale localeOf(int stationId) {
        return StationFormat.localeOf(stationRepository.findById(stationId).orElse(null));
    }

    private RemoteProduct product(
            OfferedStock stock,
            Counter counter,
            @Nullable RemoteAddress address,
            List<InventoryArt> inventoryKinds,
            Map<Integer, ItemPresentation> presentations,
            List<InventorySet> inventorySets,
            SharedFieldValues shared,
            List<UUID> viaGroups) {
        Inventory inventory = stock.inventory();
        int inventoryId = inventory.id();
        Map<Integer, InventoryArt> arts = inventoryKinds.stream()
                .collect(Collectors.toMap(InventoryArt::id, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Split split = Split.of(stock);

        var kinds = new ArrayList<RemoteKind>();
        for (var row : split.counted().entrySet()) {
            Integer artId = row.getKey();
            InventoryArt art = artId == null ? null : arts.get(artId);
            int free = counter.count(target(inventoryId, artId), row.getValue());
            kinds.add(new RemoteKind(
                    artId,
                    art == null ? "" : art.name(),
                    art == null ? "" : art.description(),
                    firstNamed(art == null ? null : art.pictureKey(), inventory.pictureKey()),
                    firstNamed(art == null ? null : art.icon(), inventory.icon()),
                    firstNamed(art == null ? null : art.color(), inventory.color()),
                    free,
                    shared.ofKind(row.getValue()),
                    artId != null && shared.differ(row.getValue())
                            ? row.getValue().stream()
                                    .map(piece -> remotePiece(piece, presentations, inventory, counter, shared))
                                    .sorted(Comparator.comparing(RemotePiece::name, String.CASE_INSENSITIVE_ORDER))
                                    .toList()
                            : null));
        }
        kinds.sort(Comparator.comparing(kind -> positionOf(arts, kind.artId())));

        var pieces = new ArrayList<RemotePiece>();
        for (var piece : split.singles()) {
            pieces.add(remotePiece(piece, presentations, inventory, counter, shared));
        }
        pieces.sort(Comparator.comparing(RemotePiece::name, String.CASE_INSENSITIVE_ORDER));
        return new RemoteProduct(
                inventory.id(),
                inventory.name(),
                inventory.description(),
                inventory.pictureKey(),
                inventory.icon(),
                inventory.color(),
                address,
                kinds,
                pieces,
                OfferedSet.of(inventorySets, split).stream()
                        .map(set -> remoteSet(set, counter.sets(inventoryId, set), arts))
                        .toList(),
                viaGroups);
    }

    /**
     * One piece as a partner asks for it on its own: a single piece, or a piece of a kind whose pieces
     * differ in a shared field.
     */
    private static RemotePiece remotePiece(
            InventoryItem piece,
            Map<Integer, ItemPresentation> presentations,
            Inventory inventory,
            Counter counter,
            SharedFieldValues shared) {
        ItemPresentation presentation = presentations.get(piece.id());
        return new RemotePiece(
                piece.id(),
                piece.name(),
                presentation == null ? "" : presentation.description(),
                firstNamed(presentation == null ? null : presentation.pictureKey(), inventory.pictureKey()),
                counter.free(piece),
                shared.ofPiece(piece));
    }

    private static RemoteSet remoteSet(OfferedSet offered, int free, Map<Integer, InventoryArt> arts) {
        var parts = offered.parts().stream()
                .map(part -> {
                    InventoryItem piece = part.piece();
                    if (piece != null) return new RemoteSetPart(null, piece.id(), 1, piece.name());
                    Integer artId = part.part().artId();
                    InventoryArt art = artId == null ? null : arts.get(artId);
                    return new RemoteSetPart(artId, null, part.part().quantity(), art == null ? "" : art.name());
                })
                .toList();
        InventorySet set = offered.set();
        return new RemoteSet(set.id(), set.name(), set.description(), set.pictureKey(), free, parts);
    }

    /**
     * What is free of a product on each day of a month: one row per kind on offer, one for an inventory
     * of copies, and one for its single pieces together; or only the one piece asked about.
     *
     * @param partner     the partnership the question arrived on
     * @param inventoryId the inventory
     * @param month       the month
     * @param itemId      the single piece asked about, or {@code null} for the whole product
     * @return one entry per day of the month
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the inventory or the piece is not on offer
     */
    public RemoteProductDays serveProductDays(
            ServingPartner partner, int inventoryId, YearMonth month, @Nullable Integer itemId) {
        int stationId = partner.servingStationId();
        OfferedStock stock = requireOffered(partner, inventoryId);
        Split split = Split.of(stock);
        InventoryItem asked = null;
        if (itemId != null) {
            asked = stock.pieces().stream()
                    .filter(piece -> piece.id() == itemId)
                    .findFirst()
                    .orElseThrow(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED::raise);
        }
        var monthCounter = counter(stationId, new Window(month.atDay(1), month.atEndOfMonth()));
        List<OfferedSet> sets =
                asked != null ? List.of() : OfferedSet.of(setRepository.findByInventory(inventoryId), split);
        var days = new ArrayList<RemoteDay>();
        for (LocalDate date = month.atDay(1); !date.isAfter(month.atEndOfMonth()); date = date.plusDays(1)) {
            Counter day = monthCounter.on(date);
            boolean blocked = asked != null ? day.pieceBlocked(asked) : day.inventoryBlocked(inventoryId);
            var counts = new ArrayList<RemoteDayCount>();
            if (asked != null) {
                counts.add(new RemoteDayCount(null, itemId, false, day.free(asked) ? 1 : 0, 1, null));
            } else {
                for (var row : split.counted().entrySet()) {
                    int free = day.count(target(inventoryId, row.getKey()), row.getValue());
                    counts.add(new RemoteDayCount(
                            row.getKey(), null, false, free, row.getValue().size(), null));
                }
                if (!split.singles().isEmpty()) {
                    int free = (int) split.singles().stream().filter(day::free).count();
                    counts.add(new RemoteDayCount(
                            null, null, true, free, split.singles().size(), null));
                }
                for (var set : sets) {
                    counts.add(new RemoteDayCount(
                            null,
                            null,
                            false,
                            day.sets(inventoryId, set),
                            set.offered(),
                            set.set().id()));
                }
            }
            days.add(new RemoteDay(date, blocked, counts));
        }
        return new RemoteProductDays(days);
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
        Window.of(dateFrom, dateTo);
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
                        answer.partner().partnerStationId(), answer.stationName(), distance, product));
            }
        }
        Comparator<ProductSummary> nearest =
                Comparator.comparing(ProductSummary::distanceKm, Comparator.nullsLast(Comparator.naturalOrder()));
        boolean searched = query != null && !query.isBlank();
        Comparator<ProductSummary> best = Comparator.comparingDouble((ProductSummary summary) ->
                        trustedRank(summary.product().rank()))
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
            for (var kind : product.kinds()) {
                if (kind.free() <= 0) continue;
                offers.add(new KindOffer(
                        product.inventoryId(),
                        product.name(),
                        kind.artId(),
                        kind.artId() == null ? null : kind.name(),
                        summary.stationId(),
                        summary.stationName(),
                        kind.free(),
                        kind.pictureKey(),
                        kind.icon(),
                        kind.color(),
                        kind.artId() == null && product.pieces().isEmpty()));
            }
            int singles =
                    (int) product.pieces().stream().filter(RemotePiece::free).count();
            if (singles > 0) {
                offers.add(new KindOffer(
                        product.inventoryId(),
                        product.name(),
                        null,
                        null,
                        summary.stationId(),
                        summary.stationName(),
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
                        summary.stationId(),
                        summary.stationName(),
                        set.free(),
                        set.pictureKey() != null ? set.pictureKey() : product.pictureKey(),
                        set.parts()));
            }
        }
        if (!offers.isEmpty() || !products.products().isEmpty()) return new KindOffers(offers, setOffers, null);
        return new KindOffers(offers, setOffers, products.emptyReason());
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
        Window.of(dateFrom, dateTo);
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
                product);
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
        Window.of(dateFrom, dateTo);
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
        YearMonth asked = month(month);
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

    private OfferedStock requireOffered(ServingPartner partner, int inventoryId) {
        int stationId = partner.servingStationId();
        return requireOffered(shareService.policyFor(stationId, partner.askingStationUid()), stationId, inventoryId);
    }

    private OfferedStock requireOffered(SharePolicy policy, int stationId, int inventoryId) {
        if (!policy.offersAnything()) throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
        return loans.offeredStock(stationId, policy, inventoryId, null).stream()
                .findFirst()
                .orElseThrow(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED::raise);
    }

    /**
     * The counter for the days asked about, today's when none were: what is free is one question
     * whatever the days, answered from the claims (loans, the station's own needs, blocks) read once.
     */
    private Counter counter(int stationId, @Nullable Window window) {
        Station station = stationRepository.findById(stationId).orElse(null);
        ZoneId zone = StationFormat.timezoneOf(station);
        Window days = window != null ? window : Window.today(StationFormat.today(station));
        return new Counter(stationId, zone, days, availability.snapshot(stationId, days.from(zone), days.to(zone)));
    }

    private static LineTarget target(int inventoryId, @Nullable Integer artId) {
        return artId == null ? LineTarget.inventory(inventoryId) : LineTarget.art(artId);
    }

    /**
     * Counts over one window from the claims read once. A piece is free when no claim names it and no
     * block covers it, its inventory or the station; a row is free up to what the claims leave of it.
     *
     * @param stationId the station counting
     * @param zone      its time zone, which the days are read in
     * @param window    the days
     * @param snapshot  the claims over the window
     */
    private final class Counter {
        private final int stationId;
        private final ZoneId zone;
        private final Window window;
        private final ClaimSnapshot snapshot;
        private final Map<LineTarget, Optional<ClaimSnapshot.Question>> questions;
        private @Nullable Set<Integer> named;

        private Counter(int stationId, ZoneId zone, Window window, ClaimSnapshot snapshot) {
            this(stationId, zone, window, snapshot, new LinkedHashMap<>());
        }

        private Counter(
                int stationId,
                ZoneId zone,
                Window window,
                ClaimSnapshot snapshot,
                Map<LineTarget, Optional<ClaimSnapshot.Question>> questions) {
            this.stationId = stationId;
            this.zone = zone;
            this.window = window;
            this.snapshot = snapshot;
            this.questions = questions;
        }

        /**
         * The same counter with the questions about every inventory of the stock and its kinds asked at
         * once, so counting many products reads the stock once rather than twice per row.
         */
        Counter asking(Collection<OfferedStock> stocks, List<InventoryArt> stationKinds) {
            if (stocks.isEmpty()) return this;
            var inventories = stocks.stream().map(OfferedStock::inventory).toList();
            var inventoryIds = inventories.stream().map(Inventory::id).collect(Collectors.toSet());
            var kinds = stationKinds.stream()
                    .filter(kind -> inventoryIds.contains(kind.inventoryId()))
                    .toList();
            availability
                    .questionsAt(stationId, inventories, kinds)
                    .forEach((target, question) -> questions.putIfAbsent(target, Optional.of(question)));
            return this;
        }

        /**
         * How many whole sets are free over the window: the fewest any part allows, a kind's free count
         * divided by what one set takes of it, a single piece one or none.
         */
        int sets(int inventoryId, OfferedSet set) {
            int whole = Integer.MAX_VALUE;
            for (var part : set.parts()) {
                InventoryItem piece = part.piece();
                int allows = piece != null
                        ? (free(piece) ? 1 : 0)
                        : count(target(inventoryId, part.part().artId()), part.pieces())
                                / part.part().quantity();
                whole = Math.min(whole, allows);
            }
            return whole == Integer.MAX_VALUE ? 0 : whole;
        }

        /** The same claims narrowed to one day, sharing what was resolved already. */
        Counter on(LocalDate day) {
            return new Counter(stationId, zone, new Window(day, day), snapshot, questions);
        }

        /** Whether a block takes the whole inventory over the window, its own or the station's. */
        boolean inventoryBlocked(int inventoryId) {
            return snapshot.blocked(
                    new ResolvedTarget(null, null, inventoryId, ""), window.from(zone), window.to(zone));
        }

        /** Whether a block covers a single piece over the window: its own, its inventory's or the station's. */
        boolean pieceBlocked(InventoryItem piece) {
            return snapshot.blocked(
                    new ResolvedTarget(piece.id(), piece.artId(), piece.inventoryId(), piece.name()),
                    window.from(zone),
                    window.to(zone));
        }

        /** Whether a single piece is free over the window. */
        boolean free(InventoryItem piece) {
            return !named().contains(piece.id()) && !pieceBlocked(piece);
        }

        /** How many of a row's pieces are free: those no claim names, never more than the claims leave. */
        int count(LineTarget target, List<InventoryItem> pieces) {
            var named = named();
            int unclaimed = (int)
                    pieces.stream().filter(piece -> !named.contains(piece.id())).count();
            var question = questions.computeIfAbsent(target, key -> availability.question(stationId, key));
            if (question.isEmpty()) return 0;
            int left = snapshot.free(question.get(), window.from(zone), window.to(zone));
            return Math.max(0, Math.min(unclaimed, left));
        }

        private Set<Integer> named() {
            if (named == null) named = snapshot.named(window.from(zone), window.to(zone));
            return named;
        }
    }

    /**
     * A set read against what a product offers: every part with the stock it draws on, a kind's pieces on
     * offer or the one single piece. A set is offered only where every part is, and only where what is on
     * offer makes at least one whole set; one that never could is no offer, there being no partial sets.
     *
     * @param set   the set
     * @param parts each part with its stock
     */
    private record OfferedSet(InventorySet set, List<PartStock> parts) {
        /** The sets of a product that are offered, in their order. */
        static List<OfferedSet> of(List<InventorySet> sets, Split split) {
            var offered = new ArrayList<OfferedSet>();
            for (var set : sets) {
                var parts = partsOf(set, split);
                if (parts == null) continue;
                var candidate = new OfferedSet(set, parts);
                if (candidate.offered() > 0) offered.add(candidate);
            }
            return offered;
        }

        private static @Nullable List<PartStock> partsOf(InventorySet set, Split split) {
            if (set.parts().isEmpty()) return null;
            var parts = new ArrayList<PartStock>();
            for (var part : set.parts()) {
                Integer artId = part.artId();
                if (artId != null) {
                    var pieces = split.counted().get(artId);
                    if (pieces == null || pieces.isEmpty()) return null;
                    parts.add(new PartStock(part, pieces, null));
                } else {
                    var piece = split.singles().stream()
                            .filter(single -> Objects.equals(single.id(), part.itemId()))
                            .findFirst()
                            .orElse(null);
                    if (piece == null) return null;
                    parts.add(new PartStock(part, List.of(piece), piece));
                }
            }
            return parts;
        }

        /** How many whole sets the gear on offer makes at most, whatever is free. */
        int offered() {
            return parts.stream()
                    .mapToInt(part -> part.pieces().size() / part.part().quantity())
                    .min()
                    .orElse(0);
        }
    }

    /**
     * One part of an offered set with the stock it draws on.
     *
     * @param part   the part
     * @param pieces the pieces on offer it draws on
     * @param piece  the single piece it is, or {@code null} for a kind
     */
    private record PartStock(
            InventorySetPart part,
            List<InventoryItem> pieces,
            @Nullable InventoryItem piece) {}

    /**
     * The pieces of a product as the catalog lends them. An inventory of copies is one count row without a
     * kind. In an inventory of different things the pieces with a kind are counted per kind and the
     * pieces without one are lent one by one.
     *
     * @param counted the count rows, keyed by kind, {@code null} for the one row of an inventory of copies
     * @param singles the pieces lent one by one
     */
    private record Split(Map<Integer, List<InventoryItem>> counted, List<InventoryItem> singles) {
        static Split of(OfferedStock stock) {
            var counted = new LinkedHashMap<Integer, List<InventoryItem>>();
            var singles = new ArrayList<InventoryItem>();
            boolean copies = stock.inventory().homogeneous();
            for (var piece : stock.pieces()) {
                if (copies) {
                    counted.computeIfAbsent(null, key -> new ArrayList<>()).add(piece);
                } else if (piece.artId() == null) {
                    singles.add(piece);
                } else {
                    counted.computeIfAbsent(piece.artId(), key -> new ArrayList<>())
                            .add(piece);
                }
            }
            return new Split(counted, singles);
        }
    }

    /**
     * Whether a partner may see a photo: one the product page shows it, of an inventory with something
     * on offer to it right now, whatever the day. Only the inventory holding the key is looked at.
     *
     * @param partner    the partnership the question arrived on
     * @param pictureKey the key asked for
     * @return whether the photo may be sent
     */
    public boolean isPictureOffered(ServingPartner partner, String pictureKey) {
        int stationId = partner.servingStationId();
        var inventoryId = artRepository.inventoryOfPicture(stationId, pictureKey);
        if (inventoryId.isEmpty()) return false;
        SharePolicy policy = shareService.policyFor(stationId, partner.askingStationUid());
        if (!policy.offersAnything()) return false;
        return loans.offeredStock(stationId, policy, inventoryId.get(), null).stream()
                .anyMatch(stock -> shownPictureKeys(stock).contains(pictureKey));
    }

    /**
     * The photos the product page shows for an offered inventory, by the same rows it draws: the
     * inventory's own, the kind's photo of each count row, and the own photo of each single piece.
     * The photo of a piece counted in a kind, or of a kind in an inventory of copies, is never shown.
     */
    private Set<String> shownPictureKeys(OfferedStock stock) {
        var keys = new HashSet<String>();
        Inventory inventory = stock.inventory();
        if (inventory.pictureKey() != null) keys.add(inventory.pictureKey());
        Split split = Split.of(stock);
        var kinds = artRepository.findByInventory(inventory.id()).stream()
                .collect(Collectors.toMap(InventoryArt::id, Function.identity()));
        for (Integer artId : split.counted().keySet()) {
            InventoryArt art = artId == null ? null : kinds.get(artId);
            if (art != null && art.pictureKey() != null) keys.add(art.pictureKey());
        }
        if (!split.singles().isEmpty()) {
            var singles = split.singles().stream().map(InventoryItem::id).collect(Collectors.toSet());
            for (var presentation : inventoryRepository.findItemPresentations(inventory.id())) {
                if (singles.contains(presentation.itemId()) && presentation.pictureKey() != null) {
                    keys.add(presentation.pictureKey());
                }
            }
        }
        for (var set : OfferedSet.of(setRepository.findByInventory(inventory.id()), split)) {
            if (set.set().pictureKey() != null) keys.add(set.set().pictureKey());
        }
        return keys;
    }

    /** The names of the kinds and pieces on offer a search reached the inventory through. */
    private static List<String> matchedNames(OfferedStock stock) {
        InventoryMatch match = stock.match();
        if (match == null || match.itself()) return List.of();
        var offeredArts = stock.offeredArtIds();
        var offeredPieces = stock.offeredPieceIds();
        var names = new ArrayList<String>();
        match.kinds().stream()
                .filter(hit -> offeredArts.contains(hit.id()))
                .map(InventoryMatch.Hit::name)
                .forEach(names::add);
        match.pieces().stream()
                .filter(hit -> offeredPieces.contains(hit.id()))
                .map(InventoryMatch.Hit::name)
                .forEach(names::add);
        return names.stream().distinct().limit(3).toList();
    }

    /**
     * A partner's rank held to what the search can produce. A partner on another instance sending more
     * would otherwise put its products first in every search.
     *
     * @param rank the rank as the partner sent it
     * @return the rank between {@code 0} and {@link #MAX_RANK}
     */
    static double trustedRank(double rank) {
        if (!Double.isFinite(rank) || rank < 0) return 0;
        return Math.min(rank, MAX_RANK);
    }

    private static double rankOf(OfferedStock stock) {
        InventoryMatch match = stock.match();
        return match == null ? 0 : match.rank();
    }

    private static int positionOf(Map<Integer, InventoryArt> arts, @Nullable Integer artId) {
        InventoryArt art = artId == null ? null : arts.get(artId);
        return art == null ? Integer.MAX_VALUE : art.position();
    }

    private @Nullable RemoteAddress addressOf(int stationId) {
        Station station = stationRepository.findById(stationId).orElse(null);
        if (station == null) return null;
        String line = Objects.requireNonNullElse(station.addressLine(), "").strip();
        String city = Objects.requireNonNullElse(station.city(), "").strip();
        if (line.isEmpty() && city.isEmpty()) return null;
        return new RemoteAddress(
                line,
                Objects.requireNonNullElse(station.postalCode(), "").strip(),
                city,
                Objects.requireNonNullElse(station.country(), "").strip());
    }

    /**
     * The start of a description without its Markdown, cut at a word near {@link #TEASER_LENGTH}.
     *
     * @param description the description in Markdown
     * @return plain text, empty where there is no description
     */
    static String teaser(@Nullable String description) {
        if (description == null || description.isBlank()) return "";
        String plain = Markdown.toPlainText(description).replaceAll("\\s+", " ").strip();
        return NotificationText.truncateSnippet(plain, TEASER_LENGTH);
    }

    @SafeVarargs
    private static <T> @Nullable T firstNamed(@Nullable T... candidates) {
        for (T candidate : candidates) {
            if (candidate instanceof String text && text.isBlank()) continue;
            if (candidate != null) return candidate;
        }
        return null;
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

    private static YearMonth month(@Nullable String value) {
        if (value == null || value.isBlank()) throw FederationRefusal.LENDING_MONTH_NOT_A_MONTH.raise();
        try {
            return YearMonth.parse(value.strip());
        } catch (DateTimeParseException e) {
            throw FederationRefusal.LENDING_MONTH_NOT_A_MONTH.raise();
        }
    }

    /**
     * The days gear is wanted for, as the request rules read them: whole days on the serving station's
     * clock, the last one included.
     */
    private record Window(LocalDate first, LocalDate last) {
        /** Today alone at the counting station, the window counted when nobody asked about days. */
        static Window today(LocalDate today) {
            return new Window(today, today);
        }

        /**
         * The window of the days asked about.
         *
         * @return the window, or {@code null} without a first day
         * @throws dev.chojo.ember.api.refusal.RefusalResponse when the last day comes before the first
         */
        static @Nullable Window of(@Nullable LocalDate from, @Nullable LocalDate to) {
            if (from == null) return null;
            if (to != null && to.isBefore(from)) throw FederationRefusal.LENDING_WINDOW_BACKWARDS.raise();
            return new Window(from, to == null ? from : to);
        }

        Instant from(ZoneId zone) {
            return EquipmentAvailabilityService.dayStart(first, zone);
        }

        Instant to(ZoneId zone) {
            return EquipmentAvailabilityService.dayEnd(last, zone);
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
     */
    public record ProductSummary(
            UUID stationId, String stationName, @Nullable Double distanceKm, RemoteProductSummary product) {}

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
     */
    public record ProductDetail(
            UUID stationId, String stationName, @Nullable Double distanceKm, RemoteProduct product) {}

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

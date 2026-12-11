/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.equipment.entity.ClaimSnapshot;
import dev.chojo.ember.feature.equipment.entity.EquipmentClaim;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteAddress;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteDay;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteDayCount;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKindTile;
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
import dev.chojo.ember.feature.federation.service.SharedFieldValues;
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
import dev.chojo.ember.feature.lending.entity.RentalTarget;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.service.LoanService.OfferedStock;
import dev.chojo.ember.feature.notifications.service.NotificationText;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Markdown;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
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
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * The lending catalog of one station as one asking side sees it: the products, the days and the photos of its
 * own stock under a {@link SharePolicy}, counted against every claim on it. Partner stations reach it through
 * the federation, and the same counting serves the station's members and the public with their own policies.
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
public class LendingCatalog {
    private final LoanService loans;
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final StationRepository stationRepository;
    private final EquipmentAvailabilityService availability;
    private final InventorySetRepository setRepository;
    private final InventoryFieldDefinitionService fieldService;

    @Inject
    public LendingCatalog(
            LoanService loans,
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            StationRepository stationRepository,
            EquipmentAvailabilityService availability,
            InventorySetRepository setRepository,
            InventoryFieldDefinitionService fieldService) {
        this.loans = loans;
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
        this.stationRepository = stationRepository;
        this.availability = availability;
        this.setRepository = setRepository;
        this.fieldService = fieldService;
    }

    /** The start of a description a tile shows, short enough for two lines. */
    public static final int TEASER_LENGTH = 200;

    /** The highest rank a search produces: one for a name hit plus at most one for the text match. */
    public static final double MAX_RANK = 2.0;

    /**
     * What this station offers the asking partner, one product per inventory with something free.
     *
     * @param stationId the lending station
     * @param policy    what the asking side may see
     * @param query    a search over names and descriptions, or {@code null}
     * @param dateFrom the first day the gear is wanted, or {@code null} for today's stock
     * @param dateTo   the last day, or {@code null} for the first one
     * @return the products, best search match first
     */
    public RemoteProducts products(
            int stationId,
            SharePolicy policy,
            @Nullable String query,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo) {
        if (!policy.offersAnything()) return new RemoteProducts(List.of(), false);
        var stocks = new ArrayList<>(loans.offeredStock(stationId, policy, null, query));
        List<InventoryArt> stationKinds = stocks.isEmpty() ? List.of() : artRepository.findByStation(stationId);
        Counter counter = counter(stationId, Window.of(dateFrom, dateTo)).asking(stocks, stationKinds);
        Map<Integer, InventoryArt> kindsById =
                stationKinds.stream().collect(Collectors.toMap(InventoryArt::id, Function.identity(), (a, b) -> a));
        stocks.sort(Comparator.comparingDouble(LendingCatalog::rankOf).reversed());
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
                    viaGroups(policy, stock),
                    matchedKinds(stock, split, counter, kindsById)));
        }
        return new RemoteProducts(products, true);
    }

    /**
     * The kinds on offer a search reached the inventory through, best match first, each with what is free of it.
     * A kind with nothing free is left out, as a product with nothing free is.
     */
    private static List<RemoteKindTile> matchedKinds(
            OfferedStock stock, Split split, Counter counter, Map<Integer, InventoryArt> kindsById) {
        InventoryMatch match = stock.match();
        if (match == null || stock.inventory().homogeneous()) return List.of();
        Inventory inventory = stock.inventory();
        var tiles = new ArrayList<RemoteKindTile>();
        for (var hit : match.kinds().stream()
                .sorted(Comparator.comparingDouble(InventoryMatch.Hit::rank).reversed())
                .toList()) {
            List<InventoryItem> pieces = split.counted().get(hit.id());
            InventoryArt art = kindsById.get(hit.id());
            if (pieces == null || art == null) continue;
            int free = counter.count(target(inventory.id(), hit.id()), pieces);
            if (free == 0) continue;
            tiles.add(new RemoteKindTile(
                    art.id(),
                    art.name(),
                    teaser(art.description()),
                    firstNamed(art.pictureKey(), inventory.pictureKey()),
                    firstNamed(art.icon(), inventory.icon()),
                    firstNamed(art.color(), inventory.color()),
                    free));
            if (tiles.size() == RemoteLendingRoutes.MAX_KIND_TILES) break;
        }
        return List.copyOf(tiles);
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
     * @param stationId the lending station
     * @param policy    what the asking side may see
     * @param inventoryId the inventory
     * @param dateFrom    the first day the gear is wanted, or {@code null} for today
     * @param dateTo      the last day, or {@code null} for the first one
     * @return the product
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the inventory offers the partner nothing
     */
    public RemoteProduct product(
            int stationId,
            SharePolicy policy,
            int inventoryId,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo) {
        OfferedStock stock = requireOffered(policy, stationId, inventoryId);
        return describe(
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
     * @param stationId the lending station
     * @param policy    what the asking side may see
     * @param query   the inventories and the days
     * @return the products on offer, in the order asked
     */
    public RemoteProductBatch productBatch(int stationId, SharePolicy policy, RemoteProductQuery query) {
        return productBatch(stationId, policy, query, claim -> false);
    }

    /**
     * Several products at once as {@link #productBatch(int, SharePolicy, RemoteProductQuery)} counts them,
     * leaving out the claims given: what the station sets aside for one of its appointments is counted
     * without that appointment's own lines, which the reservation answers.
     *
     * @param aside the claims not to count
     */
    public RemoteProductBatch productBatch(
            int stationId, SharePolicy policy, RemoteProductQuery query, Predicate<EquipmentClaim> aside) {
        Window window = Window.of(query.from(), query.to());
        List<Integer> ids = query.inventoryIds();
        var asked = ids == null
                ? new LinkedHashSet<Integer>()
                : ids.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (!policy.offersAnything() || asked.isEmpty()) return new RemoteProductBatch(List.of());
        Map<Integer, OfferedStock> offered = loans.offeredStock(stationId, policy, null, null).stream()
                .filter(stock -> asked.contains(stock.inventory().id()))
                .collect(Collectors.toMap(stock -> stock.inventory().id(), Function.identity(), (a, b) -> a));
        var kinds = artRepository.findByStation(stationId);
        Counter counter = counter(stationId, window, aside).asking(offered.values(), kinds);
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
            products.add(describe(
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

    private RemoteProduct describe(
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
     * @param stationId the lending station
     * @param policy    what the asking side may see
     * @param inventoryId the inventory
     * @param month       the month
     * @param itemId      the single piece asked about, or {@code null} for the whole product
     * @return one entry per day of the month
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the inventory or the piece is not on offer
     */
    public RemoteProductDays days(
            int stationId, SharePolicy policy, int inventoryId, YearMonth month, @Nullable Integer itemId) {
        OfferedStock stock = requireOffered(policy, stationId, inventoryId);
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
     * How many of each row asked about are free on each day of a window, counted the way the catalog counts: a
     * kind or an inventory of copies up to what the claims leave of it, a single piece one or none, a set in whole
     * sets. A day a block takes the row's inventory counts none. Only pieces of no kind are rows of their own: a
     * piece counted under a kind is refused like one not on offer, so asking piece by piece never adds up to a
     * kind's real stock.
     *
     * @param stationId the lending station
     * @param policy    what the asking side may see
     * @param targets   the rows
     * @param window    the days
     * @return for each row, where it belongs and its free count on each day of the window in order
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a row is not on offer
     */
    public Map<RentalTarget, RowDays> freeOnDays(
            int stationId, SharePolicy policy, Collection<RentalTarget> targets, Window window) {
        if (!policy.offersAnything()) throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
        var stocks = loans.offeredStock(stationId, policy, null, null);
        var rows = new LinkedHashMap<RentalTarget, Row>();
        Map<Integer, List<InventorySet>> sets = setRepository.findByStation(stationId).stream()
                .collect(Collectors.groupingBy(InventorySet::inventoryId));
        for (var target : targets) rows.put(target, rowOf(target, stocks, sets));
        Counter whole = counter(stationId, window).asking(stocks, artRepository.findByStation(stationId));
        var free = new LinkedHashMap<RentalTarget, List<Integer>>();
        rows.keySet().forEach(target -> free.put(target, new ArrayList<>()));
        for (LocalDate date = window.first(); !date.isAfter(window.last()); date = date.plusDays(1)) {
            Counter day = whole.on(date);
            rows.forEach((target, row) -> free.get(target).add(row.count().applyAsInt(day)));
        }
        var answer = new LinkedHashMap<RentalTarget, RowDays>();
        rows.forEach((target, row) ->
                answer.put(target, new RowDays(row.inventoryId(), row.artId(), List.copyOf(free.get(target)))));
        return answer;
    }

    /**
     * Where a row asked about belongs and how many of it are free on each day.
     *
     * @param inventoryId the inventory the row belongs to
     * @param artId       the kind the row counts or its piece belongs to, or {@code null}
     * @param free        the free count of each day in order
     */
    public record RowDays(int inventoryId, @Nullable Integer artId, List<Integer> free) {}

    private record Row(int inventoryId, @Nullable Integer artId, ToIntFunction<Counter> count) {}

    private static Row rowOf(
            RentalTarget target, List<OfferedStock> stocks, Map<Integer, List<InventorySet>> setsByInventory) {
        int id = target.id();
        for (var stock : stocks) {
            int inventoryId = stock.inventory().id();
            Split split = Split.of(stock);
            switch (target.kind()) {
                case INVENTORY -> {
                    if (inventoryId == id && split.counted().containsKey(null)) {
                        var pieces = split.counted().get(null);
                        return new Row(
                                id,
                                null,
                                day -> day.inventoryBlocked(id) ? 0 : day.count(LineTarget.inventory(id), pieces));
                    }
                }
                case ART -> {
                    var pieces = split.counted().get(id);
                    if (pieces != null) {
                        return new Row(
                                inventoryId,
                                id,
                                day -> day.inventoryBlocked(inventoryId) ? 0 : day.count(LineTarget.art(id), pieces));
                    }
                }
                case ITEM -> {
                    var piece = split.singles().stream()
                            .filter(found -> found.id() == id)
                            .findFirst();
                    if (piece.isPresent()) {
                        var found = piece.get();
                        return new Row(inventoryId, found.artId(), day -> day.free(found) ? 1 : 0);
                    }
                }
                case SET -> {
                    var sets = OfferedSet.of(
                            setsByInventory.getOrDefault(inventoryId, List.of()).stream()
                                    .filter(set -> set.id() == id)
                                    .toList(),
                            split);
                    if (!sets.isEmpty()) {
                        var set = sets.getFirst();
                        return new Row(
                                inventoryId,
                                null,
                                day -> day.inventoryBlocked(inventoryId) ? 0 : day.sets(inventoryId, set));
                    }
                }
            }
        }
        throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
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
        return counter(stationId, window, claim -> false);
    }

    private Counter counter(int stationId, @Nullable Window window, Predicate<EquipmentClaim> aside) {
        Station station = stationRepository.findById(stationId).orElse(null);
        ZoneId zone = StationFormat.timezoneOf(station);
        Window days = window != null ? window : Window.today(StationFormat.today(station));
        return new Counter(
                stationId, zone, days, availability.snapshotBeside(stationId, days.from(zone), days.to(zone), aside));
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
     * @param stationId  the lending station
     * @param policy     what the asking side may see
     * @param pictureKey the key asked for
     * @return whether the photo may be sent
     */
    public boolean isPictureOffered(int stationId, SharePolicy policy, String pictureKey) {
        var inventoryId = artRepository.inventoryOfPicture(stationId, pictureKey);
        if (inventoryId.isEmpty()) return false;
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
    public static double trustedRank(double rank) {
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
    public static String teaser(@Nullable String description) {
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

    /**
     * The month a days question asks about.
     *
     * @param value the month as {@code 2030-06}
     * @return the month
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when it is missing or no month
     */
    public static YearMonth month(@Nullable String value) {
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
    public record Window(LocalDate first, LocalDate last) {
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
        public static @Nullable Window of(@Nullable LocalDate from, @Nullable LocalDate to) {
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
}

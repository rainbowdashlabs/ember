/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteDay;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteDayCount;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKindTile;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductDays;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductSummary;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSet;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSetTile;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductDetail;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductList;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductSummary;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.entity.CatalogTerms;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.entity.RentalTarget;
import dev.chojo.ember.feature.lending.service.LendingTermsService.Resolved;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A station's gear as the public sees it in the rental: what is shared at the public level, with the public prices.
 *
 * <p>Every count the public sees is capped at the most one request may ask for: the public terms' maximum of the
 * row, or the rental settings' default where the terms set none. The real stock never leaves the server; a guest
 * learns that enough is free, never how much is. Single pieces are named one by one on the product, so how many there are is no
 * secret and stays as it is; the pieces counted under a kind are never listed, so the list does not add up to the
 * kind's stock.
 *
 * <p>The values of inventory fields are shown to partner stations, not to the public, so the public sees none.
 */
@Singleton
public class PublicCatalogService extends LevelCatalog {
    /** The most days one availability question may cover. */
    public static final int MAX_AVAILABILITY_DAYS = 62;
    /** The most rows one availability question may ask about. */
    public static final int MAX_AVAILABILITY_ROWS = 50;

    private final RentalSettingsService rental;
    private final RentalOpenness openness;

    @Inject
    public PublicCatalogService(
            LendingCatalog catalog,
            InventoryShareService shares,
            LendingTermsService terms,
            StationRepository stations,
            InventoryPictureService pictures,
            LendingCatalogDocuments catalogDocuments,
            MediaLibraryService media,
            InventoryRepository inventory,
            RentalSettingsService rental,
            RentalOpenness openness,
            LendingPeriods periods) {
        super(catalog, shares, terms, stations, pictures, catalogDocuments, media, inventory, periods);
        this.rental = rental;
        this.openness = openness;
    }

    @Override
    protected LendingAudience audience() {
        return LendingAudience.PUBLIC;
    }

    /**
     * The station behind a public address, refusing one whose rental is not open: switched off in its settings, or
     * its module off by itself or its cluster.
     *
     * @param address the station's uid or address name
     * @return the station's id
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when no station rents out at that address
     */
    public int openStation(String address) {
        var station = stations.findByAddress(address).orElseThrow(FederationRefusal.LENDING_RENTAL_NOT_OPEN::raise);
        if (!openness.isOpen(station.id())) throw FederationRefusal.LENDING_RENTAL_NOT_OPEN.raise();
        return station.id();
    }

    /**
     * The sites the station allows to frame its rental, as its settings keep them.
     *
     * @param stationId a station whose rental is open
     * @return the sites, empty where it allows none
     */
    public List<String> embedOrigins(int stationId) {
        return rental.settings(stationId).embedOrigins();
    }

    @Override
    public ProductList products(
            int stationId, @Nullable String query, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        requireShortWindow(dateFrom, dateTo);
        var list = super.products(stationId, query, dateFrom, dateTo);
        var caps = caps(stationId);
        var products = new ArrayList<ProductSummary>();
        for (var summary : list.products()) {
            products.add(new ProductSummary(
                    summary.stationId(),
                    summary.stationName(),
                    null,
                    caps.summary(summary.product()),
                    caps.terms(summary.product().inventoryId(), summary.terms())));
        }
        return new ProductList(products, list.emptyReason());
    }

    @Override
    public ProductDetail product(
            int stationId, int inventoryId, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        requireShortWindow(dateFrom, dateTo);
        var detail = super.product(stationId, inventoryId, dateFrom, dateTo);
        var caps = caps(stationId);
        return new ProductDetail(
                detail.stationId(),
                detail.stationName(),
                null,
                caps.product(detail.product()),
                caps.terms(inventoryId, detail.terms()),
                detail.longestDays());
    }

    @Override
    public RemoteProductDays days(int stationId, int inventoryId, @Nullable String month, @Nullable Integer itemId) {
        if (itemId != null
                && super.product(stationId, inventoryId, null, null).product().pieces().stream()
                        .noneMatch(piece -> piece.itemId() == itemId)) {
            throw FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise();
        }
        var caps = caps(stationId);
        var days = new ArrayList<RemoteDay>();
        for (var day : super.days(stationId, inventoryId, month, itemId).days()) {
            days.add(new RemoteDay(
                    day.day(),
                    day.blocked(),
                    day.counts().stream()
                            .map(count -> caps.count(inventoryId, count))
                            .toList()));
        }
        return new RemoteProductDays(days);
    }

    /**
     * Whether the rows a guest asks for fit on each day of a window, and up to how many would: only the days a
     * guest may ask for (after the shortest notice and inside the horizon), only rows offered to the public, every
     * number capped.
     *
     * @param stationId the station
     * @param from      the first day asked about
     * @param to        the last day asked about
     * @param lines     the rows and how many of each, written as {@code art-12:3,item-7:1}
     * @return one entry per day a guest may ask for, in order
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the window or the rows are not readable, or a row
     *                                                     is not offered to the public
     */
    public List<AvailabilityDay> availability(
            int stationId, @Nullable LocalDate from, @Nullable LocalDate to, @Nullable String lines) {
        if (from == null
                || to == null
                || to.isBefore(from)
                || ChronoUnit.DAYS.between(from, to) >= MAX_AVAILABILITY_DAYS) {
            throw FederationRefusal.LENDING_RENTAL_WINDOW_INVALID.raise();
        }
        var asked = askedLines(lines);
        var bookable = bookableDays(stationId);
        LocalDate first = from.isBefore(bookable.first()) ? bookable.first() : from;
        LocalDate last = to.isAfter(bookable.last()) ? bookable.last() : to;
        if (first.isAfter(last)) return List.of();
        var free = catalog.freeOnDays(
                stationId, policy(stationId), asked.keySet(), new LendingCatalog.Window(first, last));
        var caps = caps(stationId);
        var days = new ArrayList<AvailabilityDay>();
        int index = 0;
        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1), index++) {
            var fits = new ArrayList<LineFit>();
            for (var line : asked.entrySet()) {
                var row = Objects.requireNonNull(free.get(line.getKey()));
                int cap = caps.of(line.getKey(), row);
                int upTo = Math.min(row.free().get(index), cap);
                fits.add(new LineFit(line.getKey().toString(), line.getValue() <= upTo, upTo));
            }
            days.add(new AvailabilityDay(date, fits));
        }
        return days;
    }

    /**
     * Checks the rows of a guest's request: each offered to the public, none above what one request may ask for,
     * and each free in that number on every day asked for.
     *
     * @param stationId the station
     * @param asked     the rows and how many of each
     * @param window    the days asked for
     * @return where each row belongs, for writing it down as a line
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a row is not offered, asks for more than one
     *                                                     request may, or is not free on a day
     */
    public Map<RentalTarget, LendingCatalog.RowDays> requireFits(
            int stationId, Map<RentalTarget, Integer> asked, LendingCatalog.Window window) {
        var rows = catalog.freeOnDays(stationId, policy(stationId), asked.keySet(), window);
        requireWithinCaps(stationId, asked, rows);
        for (var line : asked.entrySet()) {
            var row = Objects.requireNonNull(rows.get(line.getKey()));
            if (row.free().stream().anyMatch(free -> free < line.getValue())) {
                throw FederationRefusal.LENDING_LOAN_NOT_FREE.raise();
            }
        }
        return rows;
    }

    /**
     * The days a guest may ask for at a station: from today plus the shortest notice to the end of the horizon.
     *
     * @param stationId the station
     * @return the first and the last such day
     */
    public LendingCatalog.Window bookableDays(int stationId) {
        RentalSettings settings = rental.settings(stationId);
        Station station = stations.findById(stationId).orElse(null);
        LocalDate today = StationFormat.today(station);
        return new LendingCatalog.Window(
                today.plusDays(settings.noticeDays()), today.plusMonths(settings.horizonMonths()));
    }

    /**
     * Refuses days of a catalog question longer than an availability question may cover, since every day is counted
     * over the station's whole stock and anyone may ask.
     */
    private static void requireShortWindow(@Nullable LocalDate from, @Nullable LocalDate to) {
        if (from != null && to != null && ChronoUnit.DAYS.between(from, to) >= MAX_AVAILABILITY_DAYS) {
            throw FederationRefusal.LENDING_RENTAL_WINDOW_INVALID.raise();
        }
    }

    /**
     * Refuses a row asking for more than one request may.
     *
     * @param stationId the station
     * @param asked     the rows and how many of each
     * @param rows      where each row belongs
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a row asks for more than one request may, with the
     *                                                     most it may
     */
    public void requireWithinCaps(
            int stationId, Map<RentalTarget, Integer> asked, Map<RentalTarget, LendingCatalog.RowDays> rows) {
        var caps = caps(stationId);
        for (var line : asked.entrySet()) {
            int cap = caps.of(line.getKey(), Objects.requireNonNull(rows.get(line.getKey())));
            if (line.getValue() > cap) {
                throw FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST.raise(RefusalDetail.count(cap));
            }
        }
    }

    /**
     * Where each row asked about belongs, refused where a row is not offered to the public.
     *
     * @param stationId the station
     * @param targets   the rows
     * @param window    the days the rows are counted over
     * @return where each row belongs
     */
    public Map<RentalTarget, LendingCatalog.RowDays> rows(
            int stationId, Collection<RentalTarget> targets, LendingCatalog.Window window) {
        return catalog.freeOnDays(stationId, policy(stationId), targets, window);
    }

    /**
     * Reads rows written as {@code art-12:3,item-7:1}, the counts of a row named twice added up.
     *
     * @param lines the rows
     * @return the rows and how many of each
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the rows cannot be read, or are none or too many
     */
    static LinkedHashMap<RentalTarget, Integer> askedLines(@Nullable String lines) {
        var asked = new LinkedHashMap<RentalTarget, Integer>();
        if (lines == null || lines.isBlank()) throw FederationRefusal.LENDING_RENTAL_LINES_INVALID.raise();
        for (String line : lines.split(",")) {
            int colon = line.lastIndexOf(':');
            var target =
                    colon > 0 ? RentalTarget.parse(line.substring(0, colon).strip()) : Optional.<RentalTarget>empty();
            String count = colon > 0 ? line.substring(colon + 1).strip() : "";
            if (target.isEmpty() || !count.matches("\\d{1,5}") || Integer.parseInt(count) < 1) {
                throw FederationRefusal.LENDING_RENTAL_LINES_INVALID.raise();
            }
            asked.merge(target.get(), Integer.parseInt(count), Integer::sum);
        }
        if (asked.size() > MAX_AVAILABILITY_ROWS) throw FederationRefusal.LENDING_RENTAL_LINES_INVALID.raise();
        return asked;
    }

    private Caps caps(int stationId) {
        return new Caps(levelTerms(stationId), rental.settings(stationId).defaultMaxPerRequest());
    }

    /**
     * The most one request may ask for of each row, and the catalog's numbers capped at it.
     *
     * @param terms        the public terms of the station
     * @param defaultCap   the rental settings' default maximum, for rows whose terms set none
     */
    private record Caps(Resolved terms, int defaultCap) {

        int of(RentalTarget target, LendingCatalog.RowDays row) {
            return cap(row.inventoryId(), row.artId(), target.kind() == RentalTarget.Kind.ITEM ? target.id() : null);
        }

        int cap(int inventoryId, @Nullable Integer artId, @Nullable Integer itemId) {
            return terms.of(inventoryId, artId, itemId)
                    .flatMap(found -> Optional.ofNullable(found.maxPerRequest()))
                    .orElse(defaultCap);
        }

        RemoteProductSummary summary(RemoteProductSummary product) {
            int cap = cap(product.inventoryId(), null, null);
            var matchedKinds = product.matchedKinds();
            return new RemoteProductSummary(
                    product.inventoryId(),
                    product.name(),
                    product.teaser(),
                    product.pictureKey(),
                    product.icon(),
                    product.color(),
                    product.kinds(),
                    product.pieces(),
                    Math.min(product.free(), cap),
                    product.matched(),
                    product.rank(),
                    product.sets().stream()
                            .map(set -> new RemoteSetTile(
                                    set.setId(), set.name(), set.teaser(), set.pictureKey(), Math.min(set.free(), cap)))
                            .toList(),
                    null,
                    matchedKinds == null
                            ? null
                            : matchedKinds.stream()
                                    .map(kind -> new RemoteKindTile(
                                            kind.artId(),
                                            kind.name(),
                                            kind.teaser(),
                                            kind.pictureKey(),
                                            kind.icon(),
                                            kind.color(),
                                            Math.min(kind.free(), cap(product.inventoryId(), kind.artId(), null))))
                                    .toList());
        }

        RemoteProduct product(RemoteProduct product) {
            int inventoryId = product.inventoryId();
            int cap = cap(inventoryId, null, null);
            return new RemoteProduct(
                    inventoryId,
                    product.name(),
                    product.description(),
                    product.pictureKey(),
                    product.icon(),
                    product.color(),
                    product.address(),
                    product.kinds().stream()
                            .map(kind -> new RemoteKind(
                                    kind.artId(),
                                    kind.name(),
                                    kind.description(),
                                    kind.pictureKey(),
                                    kind.icon(),
                                    kind.color(),
                                    Math.min(kind.free(), cap(inventoryId, kind.artId(), null)),
                                    null,
                                    null))
                            .toList(),
                    product.pieces().stream()
                            .map(piece -> new RemotePiece(
                                    piece.itemId(),
                                    piece.name(),
                                    piece.description(),
                                    piece.pictureKey(),
                                    piece.free()))
                            .toList(),
                    product.sets().stream()
                            .map(set -> new RemoteSet(
                                    set.setId(),
                                    set.name(),
                                    set.description(),
                                    set.pictureKey(),
                                    Math.min(set.free(), cap),
                                    set.parts()))
                            .toList(),
                    null);
        }

        RemoteDayCount count(int inventoryId, RemoteDayCount count) {
            int cap = cap(inventoryId, count.artId(), count.itemId());
            return new RemoteDayCount(
                    count.artId(),
                    count.itemId(),
                    count.singles(),
                    Math.min(count.free(), cap),
                    Math.min(count.offered(), cap),
                    count.setId());
        }

        /**
         * The terms of a product as the public sees them: every row carries its maximum, the default where its terms
         * set none, and the product itself has a row even without terms.
         */
        List<CatalogTerms> terms(int inventoryId, List<CatalogTerms> rows) {
            var shown = new ArrayList<CatalogTerms>();
            boolean productRow = false;
            for (var row : rows) {
                productRow |= row.artId() == null && row.itemId() == null;
                shown.add(new CatalogTerms(
                        row.artId(),
                        row.itemId(),
                        row.price(),
                        Objects.requireNonNullElse(row.maxPerRequest(), defaultCap),
                        row.longestDays(),
                        row.depositCents()));
            }
            if (!productRow) {
                shown.addFirst(new CatalogTerms(null, null, LinePrice.NONE, cap(inventoryId, null, null), null, null));
            }
            return List.copyOf(shown);
        }
    }

    /**
     * Whether the rows asked for fit on one day.
     *
     * @param day   the day
     * @param lines one entry per row asked about, in the order asked
     */
    public record AvailabilityDay(LocalDate day, List<LineFit> lines) {}

    /**
     * Whether one row fits on a day.
     *
     * @param target the row as the address writes it
     * @param fits   whether as many as asked are free and allowed
     * @param upTo   how many would be, never more than one request may ask for
     */
    public record LineFit(String target, boolean fits, int upTo) {}
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.BlockPiece;
import dev.chojo.ember.feature.federation.entity.BlockScope;
import dev.chojo.ember.feature.federation.entity.InventoryBlock;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The lending station's calendar over a window: its products with their kinds, the requests for its
 * gear as bars on the rows they draw from, and the block periods. Whether a day asks for more than
 * is on offer is left to the reader of the rows, who has the counts and the bars side by side.
 */
@Singleton
public class LendingCalendarService {
    /** The longest window one look reads, a quarter of a year. */
    static final int MAX_DAYS = 92;

    private final LoanService loans;
    private final LendingRepository lendingRepository;
    private final LendingOfferService offer;
    private final InventoryRepository inventoryRepository;
    private final StationRepository stationRepository;

    @Inject
    public LendingCalendarService(
            LoanService loans,
            LendingRepository lendingRepository,
            LendingOfferService offer,
            InventoryRepository inventoryRepository,
            StationRepository stationRepository) {
        this.loans = loans;
        this.lendingRepository = lendingRepository;
        this.offer = offer;
        this.inventoryRepository = inventoryRepository;
        this.stationRepository = stationRepository;
    }

    /**
     * The calendar of a station from one day to another, read on the station's day, which decides what is
     * overdue.
     *
     * @param stationId the station
     * @param from      the first day
     * @param to        the last day
     * @return the rows, the bars of the requests and the block periods
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the window runs backwards or longer than a quarter
     */
    public LendingCalendar calendar(int stationId, LocalDate from, LocalDate to) {
        return calendar(
                stationId,
                from,
                to,
                StationFormat.today(stationRepository.findById(stationId).orElse(null)));
    }

    /** The same on a given day, for a caller that already knows the station's day. */
    LendingCalendar calendar(int stationId, LocalDate from, LocalDate to, LocalDate today) {
        if (to.isBefore(from)) throw FederationRefusal.LENDING_WINDOW_BACKWARDS.raise();
        if (from.plusDays(MAX_DAYS - 1).isBefore(to)) throw FederationRefusal.LENDING_CALENDAR_TOO_LONG.raise();
        UUID own = stationRepository.requireUid(stationId);
        var pieces = new Pieces();
        var rows = rows(stationId, pieces);
        Map<UUID, String> partners = new HashMap<>();
        var bars = new ArrayList<CalendarBar>();
        var requests = lendingRepository.findRequestsTouching(own, from, to);
        var lines = lendingRepository.findItemsByRequests(
                requests.stream().map(LendingRequest::id).toList());
        for (LendingRequest request : requests) {
            UUID borrowingStation = request.requestingStationUid();
            String partner = borrowingStation == null
                    ? loans.borrowerName(request, stationId)
                    : partners.computeIfAbsent(borrowingStation, uid -> loans.stationName(uid, stationId));
            boolean overdue = LendingReturnService.isOverdue(request, today);
            LocalDate last = overdue ? today : request.requestedDateTo();
            for (var line : lines.getOrDefault(request.id(), List.of())) {
                Integer inventoryId = line.inventoryId();
                if (inventoryId == null) continue;
                Integer artId = line.artId();
                bars.add(new CalendarBar(
                        request.id(),
                        inventoryId,
                        artId != null ? artId : pieces.artOf(line.itemId()),
                        partner,
                        line.quantity(),
                        request.status(),
                        overdue,
                        request.requestedDateFrom(),
                        last));
            }
        }
        var blocks = loans.blocksBetween(stationId, from, to).stream()
                .map(block -> block(block, pieces))
                .toList();
        return new LendingCalendar(rows, bars, blocks);
    }

    private CalendarBlock block(InventoryBlock block, Pieces pieces) {
        var named = new ArrayList<BlockPiece>();
        for (int itemId : block.itemIds()) {
            var piece = pieces.find(itemId);
            if (piece != null)
                named.add(new BlockPiece(block.id(), itemId, piece.artId(), piece.name(), piece.internalId()));
        }
        return new CalendarBlock(
                block.id(),
                block.scope(),
                block.inventoryId(),
                block.artId(),
                named,
                block.quantity(),
                block.blockFrom(),
                block.blockTo(),
                block.reason());
    }

    /**
     * One row per inventory the station may lend something of, with a row below for each of its kinds
     * that has a piece, as the offer page counts them. The pieces counted are made known to the calendar.
     */
    private List<CalendarRow> rows(int stationId, Pieces pieces) {
        var rows = new ArrayList<CalendarRow>();
        for (var stock : offer.lendableStock(stationId)) {
            stock.pieces().forEach(pieces::know);
            Inventory inventory = stock.inventory();
            rows.add(new CalendarRow(
                    inventory.id(),
                    inventory.name(),
                    stock.pieces().size(),
                    stock.kinds().stream()
                            .map(kind -> new CalendarKind(
                                    kind.id(), kind.name(), stock.perKind().get(kind.id())))
                            .toList()));
        }
        return rows;
    }

    /**
     * The pieces a calendar names by id, known from the stock the rows count and read from the
     * inventory once each otherwise, so a request for many pieces asks once per piece at most.
     */
    private final class Pieces {
        private final Map<Integer, Optional<PieceRef>> known = new HashMap<>();

        void know(InventoryItem piece) {
            known.put(
                    piece.id(),
                    Optional.of(new PieceRef(piece.inventoryId(), piece.artId(), piece.name(), piece.internalId())));
        }

        @Nullable
        PieceRef find(int itemId) {
            return known.computeIfAbsent(itemId, id -> inventoryRepository
                            .findItemById(id)
                            .map(item ->
                                    new PieceRef(item.inventoryId(), item.artId(), item.name(), item.internalId())))
                    .orElse(null);
        }

        @Nullable
        Integer artOf(@Nullable Integer itemId) {
            if (itemId == null) return null;
            var piece = find(itemId);
            return piece == null ? null : piece.artId();
        }
    }

    private record PieceRef(
            int inventoryId,
            @Nullable Integer artId,
            String name,
            @Nullable String internalId) {}

    /**
     * What the calendar shows over its window.
     *
     * @param rows   the station's products, in its order
     * @param bars   one bar per line of a request for the station's gear
     * @param blocks the block periods touching the window
     */
    public record LendingCalendar(List<CalendarRow> rows, List<CalendarBar> bars, List<CalendarBlock> blocks) {}

    /**
     * One product of the calendar.
     *
     * @param pieceCount how many pieces of it the station holds and may lend
     */
    public record CalendarRow(int inventoryId, String name, int pieceCount, List<CalendarKind> kinds) {}

    public record CalendarKind(int artId, String name, int pieceCount) {}

    /**
     * One line of a request as a bar.
     *
     * @param artId   the kind the line counts or its piece belongs to, or {@code null} for the whole product
     * @param partner the asking station, by name
     * @param overdue whether the gear is out past its last day
     * @param to      the last day, the first where the request names none
     */
    public record CalendarBar(
            int requestId,
            int inventoryId,
            @Nullable Integer artId,
            String partner,
            int quantity,
            LendingStatus status,
            boolean overdue,
            LocalDate from,
            LocalDate to) {}

    /**
     * One block period.
     *
     * @param scope       what it holds back
     * @param inventoryId the inventory it covers or holds chosen pieces of, or {@code null} for everything
     * @param artId       the kind it covers, or {@code null} unless it covers a kind
     * @param pieces      the chosen pieces still there, empty unless it names pieces
     * @param quantity    how many pieces of the inventory or kind, or {@code null} for all it covers
     */
    public record CalendarBlock(
            int id,
            BlockScope scope,
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            List<BlockPiece> pieces,
            @Nullable Integer quantity,
            LocalDate from,
            LocalDate to,
            String reason) {}
}

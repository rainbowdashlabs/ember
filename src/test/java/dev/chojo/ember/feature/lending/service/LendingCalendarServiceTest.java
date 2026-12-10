/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.BlockScope;
import dev.chojo.ember.feature.federation.entity.InventoryBlock;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.service.LendingService;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.station.repository.StationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The calendar draws the requests for the station's own gear inside the window as bars on the rows
 * they draw from, and the block periods touching it, a piece's block on its product's row.
 */
class LendingCalendarServiceTest {
    private static final int STATION = 3;
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID PARTNER = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final LocalDate FROM = LocalDate.of(2030, 6, 1);
    private static final LocalDate TO = LocalDate.of(2030, 6, 28);

    private LendingService lending;
    private InventoryRepository inventories;
    private LendingCalendarService service;

    private static LendingRequest request(
            int id, UUID asking, UUID owning, LendingStatus status, LocalDate from, LocalDate to) {
        return new LendingRequest(
                id,
                asking,
                owning,
                status,
                from,
                to,
                1,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID());
    }

    private LendingRepository requests;

    private static InventoryItem radio(int id) {
        var piece = mock(InventoryItem.class);
        when(piece.id()).thenReturn(id);
        when(piece.inventoryId()).thenReturn(1);
        when(piece.artId()).thenReturn(10);
        when(piece.name()).thenReturn("FuG " + id);
        return piece;
    }

    @BeforeEach
    void setUp() {
        lending = mock(LendingService.class);
        inventories = mock(InventoryRepository.class);
        var stations = mock(StationRepository.class);
        when(stations.requireUid(STATION)).thenReturn(OWN);
        var offer = mock(LendingOfferService.class);
        var funk = new Inventory(1, STATION, "Funk", InventoryType.INTERNAL, false, true, false, null, null, null, "");
        var fug = new InventoryArt(10, 1, "FuG", "", 0, "fug", null, null, null, "");
        var radios = List.of(radio(1), radio(2), radio(3), radio(4));
        when(offer.lendableStock(STATION))
                .thenReturn(
                        List.of(new LendingOfferService.LendableInventory(funk, radios, List.of(fug), Map.of(10, 4))));
        when(lending.stationName(any(), anyInt())).thenReturn("Nord");
        var piece = mock(InventoryItem.class);
        when(piece.inventoryId()).thenReturn(1);
        when(piece.artId()).thenReturn(10);
        when(inventories.findItemById(77)).thenReturn(Optional.of(piece));
        requests = mock(LendingRepository.class);
        service = new LendingCalendarService(lending, requests, offer, inventories, stations);
    }

    /**
     * Each line of a request the window touches becomes a bar; a piece line takes its kind; gear out past
     * its last day is overdue and its bar reaches to today.
     */
    @Test
    void theRequestsOfTheWindowBecomeBars() {
        var lent = request(1, PARTNER, OWN, LendingStatus.LENT, LocalDate.of(2030, 5, 28), LocalDate.of(2030, 6, 3));
        var approved =
                request(5, PARTNER, OWN, LendingStatus.APPROVED, LocalDate.of(2030, 5, 20), LocalDate.of(2030, 6, 1));
        when(requests.findRequestsTouching(OWN, FROM, TO)).thenReturn(List.of(lent, approved));
        when(requests.findItemsByRequests(List.of(1, 5)))
                .thenReturn(Map.of(
                        5,
                        List.of(new LendingRequestItem(5, 5, 1, null, 10, 1, null, "FuG")),
                        1,
                        List.of(
                                new LendingRequestItem(1, 1, 1, 77, null, 1, null, "FuG 1"),
                                new LendingRequestItem(2, 1, null, null, null, 2, null, "fremd"))));
        when(lending.blocksBetween(STATION, FROM, TO))
                .thenReturn(List.of(new InventoryBlock(
                        5,
                        STATION,
                        1,
                        null,
                        List.of(77),
                        null,
                        LocalDate.of(2030, 6, 10),
                        LocalDate.of(2030, 6, 12),
                        "Wartung")));

        var calendar = service.calendar(STATION, FROM, TO, LocalDate.of(2030, 6, 5));

        assertEquals(1, calendar.rows().size());
        assertEquals(4, calendar.rows().getFirst().pieceCount());
        assertEquals(
                List.of(new LendingCalendarService.CalendarKind(10, "FuG", 4)),
                calendar.rows().getFirst().kinds());
        assertEquals(
                List.of(1, 5), calendar.bars().stream().map(b -> b.requestId()).toList());
        assertEquals(false, calendar.bars().get(1).overdue());
        var bar = calendar.bars().getFirst();
        assertEquals(10, bar.artId());
        assertTrue(bar.overdue());
        assertEquals(LocalDate.of(2030, 6, 5), bar.to());
        assertEquals(LocalDate.of(2030, 6, 1), calendar.bars().get(1).to());
        assertEquals("Nord", bar.partner());
        assertEquals(List.of(5), calendar.blocks().stream().map(b -> b.id()).toList());
        var block = calendar.blocks().getFirst();
        assertEquals(BlockScope.PIECES, block.scope());
        assertEquals(1, block.inventoryId());
        assertNull(block.artId());
        assertEquals(
                List.of(77),
                block.pieces().stream().map(piece -> piece.itemId()).toList());
        assertEquals(10, block.pieces().getFirst().artId());
    }

    /** A window that runs backwards or past a quarter of a year is refused. */
    @Test
    void theWindowRunsForwardForAtMostAQuarter() {
        assertEquals(
                FederationRefusal.LENDING_WINDOW_BACKWARDS,
                assertThrows(RefusalResponse.class, () -> service.calendar(STATION, TO, FROM, FROM))
                        .refusal());
        when(lending.findRequestsByStation(STATION)).thenReturn(List.of());
        when(lending.blocksBetween(eq(STATION), any(), any())).thenReturn(List.of());
        assertEquals(
                1,
                service.calendar(STATION, FROM, FROM.plusDays(91), FROM).rows().size());
        assertEquals(
                FederationRefusal.LENDING_CALENDAR_TOO_LONG,
                assertThrows(RefusalResponse.class, () -> service.calendar(STATION, FROM, FROM.plusDays(92), FROM))
                        .refusal());
    }

    /** A block whose piece cannot be read any more names no piece, and the piece is asked for once. */
    @Test
    void aBlockOnAGonePieceNamesNoPiece() {
        when(lending.findRequestsByStation(STATION)).thenReturn(List.of());
        when(inventories.findItemById(88)).thenReturn(Optional.empty());
        when(lending.blocksBetween(STATION, FROM, TO))
                .thenReturn(List.of(
                        new InventoryBlock(
                                7,
                                STATION,
                                null,
                                null,
                                List.of(88),
                                null,
                                LocalDate.of(2030, 6, 10),
                                LocalDate.of(2030, 6, 12),
                                "Weg"),
                        new InventoryBlock(
                                8,
                                STATION,
                                null,
                                null,
                                List.of(88),
                                null,
                                LocalDate.of(2030, 6, 14),
                                LocalDate.of(2030, 6, 15),
                                "Weg")));

        var block = service.calendar(STATION, FROM, TO, FROM).blocks().getFirst();

        assertEquals(BlockScope.PIECES, block.scope());
        assertNull(block.inventoryId());
        assertTrue(block.pieces().isEmpty());
        verify(inventories, times(1)).findItemById(88);
    }
}

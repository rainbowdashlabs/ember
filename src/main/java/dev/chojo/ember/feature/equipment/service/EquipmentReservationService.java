/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.api.refusal.EquipmentRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.equipment.entity.EquipmentClaim;
import dev.chojo.ember.feature.equipment.entity.EquipmentNeed;
import dev.chojo.ember.feature.equipment.entity.Reservation;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.OccurrenceWindows;
import dev.chojo.ember.feature.federation.entity.InventoryBlock;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductQuery;
import dev.chojo.ember.feature.federation.service.LendingCatalogService;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.KindOffers;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.lending.entity.ReservedBlock;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.service.LendingCatalog;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * The station's own gear on the page that collects an appointment's equipment: what is free of it over a
 * date, and setting it aside for the appointment.
 *
 * <p>The own stock is counted by the lending catalog, as a partner's is, under a policy that offers every
 * inventory of the station: the station sets gear aside for itself, so no share rule applies. The
 * appointment's own lines for the date are left out of that count, because a reservation is what answers
 * them. A reservation is a block that names the appointment, for an appointment of a series its date, and
 * where it was picked for one, the line it answers, so it is given back when the appointment or that date is
 * called off.
 */
@Singleton
public class EquipmentReservationService {
    private static final Logger log = LoggerFactory.getLogger(EquipmentReservationService.class);

    private final LendingCatalog catalog;
    private final LoanService loans;
    private final EquipmentAvailabilityService availability;
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final StationRepository stationRepository;
    private final EquipmentNeedRepository needRepository;

    @Inject
    public EquipmentReservationService(
            LendingCatalog catalog,
            LoanService loans,
            EquipmentAvailabilityService availability,
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            StationRepository stationRepository,
            EquipmentNeedRepository needRepository) {
        this.catalog = catalog;
        this.loans = loans;
        this.availability = availability;
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
        this.stationRepository = stationRepository;
        this.needRepository = needRepository;
    }

    /**
     * What the station has free of its own gear per kind and as whole sets over one date of an appointment.
     *
     * <p>The appointment's own lines for that date are left out of the count: a reservation is what answers
     * them, so the stock a line counts is offered to be set aside for it.
     *
     * @param event the appointment, the station's own
     * @param date  the date
     * @return the rows, in the shape the partners' offers come in
     */
    public KindOffers ownOffers(StationEvent event, LocalDate date) {
        int stationId = event.stationId();
        var days = daysOf(event, date);
        List<Integer> inventoryIds = inventoryRepository.findByStation(stationId).stream()
                .map(Inventory::id)
                .toList();
        var offers = new ArrayList<LendingCatalogService.KindOffer>();
        var sets = new ArrayList<LendingCatalogService.SetOffer>();
        if (!inventoryIds.isEmpty()) {
            String name =
                    stationRepository.findById(stationId).map(Station::name).orElse("");
            var batch = catalog.productBatch(
                    stationId,
                    SharePolicy.granting(inventoryIds),
                    new RemoteProductQuery(inventoryIds, days.first(), days.last()),
                    EquipmentAvailabilityService.linesOf(event.id(), date));
            for (var product : batch.products()) {
                LendingCatalogService.collectOffers(
                        stationRepository.requireUid(stationId), name, product, offers, sets);
            }
        }
        return new KindOffers(offers, sets, null);
    }

    /**
     * Sets own gear aside for one date of an appointment, all of it or nothing: one offer, or every part of a
     * set. Each part is a number of a kind or of an inventory, or chosen pieces of one inventory, and may name
     * the line of the appointment it answers, a substitute of another kind included. A number out of an
     * inventory of different things is set aside as that many of its free single pieces. The reservations of one
     * station are checked and written one after another, so two at once never take the same free pieces.
     *
     * @param event the appointment, the station's own
     * @param date  the date
     * @param parts what to set aside
     * @return the reservations as written
     * @throws RefusalResponse when there is nothing to set aside, a part names neither a number nor pieces,
     *                         names a line of another appointment or gear of another station, mixes
     *                         inventories, or asks for more than is free over the date
     */
    public List<Reservation> reserve(StationEvent event, LocalDate date, List<ReservationAsk> parts) {
        if (parts.isEmpty()) throw EquipmentRefusal.RESERVATION_EMPTY.raise();
        ZoneId zone = availability.zoneOf(event.stationId());
        var windows = new ArrayList<Window>();
        for (var part : parts) windows.add(windowOf(event, date, lineOf(event, part.needId()), zone));
        Predicate<EquipmentClaim> aside = EquipmentAvailabilityService.linesOf(event.id(), date);
        LocalDate eventDate = event.isRecurring() ? date : null;
        var written = Transactions.call(() -> {
            availability.lockReservations(event.stationId());
            var reservations = new ArrayList<Reservation>();
            for (int index = 0; index < parts.size(); index++) {
                var part = parts.get(index);
                var window = windows.get(index);
                InventoryBlock block = loans.createBlock(
                        event.stationId(),
                        targetOf(event.stationId(), part, window.from(), window.to(), aside),
                        window.first(),
                        window.last(),
                        event.name(),
                        event.id(),
                        eventDate,
                        part.needId());
                reservations.add(describe(new ReservedBlock(block, eventDate, part.needId())));
            }
            return reservations;
        });
        log.info("Reserved own gear in {} part(s) for appointment {} on {}", written.size(), event.id(), date);
        return written;
    }

    /**
     * The own gear set aside for one date of an appointment.
     *
     * @param event the appointment
     * @param date  the date
     * @return the reservations, oldest first
     */
    public List<Reservation> reservations(StationEvent event, LocalDate date) {
        return loans.blocksOfEvent(event.id(), date).stream()
                .map(this::describe)
                .toList();
    }

    /**
     * Gives back one reservation of an appointment.
     *
     * @param event         the appointment
     * @param reservationId the reservation
     * @throws RefusalResponse when it is not one of this appointment
     */
    public void release(StationEvent event, int reservationId) {
        if (!loans.releaseBlockOfEvent(reservationId, event.id())) {
            throw EquipmentRefusal.RESERVATION_NOT_HERE.raise();
        }
        log.info("Released reservation {} of appointment {}", reservationId, event.id());
    }

    /**
     * The line of the appointment a part answers.
     *
     * @return the line, or {@code null} where the part names none
     * @throws RefusalResponse when it names a line that is not one of the appointment's
     */
    private @Nullable EquipmentNeed lineOf(StationEvent event, @Nullable Integer needId) {
        if (needId == null) return null;
        return needRepository
                .findById(needId)
                .filter(need -> need.eventId() == event.id())
                .orElseThrow(EquipmentRefusal.EQUIPMENT_NEED_NOT_HERE::raise);
    }

    /**
     * The time a part sets gear aside for: the line's own window where it answers a line, the gear gone its
     * lead before the date and back its trail after, else the date itself. The block holds whole days, from
     * the first to the last day the window touches, so a reservation never stands in for its line on a day it
     * does not hold.
     */
    private static Window windowOf(StationEvent event, LocalDate date, @Nullable EquipmentNeed line, ZoneId zone) {
        Instant from = OccurrenceWindows.startOf(event, date, zone);
        Instant to = OccurrenceWindows.endOf(event, date, zone);
        if (line != null) {
            from = from.minus(line.lead());
            to = to.plus(line.trail());
        }
        LocalDate first = from.atZone(zone).toLocalDate();
        LocalDate last = to.atZone(zone).toLocalDate();
        return new Window(from, to, first, last.isBefore(first) ? first : last);
    }

    /**
     * The time one part is checked and held over.
     *
     * @param from  the first moment it is checked for
     * @param to    the last moment
     * @param first the first day the block holds
     * @param last  the last day the block holds
     */
    private record Window(Instant from, Instant to, LocalDate first, LocalDate last) {}

    /**
     * What one part sets aside, once it is known to be free: the number or the pieces asked for, or for a
     * number out of an inventory of different things, that many of its free single pieces. Gear of another
     * station is refused as not free, since none of it is free here.
     */
    private LoanService.BlockTarget targetOf(
            int stationId, ReservationAsk part, Instant from, Instant to, Predicate<EquipmentClaim> aside) {
        Integer quantity = part.quantity();
        List<Integer> itemIds = part.itemIds() == null ? List.of() : List.copyOf(part.itemIds());
        if ((quantity == null) == itemIds.isEmpty()) throw EquipmentRefusal.RESERVATION_EMPTY.raise();
        if (quantity == null) {
            for (int itemId : itemIds) {
                if (availability
                        .freePiecesBeside(stationId, LineTarget.item(itemId), from, to, aside)
                        .isEmpty()) {
                    throw EquipmentRefusal.RESERVATION_MORE_THAN_FREE.raise();
                }
            }
            return new LoanService.BlockTarget(part.inventoryId(), null, itemIds, null);
        }
        Integer inventoryId = part.inventoryId();
        Integer artId = part.artId();
        if (artId == null && inventoryId == null) throw EquipmentRefusal.RESERVATION_EMPTY.raise();
        LineTarget target = artId != null ? LineTarget.art(artId) : LineTarget.inventory(inventoryId);
        if (part.artId() == null && inventoryId != null && heldOneByOne(stationId, inventoryId)) {
            var singles = availability.freePiecesBeside(stationId, target, from, to, aside).stream()
                    .filter(this::withoutKind)
                    .limit(quantity)
                    .toList();
            if (singles.size() < quantity) throw EquipmentRefusal.RESERVATION_MORE_THAN_FREE.raise();
            return new LoanService.BlockTarget(inventoryId, null, singles, null);
        }
        int free;
        try {
            free = availability
                    .availabilityBeside(stationId, target, from, to, aside)
                    .free();
        } catch (IllegalArgumentException e) {
            throw EquipmentRefusal.RESERVATION_MORE_THAN_FREE.raise();
        }
        if (free < quantity) throw EquipmentRefusal.RESERVATION_MORE_THAN_FREE.raise();
        return new LoanService.BlockTarget(inventoryId, part.artId(), List.of(), quantity);
    }

    /** Whether an inventory of the station is a drawer of different things, whose single pieces go one by one. */
    private boolean heldOneByOne(int stationId, int inventoryId) {
        return inventoryRepository
                .findById(inventoryId)
                .filter(inventory -> inventory.stationId() == stationId)
                .map(inventory -> !inventory.homogeneous())
                .orElse(false);
    }

    private boolean withoutKind(int itemId) {
        return inventoryRepository
                .findItemById(itemId)
                .map(item -> item.artId() == null)
                .orElse(false);
    }

    private Reservation describe(ReservedBlock reserved) {
        InventoryBlock block = reserved.block();
        int inventoryId = Objects.requireNonNullElse(block.inventoryId(), 0);
        String inventoryName =
                inventoryRepository.findById(inventoryId).map(Inventory::name).orElse("");
        Integer artId = block.artId();
        String artName = artId == null
                ? null
                : artRepository.findById(artId).map(InventoryArt::name).orElse(null);
        Integer counted = block.quantity();
        int quantity = counted != null ? counted : block.itemIds().size();
        return new Reservation(
                block.id(),
                inventoryId,
                inventoryName,
                artId,
                artName,
                quantity,
                block.itemIds(),
                reserved.eventDate(),
                reserved.needId());
    }

    private DaySpan daysOf(StationEvent event, LocalDate date) {
        ZoneId zone = availability.zoneOf(event.stationId());
        LocalDate first =
                OccurrenceWindows.startOf(event, date, zone).atZone(zone).toLocalDate();
        LocalDate last = OccurrenceWindows.endOf(event, date, zone).atZone(zone).toLocalDate();
        return new DaySpan(first, last.isBefore(first) ? first : last);
    }

    private record DaySpan(LocalDate first, LocalDate last) {}

    /**
     * One part of what to set aside: a number of a kind or of an inventory, or chosen pieces of one inventory.
     *
     * @param inventoryId the inventory, or {@code null} where a kind or the pieces name it
     * @param artId       the kind, or {@code null}
     * @param quantity    how many of the kind or inventory, or {@code null} where pieces are chosen
     * @param itemIds     the chosen pieces, or {@code null} for none
     * @param needId      the line of the appointment it answers, or {@code null}
     */
    public record ReservationAsk(
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            @Nullable Integer quantity,
            @Nullable List<Integer> itemIds,
            @Nullable Integer needId) {}

    /**
     * Everything one pick sets aside: one offer, or every part of a set.
     *
     * @param parts what to set aside, or {@code null} for nothing
     */
    public record ReservationRequest(@Nullable List<ReservationAsk> parts) {}
}

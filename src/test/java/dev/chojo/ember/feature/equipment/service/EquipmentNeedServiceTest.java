/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.equipment.EquipmentTestSupport;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.inventory.entity.BorrowedPiece;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquipmentNeedServiceTest extends RepositoryTestBase {

    private static Station station;
    private static Station partner;
    private static Account account;
    private static StationMember member;
    private static Inventory drawer;
    private static Inventory foreign;
    private static InventoryArt blue;
    private static InventoryItem trailer;
    private static EventServices services;
    private static EquipmentNeedService needs;
    private static LendingRepository lendingRepo;

    @BeforeAll
    static void setup() {
        account = accountRepo.create("needsvc@test.example", "Need", "Service");
        station = stationRepo.create("NeedSvcStation");
        partner = stationRepo.create("NeedSvcPartner");
        member = stationMemberRepo.create(station.id(), account.id());
        lendingRepo = new LendingRepository();

        drawer = inventoryRepo.create(station.id(), "NeedSvcFunk", InventoryType.INTERNAL, false, false);
        blue = artRepo.create(drawer.id(), "NeedSvcBlau", "", 0);
        for (int i = 1; i <= 4; i++) {
            inventoryRepo.createItem(
                    drawer.id(),
                    "NSV-B%02d".formatted(i),
                    "Funk blau",
                    null,
                    blue.id(),
                    InventoryItemMetadata.empty(),
                    null,
                    null);
        }
        trailer = inventoryRepo.createItem(drawer.id(), "NSV-T01", "Anhaenger", null, InventoryItemMetadata.empty());
        foreign = inventoryRepo.create(partner.id(), "NeedSvcFremd", InventoryType.INTERNAL, false);

        services = newEventServices(new DomainEventBus(Set.of()));
        needs = services.equipmentNeeds();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(partner.id());
        accountRepo.delete(account.id());
    }

    @Test
    void aLineIsWrittenChangedReorderedAndTakenOff() {
        var event = EquipmentTestSupport.oneOff(
                eventRepo, station.id(), "NeedSvcCrud", EquipmentTestSupport.SATURDAY.plusDays(300));
        var counted = needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 3, 60, 120);
        assertEquals(3, counted.quantity());
        var named = needs.add(event.id(), station.id(), null, LineTarget.item(trailer.id()), 7, 0, 0);
        assertEquals(1, named.quantity(), "A named piece is one piece however many were asked for");

        assertTrue(needs.update(counted.id(), 5, 30, 30));
        assertEquals(5, needs.findById(counted.id()).orElseThrow().quantity());

        needs.reorder(event.id(), List.of(named.id(), counted.id()));
        assertEquals(
                List.of(named.id(), counted.id()),
                needs.findByEvent(event.id()).stream().map(l -> l.id()).toList());

        assertTrue(needs.delete(named.id()));
        assertEquals(1, needs.findByEvent(event.id()).size());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void whatCannotBeAskedForIsRefused() {
        var event = EquipmentTestSupport.oneOff(
                eventRepo, station.id(), "NeedSvcRefusals", EquipmentTestSupport.SATURDAY.plusDays(310));

        assertThrows(
                IllegalArgumentException.class,
                () -> needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 0, 0, 0));
        assertThrows(
                IllegalArgumentException.class,
                () -> needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 1, -1, 0));
        assertThrows(
                IllegalArgumentException.class,
                () -> needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 1, 0, 999_999));
        assertThrows(
                IllegalArgumentException.class,
                () -> needs.add(event.id(), station.id(), null, LineTarget.inventory(foreign.id()), 1, 0, 0));

        var line = needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 1, 0, 0);
        assertThrows(
                IllegalArgumentException.class,
                () -> needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> needs.update(line.id(), 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> needs.update(line.id(), 1, 0, -5));
        assertThrows(IllegalArgumentException.class, () -> needs.update(-1, 1, 0, 0));

        var named = needs.add(event.id(), station.id(), null, LineTarget.item(trailer.id()), 1, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> needs.update(named.id(), 2, 0, 0));
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void oneDateWritesALineOfItsOwn() {
        var dienst =
                EquipmentTestSupport.weekly(eventRepo, station.id(), "NeedSvcDienst", EquipmentTestSupport.SATURDAY);
        needs.add(dienst.id(), station.id(), null, LineTarget.art(blue.id()), 2, 0, 0);
        LocalDate special = EquipmentTestSupport.SATURDAY.plusWeeks(2);
        needs.add(dienst.id(), station.id(), special, LineTarget.item(trailer.id()), 1, 0, 0);

        assertEquals(
                1, needs.coverage(dienst.id(), EquipmentTestSupport.SATURDAY).size());
        assertEquals(2, needs.coverage(dienst.id(), special).size());
        equipmentNeedRepo.deleteByEvent(dienst.id());
    }

    @Test
    void aLineSaysWhatItStillMisses() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(320);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcDeckung", day);
        var line = needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 6, 0, 0);

        var coverage = needs.coverage(event.id(), day).getFirst();
        assertEquals("NeedSvcBlau", coverage.label());
        assertEquals(4, coverage.own());
        assertEquals(0, coverage.borrowed());
        assertEquals(0, coverage.outstanding());
        assertEquals(2, coverage.missing());
        assertFalse(coverage.covered());

        var request = lendingRepo.createRequest(
                station.uid(), partner.uid(), day, day, member.id(), event.id(), day, "NeedSvcDeckung");
        lendingRepo.addRequestItem(request.id(), foreign.id(), null, null, 2, line.id());
        var asked = needs.coverage(event.id(), day).getFirst();
        assertEquals(2, asked.outstanding());
        assertEquals(0, asked.missing());
        assertTrue(asked.covered());

        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    /**
     * Own gear reserved for the appointment counts towards the line beside what is free; gear reserved for
     * another appointment, or for another date of this one, is only taken out of what is free.
     */
    @Test
    void ownGearReservedForTheAppointmentCountsTowardsTheLine() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(330);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcReserviert", day);
        var other = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcAndere", day);
        needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 6, 0, 0);
        var mine = lendingRepo.createBlock(
                station.id(), drawer.id(), blue.id(), List.of(), 2, day, day, "Reserviert", event.id(), day);
        var forOther = lendingRepo.createBlock(
                station.id(), drawer.id(), blue.id(), List.of(), 1, day, day, "Reserviert", other.id(), null);
        var otherDate = lendingRepo.createBlock(
                station.id(),
                drawer.id(),
                blue.id(),
                List.of(),
                1,
                day,
                day,
                "Reserviert",
                event.id(),
                day.plusDays(7));

        var coverage = needs.coverage(event.id(), day).getFirst();

        assertEquals(2, coverage.reserved());
        assertEquals(0, coverage.own(), "four pieces, all of them reserved somewhere");
        assertEquals(4, coverage.missing());
        assertFalse(coverage.covered());

        for (var block : List.of(mine, forOther, otherDate)) lendingRepo.deleteBlock(block.id(), station.id());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void aLineFullyReservedIsCovered() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(340);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcGanz", day);
        needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 3, 0, 0);
        var block = lendingRepo.createBlock(
                station.id(), drawer.id(), blue.id(), List.of(), 3, day, day, "Reserviert", event.id(), null);

        var coverage = needs.coverage(event.id(), day).getFirst();

        assertEquals(3, coverage.reserved());
        assertEquals(1, coverage.own(), "the free piece is still free");
        assertTrue(coverage.covered());

        lendingRepo.deleteBlock(block.id(), station.id());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    /**
     * A line fully answered by its own reservation is no competition for another appointment that fits in
     * what is left, so neither reports an over-claim.
     */
    @Test
    void aReservationOfTheLineIsNoOverClaimBesideAnotherThatFits() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(345);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcEigenReserviert", day);
        var other = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcDaneben", day);
        needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 3, 0, 0);
        needs.add(other.id(), station.id(), null, LineTarget.art(blue.id()), 1, 0, 0);
        var block = lendingRepo.createBlock(
                station.id(), drawer.id(), blue.id(), List.of(), 3, day, day, "Reserviert", event.id(), day);

        var mine = needs.coverage(event.id(), day).getFirst();
        var theirs = needs.coverage(other.id(), day).getFirst();

        assertTrue(mine.covered());
        assertEquals(List.of(), mine.overClaim());
        assertEquals(1, mine.claimed(), "only the other appointment's line competes");
        assertEquals(List.of(), theirs.overClaim());
        assertTrue(theirs.covered());

        lendingRepo.deleteBlock(block.id(), station.id());
        equipmentNeedRepo.deleteByEvent(event.id());
        equipmentNeedRepo.deleteByEvent(other.id());
    }

    /**
     * Two lines of one appointment share its reservation: the line written first takes the pieces set
     * aside, and a later line asking for one of those very pieces finds them used up.
     */
    @Test
    void twoLinesOfOneAppointmentShareItsReservation() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(348);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcGeteilt", day);
        var bluePieces = inventoryRepo.findItems(drawer.id()).stream()
                .filter(item -> Integer.valueOf(blue.id()).equals(item.artId()))
                .map(item -> item.id())
                .sorted()
                .toList();
        var first = needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 3, 0, 0);
        var second = needs.add(event.id(), station.id(), null, LineTarget.item(bluePieces.getFirst()), 1, 0, 0);
        var block = lendingRepo.createBlock(
                station.id(),
                drawer.id(),
                null,
                bluePieces.subList(0, 3),
                null,
                day,
                day,
                "Reserviert",
                event.id(),
                day);

        var coverage = needs.coverage(event.id(), day);
        var firstLine = coverage.stream()
                .filter(line -> line.need().id() == first.id())
                .findFirst()
                .orElseThrow();
        var secondLine = coverage.stream()
                .filter(line -> line.need().id() == second.id())
                .findFirst()
                .orElseThrow();

        assertEquals(3, firstLine.reserved());
        assertTrue(firstLine.covered());
        assertEquals(0, secondLine.reserved(), "the piece is used up by the line written first");

        lendingRepo.deleteBlock(block.id(), station.id());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    /**
     * A delivered request and an open one answer different parts of the line, so neither cancels the
     * other out.
     */
    @Test
    void whatHasArrivedDoesNotHideWhatIsStillComing() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(360);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcUnterwegs", day);
        var line = needs.add(event.id(), station.id(), null, LineTarget.art(blue.id()), 14, 0, 0);

        var delivered = lendingRepo.createRequest(
                station.uid(), partner.uid(), day, day, member.id(), event.id(), day, "NeedSvcUnterwegs");
        var deliveredLine = lendingRepo.addRequestItem(delivered.id(), foreign.id(), null, null, 4, line.id());
        lendingRepo.updateRequestStatus(delivered.id(), LendingStatus.LENT);
        for (int copy = 1; copy <= 4; copy++) {
            inventoryRepo.createBorrowedItem(
                    drawer.id(),
                    new BorrowedPiece("NSV-L%02d".formatted(copy), "Geliehen " + copy, InventoryItemMetadata.empty()),
                    partner.uid(),
                    partner.id(),
                    deliveredLine.id());
        }

        var open = lendingRepo.createRequest(
                station.uid(), partner.uid(), day, day, member.id(), event.id(), day, "NeedSvcUnterwegs");
        lendingRepo.addRequestItem(open.id(), foreign.id(), null, null, 6, line.id());

        var coverage = needs.coverage(event.id(), day).getFirst();
        assertEquals(4, coverage.borrowed());
        assertEquals(6, coverage.outstanding());

        lendingRepo.updateRequestStatus(open.id(), LendingStatus.CLOSED);
        lendingRepo.updateRequestStatus(delivered.id(), LendingStatus.CLOSED);
        for (var borrowed : inventoryRepo.findBorrowedByLoanItem(deliveredLine.id())) {
            inventoryRepo.deleteItem(borrowed.id());
        }
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void anOverClaimIsNamedBesideTheLine() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(330);
        var mine = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcMeins", day);
        var other = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcAnderes", day);
        needs.add(mine.id(), station.id(), null, LineTarget.item(trailer.id()), 1, 0, 0);
        needs.add(other.id(), station.id(), null, LineTarget.item(trailer.id()), 1, 0, 0);

        var coverage = needs.coverage(mine.id(), day).getFirst();
        assertTrue(coverage.overClaim().stream().anyMatch(c -> "NeedSvcAnderes".equals(c.label())));
        assertEquals(1, coverage.missing());

        equipmentNeedRepo.deleteByEvent(mine.id());
        equipmentNeedRepo.deleteByEvent(other.id());
    }

    @Test
    void aPieceIsHandedOverAndComesBack() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(340);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcUebergabe", day);
        var line = needs.add(event.id(), station.id(), null, LineTarget.item(trailer.id()), 1, 60, 60);

        var handover = needs.handOver(line.id(), day, trailer.id(), member.id());
        assertEquals(trailer.id(), handover.itemId());
        assertTrue(handover.outstanding());
        assertEquals(1, needs.handovers(event.id(), day).size());

        assertTrue(needs.handBack(handover.id(), event.id()));
        assertFalse(needs.handBack(handover.id(), event.id()));
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void aHandoverOfSomebodyElsesGearIsRefused() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(350);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "NeedSvcFremdUebergabe", day);
        var line = needs.add(event.id(), station.id(), null, LineTarget.item(trailer.id()), 1, 0, 0);
        var strangerItem =
                inventoryRepo.createItem(foreign.id(), "NSV-F01", "Fremd", null, InventoryItemMetadata.empty());

        assertThrows(
                IllegalArgumentException.class, () -> needs.handOver(line.id(), day, strangerItem.id(), member.id()));
        assertThrows(IllegalArgumentException.class, () -> needs.handOver(-1, day, trailer.id(), member.id()));
        assertThrows(IllegalArgumentException.class, () -> needs.coverage(-1, day));
        equipmentNeedRepo.deleteByEvent(event.id());
    }
}

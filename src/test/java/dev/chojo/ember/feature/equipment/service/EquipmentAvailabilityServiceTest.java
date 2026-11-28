/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.equipment.EquipmentTestSupport;
import dev.chojo.ember.feature.equipment.entity.ClaimOrigin;
import dev.chojo.ember.feature.events.entity.CancellationCause;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.repository.LendingRepository;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquipmentAvailabilityServiceTest extends RepositoryTestBase {

    private static Station station;
    private static Station partner;
    private static Account account;
    private static StationMember member;
    private static Inventory drawer;
    private static InventoryArt blue;
    private static InventoryItem trailer;
    private static Inventory shed;
    private static EventServices services;
    private static EquipmentAvailabilityService availability;
    private static LendingRepository lendingRepo;

    @BeforeAll
    static void setup() {
        account = accountRepo.create("availsvc@test.example", "Avail", "Service");
        station = stationRepo.create("AvailSvcStation");
        partner = stationRepo.create("AvailSvcPartner");
        onTheTestClock(station, partner);
        member = stationMemberRepo.create(station.id(), account.id());
        lendingRepo = new LendingRepository();

        drawer = inventoryRepo.create(station.id(), "AvailSvcFunk", InventoryType.INTERNAL, false, false);
        blue = artRepo.create(drawer.id(), "AvailSvcBlau", "", 0);
        for (int i = 1; i <= 6; i++) {
            inventoryRepo.createItem(
                    drawer.id(),
                    "ASV-B%02d".formatted(i),
                    "Funk blau",
                    null,
                    blue.id(),
                    InventoryItemMetadata.empty(),
                    null,
                    null);
        }

        shed = inventoryRepo.create(station.id(), "AvailSvcAnhaenger", InventoryType.INTERNAL, false);
        trailer = inventoryRepo.createItem(shed.id(), "ASV-T01", "Anhaenger", null, InventoryItemMetadata.empty());

        services = newEventServices(new DomainEventBus(Set.of()));
        availability = services.equipmentAvailability();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(partner.id());
        accountRepo.delete(account.id());
    }

    private static Instant from(LocalDate date, int hour) {
        return EquipmentTestSupport.at(date, hour);
    }

    @Test
    void anEmptyDiaryLeavesEverythingFree() {
        var answer = availability.availability(
                station.id(),
                LineTarget.art(blue.id()),
                from(EquipmentTestSupport.SATURDAY.plusDays(200), 0),
                from(EquipmentTestSupport.SATURDAY.plusDays(201), 0));
        assertEquals(6, answer.stock());
        assertEquals(6, answer.free());
        assertFalse(answer.overClaimed());
        assertTrue(answer.claims().isEmpty());
    }

    @Test
    void twoAppointmentsClaimingTheSamePieceReportAnOverClaimRatherThanARefusal() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(70);
        var one = EquipmentTestSupport.oneOff(eventRepo, station.id(), "AvailSvcMarsch", day);
        var two = EquipmentTestSupport.oneOff(eventRepo, station.id(), "AvailSvcZeltlager", day);
        equipmentNeedRepo.create(one.id(), null, trailer.id(), null, null, 1, 0, 0);
        equipmentNeedRepo.create(two.id(), null, trailer.id(), null, null, 1, 0, 0);

        var answer = availability.availability(
                station.id(), LineTarget.item(trailer.id()), from(day, 0), from(day.plusDays(1), 0));
        assertEquals(1, answer.stock());
        assertEquals(2, answer.claimed());
        assertEquals(-1, answer.free());
        assertTrue(answer.overClaimed());
        assertTrue(answer.claims().stream().anyMatch(c -> "AvailSvcMarsch".equals(c.label())));
        assertTrue(answer.claims().stream().anyMatch(c -> "AvailSvcZeltlager".equals(c.label())));

        equipmentNeedRepo.deleteByEvent(one.id());
        equipmentNeedRepo.deleteByEvent(two.id());
    }

    @Test
    void aClaimEndingMondayMorningDoesNotCollideWithOneStartingMondayAfternoon() {
        LocalDate sunday = EquipmentTestSupport.SATURDAY.plusDays(84);
        LocalDate monday = sunday.plusDays(1);
        var weekend = EquipmentTestSupport.oneOff(eventRepo, station.id(), "AvailSvcWochenende", sunday);
        equipmentNeedRepo.create(weekend.id(), null, trailer.id(), null, null, 1, 0, 16 * 60);

        var mondayMorning = availability.availability(
                station.id(), LineTarget.item(trailer.id()), from(monday, 6), from(monday, 8));
        assertEquals(1, mondayMorning.claimed());

        var mondayAfternoon = availability.availability(
                station.id(), LineTarget.item(trailer.id()), from(monday, 14), from(monday, 16));
        assertEquals(0, mondayAfternoon.claimed());
        assertEquals(1, mondayAfternoon.free());

        equipmentNeedRepo.deleteByEvent(weekend.id());
    }

    @Test
    void aWeeklySeriesClaimsEveryDateItProduces() {
        var dienst =
                EquipmentTestSupport.weekly(eventRepo, station.id(), "AvailSvcDienst", EquipmentTestSupport.SATURDAY);
        equipmentNeedRepo.create(dienst.id(), null, null, blue.id(), null, 4, 60, 60);

        for (int week = 0; week < 3; week++) {
            LocalDate date = EquipmentTestSupport.SATURDAY.plusWeeks(week);
            var answer =
                    availability.availability(station.id(), LineTarget.art(blue.id()), from(date, 19), from(date, 21));
            assertEquals(4, answer.claimed(), "week " + week);
            assertEquals(2, answer.free());
        }

        var wednesday = EquipmentTestSupport.SATURDAY.plusDays(4);
        assertEquals(
                0,
                availability
                        .availability(station.id(), LineTarget.art(blue.id()), from(wednesday, 19), from(wednesday, 21))
                        .claimed());

        equipmentNeedRepo.deleteByEvent(dienst.id());
    }

    @Test
    void oneDateOverridesItsOwnLineWithoutTouchingTheSeries() {
        var dienst = EquipmentTestSupport.weekly(
                eventRepo, station.id(), "AvailSvcUeberschreiben", EquipmentTestSupport.SATURDAY);
        equipmentNeedRepo.create(dienst.id(), null, null, blue.id(), null, 2, 0, 0);
        LocalDate special = EquipmentTestSupport.SATURDAY.plusWeeks(1);
        equipmentNeedRepo.create(dienst.id(), special, null, blue.id(), null, 5, 0, 0);

        assertEquals(
                2,
                availability
                        .availability(
                                station.id(),
                                LineTarget.art(blue.id()),
                                from(EquipmentTestSupport.SATURDAY, 19),
                                from(EquipmentTestSupport.SATURDAY, 21))
                        .claimed());
        assertEquals(
                5,
                availability
                        .availability(station.id(), LineTarget.art(blue.id()), from(special, 19), from(special, 21))
                        .claimed());

        equipmentNeedRepo.deleteByEvent(dienst.id());
    }

    @Test
    void aCancelledAppointmentClaimsNothing() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(98);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "AvailSvcAbgesagt", day);
        equipmentNeedRepo.create(event.id(), null, trailer.id(), null, null, 1, 0, 0);
        assertEquals(
                1,
                availability
                        .availability(
                                station.id(), LineTarget.item(trailer.id()), from(day, 0), from(day.plusDays(1), 0))
                        .claimed());

        eventDateCancellationRepo.cancel(event.id(), day, CancellationCause.MANUAL, "Wetter", null);
        assertEquals(
                0,
                availability
                        .availability(
                                station.id(), LineTarget.item(trailer.id()), from(day, 0), from(day.plusDays(1), 0))
                        .claimed());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void aLoanAndABlockClaimTheSameStockTheNeedsDo() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(112);
        var request = lendingRepo.createRequest(
                partner.uid(), station.uid(), day, day, member.id(), null, null, "Nachbarwache");
        lendingRepo.addRequestItem(request.id(), drawer.id(), null, blue.id(), 2, null);
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.APPROVED);

        var withLoan = availability.availability(station.id(), LineTarget.art(blue.id()), from(day, 10), from(day, 12));
        assertEquals(2, withLoan.claimed());
        assertTrue(withLoan.claims().stream().anyMatch(c -> c.origin() == ClaimOrigin.LOAN));

        var block = lendingRepo.createBlock(station.id(), drawer.id(), null, day, day, "Inspektion");
        var withBlock =
                availability.availability(station.id(), LineTarget.art(blue.id()), from(day, 10), from(day, 12));
        assertTrue(withBlock.claims().stream().anyMatch(c -> c.origin() == ClaimOrigin.BLOCK));
        assertTrue(withBlock.overClaimed());

        lendingRepo.deleteBlock(block.id(), station.id());
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
    }

    @Test
    void aPieceSetAsideByNameLeavesTheFreeList() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(126);
        var pieces = equipmentAvailabilityRepo.piecesOf(station.id(), LineTarget.art(blue.id()));
        var request = lendingRepo.createRequest(
                partner.uid(), station.uid(), day, day, member.id(), null, null, "Nachbarwache");
        var line = lendingRepo.addRequestItem(request.id(), drawer.id(), null, blue.id(), 1, null);
        lendingRepo.assignItem(line.id(), pieces.getFirst());
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.LENT);

        var free = availability.freePieces(station.id(), LineTarget.art(blue.id()), from(day, 10), from(day, 12));
        assertFalse(free.contains(pieces.getFirst()));
        assertEquals(pieces.size() - 1, free.size());
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
    }

    /** A block on the inventory or on the whole station leaves no free piece in it, not only no free count. */
    @Test
    void aBlockOnTheInventoryOrTheStationLeavesNoFreePiece() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(133);
        var target = LineTarget.art(blue.id());
        assertFalse(availability
                .freePieces(station.id(), target, from(day, 10), from(day, 12))
                .isEmpty());

        var drawerBlock = lendingRepo.createBlock(station.id(), drawer.id(), null, day, day, "Inspektion");
        assertEquals(List.of(), availability.freePieces(station.id(), target, from(day, 10), from(day, 12)));
        lendingRepo.deleteBlock(drawerBlock.id(), station.id());

        var stationBlock = lendingRepo.createBlock(station.id(), null, null, day, day, "Wache geschlossen");
        assertEquals(List.of(), availability.freePieces(station.id(), target, from(day, 10), from(day, 12)));
        lendingRepo.deleteBlock(stationBlock.id(), station.id());
    }

    /**
     * Gear handed over is out until it is back: a loan past its last day still claims its piece today,
     * and an agreed loan claims nothing before its first day.
     */
    @Test
    void lentGearIsOutUntilItIsBackAndAgreedGearOnlyOnItsDays() {
        var pieces = equipmentAvailabilityRepo.piecesOf(station.id(), LineTarget.art(blue.id()));
        LocalDate today = LocalDate.now();
        var overdue = lendingRepo.createRequest(
                partner.uid(), station.uid(), today.minusDays(5), today.minusDays(2), member.id(), null, null, "");
        lendingRepo.assignItem(
                lendingRepo
                        .addRequestItem(overdue.id(), drawer.id(), null, blue.id(), 1, null)
                        .id(),
                pieces.get(0));
        lendingRepo.updateRequestStatus(overdue.id(), LendingStatus.LENT);
        var later = lendingRepo.createRequest(
                partner.uid(), station.uid(), today.plusDays(20), today.plusDays(22), member.id(), null, null, "");
        lendingRepo.assignItem(
                lendingRepo
                        .addRequestItem(later.id(), drawer.id(), null, blue.id(), 1, null)
                        .id(),
                pieces.get(1));
        lendingRepo.updateRequestStatus(later.id(), LendingStatus.APPROVED);

        var custodyBefore =
                inventoryRepo.findItemById(pieces.get(0)).orElseThrow().custody();
        inventoryRepo.updateCustody(pieces.get(0), ItemCustody.WITH_PARTNER, station.id(), null, null, partner.id());

        var target = LineTarget.art(blue.id());
        var free = availability.freePieces(station.id(), target, from(today, 10), from(today, 12));
        assertFalse(free.contains(pieces.get(0)), "the overdue piece is still out");
        assertTrue(free.contains(pieces.get(1)), "the piece agreed for later is on the shelf today");
        assertEquals(
                pieces.size() - 1,
                availability
                        .availability(station.id(), target, from(today, 10), from(today, 12), null)
                        .free(),
                "the piece out is taken once, by its loan, not again by the stock");
        LocalDate nextWeek = today.plusDays(7);
        assertTrue(
                availability
                        .freePieces(station.id(), target, from(nextWeek, 10), from(nextWeek, 12))
                        .contains(pieces.get(0)),
                "gear out today counts again once its loan no longer holds it");

        inventoryRepo.updateCustody(
                pieces.get(0),
                custodyBefore,
                custodyBefore == ItemCustody.WITH_OWNER ? null : station.id(),
                null,
                null,
                null);
        lendingRepo.updateRequestStatus(overdue.id(), LendingStatus.CLOSED);
        lendingRepo.updateRequestStatus(later.id(), LendingStatus.CLOSED);
    }

    @Test
    void aHandedOverPieceReplacesTheLooseClaimItCameFrom() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(140);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "AvailSvcUebergabe", day);
        var need = equipmentNeedRepo.create(event.id(), null, null, blue.id(), null, 2, 0, 0);
        var pieces = equipmentAvailabilityRepo.piecesOf(station.id(), LineTarget.art(blue.id()));
        equipmentNeedRepo.recordHandover(need.id(), day, pieces.getFirst(), from(day, 9), from(day, 17), member.id());

        var answer = availability.availability(station.id(), LineTarget.art(blue.id()), from(day, 10), from(day, 12));
        assertEquals(2, answer.claimed());
        assertTrue(answer.claims().stream().anyMatch(c -> c.firm() && c.quantity() == 1));
        assertTrue(answer.claims().stream().anyMatch(c -> !c.firm() && c.quantity() == 1));
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void aLineAskingWhatIsLeftDoesNotCountItself() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(154);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "AvailSvcSelbst", day);
        var need = equipmentNeedRepo.create(event.id(), null, null, blue.id(), null, 3, 0, 0);

        assertEquals(
                3,
                availability
                        .availability(station.id(), LineTarget.art(blue.id()), from(day, 10), from(day, 12))
                        .claimed());
        assertEquals(
                0,
                availability
                        .availability(station.id(), LineTarget.art(blue.id()), from(day, 10), from(day, 12), need.id())
                        .claimed());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void anAppointmentInABreakProducesNoOccurrence() {
        var dienst =
                EquipmentTestSupport.weekly(eventRepo, station.id(), "AvailSvcFerien", EquipmentTestSupport.SATURDAY);
        equipmentNeedRepo.create(dienst.id(), null, trailer.id(), null, null, 1, 0, 0);
        LocalDate date = EquipmentTestSupport.SATURDAY.plusWeeks(4);
        var pause = eventBreakRepo.create(station.id(), "AvailSvcSommerferien", date.minusDays(1), date.plusDays(1));

        assertEquals(
                0,
                availability
                        .availability(station.id(), LineTarget.item(trailer.id()), from(date, 19), from(date, 21))
                        .claimed());

        eventBreakRepo.delete(pause.id());
        equipmentNeedRepo.deleteByEvent(dienst.id());
    }

    @Test
    void askingAboutSomethingThatIsGoneIsRefused() {
        assertThrows(
                IllegalArgumentException.class,
                () -> availability.availability(
                        station.id(),
                        LineTarget.art(-1),
                        from(EquipmentTestSupport.SATURDAY, 10),
                        from(EquipmentTestSupport.SATURDAY, 12)));
        assertTrue(availability.resolve(LineTarget.art(-1)).isEmpty());
    }

    /**
     * A block's day runs midnight to midnight on the clock of the station whose gear it is: at a station
     * fourteen hours ahead of UTC, the early hours of the blocked day are blocked, and the evening before
     * is not, though in UTC both lie on the day before.
     */
    @Test
    void aBlockedDayRunsOnTheStationsClock() {
        var east = stationRepo.create("AvailSvcEast");
        ZoneId zone = ZoneId.of("Pacific/Kiritimati");
        stationRepo.updateTimezone(east.id(), zone.getId());
        try {
            var tents = inventoryRepo.create(east.id(), "AvailSvcZelte", InventoryType.INTERNAL, false);
            LocalDate day = LocalDate.of(2031, 3, 10);
            lendingRepo.createBlock(east.id(), tents.id(), null, day, day, "Prüfung");
            var target = LineTarget.inventory(tents.id());

            Instant early = day.atTime(1, 0).atZone(zone).toInstant();
            Instant evening = day.minusDays(1).atTime(22, 0).atZone(zone).toInstant();
            assertTrue(availability.blocked(east.id(), target, early, early.plusSeconds(3600)));
            assertFalse(availability.blocked(east.id(), target, evening, evening.plusSeconds(3600)));

            LocalDate loanDay = day.plusDays(7);
            var request = lendingRepo.createRequest(
                    partner.uid(), east.uid(), loanDay, loanDay, member.id(), null, null, "Zeltlager");
            lendingRepo.addRequestItem(request.id(), tents.id(), null, null, 1, null);
            lendingRepo.updateRequestStatus(request.id(), LendingStatus.APPROVED);
            Instant loanEarly = loanDay.atTime(1, 0).atZone(zone).toInstant();
            Instant loanEvening =
                    loanDay.minusDays(1).atTime(22, 0).atZone(zone).toInstant();
            assertEquals(
                    1,
                    availability
                            .availability(east.id(), target, loanEarly, loanEarly.plusSeconds(3600))
                            .claimed(),
                    "the loan's day starts at midnight on the station's clock");
            assertEquals(
                    0,
                    availability
                            .availability(east.id(), target, loanEvening, loanEvening.plusSeconds(3600))
                            .claimed());
        } finally {
            lendingRepo.findRequestsByStation(east.uid()).forEach(found -> lendingRepo.deleteRequest(found.uid()));
            stationRepo.delete(east.id());
        }
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.repository.LendingRepository;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LendingRepositoryTest extends RepositoryTestBase {

    private static LendingRepository lendingRepo;

    private static Station stationA;
    private static Station stationB;
    private static Account account;
    private static StationMember memberA;
    private static StationMember memberB;

    private static int requestId;
    private static int requestItemId;
    private static int blockId;
    private static int inventoryIdA;
    private static int itemIdA;

    @BeforeAll
    static void setup() {
        lendingRepo = new LendingRepository();

        stationA = stationRepo.create("LendRepoTestStationA");
        stationB = stationRepo.create("LendRepoTestStationB");
        onTheTestClock(stationA, stationB);

        account = accountRepo.create("lendrepo@test.com", "Lend", "Tester");
        memberA = stationMemberRepo.create(stationA.id(), account.id());
        memberB = stationMemberRepo.create(stationB.id(), account.id());

        var inv = inventoryRepo.create(stationA.id(), "LendRepoInventory", InventoryType.INTERNAL, false);
        inventoryIdA = inv.id();
        var item = inventoryRepo.createItem(inventoryIdA, "LEND-001", "Lend Item", null, null);
        itemIdA = item.id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(stationA.id());
        stationRepo.delete(stationB.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void createRequest() {
        var dateFrom = LocalDate.now();
        var dateTo = LocalDate.now().plusDays(7);
        var request = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), dateFrom, dateTo, memberB.id(), null, null, "");
        assertNotNull(request);
        assertTrue(request.id() > 0);
        assertEquals(stationB.uid(), request.requestingStationUid());
        assertEquals(stationA.uid(), request.owningStationUid());
        assertEquals(LendingStatus.REQUESTED, request.status());
        assertEquals(dateFrom, request.requestedDateFrom());
        assertEquals(dateTo, request.requestedDateTo());
        requestId = request.id();
    }

    @Test
    @Order(2)
    void findRequestById() {
        var found = lendingRepo.findRequestById(requestId);
        assertTrue(found.isPresent());
        assertEquals(requestId, found.get().id());
        assertEquals(LendingStatus.REQUESTED, found.get().status());
    }

    @Test
    @Order(3)
    void findRequestsByStation() {
        var fromB = lendingRepo.findRequestsByStation(stationB.uid());
        assertTrue(fromB.stream().anyMatch(r -> r.id() == requestId));

        var fromA = lendingRepo.findRequestsByStation(stationA.uid());
        assertTrue(fromA.stream().anyMatch(r -> r.id() == requestId));
    }

    @Test
    @Order(10)
    void addRequestItem() {
        var item = lendingRepo.addRequestItem(requestId, inventoryIdA, itemIdA, null, 1, null);
        assertNotNull(item);
        assertTrue(item.id() > 0);
        assertEquals(requestId, item.requestId());
        assertEquals(inventoryIdA, item.inventoryId());
        assertEquals(itemIdA, item.itemId());
        assertEquals(1, item.quantity());
        assertTrue(lendingRepo.findAssignedItems(item.id()).isEmpty());
        requestItemId = item.id();
    }

    @Test
    @Order(11)
    void findItemsByRequest() {
        var items = lendingRepo.findItemsByRequest(requestId);
        assertFalse(items.isEmpty());
        assertTrue(items.stream().anyMatch(i -> i.id() == requestItemId));
    }

    @Test
    @Order(12)
    void assignItem() {
        assertTrue(lendingRepo.assignItem(requestItemId, itemIdA));
        assertEquals(List.of(itemIdA), lendingRepo.findAssignedItems(requestItemId));
    }

    @Test
    @Order(20)
    void updateRequestStatus() {
        assertTrue(lendingRepo.updateRequestStatus(requestId, LendingStatus.APPROVED));
        var approved = lendingRepo.findRequestById(requestId).orElseThrow();
        assertEquals(LendingStatus.APPROVED, approved.status());

        assertTrue(lendingRepo.updateRequestStatus(requestId, LendingStatus.LENT));
        var lent = lendingRepo.findRequestById(requestId).orElseThrow();
        assertEquals(LendingStatus.LENT, lent.status());

        assertTrue(lendingRepo.updateRequestStatus(requestId, LendingStatus.RETURNED));
        var returned = lendingRepo.findRequestById(requestId).orElseThrow();
        assertEquals(LendingStatus.RETURNED, returned.status());

        assertTrue(lendingRepo.updateRequestStatus(requestId, LendingStatus.CLOSED));
        var closed = lendingRepo.findRequestById(requestId).orElseThrow();
        assertEquals(LendingStatus.CLOSED, closed.status());
    }

    @Test
    @Order(30)
    void createMessage() {
        var msg = lendingRepo.createMessage(requestId, stationA.uid(), memberA.id(), "Hello from A", false);
        assertNotNull(msg);
        assertTrue(msg.id() > 0);
        assertEquals(requestId, msg.requestId());
        assertEquals(stationA.uid(), msg.senderStationUid());
        assertEquals(memberA.id(), msg.senderMemberId());
        assertEquals("Hello from A", msg.message());
        assertFalse(msg.isSystem());
    }

    @Test
    @Order(31)
    void createSystemMessage() {
        var msg = lendingRepo.createMessage(requestId, stationB.uid(), null, "System event", true);
        assertNotNull(msg);
        assertTrue(msg.isSystem());
        assertNull(msg.senderMemberId());
    }

    @Test
    @Order(32)
    void findMessagesByRequest() {
        var messages = lendingRepo.findMessagesByRequest(requestId);
        assertTrue(messages.size() >= 2);
    }

    @Test
    @Order(33)
    void findLocalMessages() {
        lendingRepo.createMessage(requestId, stationA.uid(), memberA.id(), "Another from A", false);

        var localA = lendingRepo.findLocalMessages(requestId, stationA.uid());
        assertTrue(localA.size() >= 2);
        assertTrue(localA.stream().allMatch(m -> stationA.uid().equals(m.senderStationUid())));

        var localB = lendingRepo.findLocalMessages(requestId, stationB.uid());
        assertFalse(localB.isEmpty());
        assertTrue(localB.stream().allMatch(m -> stationB.uid().equals(m.senderStationUid())));
    }

    @Test
    @Order(40)
    void createBlock() {
        var from = LocalDate.now();
        var to = LocalDate.now().plusDays(14);
        var block =
                lendingRepo.createBlock(stationA.id(), null, null, List.of(), null, from, to, "Station maintenance");
        assertNotNull(block);
        assertTrue(block.id() > 0);
        assertEquals(stationA.id(), block.stationId());
        assertNull(block.inventoryId());
        assertTrue(block.itemIds().isEmpty());
        assertNull(block.artId());
        assertNull(block.quantity());
        assertEquals("Station maintenance", block.reason());
        blockId = block.id();
    }

    @Test
    @Order(41)
    void findBlocksByStation() {
        var blocks = lendingRepo.findBlocksByStation(stationA.id());
        assertFalse(blocks.isEmpty());
        assertTrue(blocks.stream().anyMatch(b -> b.id() == blockId));
    }

    @Test
    @Order(45)
    void deleteBlock() {
        var block = lendingRepo.createBlock(
                stationA.id(),
                null,
                null,
                List.of(),
                null,
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                "Temp block");
        assertTrue(lendingRepo.deleteBlock(block.id(), stationA.id()));
        assertFalse(lendingRepo.findBlocksByStation(stationA.id()).stream().anyMatch(b -> b.id() == block.id()));
    }

    /**
     * The station is part of the delete, so a block another station owns survives an attempt to
     * remove it: a deleted block would silently reopen that station's inventory to lending.
     */
    @Test
    @Order(46)
    void deleteBlockOfAnotherStationDoesNothing() {
        var block = lendingRepo.createBlock(
                stationA.id(),
                null,
                null,
                List.of(),
                null,
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                "Foreign block");

        assertFalse(lendingRepo.deleteBlock(block.id(), stationB.id()));
        assertTrue(lendingRepo.findBlocksByStation(stationA.id()).stream().anyMatch(b -> b.id() == block.id()));

        assertTrue(lendingRepo.deleteBlock(block.id(), stationA.id()));
    }

    @Test
    @Order(50)
    void findLentOutByInventory() {
        var dateFrom = LocalDate.now();
        var dateTo = LocalDate.now().plusDays(7);
        var request = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), dateFrom, dateTo, memberB.id(), null, null, "");
        lendingRepo.addRequestItem(request.id(), inventoryIdA, itemIdA, null, 1, null);
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.APPROVED);
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.LENT);

        var lentOut = lendingRepo.findLentOutByInventory(inventoryIdA, stationA.uid());
        assertFalse(lentOut.isEmpty());
        assertTrue(lentOut.stream().anyMatch(l -> l.requestId() == request.id()));
    }

    @Test
    @Order(51)
    void countActionableRequests() {
        int count = lendingRepo.countActionableRequests(stationA.uid());
        assertTrue(count >= 0);
    }

    /**
     * A copy of a request from a station on another instance: found by the identity both copies
     * carry, its lines named in the lending station's words, and gone again when it could not be
     * delivered.
     */
    @Test
    @Order(60)
    void aRequestCopyIsFoundByItsSharedIdentity() {
        UUID uid = UUID.randomUUID();
        UUID elsewhere = UUID.randomUUID();
        var copy = lendingRepo.createRequest(
                uid, stationA.uid(), elsewhere, LocalDate.now(), LocalDate.now(), null, null, null, "Übung");
        assertEquals(uid, copy.uid());
        assertNull(copy.createdBy());
        assertEquals(copy.id(), lendingRepo.findRequestByUid(uid).orElseThrow().id());
        assertTrue(lendingRepo.findRequestByUid(UUID.randomUUID()).isEmpty());

        lendingRepo.addRequestItem(copy.id(), null, null, null, 2, null);
        lendingRepo.addRequestItem(copy.id(), null, null, null, 1, null);
        lendingRepo.labelItems(copy.id(), List.of("Funkgeräte", "Zelt", "ignored"));
        assertEquals(
                List.of("Funkgeräte", "Zelt"),
                lendingRepo.findItemsByRequest(copy.id()).stream()
                        .map(LendingRequestItem::label)
                        .toList());

        assertTrue(lendingRepo.deleteRequest(uid));
        assertFalse(lendingRepo.deleteRequest(uid));
        assertTrue(lendingRepo.findRequestByUid(uid).isEmpty());
    }

    /** A line is labelled with what it names when it is asked for. */
    @Test
    @Order(61)
    void aLineIsLabelledWhenItIsAskedFor() {
        var request = lendingRepo.createRequest(
                UUID.randomUUID(),
                stationB.uid(),
                stationA.uid(),
                LocalDate.now(),
                LocalDate.now(),
                null,
                null,
                null,
                "");

        assertEquals(
                "Lend Item",
                lendingRepo
                        .addRequestItem(request.id(), inventoryIdA, itemIdA, null, 1, null)
                        .label());
        assertEquals(
                "LendRepoInventory",
                lendingRepo
                        .addRequestItem(request.id(), inventoryIdA, null, null, 1, null)
                        .label());
        assertEquals(
                "",
                lendingRepo
                        .addRequestItem(request.id(), null, null, null, 1, null)
                        .label());

        lendingRepo.deleteRequest(request.uid());
    }

    /**
     * A copy that arrived with a moved station joins the copy its partner keeps: lines by position,
     * the pieces and messages over, the empty fields filled, extra lines moved, the arrived copy gone.
     */
    @Test
    @Order(62)
    void anArrivedCopyJoinsTheCopyThePartnerKeeps() {
        var kept = lendingRepo.createRequest(
                UUID.randomUUID(),
                stationB.uid(),
                stationA.uid(),
                LocalDate.now(),
                LocalDate.now(),
                memberB.id(),
                null,
                null,
                "");
        int keptLine =
                lendingRepo.addRequestItem(kept.id(), null, null, null, 1, null).id();
        lendingRepo.labelItems(kept.id(), List.of("Lend Item"));
        var arrived = lendingRepo.createRequest(
                UUID.randomUUID(),
                stationB.uid(),
                stationA.uid(),
                LocalDate.now(),
                LocalDate.now(),
                null,
                null,
                null,
                "Übung");
        int arrivedLine = lendingRepo
                .addRequestItem(arrived.id(), inventoryIdA, itemIdA, null, 1, null)
                .id();
        int extraLine = lendingRepo
                .addRequestItem(arrived.id(), inventoryIdA, null, null, 2, null)
                .id();
        lendingRepo.assignItem(arrivedLine, itemIdA);
        lendingRepo.createMessage(arrived.id(), stationA.uid(), null, "Liegt bereit", false);
        lendingRepo.updateRequestStatus(arrived.id(), LendingStatus.LENT);

        lendingRepo.joinLine(arrivedLine, keptLine);
        lendingRepo.moveLine(extraLine, kept.id());
        lendingRepo.joinRequest(arrived.id(), kept.id());
        lendingRepo.nameStationsHere(kept.id());

        var lines = lendingRepo.findItemsByRequest(kept.id());
        assertEquals(
                List.of(keptLine, extraLine),
                lines.stream().map(LendingRequestItem::id).toList());
        assertEquals(itemIdA, lines.getFirst().itemId());
        assertEquals("Lend Item", lines.getFirst().label());
        assertEquals(List.of(itemIdA), lendingRepo.findAssignedItems(keptLine));
        var joined = lendingRepo.findRequestById(kept.id()).orElseThrow();
        assertEquals(memberB.id(), joined.createdBy());
        assertEquals("Übung", joined.occasion());
        assertEquals(LendingStatus.LENT, joined.status(), "the state changed later wins");
        assertEquals(1, lendingRepo.findMessagesByRequest(kept.id()).size());
        assertTrue(lendingRepo.findRequestById(arrived.id()).isEmpty());

        lendingRepo.deleteRequest(kept.uid());
    }

    /**
     * A line keeps what it asked for in the lending station's ids: the referenced ids where the gear
     * is here, the ids given apart where it is not.
     */
    @Test
    void aLineKeepsWhatItAskedForInTheLendersIds() {
        var request = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), LocalDate.now(), LocalDate.now(), memberB.id(), null, null, "");
        lendingRepo.addRequestItem(request.id(), inventoryIdA, itemIdA, null, 1, null);
        lendingRepo.addRequestItem(
                request.id(), null, null, null, 2, null, new LendingRepository.OfferedIds(77, 5, null));

        var lines = lendingRepo.findOfferedLines(request.id());

        assertEquals(
                new LendingRepository.OfferedLine(
                        inventoryIdA, null, itemIdA, 1, lines.get(0).label()),
                lines.get(0));
        assertEquals(new LendingRepository.OfferedLine(77, 5, null, 2, ""), lines.get(1));
        lendingRepo.deleteRequest(request.uid());
    }

    /** A lent request past its last day is found for its reminder until it was reminded. */
    @Test
    void anOverdueLoanIsFoundUntilReminded() {
        var request = lendingRepo.createRequest(
                stationB.uid(),
                stationA.uid(),
                LocalDate.now().minusDays(9),
                LocalDate.now().minusDays(2),
                memberB.id(),
                null,
                null,
                "");
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.LENT);

        assertTrue(lendingRepo.findOverdueUnreminded().stream().anyMatch(found -> found.id() == request.id()));
        lendingRepo.markReminded(request.id());
        assertTrue(lendingRepo.findOverdueUnreminded().stream().noneMatch(found -> found.id() == request.id()));
        lendingRepo.deleteRequest(request.uid());
    }

    /** Neither agreed gear, nor gear due today, is overdue; a one-day loan is overdue the day after. */
    @Test
    void onlyLentGearPastItsLastDayIsOverdue() {
        var agreed = lendingRepo.createRequest(
                stationB.uid(),
                stationA.uid(),
                LocalDate.now().minusDays(5),
                LocalDate.now().minusDays(2),
                memberB.id(),
                null,
                null,
                "");
        lendingRepo.updateRequestStatus(agreed.id(), LendingStatus.APPROVED);
        var dueToday = lendingRepo.createRequest(
                stationB.uid(),
                stationA.uid(),
                LocalDate.now().minusDays(5),
                LocalDate.now(),
                memberB.id(),
                null,
                null,
                "");
        lendingRepo.updateRequestStatus(dueToday.id(), LendingStatus.LENT);
        var oneDay = lendingRepo.createRequest(
                stationB.uid(),
                stationA.uid(),
                LocalDate.now().minusDays(1),
                LocalDate.now().minusDays(1),
                memberB.id(),
                null,
                null,
                "");
        lendingRepo.updateRequestStatus(oneDay.id(), LendingStatus.LENT);

        var found =
                lendingRepo.findOverdueUnreminded().stream().map(r -> r.id()).toList();

        assertFalse(found.contains(agreed.id()));
        assertFalse(found.contains(dueToday.id()));
        assertTrue(found.contains(oneDay.id()));
        for (var request : List.of(agreed, dueToday, oneDay)) lendingRepo.deleteRequest(request.uid());
    }

    /** A status is written only from a status the step is allowed from, so a step that lost a race changes nothing. */
    @Test
    void aStatusMovesOnlyFromAnAllowedOne() {
        var request = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), LocalDate.now(), LocalDate.now(), memberB.id(), null, null, "");

        assertFalse(lendingRepo.moveStatus(request.id(), LendingStatus.LENT), "nothing is handed over unagreed");
        assertTrue(lendingRepo.moveStatus(request.id(), LendingStatus.APPROVED));
        assertFalse(lendingRepo.moveStatus(request.id(), LendingStatus.APPROVED), "a second agreement moves nothing");
        assertEquals(
                LendingStatus.APPROVED,
                lendingRepo.findRequestById(request.id()).orElseThrow().status());
        assertTrue(lendingRepo.moveStatus(
                request.id(), Set.of(LendingStatus.REQUESTED, LendingStatus.APPROVED), LendingStatus.LENT));
        lendingRepo.deleteRequest(request.uid());
    }

    /** The day at a station follows its time zone; one the database does not know, or none, counts as UTC. */
    @Test
    void aStationsDayFollowsItsTimeZone() {
        assertEquals(LocalDate.now(ZoneId.of("Pacific/Kiritimati")), stationDay("Pacific/Kiritimati"));
        assertEquals(LocalDate.now(ZoneOffset.UTC), stationDay("Mars/Olympus_Mons"));
        assertEquals(LocalDate.now(ZoneOffset.UTC), stationDay(null));
    }

    private static LocalDate stationDay(@Nullable String timeZone) {
        return query("SELECT station_day(:time_zone) AS day;")
                .single(call().bind("time_zone", timeZone))
                .map(row -> row.getObject("day", LocalDate.class))
                .first()
                .orElseThrow();
    }

    /**
     * What is overdue and what a loan holds today follow the day at the station the gear belongs to: the
     * same dates are past at a station far east and not yet at one far west.
     */
    @Test
    void overdueAndHoldsFollowTheOwningStationsDay() {
        var east = stationRepo.create("LendRepoEast");
        var west = stationRepo.create("LendRepoWest");
        stationRepo.updateTimezone(east.id(), "Pacific/Kiritimati");
        stationRepo.updateTimezone(west.id(), "Pacific/Pago_Pago");
        LocalDate eastToday = LocalDate.now(ZoneId.of("Pacific/Kiritimati"));
        try {
            var eastLoan = lentBy(east, eastToday.minusDays(1));
            var westLoan = lentBy(west, eastToday.minusDays(1));
            var overdue = lendingRepo.findOverdueUnreminded().stream()
                    .map(r -> r.id())
                    .toList();
            assertTrue(overdue.contains(eastLoan), "past the last day at the station far east");
            assertFalse(overdue.contains(westLoan), "not yet at the station far west");

            int eastPiece = agreedPieceOf(east, eastToday);
            int westPiece = agreedPieceOf(west, eastToday);
            assertTrue(inventoryRepo.isSetAsideForALoan(eastPiece), "the agreed day has come in the east");
            assertFalse(inventoryRepo.isSetAsideForALoan(westPiece), "and not yet in the west");
        } finally {
            for (var owner : List.of(east, west)) {
                lendingRepo
                        .findRequestsByStation(owner.uid())
                        .forEach(request -> lendingRepo.deleteRequest(request.uid()));
                stationRepo.delete(owner.id());
            }
        }
    }

    private static int lentBy(Station owner, LocalDate lastDay) {
        var request = lendingRepo.createRequest(
                stationB.uid(), owner.uid(), lastDay.minusDays(2), lastDay, memberB.id(), null, null, "");
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.LENT);
        return request.id();
    }

    private static int agreedPieceOf(Station owner, LocalDate day) {
        var inventory = inventoryRepo.create(owner.id(), "LendRepoZone " + owner.id(), InventoryType.INTERNAL, false);
        var piece = inventoryRepo.createItem(inventory.id(), "Z-" + owner.id(), "Zone", null, null);
        var request = lendingRepo.createRequest(stationB.uid(), owner.uid(), day, day, memberB.id(), null, null, "");
        var line = lendingRepo.addRequestItem(request.id(), inventory.id(), null, null, 1, null);
        lendingRepo.assignItem(line.id(), piece.id());
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.APPROVED);
        return piece.id();
    }

    /**
     * The requests a calendar window touches are the station's own, not declined, on the window's days,
     * and gear handed over that is past its last day reaches to today; their lines come at once.
     */
    @Test
    void theRequestsTouchingAWindowAreReadWithTheirLines() {
        LocalDate today = LocalDate.now();
        var inside = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), today.plusDays(10), today.plusDays(12), memberB.id(), null, null, "");
        var outside = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), today.plusDays(30), today.plusDays(31), memberB.id(), null, null, "");
        var declined = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), today.plusDays(10), today.plusDays(11), memberB.id(), null, null, "");
        lendingRepo.updateRequestStatus(declined.id(), LendingStatus.DECLINED);
        var borrowed = lendingRepo.createRequest(
                stationA.uid(), stationB.uid(), today.plusDays(10), today.plusDays(11), memberA.id(), null, null, "");
        var overdue = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), today.minusDays(20), today.minusDays(15), memberB.id(), null, null, "");
        lendingRepo.updateRequestStatus(overdue.id(), LendingStatus.LENT);
        var returned = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), today.minusDays(20), today.minusDays(15), memberB.id(), null, null, "");
        lendingRepo.updateRequestStatus(returned.id(), LendingStatus.RETURNED);
        var line = lendingRepo.addRequestItem(inside.id(), null, null, null, 2, null);
        try {
            var touching = lendingRepo.findRequestsTouching(stationA.uid(), today, today.plusDays(14)).stream()
                    .map(LendingRequest::id)
                    .toList();
            assertTrue(touching.containsAll(List.of(inside.id(), overdue.id())));
            assertFalse(touching.contains(outside.id()), "after the window");
            assertFalse(touching.contains(declined.id()), "declined");
            assertFalse(touching.contains(borrowed.id()), "the other station's gear");
            assertFalse(touching.contains(returned.id()), "back before the window");

            var lines = lendingRepo.findItemsByRequests(List.of(inside.id(), overdue.id()));
            assertEquals(
                    List.of(line.id()),
                    lines.get(inside.id()).stream().map(LendingRequestItem::id).toList());
            assertFalse(lines.containsKey(overdue.id()));
        } finally {
            for (var request : List.of(inside, outside, declined, borrowed, overdue, returned)) {
                lendingRepo.deleteRequest(request.uid());
            }
        }
    }

    /** The pieces a request holds come line by line with their names and identifiers. */
    @Test
    void theHeldPiecesOfARequestComeWithTheirNames() {
        var inventory = inventoryRepo.create(stationA.id(), "LendRepoHeld", InventoryType.INTERNAL, false);
        var second = inventoryRepo.createItem(inventory.id(), "Held B", "Funk", null, null);
        var first = inventoryRepo.createItem(inventory.id(), "Held A", "Funk", null, null);
        var request = lendingRepo.createRequest(
                stationB.uid(), stationA.uid(), LocalDate.now(), LocalDate.now(), memberB.id(), null, null, "");
        try {
            var line = lendingRepo.addRequestItem(request.id(), inventory.id(), null, null, 2, null);
            lendingRepo.assignItem(line.id(), second.id());
            lendingRepo.assignItem(line.id(), first.id());

            var held = lendingRepo.findHeldPieces(request.id());

            assertEquals(
                    List.of(second.id(), first.id()).stream().sorted().toList(),
                    held.stream().map(LendingRepository.HeldPiece::itemId).toList());
            assertEquals(
                    "Held B",
                    held.stream()
                            .filter(piece -> piece.itemId() == second.id())
                            .findFirst()
                            .orElseThrow()
                            .internalId());
        } finally {
            lendingRepo.deleteRequest(request.uid());
        }
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.entity.LentOutItem;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.lending.repository.LoanDocumentRepository;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Which requests a station reads and acts on, and how a request, its lines and its messages are
 * named for the screens.
 */
class LendingRequestViewServiceTest {
    private static final int STATION = 3;
    private static final UUID HERE = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID PARTNER = UUID.fromString("00000000-0000-0000-0000-000000000099");
    private static final UUID STRANGER = UUID.fromString("00000000-0000-0000-0000-000000000098");

    private LoanService lending;
    private LendingRepository lendingRepository;
    private StationRepository stations;
    private InventoryRepository inventories;
    private StationMemberRepository members;
    private AccountRepository accounts;
    private EventCrudService events;
    private LendingRequestViewService service;

    private static LendingRequest request(
            int id, UUID asking, UUID owning, LendingStatus status, @Nullable LocalDate to) {
        return new LendingRequest(
                id,
                asking,
                owning,
                status,
                LocalDate.of(2020, 1, 1),
                to == null ? LocalDate.of(2020, 1, 1) : to,
                11,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "");
    }

    private LoanDepositRepository deposits;

    @BeforeEach
    void setup() {
        lending = mock(LoanService.class);
        lendingRepository = mock(LendingRepository.class);
        stations = mock(StationRepository.class);
        inventories = mock(InventoryRepository.class);
        members = mock(StationMemberRepository.class);
        accounts = mock(AccountRepository.class);
        events = mock(EventCrudService.class);
        deposits = mock(LoanDepositRepository.class);
        service = new LendingRequestViewService(
                lending,
                lendingRepository,
                stations,
                inventories,
                members,
                accounts,
                events,
                new LoanDocumentRepository(),
                deposits);
        when(stations.resolveUid(STATION)).thenReturn(HERE);
        when(stations.requireUid(STATION)).thenReturn(HERE);
        when(lending.stationName(any(), anyInt())).thenAnswer(call -> "Station " + call.getArgument(0));
    }

    @Test
    void aManagerReadsEveryRequestAndAnAskerOnlyTheirOwn() {
        var asked = request(1, HERE, PARTNER, LendingStatus.REQUESTED, null);
        var lent = request(2, PARTNER, HERE, LendingStatus.REQUESTED, null);
        when(lending.findRequestsByStation(STATION)).thenReturn(List.of(asked, lent));

        assertEquals(2, service.requestsFor(STATION, true).size());
        var own = service.requestsFor(STATION, false);
        assertEquals(1, own.size());
        assertSame(asked, own.getFirst().request());
    }

    @Test
    void eitherPartyReadsARequestAndNobodyElse() {
        when(lending.findRequest(1)).thenReturn(Optional.of(request(1, HERE, PARTNER, LendingStatus.LENT, null)));
        when(lending.findRequest(2)).thenReturn(Optional.of(request(2, PARTNER, HERE, LendingStatus.LENT, null)));
        when(lending.findRequest(3)).thenReturn(Optional.of(request(3, PARTNER, STRANGER, LendingStatus.LENT, null)));

        assertEquals(1, service.requireParty(1, STATION, false).id());
        assertEquals(2, service.requireParty(2, STATION, false).id());
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                refusal(() -> service.requireParty(3, STATION, true)));
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                refusal(() -> service.requireParty(4, STATION, true)));
    }

    /**
     * A loan to a member of the station is reached on the station's routes by its lending managers only;
     * any other member is refused as though there were none, and so is another station's manager.
     */
    @Test
    void aLoanToAMemberIsALendingManagersOnly() {
        var memberLoan = new LendingRequest(
                5,
                null,
                HERE,
                LendingStatus.REQUESTED,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 2),
                11,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                BorrowerKind.MEMBER,
                12,
                null,
                "Mia",
                null);
        var elsewhere = new LendingRequest(
                6,
                null,
                STRANGER,
                LendingStatus.REQUESTED,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 2),
                11,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                BorrowerKind.MEMBER,
                13,
                null,
                "Max",
                null);
        when(lending.findRequest(5)).thenReturn(Optional.of(memberLoan));
        when(lending.findRequest(6)).thenReturn(Optional.of(elsewhere));

        assertEquals(5, service.requireParty(5, STATION, true).id());
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                refusal(() -> service.requireParty(5, STATION, false)));
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                refusal(() -> service.requireBorrower(5, STATION)));
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                refusal(() -> service.requireParty(6, STATION, true)));
    }

    /**
     * A loan to a guest carries the guest's contact on its detail, so it is reached by the station's lending
     * managers only, like a loan to a member.
     */
    @Test
    void aLoanToAGuestIsALendingManagersOnly() {
        var guestLoan = new LendingRequest(
                8,
                null,
                HERE,
                LendingStatus.REQUESTED,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 2),
                null,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                BorrowerKind.GUEST,
                null,
                21,
                "Erika",
                null);
        when(lending.findRequest(8)).thenReturn(Optional.of(guestLoan));

        assertEquals(8, service.requireParty(8, STATION, true).id());
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                refusal(() -> service.requireParty(8, STATION, false)));
    }

    @Test
    void aMemberWhoIsNoManagerNeverListsALoanToAMember() {
        var memberLoan = new LendingRequest(
                7,
                null,
                HERE,
                LendingStatus.REQUESTED,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 2),
                11,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                BorrowerKind.MEMBER,
                12,
                null,
                "Mia",
                null);
        when(lending.findRequestsByStation(STATION)).thenReturn(List.of(memberLoan));

        assertEquals(1, service.requestsFor(STATION, true).size());
        assertEquals(0, service.requestsFor(STATION, false).size());
    }

    /** Only the borrowing side withdraws as a borrower; the lending side's decline is a manager's. */
    @Test
    void onlyTheBorrowingSideWithdraws() {
        when(lending.findRequest(1)).thenReturn(Optional.of(request(1, HERE, PARTNER, LendingStatus.APPROVED, null)));
        when(lending.findRequest(2)).thenReturn(Optional.of(request(2, PARTNER, HERE, LendingStatus.APPROVED, null)));
        when(lending.findRequest(3))
                .thenReturn(Optional.of(request(3, PARTNER, STRANGER, LendingStatus.APPROVED, null)));

        assertEquals(1, service.requireBorrower(1, STATION).id());
        assertEquals(GeneralRefusal.ROUTE_PERMISSION_MISSING, refusal(() -> service.requireBorrower(2, STATION)));
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                refusal(() -> service.requireBorrower(3, STATION)));
    }

    @Test
    void onlyTheOwnerActsOnARequest() {
        when(lending.findRequest(1)).thenReturn(Optional.of(request(1, HERE, PARTNER, LendingStatus.LENT, null)));
        when(lending.findRequest(2)).thenReturn(Optional.of(request(2, PARTNER, HERE, LendingStatus.LENT, null)));

        assertEquals(2, service.requireOwner(2, STATION).id());
        assertEquals(FederationRefusal.LENDING_NOT_THE_OWNING_STATION, refusal(() -> service.requireOwner(1, STATION)));
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                refusal(() -> service.requireOwner(4, STATION)));
    }

    @Test
    void aStationRecognisesItself() {
        assertTrue(service.isOwnStation(STATION, HERE));
        assertFalse(service.isOwnStation(STATION, PARTNER));
    }

    @Test
    void theOccasionIsTheNameOfTheStationsOwnAppointment() {
        var own = mock(StationEvent.class);
        when(own.stationId()).thenReturn(STATION);
        when(own.name()).thenReturn("Zeltlager");
        var foreign = mock(StationEvent.class);
        when(foreign.stationId()).thenReturn(8);
        when(events.findById(4)).thenReturn(Optional.of(own));
        when(events.findById(5)).thenReturn(Optional.of(foreign));

        assertEquals("Zeltlager", service.occasionOf(STATION, 4));
        assertEquals("", service.occasionOf(STATION, 5));
        assertEquals("", service.occasionOf(STATION, null));
    }

    @Test
    void aRequestIsDescribedWithItsPartiesAndWhetherItIsOverdue() {
        when(lending.buildItemSummaries(any())).thenAnswer(call -> {
            List<LendingRequest> asked = call.getArgument(0);
            return asked.stream().collect(Collectors.toMap(LendingRequest::id, request -> "2 Zelte"));
        });
        var past = LocalDate.of(2020, 1, 3);

        var overdue = service.describe(request(1, PARTNER, HERE, LendingStatus.LENT, past), STATION, true);
        assertTrue(overdue.overdue());
        assertTrue(overdue.isOwner());
        assertEquals("Station " + PARTNER, overdue.requestingStationName());
        assertEquals("2 Zelte", overdue.itemSummary());

        assertFalse(service.describe(request(2, PARTNER, HERE, LendingStatus.APPROVED, past), STATION, true)
                .overdue());
        assertFalse(service.describe(request(3, HERE, PARTNER, LendingStatus.RETURNED, past), STATION, true)
                .overdue());
        assertTrue(service.describe(request(4, HERE, PARTNER, LendingStatus.LENT, null), STATION, true)
                .overdue());
        assertFalse(
                service.describe(request(5, HERE, PARTNER, LendingStatus.LENT, LocalDate.of(2999, 1, 1)), STATION, true)
                        .overdue());
    }

    /** A member's loan out past its last day reads as overdue on the lending overview, under the member's name. */
    @Test
    void aMembersLoanPastItsLastDayIsOverdue() {
        var memberLoan = new LendingRequest(
                7,
                null,
                HERE,
                LendingStatus.LENT,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 2),
                11,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                BorrowerKind.MEMBER,
                12,
                null,
                "Mia",
                null);

        when(lending.borrowerName(memberLoan, STATION)).thenReturn("Mia");

        var described = service.describe(memberLoan, STATION, true);

        assertTrue(described.overdue());
        assertEquals("Mia", described.requestingStationName());
    }

    /**
     * The deposit of a loan to a member, with why part of it was kept, is for the lending station's lending managers
     * only: a member of the station who does not manage lending reads the loan without it.
     */
    @Test
    void theDepositOfALoanIsForTheLendingManagersOnly() {
        var memberLoan = new LendingRequest(
                8,
                null,
                HERE,
                LendingStatus.RETURNED,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 2),
                11,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                BorrowerKind.MEMBER,
                12,
                null,
                "Mia",
                null);
        var deposit = new LoanDeposit(8, 5000, Instant.EPOCH, 3500, 1500, "Riss");
        when(deposits.findAll(List.of(8))).thenReturn(Map.of(8, deposit));
        when(lending.borrowerName(memberLoan, STATION)).thenReturn("Mia");

        assertEquals(deposit, service.describe(memberLoan, STATION, true).deposit());
        assertNull(service.describe(memberLoan, STATION, false).deposit());
    }

    /** A list of requests reads the line summaries once and each station's name once, however many requests. */
    @Test
    void aListReadsWhatItsRequestsShareOnce() {
        var past = LocalDate.of(2020, 1, 3);
        var requests = List.of(
                request(1, PARTNER, HERE, LendingStatus.LENT, past),
                request(2, PARTNER, HERE, LendingStatus.APPROVED, past),
                request(3, PARTNER, HERE, LendingStatus.REQUESTED, past));
        when(lending.findRequestsByStation(STATION)).thenReturn(requests);
        when(lending.buildItemSummaries(requests)).thenReturn(Map.of(1, "1x Funk", 2, "2x Funk", 3, "3x Funk"));

        var described = service.requestsFor(STATION, true);

        assertEquals(
                List.of("1x Funk", "2x Funk", "3x Funk"),
                described.stream()
                        .map(LendingRequestViewService.LendingRequestResponse::itemSummary)
                        .toList());
        verify(lending, times(1)).buildItemSummaries(any());
        verify(lending, times(1)).stationName(eq(PARTNER), anyInt());
        verify(lending, times(1)).stationName(eq(HERE), anyInt());
    }

    /**
     * A line goes by what the lending station called it where that station is on another instance, or
     * where the inventory it names is not the lending station's.
     */
    @Test
    void aLineGoesByItsLabelWhereItsInventoryIsNotTheLendersHere() {
        var line = new LendingRequestItem(1, 5, 2, null, null, 1, null, "Zelte (Nord)");
        var elsewhere = request(5, HERE, PARTNER, LendingStatus.APPROVED, LocalDate.of(2030, 1, 1));
        var here = request(6, PARTNER, HERE, LendingStatus.APPROVED, LocalDate.of(2030, 1, 1));
        var foreign = new Inventory(2, 99, "Fremd", InventoryType.INTERNAL, false, true, false, null, null, null, "");
        var namer = new LoanService.LineNamer(Map.of(HERE, STATION), Map.of(2, foreign), Map.of(), Map.of(), Set.of());

        assertEquals("Zelte (Nord)", namer.nameOf(elsewhere, line), "the lender is on another instance");
        assertEquals("Zelte (Nord)", namer.nameOf(here, line), "the inventory is another station's");
        assertEquals("?", namer.nameOf(here, new LendingRequestItem(2, 6, 2, null, null, 1, null, null)));
        assertNull(namer.contextOf(elsewhere, line), "no context from another instance");
        assertNull(namer.contextOf(here, line), "no context from another station's inventory");
    }

    /**
     * A line goes by what it lends, the kind or the piece, with the inventory it is found in as context, and by the
     * name it was made with where its kind is gone; a line counting copies of the inventory as a whole goes by the
     * inventory and has no context.
     */
    @Test
    void theLinesGoByWhatTheyLendWithTheirInventoryAsContext() {
        var whole = new LendingRequestItem(1, 5, 2, null, null, 1, null, null);
        var benches = new LendingRequestItem(2, 5, 2, null, 7, 6, null, "alt");
        var piece = new LendingRequestItem(3, 5, 2, 9, null, 1, null, "alt");
        var request = request(5, PARTNER, HERE, LendingStatus.APPROVED, LocalDate.of(2030, 1, 1));
        var goneKind = new LendingRequestItem(4, 5, 2, null, null, 2, null, "Festzeltgarnitur");
        when(lending.findRequestItems(5)).thenReturn(List.of(whole, benches, piece, goneKind));
        when(lending.lineNamer(any(), any()))
                .thenReturn(new LoanService.LineNamer(
                        Map.of(HERE, STATION),
                        Map.of(
                                2,
                                new Inventory(
                                        2,
                                        STATION,
                                        "Bierzeltgarnituren",
                                        InventoryType.INTERNAL,
                                        false,
                                        false,
                                        false,
                                        null,
                                        null,
                                        null,
                                        "")),
                        Map.of(7, "Bierbank"),
                        Map.of(9, "Biertisch BT-01"),
                        Set.of(4)));

        var items = service.describeItems(request);

        assertEquals(
                List.of("Bierzeltgarnituren", "Bierbank", "Biertisch BT-01", "Festzeltgarnitur"),
                items.stream().map(LendingRequestViewService.EnrichedItem::name).toList());
        assertEquals(
                Arrays.asList(null, "Bierzeltgarnituren", "Bierzeltgarnituren", "Bierzeltgarnituren"),
                items.stream()
                        .map(LendingRequestViewService.EnrichedItem::inventoryName)
                        .toList());
    }

    @Test
    void theAssignablePiecesAreListedPerLineWithTheNamedOnePreselected() {
        var tents = mock(Inventory.class);
        when(tents.name()).thenReturn("Zelte");
        when(inventories.findById(2)).thenReturn(Optional.of(tents));
        when(inventories.findSizes(2)).thenReturn(List.of(new InventorySize(30, 2, "groß", 0, null)));
        var sized = mock(InventoryItem.class);
        when(sized.id()).thenReturn(9);
        when(sized.sizeId()).thenReturn(30);
        var plain = mock(InventoryItem.class);
        when(plain.id()).thenReturn(10);
        when(plain.sizeId()).thenReturn(null);
        when(lending.findAssignableItems(
                        eq(STATION), argThat(line -> Integer.valueOf(2).equals(line.inventoryId()))))
                .thenReturn(List.of(sized, plain));
        when(lending.findRequestItems(5))
                .thenReturn(List.of(
                        new LendingRequestItem(1, 5, 2, 9, null, 1, null, null),
                        new LendingRequestItem(2, 5, null, null, 4, 1, null, null),
                        new LendingRequestItem(3, 5, 6, null, null, 1, null, null)));

        var available = service.availableItems(5, STATION);

        assertEquals(2, available.size());
        assertEquals("groß", available.get(0).sizeName());
        assertTrue(available.get(0).preselected());
        assertNull(available.get(1).sizeName());
        assertFalse(available.get(1).preselected());
        assertEquals("Zelte", available.get(1).inventoryName());
    }

    @Test
    void aMessageWrittenHereNamesItsWriter() {
        var station = mock(Station.class);
        when(stations.findHereByUid(HERE)).thenReturn(Optional.of(station));
        when(members.findById(21))
                .thenReturn(Optional.of(new StationMember(
                        21, STATION, null, null, false, null, "Mara", StationUserType.MEMBER, LocalDate.EPOCH)));
        when(members.findById(22))
                .thenReturn(Optional.of(new StationMember(
                        22, STATION, null, 1, false, null, " ", StationUserType.MEMBER, LocalDate.EPOCH)));
        when(accounts.findById(1)).thenReturn(Optional.of(TestSessions.account()));
        when(members.findById(23))
                .thenReturn(Optional.of(new StationMember(
                        23, STATION, null, null, false, null, null, StationUserType.MEMBER, LocalDate.EPOCH)));

        assertEquals("Mara", service.describe(message(21, HERE, false), STATION).senderName());
        assertEquals(
                NameParts.of(TestSessions.account()).called(),
                service.describe(message(22, HERE, false), STATION).senderName());
        assertNull(service.describe(message(23, HERE, false), STATION).senderName());
        assertNull(service.describe(message(24, HERE, false), STATION).senderName());
        assertEquals(
                "Station " + HERE,
                service.describe(message(21, HERE, false), STATION).senderStationName());
    }

    @Test
    void aMessageFromElsewhereOrFromTheSystemNamesNoWriter() {
        assertNull(service.describe(message(21, PARTNER, false), STATION).senderName());
        when(stations.findHereByUid(HERE)).thenReturn(Optional.of(mock(Station.class)));
        assertNull(service.describe(message(21, HERE, true), STATION).senderName());
        assertNull(service.describe(message(null, HERE, false), STATION).senderName());
    }

    @Test
    void whatIsLentOutIsAskedForTheStationsOwnGear() {
        var out = new LentOutItem(1, 5, 9, 1, 9, "LENT", null, null, "Wache Süd", null);
        when(lendingRepository.findLentOutByInventory(2, HERE)).thenReturn(List.of(out));

        assertEquals(List.of(out), service.lentOut(2, STATION));
    }

    /** A loan to a member is listed under what the member is called now, not under the name stored with it. */
    @Test
    void whatIsLentToAMemberNamesTheMemberAsTheyAreCalledNow() {
        var stored = new LentOutItem(1, 5, 9, 1, 9, "LENT", null, null, "", 12);
        var gone = new LentOutItem(2, 6, 9, 1, 8, "LENT", null, null, "Alter Name", 13);
        when(lendingRepository.findLentOutByInventory(2, HERE)).thenReturn(List.of(stored, gone));
        when(lending.memberName(12)).thenReturn("Mia Muster");

        assertEquals(
                List.of("Mia Muster", "Alter Name"),
                service.lentOut(2, STATION).stream()
                        .map(LentOutItem::requestingStationName)
                        .toList());
    }

    private static LendingMessage message(Integer memberId, UUID station, boolean system) {
        return new LendingMessage(1, 5, station, memberId, "Hallo", system, Instant.EPOCH);
    }

    private static Refusal refusal(Runnable call) {
        return assertThrows(RefusalResponse.class, call::run).refusal();
    }
}

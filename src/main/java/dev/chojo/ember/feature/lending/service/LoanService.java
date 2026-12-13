/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.LendingMessageSent;
import dev.chojo.ember.event.events.LendingStatusChanged;
import dev.chojo.ember.feature.cluster.entity.Cluster;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.equipment.entity.ClaimSnapshot;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.entity.BlockPiece;
import dev.chojo.ember.feature.federation.entity.BlockScope;
import dev.chojo.ember.feature.federation.entity.InventoryBlock;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingPiece;
import dev.chojo.ember.feature.inventory.entity.BorrowedPiece;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryMatch;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.BorrowedGearService;
import dev.chojo.ember.feature.inventory.service.InventorySearchService;
import dev.chojo.ember.feature.inventory.service.ItemCustodyService;
import dev.chojo.ember.feature.inventory.service.LineTargetService;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.LoanMessage;
import dev.chojo.ember.feature.lending.entity.ReservedBlock;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * The loans of a station, whoever borrows: the status chain, the lines and the pieces set aside on
 * them, blocks, messages and how lines are named. Everything a loan does at the lending station is
 * done here; what has to travel to a borrowing station on another instance goes through the
 * {@link LoanRelay}.
 */
@Singleton
public class LoanService {
    private static final Logger log = LoggerFactory.getLogger(LoanService.class);

    private final LendingRepository repository;
    private final StationRepository stationRepository;
    private final InventoryRepository inventoryRepository;
    private final ClusterRepository clusterRepository;
    private final ItemCustodyService custodyService;
    private final BorrowedGearService borrowedGearService;
    private final InventoryShareService shareService;
    private final InventoryArtRepository artRepository;
    private final LineTargetService lineTargets;
    private final EquipmentAvailabilityService availability;
    private final DomainEventBus eventBus;
    private final InventorySearchService searchService;
    private final StationMemberRepository memberRepository;
    private final MemberNameResolver names;
    private final LendingDeposits deposits;
    private final Provider<LoanRelay> relay;

    @Inject
    public LoanService(
            LendingRepository repository,
            StationRepository stationRepository,
            InventoryRepository inventoryRepository,
            ClusterRepository clusterRepository,
            ItemCustodyService custodyService,
            BorrowedGearService borrowedGearService,
            InventoryShareService shareService,
            InventoryArtRepository artRepository,
            LineTargetService lineTargets,
            EquipmentAvailabilityService availability,
            DomainEventBus eventBus,
            InventorySearchService searchService,
            StationMemberRepository memberRepository,
            MemberNameResolver names,
            Provider<LoanRelay> relay,
            LendingDeposits deposits) {
        this.repository = repository;
        this.stationRepository = stationRepository;
        this.inventoryRepository = inventoryRepository;
        this.clusterRepository = clusterRepository;
        this.custodyService = custodyService;
        this.borrowedGearService = borrowedGearService;
        this.shareService = shareService;
        this.artRepository = artRepository;
        this.lineTargets = lineTargets;
        this.availability = availability;
        this.eventBus = eventBus;
        this.searchService = searchService;
        this.memberRepository = memberRepository;
        this.names = names;
        this.deposits = deposits;
        this.relay = relay;
    }

    /**
     * What a line is called: the kind of thing it asks for, the piece it names or the inventory it
     * draws from, and where none of them is on this instance, what the lending station called it.
     *
     * @param item the line
     * @return its name, {@code "?"} where nothing names it
     */
    public String lineLabel(LendingRequestItem item) {
        Integer artId = item.artId();
        if (artId != null) {
            var art = artRepository.findById(artId).map(InventoryArt::name);
            if (art.isPresent()) return art.get();
        }
        Integer itemId = item.itemId();
        if (itemId != null) {
            var piece = inventoryRepository.findItemById(itemId).map(InventoryItem::name);
            if (piece.isPresent()) return piece.get();
        }
        Integer inventoryId = item.inventoryId();
        if (inventoryId != null) {
            var inventory = inventoryRepository.findById(inventoryId).map(Inventory::name);
            if (inventory.isPresent()) return inventory.get();
        }
        return item.label() == null || item.label().isBlank() ? "?" : item.label();
    }

    public Optional<LendingRequest> findRequest(int id) {
        return repository.findRequestById(id);
    }

    public List<LendingRequest> findRequestsByStation(int stationId) {
        return repository.findRequestsByStation(stationRepository.requireUid(stationId));
    }

    public LendingRequestItem addRequestItem(
            int requestId,
            @Nullable Integer inventoryId,
            @Nullable Integer itemId,
            @Nullable Integer artId,
            int quantity,
            @Nullable Integer needId) {
        LendingRequestItem added = repository.addRequestItem(requestId, inventoryId, itemId, artId, quantity, needId);
        log.info("Lending request {} now asks for {} piece(s) more", requestId, quantity);
        return added;
    }

    /**
     * Opens a loan of the station's gear to one of its members or to a guest.
     *
     * <p>Such a loan stays on this instance: no partner is asked and nothing travels. It starts as
     * requested, with the borrower's name and the price of each line copied onto it and its deposit fixed
     * ({@link LendingDeposits}), so a later rename or change of the terms leaves it alone. Where the station
     * itself makes the loan it is approved at once, which sets pieces aside as every approval does.
     * Opening and approving are one transaction: a loan whose approval fails is not kept, so a caller may
     * simply try again.
     *
     * @param stationId     the station that lends
     * @param borrower      the member or guest who borrows
     * @param dateFrom      the first day
     * @param dateTo        the last day
     * @param occasion      what the loan is for, or an empty text
     * @param createdBy     the member who made the loan, or {@code null}
     * @param lines         what is lent, each with its price
     * @param estimateCents the non-binding price of the whole loan, or {@code null}
     * @param approved      whether the station makes the loan itself and approves it at once
     * @return the loan as it stands after opening
     * @throws RefusalResponse when the last day comes before the first, there is no line, a line asks for
     *                         no piece, a line names gear that is not the station's, or the member is not
     *                         one of the station's
     */
    public LendingRequest openBorrowerLoan(
            int stationId,
            LoanBorrower borrower,
            LocalDate dateFrom,
            LocalDate dateTo,
            String occasion,
            @Nullable Integer createdBy,
            List<LoanLine> lines,
            @Nullable Integer estimateCents,
            boolean approved) {
        if (dateTo.isBefore(dateFrom)) throw FederationRefusal.LENDING_WINDOW_BACKWARDS.raise();
        if (lines.isEmpty()) throw FederationRefusal.LENDING_LOAN_WITHOUT_LINES.raise();
        if (borrower instanceof LoanBorrower.Member member && !isMemberOf(member.memberId(), stationId)) {
            throw FederationRefusal.LENDING_BORROWER_NOT_A_MEMBER_HERE.raise();
        }
        for (var line : lines) {
            if (line.quantity() < 1) throw FederationRefusal.LENDING_LINE_QUANTITY_TOO_SMALL.raise();
            var target = lineOf(line).target();
            if (target == null || !ownsTarget(stationId, target)) {
                throw FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR.raise();
            }
        }
        UUID owningUid = stationRepository.requireUid(stationId);
        var opened = Transactions.call(() -> {
            var loan = repository.createBorrowerLoan(
                    owningUid, borrower, dateFrom, dateTo, createdBy, occasion, estimateCents);
            for (var line : lines) {
                repository.addRequestItem(
                        loan.id(),
                        line.inventoryId(),
                        line.itemId(),
                        line.artId(),
                        line.quantity(),
                        null,
                        new LendingRepository.OfferedIds(line.inventoryId(), line.artId(), line.itemId()),
                        line.price());
            }
            deposits.fix(loan.id(), stationId, borrower.kind(), lines);
            if (approved) approveRequest(loan.id(), stationId);
            return loan;
        });
        log.info("Lending request {} opened for a {} of station {}", opened.id(), borrower.kind(), stationId);
        return repository.findRequestById(opened.id()).orElse(opened);
    }

    private boolean isMemberOf(int memberId, int stationId) {
        return memberRepository
                .findById(memberId)
                .filter(member -> member.stationId() == stationId)
                .isPresent();
    }

    private static LendingRequestItem lineOf(LoanLine line) {
        return new LendingRequestItem(0, 0, line.inventoryId(), line.itemId(), line.artId(), 0, null, "");
    }

    /**
     * Withdraws the requests an appointment has sent that nobody has settled yet.
     *
     * <p>Cancelling an appointment is the moment a partner's shelf has to be given back: the date they
     * were holding gear for is not happening, and the partner has no other way of learning that.
     *
     * @param eventId   the appointment
     * @param stationId the station it belongs to
     * @return how many requests were withdrawn
     */
    public int withdrawForEvent(int eventId, int stationId) {
        return withdraw(repository.findOpenRequestsForEvent(eventId), stationId);
    }

    /**
     * Takes away every block reserving own gear for an appointment, which is not happening.
     *
     * @param eventId the appointment
     * @return how many blocks went
     */
    public int releaseBlocksOfEvent(int eventId) {
        return repository.deleteBlocksOfEvent(eventId);
    }

    /**
     * The blocks reserving own gear for one date of an appointment, that date's and the whole
     * appointment's.
     *
     * @param eventId the appointment
     * @param date    the date
     * @return the blocks
     */
    public List<ReservedBlock> blocksOfEvent(int eventId, LocalDate date) {
        return repository.findBlocksOfEvent(eventId, date);
    }

    /**
     * Gives back one block reserving own gear, only through the appointment it reserves for.
     *
     * @param blockId the block
     * @param eventId the appointment
     * @return whether a block went
     */
    public boolean releaseBlockOfEvent(int blockId, int eventId) {
        return repository.deleteBlockOfEvent(blockId, eventId);
    }

    /**
     * Takes away the blocks reserving own gear for one date of an appointment.
     *
     * @param eventId the appointment
     * @param date    the date called off
     * @return how many blocks went
     */
    public int releaseBlocksOfEventDate(int eventId, LocalDate date) {
        return repository.deleteBlocksOfEventDate(eventId, date);
    }

    /**
     * Withdraws the requests an appointment has sent for one of its dates that nobody has settled yet.
     *
     * <p>What calling off a single date does: the requests for the other dates of the series still
     * stand, and so does one written for the appointment as a whole.
     *
     * @param eventId   the appointment
     * @param stationId the station it belongs to
     * @param date      the date called off
     * @return how many requests were withdrawn
     */
    public int withdrawForEventDate(int eventId, int stationId, LocalDate date) {
        return withdraw(
                repository.findOpenRequestsForEvent(eventId).stream()
                        .filter(request -> date.equals(request.eventDate()))
                        .toList(),
                stationId);
    }

    private int withdraw(List<LendingRequest> requests, int stationId) {
        int withdrawn = 0;
        for (var request : requests) {
            try {
                if (declineRequest(request.id(), stationId, "Der Termin wurde abgesagt")) withdrawn++;
            } catch (RefusalResponse e) {
                log.info(
                        "Lending request {} stays as it is after its appointment was called off: {}",
                        request.id(),
                        e.refusal());
            }
        }
        return withdrawn;
    }

    public List<LendingRequestItem> findRequestItems(int requestId) {
        return repository.findItemsByRequest(requestId);
    }

    /**
     * Sets one piece of gear aside for a lending request, by hand.
     *
     * <p>This is the path a person drives, so it refuses out loud. The automatic path cannot, and
     * quietly passes over what it may not lend instead.
     *
     * @param requestId      the request being filled
     * @param requestItemId  the line of that request being filled
     * @param assignedItemId the piece being set aside
     * @param stationId      the station doing the lending, whose gear it has to be
     * @throws RefusalResponse when the line is not one of the request's, the piece is not this
     *                         station's to lend or does not fit the line, is damaged, is reported
     *                         missing, an open movement carries it, or another loan holds it
     */
    public boolean assignItem(int requestId, int requestItemId, int assignedItemId, int stationId) {
        var line = repository
                .findRequestItem(requestItemId)
                .filter(found -> found.requestId() == requestId)
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
        var request = repository
                .findRequestById(requestId)
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
        if (request.status() != LendingStatus.APPROVED) throw FederationRefusal.LENDING_REQUEST_NOT_APPROVED.raise();
        requireLendable(stationId, assignedItemId);
        var piece = inventoryRepository.findItemById(assignedItemId).orElse(null);
        if (piece != null && !fitsLine(line, piece)) throw FederationRefusal.LENDING_PIECE_NOT_FOR_LINE.raise();
        if (piece != null && piece.damaged()) throw InventoryRefusal.CUSTODY_PIECE_DAMAGED.raise();
        ZoneId zone = availability.zoneOf(stationId);
        if (availability.blocked(
                stationId, LineTarget.item(assignedItemId), dayStart(request, zone), dayEnd(request, zone))) {
            throw FederationRefusal.LENDING_PIECE_BLOCKED.raise();
        }
        custodyService.requireFreeToActOn(assignedItemId, ItemCustodyService.Allowance.lending(requestId));
        boolean assigned = repository.assignItem(requestItemId, assignedItemId);
        if (assigned) log.info("Item {} was set aside for lending request item {}", assignedItemId, requestItemId);
        else log.warn("Assign of item {} to lending request item {} affected zero rows", assignedItemId, requestItemId);
        return assigned;
    }

    /**
     * The gear a station may hand over for one line of a request, which is what the picker behind a
     * manual assignment shows: pieces of the line's inventory, of its kind where it counts a kind, and
     * only the named piece where it names one. A piece an open movement carries or a loan already holds
     * is left out, as filling a loan by itself leaves it out.
     *
     * @param stationId the station doing the lending
     * @param line      the line being filled
     * @return the free pieces that are this station's to lend for that line
     */
    public List<InventoryItem> findAssignableItems(int stationId, LendingRequestItem line) {
        Integer inventoryId = line.inventoryId();
        if (inventoryId == null || !ownsInventory(stationId, inventoryId)) return List.of();
        var request = repository.findRequestById(line.requestId()).orElse(null);
        if (request == null) return List.of();
        ZoneId zone = availability.zoneOf(stationId);
        var free = Set.copyOf(availability.freePieces(
                stationId,
                LineTarget.inventory(inventoryId),
                dayStart(request, zone),
                dayEnd(request, zone),
                request.id()));
        var lender = lenderAt(stationId);
        return inventoryRepository.findLendable(inventoryId).stream()
                .filter(item -> free.contains(item.id()))
                .filter(lender::owns)
                .filter(item -> fitsLine(line, item))
                .filter(item ->
                        custodyService.isFreeToActOn(item.id(), ItemCustodyService.Allowance.lending(request.id())))
                .toList();
    }

    private static Instant dayStart(LendingRequest request, ZoneId zone) {
        return EquipmentAvailabilityService.dayStart(request.requestedDateFrom(), zone);
    }

    private static Instant dayEnd(LendingRequest request, ZoneId zone) {
        return EquipmentAvailabilityService.dayEnd(request.requestedDateTo(), zone);
    }

    /**
     * Whether a piece answers a line: the line's piece where the line names one, wherever it lies now,
     * as approving fills such a line; otherwise a piece of the line's inventory, of the line's kind
     * where the line counts a kind.
     */
    public static boolean fitsLine(LendingRequestItem line, InventoryItem item) {
        Integer itemId = line.itemId();
        if (itemId != null) return itemId == item.id();
        if (!Objects.equals(line.inventoryId(), item.inventoryId())) return false;
        Integer artId = line.artId();
        return artId == null || artId.equals(item.artId());
    }

    /**
     * Refuses to lend on gear that is not the station's to lend.
     *
     * <p>Lending is the owner's decision, and a station holding a cluster's jacket is not its owner.
     * Passing it to a third party would put it somewhere the cluster never agreed to and, worse,
     * somewhere the cluster cannot see: the partner's records are not ours to read.
     *
     * @param stationId the station doing the lending
     * @param itemId    the item somebody wants to lend out
     * @throws RefusalResponse when the item is not this station's to lend
     */
    private void requireLendable(int stationId, int itemId) {
        var item = inventoryRepository.findItemById(itemId).orElse(null);
        if (item == null) return;
        if (!isLendable(lenderAt(stationId), item)) {
            throw FederationRefusal.LENDING_GEAR_NOT_THE_STATIONS.raise();
        }
    }

    /**
     * Whether a piece is this station's to lend: it sits in one of the station's own inventories, and
     * the station owns it rather than merely holding it.
     *
     * @param lender the station doing the lending, with what it owns already resolved
     * @param item   the piece in question
     * @return {@code true} when the piece may travel to a partner
     */
    private boolean isLendable(Lender lender, InventoryItem item) {
        return lender.owns(item) && ownsInventory(lender.stationId(), item.inventoryId());
    }

    /**
     * Whether an inventory is run by the given station. The requesting side names the inventory it
     * wants gear from, and nothing until now checked that the naming was honest.
     *
     * @param stationId   the station doing the lending
     * @param inventoryId the inventory named on the request
     * @return {@code true} when the inventory is that station's own
     */
    private boolean ownsInventory(int stationId, int inventoryId) {
        return inventoryRepository
                .findById(inventoryId)
                .map(inventory -> inventory.stationId() == stationId)
                .orElse(false);
    }

    /**
     * Whether a piece is the station's to lend at all, before anything about sharing: owned by the
     * station, or by the association it is home to, and not a partner's piece on loan here.
     *
     * @param stationId the station doing the lending
     * @return the test, read once for the station
     */
    public Predicate<InventoryItem> lendableBy(int stationId) {
        return lenderAt(stationId)::owns;
    }

    /**
     * Resolves once, per station, what that station counts as its own.
     *
     * @param stationId the station doing the lending
     * @return the station together with the cluster whose shell it is, if it is one
     */
    private Lender lenderAt(int stationId) {
        return new Lender(
                stationId,
                clusterRepository.findByHomeStation(stationId).map(Cluster::id).orElse(null));
    }

    /**
     * A station in its role as lender, and the one question that role has to answer.
     *
     * <p>The owner may lend, a holder may not lend on. A cluster owns what sits on the station shell
     * it owns, so the shell lending the cluster's gear is the owner acting and is not refused here;
     * a member station holding the same gear is refused.
     *
     * <p>Gear borrowed from another partner is refused for the same reason and more plainly: lending
     * it on would put a third station's radio somewhere its owner never agreed to and cannot see.
     *
     * @param stationId     the station doing the lending
     * @param homeClusterId the cluster this station is the shell of, or {@code null} when it is not one
     */
    private record Lender(int stationId, Integer homeClusterId) {
        boolean owns(InventoryItem item) {
            if (item.ownerKind() == ItemOwner.PARTNER_STATION) return false;
            if (item.ownerKind() != ItemOwner.CLUSTER) return true;
            return homeClusterId != null && homeClusterId.equals(item.ownerClusterId());
        }
    }

    public boolean approveRequest(int requestId, int stationId) {
        return moveOn(requestId, stationId, LendingStatus.APPROVED, "Anfrage genehmigt", null);
    }

    /**
     * Declines a request as the lending station, or withdraws it as the borrowing one, until the gear
     * is handed over. The thread shows which of the two it was.
     *
     * @param requestId the request
     * @param stationId the station declining or withdrawing
     * @param reason    why, or {@code null}
     * @return {@code true} when the request moved, {@code false} when there is no such request
     */
    public boolean declineRequest(int requestId, int stationId, @Nullable String reason) {
        String why = reason != null && !reason.isBlank() ? ": " + reason : "";
        return moveOn(
                requestId,
                stationId,
                LendingStatus.DECLINED,
                lender -> (lender ? "Anfrage abgelehnt" : "Anfrage zurückgezogen") + why,
                reason);
    }

    /**
     * Hands the gear over, which is where a borrowed piece becomes a thing at the borrower.
     *
     * <p>Two rows come out of one radio and they are different sentences. The owner's row is the
     * truth about the thing and now shows which partner has it; the borrower's row is the truth about
     * where it is this fortnight, and it goes away again when the gear does.
     *
     * @param requestId the lending request
     * @param stationId the station handing the gear over
     * @return {@code true} when the request moved to lent
     */
    public boolean markLent(int requestId, int stationId) {
        requireReadyToHandOver(requestId);
        return moveOn(requestId, stationId, LendingStatus.LENT, "Gegenstände ausgeliehen", null);
    }

    /**
     * Refuses to hand over a loan whose pieces have changed since it was agreed.
     *
     * <p>A loan is agreed days before the gear leaves, and in between a piece may have gone missing, been
     * handed to a member or taken up by a movement. Handing it over regardless wrote the partner as
     * having it while somebody else did. Every piece is asked before anything moves, so a loan is handed
     * over whole or not at all.
     *
     * @param requestId the lending request about to be handed over
     * @throws RefusalResponse when a piece set aside for it is reported missing, carried by an open
     *                         movement, held by another loan, or no longer resting at the station
     */
    private void requireReadyToHandOver(int requestId) {
        for (var line : repository.findItemsByRequest(requestId)) {
            for (int itemId : repository.findAssignedItems(line.id())) {
                custodyService.requireFreeToActOn(itemId, ItemCustodyService.Allowance.lending(requestId));
                inventoryRepository
                        .findItemById(itemId)
                        .filter(item ->
                                item.custody() != ItemCustody.WITH_OWNER && item.custody() != ItemCustody.AT_STATION)
                        .ifPresent(item -> {
                            throw InventoryRefusal.CUSTODY_NOT_HANDED_OUT_FROM_HERE.raise();
                        });
            }
        }
    }

    /**
     * Takes the gear back, which is where the borrower's row goes away.
     *
     * <p>The row goes rather than being marked returned: it was a copy of somebody else's gear taken
     * for the length of one loan, and a snapshot that outlives its loan is only a way of being wrong
     * later. The loan stays at both ends, which is the history worth having.
     *
     * @param requestId the lending request
     * @param stationId the station taking the gear back
     * @return {@code true} when the request moved to returned
     */
    public boolean markReturned(int requestId, int stationId) {
        return moveOn(requestId, stationId, LendingStatus.RETURNED, "Gegenstände zurückgegeben", null);
    }

    public boolean closeRequest(int requestId, int stationId) {
        return moveOn(requestId, stationId, LendingStatus.CLOSED, "Anfrage geschlossen", null);
    }

    /**
     * Moves a request on as one of its two stations, and notifies the other one.
     *
     * <p>The step has to be one {@link LendingStatus} allows from where the request is, and one the
     * acting station may take: agreeing, handing over and taking back are the lending station's. The
     * write itself only happens from an allowed status, so two steps racing each other move the
     * request once and refuse the second.
     *
     * <p>The change is made here, with its consequences for the gear, the station's own note in the
     * thread and the notice to the other station's managers, and then handed to the other station.
     * A station on this instance reads the same row and finds the change already made; a station on
     * another instance makes it on its own copy. A loan to a member or a guest has no other station,
     * so nothing is handed on.
     *
     * @param requestId     the request
     * @param stationId     the station moving it on
     * @param status        where it moves to
     * @param systemMessage what the station's thread shows about it
     * @param reason        why, where it was declined, or {@code null}
     * @return {@code true} when the request moved, {@code false} when there is no such request
     * @throws RefusalResponse when the step is not the acting station's or not allowed from where the
     *                         request is
     */
    private boolean moveOn(
            int requestId, int stationId, LendingStatus status, String systemMessage, @Nullable String reason) {
        return moveOn(requestId, stationId, status, lender -> systemMessage, reason);
    }

    /**
     * The same, with the thread's message chosen by whether the lending station takes the step.
     *
     * <p>A borrowing station's withdraw has to reach the lending station before it stands: the lending
     * station's copy is the truth about whether the gear is out, and a withdraw it never heard of would
     * split the two copies, which is why the relay confirms such a step before it stands.
     *
     * @param message the thread's message, given whether the acting station is the lending one
     */
    private boolean moveOn(
            int requestId,
            int stationId,
            LendingStatus status,
            Function<Boolean, String> message,
            @Nullable String reason) {
        var before = repository.findRequestById(requestId).orElse(null);
        if (before == null) {
            log.warn("Moving lending request {} to {} by station {} found no request", requestId, status, stationId);
            return false;
        }
        UUID actingUid = stationRepository.requireUid(stationId);
        boolean lender = before.owningStationUid().equals(actingUid);
        requireStep(before, status, actingUid);
        if (!repository.moveStatus(requestId, status)) throw FederationRefusal.LENDING_STEP_NOT_ALLOWED.raise();
        boolean confirmed = false;
        if (before.isStationLoan()) {
            try {
                confirmed = relay.get().confirmStep(stationId, before, status, reason, lender);
            } catch (RuntimeException e) {
                repository.moveStatus(before.id(), EnumSet.of(status), before.status());
                throw e;
            }
        }
        var request = repository.findRequestById(requestId).orElse(before);
        var handedOver = applyConsequences(request, status);
        repository.createMessage(requestId, actingUid, null, message.apply(lender), true);
        publishStatusChange(
                request, stationId, stationName(stationId), stationOf(request.otherParty(actingUid)), status, reason);
        if (!confirmed && request.isStationLoan()) {
            relay.get().announceStep(stationId, request, status, reason, handedOver);
        }
        log.info("Lending request {} moved to {} by station {}", requestId, status, stationId);
        return true;
    }

    /**
     * Refuses a step the acting station may not take, or one the request cannot take from where it is.
     *
     * @param request   the request as it is now
     * @param next      the status asked for
     * @param actingUid the station taking the step
     * @throws RefusalResponse with {@link FederationRefusal#LENDING_NOT_THE_OWNING_STATION} for a lending
     *                         station's step taken by the borrower, and
     *                         {@link FederationRefusal#LENDING_STEP_NOT_ALLOWED} for a step the table refuses
     */
    public static void requireStep(LendingRequest request, LendingStatus next, UUID actingUid) {
        if (next.lenderOnly() && !request.owningStationUid().equals(actingUid)) {
            throw FederationRefusal.LENDING_NOT_THE_OWNING_STATION.raise();
        }
        if (!request.status().canMoveTo(next)) throw FederationRefusal.LENDING_STEP_NOT_ALLOWED.raise();
    }

    /**
     * The steps a station may take on a request now, for the screen to offer exactly those.
     *
     * <p>Every step of the lending station is a lending manager's; the borrowing station's members who
     * may ask for gear may also withdraw and close.
     *
     * @param request    the request as it is now
     * @param stationUid the station looking at it
     * @param manager    whether the reader manages the station's lending
     * @return the statuses it may move the request to
     */
    public static List<LendingStatus> allowedSteps(LendingRequest request, UUID stationUid, boolean manager) {
        boolean lender = request.owningStationUid().equals(stationUid);
        return Arrays.stream(LendingStatus.values())
                .filter(next -> request.status().canMoveTo(next))
                .filter(next -> lender ? manager : !next.lenderOnly())
                .toList();
    }

    /**
     * What a request moving on does to the gear. Agreeing fills the lines, handing over and giving
     * back move the pieces set aside. On a copy of a request whose gear is on another instance there
     * are no pieces here to move, so only the borrowed copies come and go there.
     *
     * @return what was handed over, for a borrowing station on another instance to write down; empty
     * unless the gear was handed over here
     */
    public List<RemoteLendingPiece> applyConsequences(LendingRequest request, LendingStatus status) {
        switch (status) {
            case APPROVED -> autoAssignItems(request.id());
            case LENT -> {
                return handOver(request);
            }
            case RETURNED -> takeBack(request);
            default -> {}
        }
        return List.of();
    }

    /**
     * Hands the pieces set aside over to the borrowing station, line by line. The owner's rows show
     * which partner has them; a borrower on this instance gets its copies written here, and one on
     * another instance writes them itself from the pieces listed in the answer.
     *
     * <p>On a loan to a member or a guest each piece is on loan from then on, which takes it out of every
     * list of gear at hand until it is back. No copy is written anywhere, since the borrower keeps no
     * inventory of their own here.
     *
     * @return the pieces handed over, each with the position of its line
     */
    private List<RemoteLendingPiece> handOver(LendingRequest request) {
        UUID borrowingStation = request.requestingStationUid();
        if (borrowingStation == null) {
            forEachAssignedPiece(request, itemId -> custodyService.lendToBorrower(itemId, request.id()));
            return List.of();
        }
        Integer borrower = stationHere(borrowingStation);
        Integer owner = stationHere(request.owningStationUid());
        var lines = repository.findItemsByRequest(request.id());
        var handedOver = new ArrayList<RemoteLendingPiece>();
        for (int position = 0; position < lines.size(); position++) {
            int lineId = lines.get(position).id();
            var pieces = new ArrayList<BorrowedPiece>();
            for (int itemId : repository.findAssignedItems(lineId)) {
                custodyService.lendToPartner(itemId, borrower);
                inventoryRepository.findItemById(itemId).map(BorrowedPiece::of).ifPresent(pieces::add);
            }
            if (borrower != null && owner != null) {
                borrowedGearService.handOver(pieces, request.owningStationUid(), owner, borrower, lineId);
            }
            for (var piece : pieces) {
                handedOver.add(new RemoteLendingPiece(position, piece.internalId(), piece.name()));
            }
        }
        return handedOver;
    }

    /**
     * Runs over every piece set aside on a loan, line by line.
     *
     * @param request the loan
     * @param action  what happens to each piece, given its id
     */
    private void forEachAssignedPiece(LendingRequest request, IntConsumer action) {
        for (var line : repository.findItemsByRequest(request.id())) {
            repository.findAssignedItems(line.id()).forEach(action::accept);
        }
    }

    /**
     * Takes the gear back: the borrowed copies of every line go, wherever they were written, and the
     * owner's pieces set aside on them are home again.
     */
    private void takeBack(LendingRequest request) {
        if (!request.isStationLoan()) {
            forEachAssignedPiece(request, custodyService::returnFromBorrower);
            return;
        }
        for (var line : repository.findItemsByRequest(request.id())) {
            borrowedGearService.handBack(line.id());
        }
        forEachAssignedPiece(request, custodyService::returnFromPartner);
    }

    private int stationOf(@Nullable UUID stationUid) {
        return stationUid == null ? 0 : Objects.requireNonNullElse(stationHere(stationUid), 0);
    }

    /**
     * The station running on this instance under a uid. A station that moved to another instance
     * left a copy here under the same uid, and that copy is not where the station is.
     *
     * @param stationUid the station
     * @return its id here, or {@code null} where it runs on another instance
     */
    public @Nullable Integer stationHere(UUID stationUid) {
        return stationRepository.findHereByUid(stationUid).map(Station::id).orElse(null);
    }

    public LendingMessage sendMessage(
            int requestId, int senderStationId, int senderMemberId, String senderName, String message) {
        return deliver(requestId, senderStationId, senderMemberId, senderName, message, false);
    }

    /**
     * Writes a message in a station's own name rather than a member's, such as a reminder sent on
     * its own, and lets the other station know as any message does.
     *
     * @param requestId       the request
     * @param senderStationId the station writing
     * @param message         what it writes
     * @return the stored message
     */
    public LendingMessage sendStationMessage(int requestId, int senderStationId, String message) {
        return deliver(requestId, senderStationId, null, stationName(senderStationId), message, true);
    }

    private LendingMessage deliver(
            int requestId,
            int senderStationId,
            @Nullable Integer senderMemberId,
            String senderName,
            String message,
            boolean fromStation) {
        UUID senderStationUid = stationRepository.requireUid(senderStationId);
        var msg = repository.createMessage(requestId, senderStationUid, senderMemberId, message, fromStation);
        repository.findRequestById(requestId).ifPresent(r -> {
            UUID targetStationUid = r.otherParty(senderStationUid);
            eventBus.publish(new LendingMessageSent(
                    senderStationId, stationOf(targetStationUid), requestId, stationName(senderStationId), senderName));
            if (r.isStationLoan()) relay.get().announceMessage(senderStationId, r, senderName);
        });
        log.info("Lending message {} sent on request {} by station {}", msg.id(), requestId, senderStationId);
        return msg;
    }

    /**
     * Holds gear back from lending over some days: everything, one inventory, one kind, or chosen pieces
     * of one inventory, and of an inventory or a kind also only a number of its pieces.
     *
     * <p>The inventory follows from a kind or from the pieces where it is not given, and everything named
     * must belong to the station and together, so a block never reaches another station's gear.
     *
     * @param stationId the station holding the gear back
     * @param scope     what the block names
     * @param from      the first day
     * @param to        the last day
     * @param reason    why
     * @return the block as written
     * @throws RefusalResponse when the scope names gear of another station, mixes a kind with pieces or
     *                         pieces of two inventories, or gives a number where none fits
     */
    public InventoryBlock createBlock(int stationId, BlockTarget scope, LocalDate from, LocalDate to, String reason) {
        return createBlock(stationId, scope, from, to, reason, null, null, null);
    }

    /**
     * Holds gear back as {@link #createBlock(int, BlockTarget, LocalDate, LocalDate, String)} does, reserving
     * it for an appointment of the station, which gives it back when it is called off.
     *
     * @param eventId   the appointment the gear is reserved for, or {@code null} for a block set by hand
     * @param eventDate the date of a series the gear is reserved for, or {@code null} for the whole appointment
     * @param needId    the line of the appointment the reservation answers, or {@code null}
     * @return the block as written
     * @throws RefusalResponse as the block set by hand does
     */
    public InventoryBlock createBlock(
            int stationId,
            BlockTarget scope,
            LocalDate from,
            LocalDate to,
            String reason,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            @Nullable Integer needId) {
        var resolved = resolveBlock(stationId, scope);
        var block = repository.createBlock(
                stationId,
                resolved.inventoryId(),
                resolved.artId(),
                resolved.itemIds(),
                resolved.quantity(),
                from,
                to,
                reason,
                eventId,
                eventDate,
                needId);
        log.info("Created inventory block {} for station {}", block.id(), stationId);
        return block;
    }

    private BlockTarget resolveBlock(int stationId, BlockTarget scope) {
        Integer quantity = scope.quantity();
        List<Integer> itemIds = List.copyOf(new LinkedHashSet<>(scope.itemIds()));
        if (quantity != null && quantity < 1) throw FederationRefusal.LENDING_BLOCK_COUNT_TOO_SMALL.raise();
        Integer artId = scope.artId();
        if (artId != null && !itemIds.isEmpty()) throw FederationRefusal.LENDING_BLOCK_SCOPE_MIXED.raise();
        Integer inventoryId = scope.inventoryId();
        if (artId != null) {
            int kindInventory = artRepository
                    .findById(artId)
                    .map(InventoryArt::inventoryId)
                    .orElseThrow(FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE::raise);
            if (inventoryId != null && inventoryId != kindInventory) {
                throw FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE.raise();
            }
            inventoryId = kindInventory;
        }
        if (!itemIds.isEmpty()) {
            if (quantity != null) throw FederationRefusal.LENDING_BLOCK_COUNT_NOT_HERE.raise();
            var inventories = new HashSet<Integer>();
            for (int itemId : itemIds) {
                int pieceInventory = inventoryRepository
                        .findItemById(itemId)
                        .map(InventoryItem::inventoryId)
                        .orElseThrow(FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE::raise);
                if (inventories.add(pieceInventory) && !isStationsInventory(pieceInventory, stationId)) {
                    throw FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE.raise();
                }
            }
            if (inventories.size() > 1) throw FederationRefusal.LENDING_BLOCK_SCOPE_MIXED.raise();
            int pieceInventory = inventories.iterator().next();
            if (inventoryId != null && inventoryId != pieceInventory) {
                throw FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE.raise();
            }
            inventoryId = pieceInventory;
        }
        if (inventoryId == null) {
            if (quantity != null) throw FederationRefusal.LENDING_BLOCK_COUNT_NOT_HERE.raise();
            return new BlockTarget(null, null, List.of(), null);
        }
        if (!isStationsInventory(inventoryId, stationId)) throw FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE.raise();
        return new BlockTarget(inventoryId, artId, itemIds, quantity);
    }

    private boolean isStationsInventory(int inventoryId, int stationId) {
        return inventoryRepository
                .findById(inventoryId)
                .map(inventory -> inventory.stationId() == stationId)
                .orElse(false);
    }

    public boolean deleteBlock(int blockId, int stationId) {
        boolean deleted = repository.deleteBlock(blockId, stationId);
        if (deleted) {
            log.info("Deleted inventory block {}", blockId);
        } else {
            log.warn("Delete of inventory block {} affected no row", blockId);
        }
        return deleted;
    }

    /**
     * The station's blocks, each with what it holds back and, for a number of pieces, how many there are
     * to hold back now, so a number above the stock can be pointed out.
     *
     * @param stationId the station
     * @return the blocks, the earliest first
     */
    public List<BlockListing> findBlocks(int stationId) {
        var pieces = repository.findBlockPieces(stationId);
        return repository.findBlocksByStation(stationId).stream()
                .map(block -> new BlockListing(
                        block,
                        block.scope(),
                        pieces.getOrDefault(block.id(), List.of()),
                        stockHeldBack(stationId, block)))
                .toList();
    }

    private @Nullable Integer stockHeldBack(int stationId, InventoryBlock block) {
        Integer inventoryId = block.inventoryId();
        Integer artId = block.artId();
        if (block.quantity() == null || inventoryId == null) return null;
        LineTarget target = artId != null ? LineTarget.art(artId) : LineTarget.inventory(inventoryId);
        return availability
                .question(stationId, target)
                .map(ClaimSnapshot.Question::stock)
                .orElse(0);
    }

    public String stationName(int stationId) {
        return stationRepository.findById(stationId).map(Station::name).orElse("?");
    }

    /**
     * A compact summary of the lines of a request, in the form {@code "2x Ladder, 1x Drill"}, each
     * named as {@link LineNamer} names it.
     *
     * @param request the lending request
     * @return the item summary line
     */
    public String buildItemSummary(LendingRequest request) {
        return buildItemSummaries(List.of(request)).getOrDefault(request.id(), "");
    }

    /**
     * The line summaries of several requests, such as "2x Funk, 1x Bierbank", with their lines and the
     * inventories, kinds and pieces they ask for read once for all of them.
     *
     * @param requests the requests
     * @return each request's summary by its id
     */
    public Map<Integer, String> buildItemSummaries(List<LendingRequest> requests) {
        var lines = repository.findItemsByRequests(
                requests.stream().map(LendingRequest::id).toList());
        var namer = lineNamer(
                requests, lines.values().stream().flatMap(List::stream).toList());
        var summaries = new HashMap<Integer, String>();
        for (var request : requests) {
            summaries.put(
                    request.id(),
                    lines.getOrDefault(request.id(), List.of()).stream()
                            .map(line -> line.quantity() + "x " + namer.nameOf(request, line))
                            .collect(Collectors.joining(", ")));
        }
        return summaries;
    }

    /**
     * The namer for the lines of some requests, with the lending stations on this instance and the
     * inventories, kinds and pieces the lines ask for read once.
     *
     * @param requests the requests
     * @param lines    their lines
     * @return the namer
     */
    public LineNamer lineNamer(Collection<LendingRequest> requests, Collection<LendingRequestItem> lines) {
        var lendersHere = new HashMap<UUID, Integer>();
        for (UUID lender :
                requests.stream().map(LendingRequest::owningStationUid).collect(Collectors.toSet())) {
            stationRepository.findHereByUid(lender).ifPresent(station -> lendersHere.put(lender, station.id()));
        }
        var inventoryIds = lines.stream()
                .map(LendingRequestItem::inventoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        var artIds = lines.stream()
                .map(LendingRequestItem::artId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        var itemIds = lines.stream()
                .map(LendingRequestItem::itemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return new LineNamer(
                lendersHere,
                inventoryRepository.findByIds(inventoryIds),
                artRepository.findNamesByIds(artIds),
                inventoryRepository.findItemNamesByIds(itemIds),
                repository.findLinesWhoseGearIsGone(
                        lines.stream().map(LendingRequestItem::id).toList()));
    }

    /**
     * A line of a request goes by what it lends: the piece, the kind, or the inventory where the line counts copies
     * of the inventory as a whole, as they are called now, where the lending station is on this instance and the
     * inventory is its own. The inventory is the context a piece or a kind is found in, not its name: a line of
     * benches is "Bierbank", not the shelf "Bierzeltgarnituren" it stands on. A line whose kind or piece is gone goes
     * by the name it was given when it was made. Otherwise the ids are the lending station's own numbering, which
     * means nothing here, and the line goes by what the lending station called it.
     *
     * @param lendersHere the lending stations on this instance, by uid
     * @param inventories the inventories the lines ask from, by id
     * @param artNames    the names of the kinds the lines ask for, by id
     * @param itemNames   the names of the pieces the lines ask for, by id
     * @param gearGone    the lines whose kind or piece was deleted since, by id
     */
    public record LineNamer(
            Map<UUID, Integer> lendersHere,
            Map<Integer, Inventory> inventories,
            Map<Integer, String> artNames,
            Map<Integer, String> itemNames,
            Set<Integer> gearGone) {
        /**
         * The name of one line.
         *
         * @param request the request
         * @param line    one of its lines
         * @return the name, {@code "?"} where nothing is known to call it
         */
        public String nameOf(LendingRequest request, LendingRequestItem line) {
            var inventory = ownInventory(request, line);
            if (inventory.isPresent())
                return articleOf(line).orElse(inventory.get().name());
            return labelOf(line).orElse("?");
        }

        /**
         * The inventory a line's piece or kind is found in, as context beside its name, where the lending station is
         * on this instance, the inventory is its own and the line asks for something within it.
         *
         * @param request the request
         * @param line    one of its lines
         * @return the inventory's name, or {@code null} where the line asks for the inventory as a whole or the
         *     inventory is not known here
         */
        public @Nullable String contextOf(LendingRequest request, LendingRequestItem line) {
            var inventory = ownInventory(request, line);
            if (inventory.isEmpty() || articleOf(line).isEmpty()) return null;
            return inventory.get().name();
        }

        private Optional<Inventory> ownInventory(LendingRequest request, LendingRequestItem line) {
            Integer lender = lendersHere.get(request.owningStationUid());
            Integer inventoryId = line.inventoryId();
            if (lender == null || inventoryId == null) return Optional.empty();
            return Optional.ofNullable(inventories.get(inventoryId))
                    .filter(inventory -> inventory.stationId() == lender);
        }

        /** The piece or the kind a line asks for as it is called now, or as the line was made where it is gone. */
        private Optional<String> articleOf(LendingRequestItem line) {
            Integer itemId = line.itemId();
            if (itemId != null && itemNames.containsKey(itemId)) return Optional.of(itemNames.get(itemId));
            Integer artId = line.artId();
            if (artId != null && artNames.containsKey(artId)) return Optional.of(artNames.get(artId));
            return gearGone.contains(line.id()) ? labelOf(line) : Optional.empty();
        }

        private static Optional<String> labelOf(LendingRequestItem line) {
            return Optional.ofNullable(line.label()).filter(label -> !label.isBlank());
        }
    }

    public void publishStatusChange(
            LendingRequest request, int actingStationId, String actingName, int targetStationId, LendingStatus status) {
        publishStatusChange(request, actingStationId, actingName, targetStationId, status, null);
    }

    /**
     * Publishes that a loan moved on, with the reason given for the step.
     *
     * @param actingStationId the station that took the step, {@code 0} where the borrower took it
     * @param reason          why, or {@code null}
     */
    public void publishStatusChange(
            LendingRequest request,
            int actingStationId,
            String actingName,
            int targetStationId,
            LendingStatus status,
            @Nullable String reason) {
        eventBus.publish(new LendingStatusChanged(
                actingStationId,
                targetStationId,
                request.id(),
                NotificationType.LENDING_STATUS_CHANGE,
                actingName,
                status,
                reason));
    }

    /**
     * Fills the lines of an approved request with gear.
     *
     * <p><b>This filters, it never throws.</b> The status change is already committed by the time it
     * runs and there is nothing holding the two together, so a refusal here would turn one piece the
     * station may not lend into a rejected call on an approval that has already happened, with the
     * partner never notified. A line that cannot be filled is left empty for somebody to fill by hand.
     *
     * <p>What may be filled in is the owning station's own gear, whichever way the line names it: the
     * requesting side chooses both the inventory and, where it wants one piece in particular, the
     * piece, and neither naming was checked before.
     *
     * <p>How much may be filled in is what is free over the window, which is more than which pieces
     * nobody has named: an appointment of the station's own asking for four radios that weekend names
     * no piece and still takes four. So the count is bounded by the whole reckoning of free and the
     * choice of pieces by the ones nobody has spoken for, and the request being filled is left out of
     * both, because it is approved by now and would otherwise read as its own competition.
     *
     * <p>A line naming a piece is filled first, and a piece given to one line of the request is not
     * given to another: a request may ask for one chosen piece of a kind and a number of the same kind
     * beside it.
     *
     * @param requestId the request that was just approved
     */
    private void autoAssignItems(int requestId) {
        var request = repository.findRequestById(requestId).orElse(null);
        if (request == null) return;
        var owningStation =
                stationRepository.findHereByUid(request.owningStationUid()).orElse(null);
        if (owningStation == null) return;
        var lender = lenderAt(owningStation.id());
        ZoneId zone = availability.zoneOf(owningStation.id());
        Instant from = dayStart(request, zone);
        Instant to = dayEnd(request, zone);
        var lines = repository.findItemsByRequest(requestId).stream()
                .sorted(Comparator.comparing(line -> line.itemId() == null))
                .toList();
        Set<Integer> taken = new HashSet<>();
        for (var ri : lines) {
            taken.addAll(repository.findAssignedItems(ri.id()));
        }
        for (var ri : lines) {
            int alreadySet = repository.findAssignedItems(ri.id()).size();
            if (alreadySet >= ri.quantity()) continue;
            Integer namedPiece = ri.itemId();
            if (namedPiece != null) {
                inventoryRepository
                        .findItemById(namedPiece)
                        .filter(item -> isLendable(lender, item))
                        .filter(item -> custodyService.isFreeToActOn(
                                item.id(), ItemCustodyService.Allowance.lending(requestId)))
                        .filter(item -> isFree(owningStation.id(), LineTarget.item(item.id()), from, to, requestId))
                        .filter(item -> taken.add(item.id()))
                        .ifPresent(item -> repository.assignItem(ri.id(), item.id()));
                continue;
            }
            LineTarget target = ri.target();
            if (target == null || !ownsTarget(lender.stationId(), target)) continue;
            var free = availability.freePieces(owningStation.id(), target, from, to, requestId).stream()
                    .map(inventoryRepository::findItemById)
                    .flatMap(Optional::stream)
                    .filter(lender::owns)
                    .filter(item ->
                            custodyService.isFreeToActOn(item.id(), ItemCustodyService.Allowance.lending(requestId)))
                    .filter(item -> !taken.contains(item.id()))
                    .toList();
            int room = availability
                            .availability(owningStation.id(), target, from, to, null, requestId)
                            .free()
                    - alreadySet;
            for (int q = 0; q < ri.quantity() - alreadySet && q < free.size() && q < room; q++) {
                repository.assignItem(ri.id(), free.get(q).id());
                taken.add(free.get(q).id());
            }
        }
    }

    /**
     * Whether one named piece is still there to be promised over a window.
     *
     * <p>Ownership means a station may lend a piece; it does not mean the piece is here. Gear already at
     * a partner, in the post or set aside for another date is owned all the same, and promising it
     * a second time is how one radio is lent twice.
     *
     * @param stationId the station doing the lending
     * @param target    the piece
     * @param from      the first moment of the window
     * @param to        the last moment of the window
     * @return {@code true} when nobody has it and nobody has spoken for it
     */
    private boolean isFree(int stationId, LineTarget target, Instant from, Instant to, int requestId) {
        return !availability.freePieces(stationId, target, from, to, requestId).isEmpty();
    }

    /**
     * Whether what a line names is the lending station's to offer at all.
     *
     * @param stationId the station being asked
     * @param target    what the line names
     * @return {@code true} when it belongs to that station
     */
    public boolean ownsTarget(int stationId, LineTarget target) {
        try {
            return lineTargets.stationOf(target) == stationId;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * What a station offers under a policy, per inventory: the pieces it can lend at all (on the shelf
     * or out on a loan and coming back, carried by no open movement), owned by the station and shared
     * with the partner. Whether a piece is free on given days is the claims' question, asked by the
     * caller. An inventory with nothing on offer is left out, and so is one the search does not reach
     * through something on offer.
     *
     * @param lendingStationId the station doing the lending
     * @param policy           what the station shares with the asking partner
     * @param onlyInventory    one inventory to look at, or {@code null} for every one
     * @param query            a search over names and descriptions, or {@code null}
     * @return one entry per inventory with something on offer, in the station's order
     */
    public List<OfferedStock> offeredStock(
            int lendingStationId, SharePolicy policy, @Nullable Integer onlyInventory, @Nullable String query) {
        var lender = lenderAt(lendingStationId);
        var result = new ArrayList<OfferedStock>();
        Map<Integer, InventoryMatch> matches =
                query == null || query.isBlank() ? null : searchService.match(lendingStationId, query);
        Map<Integer, List<InventoryItem>> lendable = onlyInventory == null
                ? inventoryRepository.findLendableByStation(lendingStationId)
                : Map.of(onlyInventory, inventoryRepository.findLendable(onlyInventory));
        for (var inv : inventoryRepository.findByStation(lendingStationId)) {
            if (onlyInventory != null && inv.id() != onlyInventory) continue;
            InventoryMatch match = matches == null ? null : matches.get(inv.id());
            if (matches != null && match == null) continue;
            var offered = shareService.filterShared(
                    policy,
                    lendable.getOrDefault(inv.id(), List.of()).stream()
                            .filter(lender::owns)
                            .toList());
            if (offered.isEmpty()) continue;
            if (match != null && !matchesAnyOffered(match, offered)) continue;
            result.add(new OfferedStock(inv, offered, match));
        }
        return result;
    }

    /**
     * The blocks of a station that touch any of the days, read once.
     *
     * @param stationId the station
     * @param first     the first day
     * @param last      the last day, inclusive
     * @return the blocks
     */
    public List<InventoryBlock> blocksBetween(int stationId, LocalDate first, LocalDate last) {
        return repository.findActiveBlocks(stationId, first, last);
    }

    /**
     * One block as the block page lists it.
     *
     * @param block  the block
     * @param scope  what it holds back
     * @param pieces the chosen pieces with their names, empty unless it names pieces
     * @param stock  how many pieces its inventory or kind has to hold back now, for a block of a number of
     *               pieces; {@code null} otherwise
     */
    public record BlockListing(
            InventoryBlock block,
            BlockScope scope,
            List<BlockPiece> pieces,
            @Nullable Integer stock) {}

    /**
     * What a block holds back, as asked for or as resolved: an inventory, a kind of it, chosen pieces of
     * it, or with none of these everything the station lends, and of an inventory or kind possibly only a
     * number of pieces.
     *
     * @param inventoryId the inventory, or {@code null}
     * @param artId       the kind, or {@code null}
     * @param itemIds     the chosen pieces, empty for none
     * @param quantity    how many pieces, or {@code null} for all
     */
    public record BlockTarget(
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            List<Integer> itemIds,
            @Nullable Integer quantity) {}

    /**
     * One inventory with the pieces of it on offer to a partner, and how a search reached it.
     *
     * @param inventory the inventory
     * @param pieces    the pieces on offer, never empty
     * @param match     how the search reached it, or {@code null} where nothing was searched for
     */
    public record OfferedStock(
            Inventory inventory,
            List<InventoryItem> pieces,
            @Nullable InventoryMatch match) {

        /** The kinds at least one offered piece is of. */
        public Set<Integer> offeredArtIds() {
            return pieces.stream()
                    .map(InventoryItem::artId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
        }

        /** The ids of the offered pieces. */
        public Set<Integer> offeredPieceIds() {
            return pieces.stream().map(InventoryItem::id).collect(Collectors.toSet());
        }
    }

    /**
     * Whether a search reaches the inventory through something actually on offer: the inventory
     * itself, or a kind or a piece among the offered pieces. A match on a piece held back must not
     * bring the inventory into the answer, or the search would reveal to the partner that it exists.
     */
    private static boolean matchesAnyOffered(InventoryMatch match, List<InventoryItem> offered) {
        if (match.itself()) return true;
        var kinds = match.kinds().stream().map(InventoryMatch.Hit::id).collect(Collectors.toSet());
        var pieces = match.pieces().stream().map(InventoryMatch.Hit::id).collect(Collectors.toSet());
        return offered.stream()
                .anyMatch(item -> pieces.contains(item.id()) || (item.artId() != null && kinds.contains(item.artId())));
    }

    /**
     * One line of a request as the borrowing station writes it.
     *
     * @param inventoryId the inventory the line draws from, or {@code null}
     * @param itemId      the piece the line names, or {@code null}
     * @param artId       the kind of thing the line asks for, or {@code null}
     * @param needId      the line of an appointment's needs this fills, or {@code null}
     */
    public record RequestLine(
            @Nullable Integer inventoryId,
            @Nullable Integer itemId,
            @Nullable Integer artId,
            int quantity,
            @Nullable Integer needId) {}

    /**
     * Returns all messages for a lending request, the station's own merged with the other station's,
     * oldest first.
     *
     * @param requestId      the request
     * @param localStationId the station reading
     * @return the messages
     */
    public List<LendingMessage> getMessages(int requestId, int localStationId) {
        var request = repository.findRequestById(requestId).orElseThrow();
        UUID localStationUid = stationRepository.requireUid(localStationId);
        var all = new ArrayList<>(repository.findLocalMessages(requestId, localStationUid));
        if (request.isStationLoan()) all.addAll(relay.get().partnerMessages(localStationId, request));
        all.sort(Comparator.comparing(LendingMessage::createdAt));
        return all;
    }

    /**
     * What a station taking part in a request is called, as the viewing station knows it: its own
     * name where it is on this instance, the partner's name otherwise.
     *
     * @param stationUid       the station
     * @param viewingStationId the station asking
     * @return the name, {@code "Unknown"} where neither is known
     */
    public String stationName(UUID stationUid, int viewingStationId) {
        var here = stationRepository.findHereByUid(stationUid).map(Station::name);
        if (here.isPresent()) return here.get();
        return Objects.requireNonNullElse(relay.get().partnerStationName(viewingStationId, stationUid), "Unknown");
    }

    /**
     * Who borrows on a loan, as the viewing station shows it: the borrowing station by its name, a
     * member by what they are called now and a guest by the name copied onto the loan.
     *
     * @param request          the loan
     * @param viewingStationId the station asking
     * @return the name, {@code "?"} where none is known
     */
    public String borrowerName(LendingRequest request, int viewingStationId) {
        UUID station = request.requestingStationUid();
        if (station != null) return stationName(station, viewingStationId);
        Integer memberId = request.borrowerMemberId();
        String name = memberId == null ? request.borrowerName() : memberName(memberId);
        return name == null || name.isBlank() ? "?" : name;
    }

    /**
     * What a member is called at their station, read now, as a loan to them is named.
     *
     * @param memberId the member
     * @return the name, or null where the member is not known
     */
    public @Nullable String memberName(int memberId) {
        return names.called(memberId);
    }

    /**
     * Writes a message on a loan to a member or a guest in the borrower's name, and lets the lending
     * station's managers know.
     *
     * @param requestId the loan
     * @param memberId  the member writing on a loan to a member, ignored on a loan to a guest
     * @param message   what they write
     * @return the stored message
     * @throws RefusalResponse when there is no such loan or it is a loan to a station, whose messages are
     *                         written by a station
     */
    public LoanMessage sendBorrowerMessage(int requestId, @Nullable Integer memberId, String message) {
        var request = repository
                .findRequestById(requestId)
                .filter(loan -> !loan.isStationLoan())
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
        boolean member = request.borrowerKind() == BorrowerKind.MEMBER;
        SenderKind kind = member ? SenderKind.MEMBER : SenderKind.GUEST;
        var stored = repository.createLoanMessage(requestId, kind, null, member ? memberId : null, message, false);
        String senderName = borrowerName(request, 0);
        eventBus.publish(
                new LendingMessageSent(0, stationOf(request.owningStationUid()), requestId, senderName, senderName));
        log.info("Lending message {} written on request {} by its {}", stored.id(), requestId, kind);
        return stored;
    }

    /**
     * Withdraws a loan to a member in the member's name, while the station has not answered it yet. The thread
     * shows the member withdrew it, and the station's managers are told.
     *
     * @param requestId the loan
     * @param memberId  the member withdrawing it
     * @return the loan as it stands afterwards
     * @throws RefusalResponse when there is no such loan to a member, or it was answered already
     */
    public LendingRequest withdrawByMember(int requestId, int memberId) {
        return withdrawByBorrower(requestId, BorrowerKind.MEMBER, memberId, EnumSet.of(LendingStatus.REQUESTED));
    }

    /**
     * Withdraws a loan to a guest in the guest's name, before the gear is handed out: while it is asked for, and
     * after the station agreed, which frees the pieces set aside. The thread shows the guest withdrew it, and the
     * station's managers and the guest are told.
     *
     * @param requestId the loan
     * @return the loan as it stands afterwards
     * @throws RefusalResponse when there is no such loan to a guest, or the gear is handed out already
     */
    public LendingRequest withdrawByGuest(int requestId) {
        return withdrawByBorrower(
                requestId, BorrowerKind.GUEST, null, EnumSet.of(LendingStatus.REQUESTED, LendingStatus.APPROVED));
    }

    private LendingRequest withdrawByBorrower(
            int requestId, BorrowerKind kind, @Nullable Integer memberId, Set<LendingStatus> from) {
        var before = repository
                .findRequestById(requestId)
                .filter(loan -> loan.borrowerKind() == kind)
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
        if (!from.contains(before.status()) || !repository.moveStatus(requestId, from, LendingStatus.DECLINED)) {
            throw FederationRefusal.LENDING_STEP_NOT_ALLOWED.raise();
        }
        SenderKind sender = kind == BorrowerKind.MEMBER ? SenderKind.MEMBER : SenderKind.GUEST;
        repository.createLoanMessage(requestId, sender, null, memberId, "Anfrage zurückgezogen", true);
        var after = repository.findRequestById(requestId).orElse(before);
        publishStatusChange(
                after, 0, borrowerName(after, 0), stationOf(after.owningStationUid()), LendingStatus.DECLINED);
        log.info("Lending request {} withdrawn by its borrowing {}", requestId, kind);
        return after;
    }

    /**
     * Every message on a loan, whoever wrote it, oldest first. For a loan between stations that is only
     * what this instance holds; {@link #getMessages} also asks the other station.
     *
     * @param requestId the loan
     * @return the messages
     */
    public List<LoanMessage> loanMessages(int requestId) {
        return repository.findLoanMessages(requestId);
    }

    /**
     * Refuses lines that ask for gear the lending station does not offer the asking one.
     *
     * <p>Every line has to name gear of the lending station that its share policy offers the asking
     * station: the named piece itself, or at least one piece of the kind or inventory a count is drawn
     * from. Every id a line carries is kept and shown later, so the wider ones have to agree with the
     * narrowest: a piece's inventory and kind, a kind's inventory. Gear that is not shared is refused
     * with the same refusal as gear of another station, so a request cannot tell what a station holds
     * back from what it does not have. Each inventory is read once, however many lines draw on it.
     *
     * @param lendingStationId the station asked for the gear
     * @param policy           what the asking side may borrow
     * @param lines            the lines as asked for
     * @throws RefusalResponse when one line names gear that is not offered
     */
    public void requireOffered(int lendingStationId, SharePolicy policy, List<AskedLine> lines) {
        if (lines.isEmpty()) return;
        var lendable = lendableBy(lendingStationId);
        Map<Integer, List<InventoryItem>> offeredByInventory = new HashMap<>();
        Function<Integer, List<InventoryItem>> offeredIn = inventoryId -> offeredByInventory.computeIfAbsent(
                inventoryId,
                id -> shareService.filterShared(
                        policy,
                        inventoryRepository.findItems(id).stream()
                                .filter(lendable)
                                .toList()));
        for (var line : lines) {
            if (!offers(lendingStationId, line, offeredIn)) {
                throw FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR.raise();
            }
        }
    }

    private boolean offers(int lendingStationId, AskedLine line, Function<Integer, List<InventoryItem>> offeredIn) {
        var target =
                new LendingRequestItem(0, 0, line.inventoryId(), line.itemId(), line.artId(), 0, null, "").target();
        if (target == null || !ownsTarget(lendingStationId, target)) return false;
        Integer itemId = line.itemId();
        if (itemId != null) {
            var item = inventoryRepository.findItemById(itemId).orElse(null);
            return item != null
                    && agrees(line.inventoryId(), item.inventoryId())
                    && agrees(line.artId(), item.artId())
                    && offeredIn.apply(item.inventoryId()).stream().anyMatch(piece -> piece.id() == itemId);
        }
        Integer artId = line.artId();
        if (artId != null) {
            var art = artRepository.findById(artId).orElse(null);
            return art != null
                    && agrees(line.inventoryId(), art.inventoryId())
                    && offeredIn.apply(art.inventoryId()).stream().anyMatch(piece -> artId.equals(piece.artId()));
        }
        return !offeredIn.apply(Objects.requireNonNull(line.inventoryId())).isEmpty();
    }

    private static boolean agrees(@Nullable Integer asked, @Nullable Integer actual) {
        return asked == null || asked.equals(actual);
    }

    /**
     * One line of a request as the asking station wrote it, before any of its ids are trusted.
     *
     * @param inventoryId the inventory it names, or {@code null}
     * @param itemId      the piece it names, or {@code null}
     * @param artId       the kind it names, or {@code null}
     */
    public record AskedLine(
            @Nullable Integer inventoryId,
            @Nullable Integer itemId,
            @Nullable Integer artId) {}
}

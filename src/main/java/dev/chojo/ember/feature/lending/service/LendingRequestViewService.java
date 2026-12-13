/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.entity.LentOutItem;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.lending.repository.LoanDocumentRepository;
import dev.chojo.ember.feature.lending.repository.LoanDocumentRepository.AgreementMark;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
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
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A station's side of its lending requests: which requests it may see and act on, and each request,
 * line and message described with the names the screens show.
 *
 * <p>A request has two parties, the station asking and the station owning the gear. Either may read
 * it and talk about it; only the owner decides it and hands out the gear.
 */
@Singleton
public class LendingRequestViewService {
    private final LoanService loans;
    private final LendingRepository lendingRepository;
    private final StationRepository stationRepository;
    private final InventoryRepository inventoryRepository;
    private final StationMemberRepository stationMemberRepository;
    private final AccountRepository accountRepository;
    private final EventCrudService eventService;
    private final LoanDocumentRepository papers;
    private final LoanDepositRepository deposits;

    @Inject
    public LendingRequestViewService(
            LoanService loans,
            LendingRepository lendingRepository,
            StationRepository stationRepository,
            InventoryRepository inventoryRepository,
            StationMemberRepository stationMemberRepository,
            AccountRepository accountRepository,
            EventCrudService eventService,
            LoanDocumentRepository papers,
            LoanDepositRepository deposits) {
        this.loans = loans;
        this.lendingRepository = lendingRepository;
        this.stationRepository = stationRepository;
        this.inventoryRepository = inventoryRepository;
        this.stationMemberRepository = stationMemberRepository;
        this.accountRepository = accountRepository;
        this.eventService = eventService;
        this.papers = papers;
        this.deposits = deposits;
    }

    /**
     * The requests a station's member reads: all of the station's for a lending manager, only those
     * the station asked for otherwise.
     *
     * @param stationId the station
     * @param manager   whether the reader manages the station's lending
     * @return the requests, described
     */
    public List<LendingRequestResponse> requestsFor(int stationId, boolean manager) {
        UUID stationUid = stationRepository.requireUid(stationId);
        var requests = loans.findRequestsByStation(stationId).stream()
                .filter(r -> manager || Objects.equals(r.requestingStationUid(), stationUid))
                .toList();
        return describeAll(requests, stationId, stationUid, manager);
    }

    /**
     * Several requests as one station reads them, with what they share read once.
     *
     * @param requests         the requests
     * @param currentStationId the station viewing them
     * @param manager          whether the reader manages the station's lending
     * @return the requests, described, in the order given
     */
    public List<LendingRequestResponse> describeAll(
            List<LendingRequest> requests, int currentStationId, boolean manager) {
        return describeAll(requests, currentStationId, stationRepository.resolveUid(currentStationId), manager);
    }

    private List<LendingRequestResponse> describeAll(
            List<LendingRequest> requests, int stationId, @Nullable UUID stationUid, boolean manager) {
        var viewer = new Viewer(
                stationId,
                stationUid,
                manager,
                todayAt(stationId),
                loans.buildItemSummaries(requests),
                new HashMap<>(),
                agreementsOf(requests, stationUid),
                depositsOf(requests, stationUid));
        return requests.stream().map(r -> describe(r, viewer)).toList();
    }

    /**
     * Who reads a list of requests, with what is the same for every request of it read once.
     *
     * @param stationId  the station viewing
     * @param stationUid its uid, or {@code null} where it has none
     * @param manager    whether the reader manages the station's lending
     * @param today      the viewing station's day
     * @param summaries  the line summaries by request id
     * @param names      the station names read so far, by uid
     * @param agreements the current rental agreements of the viewing station's guest loans, by loan id
     * @param deposits   the deposits of the viewing station's loans to members and guests, by loan id
     */
    private record Viewer(
            int stationId,
            @Nullable UUID stationUid,
            boolean manager,
            LocalDate today,
            Map<Integer, String> summaries,
            Map<UUID, String> names,
            Map<Integer, AgreementMark> agreements,
            Map<Integer, LoanDeposit> deposits) {}

    /** The deposits of the loans to members and guests the station lends among some loans, read in one go. */
    private Map<Integer, LoanDeposit> depositsOf(List<LendingRequest> requests, @Nullable UUID stationUid) {
        if (stationUid == null) return Map.of();
        var borrowerLoans = requests.stream()
                .filter(request -> request.borrowerKind() != BorrowerKind.STATION)
                .filter(request -> stationUid.equals(request.owningStationUid()))
                .map(LendingRequest::id)
                .toList();
        return deposits.findAll(borrowerLoans);
    }

    /** The current rental agreements of the guest loans the station lends among some loans, read in one go. */
    private Map<Integer, AgreementMark> agreementsOf(List<LendingRequest> requests, @Nullable UUID stationUid) {
        if (stationUid == null) return Map.of();
        var guestLoans = requests.stream()
                .filter(request -> request.borrowerKind() == BorrowerKind.GUEST)
                .filter(request -> stationUid.equals(request.owningStationUid()))
                .map(LendingRequest::id)
                .toList();
        return papers.findAgreementMarks(guestLoans);
    }

    private String nameOf(UUID station, Viewer viewer) {
        return viewer.names().computeIfAbsent(station, uid -> loans.stationName(uid, viewer.stationId()));
    }

    /** Who borrows, by kind: the station by its name, a member or a guest by the name on the loan. */
    private String borrowerOf(LendingRequest request, Viewer viewer) {
        UUID station = request.requestingStationUid();
        return station != null ? nameOf(station, viewer) : loans.borrowerName(request, viewer.stationId());
    }

    private LocalDate todayAt(int stationId) {
        return StationFormat.today(stationRepository.findById(stationId).orElse(null));
    }

    /**
     * A request either party may read and act on.
     *
     * <p>A loan to a member or a guest has one station only, the lending one, and on the station's routes
     * only its lending managers reach it; the borrower reads their own loan on routes of their own. Any
     * other reader is refused as though there were no such loan.
     *
     * @param requestId the request
     * @param stationId the station asking
     * @param manager   whether the reader manages the station's lending
     * @return the request
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when there is none, the station is neither party,
     *                                                     or it is a loan to a member or a guest and the
     *                                                     reader no lending manager of its station
     */
    public LendingRequest requireParty(int requestId, int stationId, boolean manager) {
        var request = loans.findRequest(requestId)
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
        UUID stationUid = stationRepository.requireUid(stationId);
        if (!request.isParty(stationUid) || (!request.isStationLoan() && !manager)) {
            throw FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS.raise();
        }
        return request;
    }

    /**
     * A request the asking station may withdraw: its own, never one it lends.
     *
     * @param requestId the request
     * @param stationId the station asking
     * @return the request
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when there is none, the station is not a party, or
     *                                                     it is the lending station, whose decline is a
     *                                                     lending manager's
     */
    public LendingRequest requireBorrower(int requestId, int stationId) {
        var request = requireParty(requestId, stationId, false);
        if (request.owningStationUid().equals(stationRepository.requireUid(stationId))) {
            throw GeneralRefusal.ROUTE_PERMISSION_MISSING.raise();
        }
        return request;
    }

    /**
     * A request only the owning station may act on.
     *
     * @param requestId the request
     * @param stationId the station asking
     * @return the request
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when there is none or the station does not own the gear
     */
    public LendingRequest requireOwner(int requestId, int stationId) {
        var request = loans.findRequest(requestId)
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
        if (!request.owningStationUid().equals(stationRepository.requireUid(stationId))) {
            throw FederationRefusal.LENDING_NOT_THE_OWNING_STATION.raise();
        }
        return request;
    }

    /**
     * Whether the given uid is the station's own, which a station cannot borrow from.
     *
     * @param stationId  the station
     * @param stationUid the station the gear would come from
     * @return {@code true} when both are the same station
     */
    public boolean isOwnStation(int stationId, UUID stationUid) {
        return Objects.equals(stationRepository.resolveUid(stationId), stationUid);
    }

    /**
     * What the owning station sees the request is for: the appointment's name, and nothing else.
     *
     * <p>Copied here rather than resolved later, so a rename does not rewrite what was asked for and
     * nothing that is added to an appointment afterwards can travel with it.
     *
     * @param stationId the station asking
     * @param eventId   the appointment the list was collected for, or {@code null}
     * @return the name, or an empty string where there is no appointment or it is not this station's
     */
    public String occasionOf(int stationId, @Nullable Integer eventId) {
        if (eventId == null) return "";
        return eventService
                .findById(eventId)
                .filter(event -> event.stationId() == stationId)
                .map(StationEvent::name)
                .orElse("");
    }

    /**
     * A request with the names of both parties, whether the viewer owns the gear, a summary of the
     * lines, and whether it has run past its last day.
     *
     * <p>Overdue is read on the viewing station's day. The reminder goes out on the lending station's
     * day; a borrowing station on another instance does not know the lending station's time zone, so
     * each side reads its own, which differs by hours at most.
     *
     * @param request          the request
     * @param currentStationId the station viewing it
     * @param manager          whether the reader manages the station's lending, which decides the steps offered
     * @return the description
     */
    public LendingRequestResponse describe(LendingRequest request, int currentStationId, boolean manager) {
        return describe(
                request,
                new Viewer(
                        currentStationId,
                        stationRepository.resolveUid(currentStationId),
                        manager,
                        todayAt(currentStationId),
                        loans.buildItemSummaries(List.of(request)),
                        new HashMap<>(),
                        agreementsOf(List.of(request), stationRepository.resolveUid(currentStationId)),
                        depositsOf(List.of(request), stationRepository.resolveUid(currentStationId))));
    }

    private LendingRequestResponse describe(LendingRequest request, Viewer viewer) {
        String requestingName = borrowerOf(request, viewer);
        String owningName = nameOf(request.owningStationUid(), viewer);
        UUID currentStationUid = viewer.stationUid();
        boolean isOwner = Objects.equals(request.owningStationUid(), currentStationUid);
        boolean manager = viewer.manager();

        String itemSummary = viewer.summaries().getOrDefault(request.id(), "");

        boolean overdue = LendingReturnService.isOverdue(request, viewer.today());

        var agreement = isOwner && manager ? viewer.agreements().get(request.id()) : null;
        var deposit = isOwner && manager ? viewer.deposits().get(request.id()) : null;
        return new LendingRequestResponse(
                request,
                requestingName,
                owningName,
                isOwner,
                itemSummary,
                overdue,
                currentStationUid == null ? List.of() : LoanService.allowedSteps(request, currentStationUid, manager),
                agreement == null ? null : new AgreementMarkView(agreement.documentId(), agreement.signed()),
                deposit);
    }

    /**
     * The lines of a request, each with what it lends and the inventory that is found in.
     *
     * @param request the request
     * @return the lines, described
     */
    public List<EnrichedItem> describeItems(LendingRequest request) {
        var lines = loans.findRequestItems(request.id());
        var namer = loans.lineNamer(List.of(request), lines);
        return lines.stream()
                .map(item -> new EnrichedItem(item, namer.nameOf(request, item), namer.contextOf(request, item)))
                .toList();
    }

    /**
     * The pieces the owning station could hand out for each line of a request, the one a line
     * already names marked as preselected.
     *
     * @param requestId the request
     * @param stationId the owning station
     * @return one entry per assignable piece and line
     */
    public List<AvailableItemDetail> availableItems(int requestId, int stationId) {
        var result = new ArrayList<AvailableItemDetail>();
        for (var ri : loans.findRequestItems(requestId)) {
            Integer inventoryId = ri.inventoryId();
            if (inventoryId == null) continue;
            var inv = inventoryRepository.findById(inventoryId).orElse(null);
            if (inv == null) continue;
            Integer preselected = ri.itemId();
            Map<Integer, String> sizes = null;
            for (var item : loans.findAssignableItems(stationId, ri)) {
                String sizeName = null;
                Integer sizeId = item.sizeId();
                if (sizeId != null) {
                    if (sizes == null) {
                        sizes = inventoryRepository.findSizes(inventoryId).stream()
                                .collect(Collectors.toMap(InventorySize::id, InventorySize::label, (a, b) -> a));
                    }
                    sizeName = sizes.get(sizeId);
                }
                result.add(new AvailableItemDetail(
                        item.id(),
                        inventoryId,
                        inv.name(),
                        item.internalId(),
                        item.name(),
                        sizeName,
                        ri.id(),
                        preselected != null && preselected == item.id()));
            }
        }
        return result;
    }

    /**
     * A message with who wrote it. The member is looked up only where the station that wrote it is on
     * this instance: a member number written on another instance names somebody else here.
     *
     * @param msg              the message
     * @param viewingStationId the station reading it
     * @return the message, described
     */
    public EnrichedMessage describe(LendingMessage msg, int viewingStationId) {
        String senderName = null;
        boolean writtenHere =
                stationRepository.findHereByUid(msg.senderStationUid()).isPresent();
        Integer senderMemberId = msg.senderMemberId();
        if (!msg.isSystem() && senderMemberId != null && writtenHere) {
            senderName = stationMemberRepository
                    .findById(senderMemberId)
                    .map(m -> {
                        if (m.displayName() != null && !m.displayName().isBlank()) return m.displayName();
                        Integer accountId = m.accountId();
                        if (accountId != null) {
                            return accountRepository
                                    .findById(accountId)
                                    .map(a -> NameParts.of(a).called())
                                    .orElse(null);
                        }
                        return null;
                    })
                    .orElse(null);
        }
        return new EnrichedMessage(msg, senderName, loans.stationName(msg.senderStationUid(), viewingStationId));
    }

    /**
     * What of one of the station's inventories is out on loan right now.
     *
     * @param inventoryId the inventory
     * @param stationId   the owning station
     * @return the lines lent out from it, a loan to a member under what the member is called now
     */
    public List<LentOutItem> lentOut(int inventoryId, int stationId) {
        UUID stationUid = stationRepository.requireUid(stationId);
        return lendingRepository.findLentOutByInventory(inventoryId, stationUid).stream()
                .map(line -> {
                    Integer memberId = line.borrowerMemberId();
                    if (memberId == null) return line;
                    String name = loans.memberName(memberId);
                    return line.named(name == null || name.isBlank() ? line.requestingStationName() : name);
                })
                .toList();
    }

    /**
     * A request as one station reads it.
     *
     * @param requestingStationName who borrows: the borrowing station's name, or for a loan to a member
     *                              or a guest the name on the loan; the member is named by
     *                              {@code request.borrowerMemberId()} for a link to them
     * @param agreement             the current rental agreement of a guest loan the viewing station lends, or null
     *                              where it has none or another station reads the loan
     * @param deposit               the deposit of a loan to a member or a guest the viewing station lends and what
     *                              became of it, for its lending managers, or null where it asks none
     */
    public record LendingRequestResponse(
            LendingRequest request,
            String requestingStationName,
            String owningStationName,
            boolean isOwner,
            String itemSummary,
            boolean overdue,
            List<LendingStatus> allowedSteps,
            @Nullable AgreementMarkView agreement,
            @Nullable LoanDeposit deposit) {}

    /**
     * The current rental agreement of a loan as a list of loans marks it.
     *
     * @param documentId the agreement, which the loan's paperwork route opens
     * @param signed     whether the borrower signed it
     */
    public record AgreementMarkView(int documentId, boolean signed) {}

    public record EnrichedMessage(
            LendingMessage message, @Nullable String senderName, String senderStationName) {}

    /**
     * A line of a request as its page shows it.
     *
     * @param item          the line
     * @param name          what it lends: the piece, the kind or the inventory as a whole
     * @param inventoryName the inventory the piece or kind is found in, or {@code null} where the line asks for the
     *                      inventory as a whole or the inventory is not known here
     */
    public record EnrichedItem(
            LendingRequestItem item, String name, @Nullable String inventoryName) {}

    public record AvailableItemDetail(
            int itemId,
            int inventoryId,
            String inventoryName,
            @Nullable String internalId,
            String itemName,
            @Nullable String sizeName,
            int requestItemId,
            boolean preselected) {}
}

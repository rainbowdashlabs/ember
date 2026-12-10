/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.LendingMessageSent;
import dev.chojo.ember.event.events.LendingRequested;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingAccepted;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingLine;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingNotice;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingPiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingRequest;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingStatus;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.federation.transport.FederationServer;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.inventory.entity.BorrowedPiece;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.BorrowedGearService;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository.OfferedIds;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LoanRelay;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.lending.service.LoanService.RequestLine;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.StationLocationService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * Lending between stations over the federation: requests to and from partner stations, steps and
 * messages handed between the two copies of a request, and what a partner may ask for. Every change
 * to a loan itself is made through {@link LoanService}; this class carries it across.
 */
@Singleton
public class FederatedLendingService implements FederationServer, LoanRelay {
    private static final Logger log = LoggerFactory.getLogger(FederatedLendingService.class);

    private final LendingRepository repository;
    private final FederationTransport transport;
    private final FederationService federationService;
    private final StationRepository stationRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final InventoryShareService shareService;
    private final BorrowedGearService borrowedGearService;
    private final DomainEventBus eventBus;
    private final LoanService loans;

    @Inject
    public FederatedLendingService(
            LendingRepository repository,
            FederationTransport transport,
            FederationService federationService,
            StationRepository stationRepository,
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            InventoryShareService shareService,
            BorrowedGearService borrowedGearService,
            DomainEventBus eventBus,
            LoanService loans) {
        this.repository = repository;
        this.transport = transport;
        this.federationService = federationService;
        this.stationRepository = stationRepository;
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
        this.shareService = shareService;
        this.borrowedGearService = borrowedGearService;
        this.eventBus = eventBus;
        this.loans = loans;
    }

    /**
     * Registers what this station answers a lending partner: what it offers, requests for gear,
     * requests moving on, its half of a request's messages and word of a new one.
     */
    @Override
    public void serveOn(FederationEndpoints endpoints) {
        endpoints.<RemoteLendingRequest, RemoteLendingAccepted>serve(
                RemoteLendingRoutes.CREATE_REQUEST, (partner, params, body) -> serveRequest(partner, body));
        endpoints.<RemoteLendingStatus, Void>serve(RemoteLendingRoutes.CHANGE_STATUS, (partner, params, body) -> {
            serveStatus(partner, params.uuid("requestUid"), body);
            return null;
        });
        endpoints.serve(
                RemoteLendingRoutes.GET_MESSAGES,
                (partner, params, body) -> serveMessages(partner, params.uuid("requestUid")));
        endpoints.<RemoteLendingNotice, Void>serve(RemoteLendingRoutes.MESSAGE_NOTICE, (partner, params, body) -> {
            serveNotice(partner, params.uuid("requestUid"), body);
            return null;
        });
    }

    /**
     * Opens a request for gear at a partner station, with no lines yet.
     *
     * @see #createRequest(int, UUID, LocalDate, LocalDate, int, Integer, LocalDate, String, List)
     */
    public LendingRequest createRequest(
            int requestingStationId,
            int owningStationId,
            LocalDate dateFrom,
            LocalDate dateTo,
            int createdBy,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            String occasion) {
        return createRequest(
                requestingStationId,
                stationRepository.requireUid(owningStationId),
                dateFrom,
                dateTo,
                createdBy,
                eventId,
                eventDate,
                occasion,
                List.of());
    }

    /**
     * Opens a request for gear at a partner station, wherever the partner lives.
     *
     * <p>The occasion is a copy of the appointment's name rather than a link to it, deliberately: why
     * a request is being made is the question that decides a yes, and a title plus a window answers
     * it. Adding a field to an appointment must never quietly add it to a request.
     *
     * <p>The request is written down here and then handed to the lending station, which writes down
     * its own copy under the same identity. A lending station on this instance finds the request
     * already written and has nothing to add. One on another instance names the lines in its own
     * words, since its inventories are not here to name them; when it cannot be reached, the request
     * written here goes again and the refusal is passed on, so nobody is left holding a request the
     * other side never heard of.
     *
     * @param owningUid the station asked for the gear
     * @param eventId   the appointment the request was collected for, or {@code null}
     * @param eventDate the date of that appointment, or {@code null}
     * @param occasion  what to show the owning station the request is for
     * @param lines     what is asked for
     */
    public LendingRequest createRequest(
            int requestingStationId,
            UUID owningUid,
            LocalDate dateFrom,
            LocalDate dateTo,
            int createdBy,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            String occasion,
            List<RequestLine> lines) {
        if (dateTo.isBefore(dateFrom)) throw FederationRefusal.LENDING_WINDOW_BACKWARDS.raise();
        UUID requestingUid = stationRepository.requireUid(requestingStationId);
        var partner = requireLendingPartner(requestingStationId, owningUid);
        Integer lendingStationHere = loans.stationHere(owningUid);
        if (lendingStationHere != null) {
            requireOffered(
                    lendingStationHere,
                    requestingUid,
                    lines.stream()
                            .map(line -> new AskedLine(line.inventoryId(), line.itemId(), line.artId()))
                            .toList());
        }
        var request = repository.createRequest(
                UUID.randomUUID(), requestingUid, owningUid, dateFrom, dateTo, createdBy, eventId, eventDate, occasion);
        for (var line : lines) {
            if (lendingStationHere != null) {
                repository.addRequestItem(
                        request.id(), line.inventoryId(), line.itemId(), line.artId(), line.quantity(), line.needId());
            } else {
                repository.addRequestItem(
                        request.id(),
                        null,
                        null,
                        null,
                        line.quantity(),
                        line.needId(),
                        new OfferedIds(line.inventoryId(), line.artId(), line.itemId()));
            }
        }
        var sent = new RemoteLendingRequest(
                request.uid(),
                dateFrom,
                dateTo,
                occasion,
                lines.stream()
                        .map(line ->
                                new RemoteLendingLine(line.inventoryId(), line.itemId(), line.artId(), line.quantity()))
                        .toList());
        RemoteLendingAccepted accepted;
        try {
            accepted =
                    transport.send(partner, RemoteLendingRoutes.CREATE_REQUEST.at(), sent, RemoteLendingAccepted.class);
        } catch (RuntimeException e) {
            repository.deleteRequest(request.uid());
            throw e;
        }
        if (lendingStationHere == null) repository.labelItems(request.id(), accepted.labels());
        eventBus.publish(new LendingRequested(
                requestingStationId,
                lendingStationHere == null ? 0 : lendingStationHere,
                request.id(),
                loans.stationName(requestingStationId),
                loans.buildItemSummary(request)));
        log.info(
                "Created lending request {} from station {} to station {}",
                request.id(),
                requestingStationId,
                owningUid);
        return request;
    }

    /**
     * Refuses a request aimed at a station this one does not lend with.
     *
     * <p>Two things are asked here, and neither was asked before: whether the stations are federated
     * at all, and whether lending is switched on for that partnership. Somebody who turns lending off
     * for a partner meant it, so that partner stops asking as well as stops browsing.
     *
     * @param requestingStationId the station asking for gear
     * @param owningUid           the station it wants the gear from
     * @return the partnership the request travels along
     * @throws RefusalResponse when the two stations do not lend with each other
     */
    private FederationPartner requireLendingPartner(int requestingStationId, UUID owningUid) {
        var partner = lendingPartnerOf(requestingStationId, owningUid);
        if (partner == null) throw FederationRefusal.LENDING_PARTNER_DOES_NOT_LEND.raise();
        return partner;
    }

    /**
     * The active partnership two stations lend along, which is the one rule every lending question
     * asks first: the catalog, the request list and every request.
     *
     * @param stationId        the station asking
     * @param partnerStationUid the station it wants to borrow from
     * @return the partnership, or {@code null} when the two are not partners or lending is off for it
     */
    @Nullable
    public FederationPartner lendingPartnerOf(int stationId, UUID partnerStationUid) {
        var partner = findPartnerForStation(stationId, partnerStationUid);
        return partner != null && lendsWith(partner) ? partner : null;
    }

    /**
     * Writes down a partner's request for this station's gear.
     *
     * <p>A request this instance already holds is the one row two stations of this instance share,
     * and nothing is added to it. Otherwise every line has to name gear of this station, and the
     * request is kept as this station's copy of the partner's request.
     *
     * @param partner the partnership the request arrived on
     * @param body    the request
     * @return what this station calls each line
     */
    public RemoteLendingAccepted serveRequest(ServingPartner partner, RemoteLendingRequest body) {
        UUID lendingUid = stationRepository.requireUid(partner.servingStationId());
        var known = repository.findRequestByUid(body.uid());
        if (known.isPresent()) {
            var request = known.get();
            if (!request.isStationLoan()
                    || !lendingUid.equals(request.owningStationUid())
                    || !partner.askingStationUid().equals(request.requestingStationUid())) {
                throw FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS.raise();
            }
            return new RemoteLendingAccepted(labelsOf(request.id()));
        }
        LocalDate dateFrom = body.dateFrom();
        if (dateFrom == null) throw FederationRefusal.LENDING_FIRST_DAY_MISSING.raise();
        LocalDate dateTo = Objects.requireNonNullElse(body.dateTo(), dateFrom);
        if (dateTo.isBefore(dateFrom)) throw FederationRefusal.LENDING_WINDOW_BACKWARDS.raise();
        var lines = body.lines() == null ? List.<RemoteLendingLine>of() : body.lines();
        requireOffered(
                partner.servingStationId(),
                partner.askingStationUid(),
                lines.stream()
                        .map(line -> new AskedLine(line.inventoryId(), line.itemId(), line.artId()))
                        .toList());
        var request = repository.createRequest(
                body.uid(),
                partner.askingStationUid(),
                lendingUid,
                dateFrom,
                dateTo,
                null,
                null,
                null,
                body.occasion());
        for (var line : lines) {
            repository.addRequestItem(
                    request.id(), line.inventoryId(), line.itemId(), line.artId(), line.quantity(), null);
        }
        eventBus.publish(new LendingRequested(
                0, partner.servingStationId(), request.id(), partnerName(partner), loans.buildItemSummary(request)));
        log.info("Wrote down lending request {} of partner {}", request.id(), partner.partnerId());
        return new RemoteLendingAccepted(labelsOf(request.id()));
    }

    private List<String> labelsOf(int requestId) {
        return repository.findItemsByRequest(requestId).stream()
                .map(loans::lineLabel)
                .toList();
    }

    private String partnerName(ServingPartner partner) {
        return FederationDisplayNames.partnerName(stationRepository, partner.row(), "?");
    }

    /**
     * The request both stations of a partnership share, as this instance holds it.
     *
     * @param partner the partnership the call arrived on
     * @param uid     the request's identity between the two stations
     * <p>A loan to a member or a guest is no partner's business: it is refused as though it did not
     * exist, so a partner cannot even learn that there is one.
     *
     * @return this instance's copy, refused alike when missing, when the two are not its parties and when
     * it is not a loan between stations
     */
    private LendingRequest sharedRequest(ServingPartner partner, UUID uid) {
        UUID servingUid = stationRepository.requireUid(partner.servingStationId());
        return repository
                .findRequestByUid(uid)
                .filter(LendingRequest::isStationLoan)
                .filter(request -> request.isParty(servingUid) && request.isParty(partner.askingStationUid()))
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
    }

    /**
     * Whether lending is switched on for a partnership. This is the coarsest of the questions asked
     * before anything is offered or requested, and it is the one every other federated feature
     * already asks of its own capability.
     *
     * @param partner the partnership seen from the asking station
     * @return {@code true} when gear may travel along it
     */
    boolean lendsWith(FederationPartner partner) {
        return federationService.hasCapability(partner, CapabilityType.INVENTORY_LEND, Direction.IMPORT);
    }

    /**
     * A request moved on by the partner station, made on this instance's copy.
     *
     * <p>Only the lending station agrees to a request and hands the gear over; either of the two may
     * decline, give back or close it. A change this copy already shows is the one row two stations of
     * this instance share, and nothing further happens. Gear handed over by a lending station on
     * another instance is written down here from the pieces it lists.
     *
     * <p>A step of the lending station reaches a copy that is behind on the lending station's path
     * (a message that came late or never) and moves it straight there; a close from the lending station
     * takes gear the copy still shows as out back first.
     *
     * @param partner the partnership the change arrived on
     * @param uid     the request's identity between the two stations
     * @param body    what it moved to
     */
    public void serveStatus(ServingPartner partner, UUID uid, RemoteLendingStatus body) {
        var request = sharedRequest(partner, uid);
        if (body.status().lenderOnly() && !request.owningStationUid().equals(partner.askingStationUid())) {
            throw FederationRefusal.LENDING_NOT_THE_OWNING_STATION.raise();
        }
        if (request.status() == body.status()) return;
        boolean fromLender = request.owningStationUid().equals(partner.askingStationUid());
        if (fromLender && body.status() == LendingStatus.CLOSED && request.status() == LendingStatus.LENT) {
            serveStatus(partner, uid, new RemoteLendingStatus(LendingStatus.RETURNED, null));
            request = sharedRequest(partner, uid);
        }
        var catchUp = LendingStatus.catchUpFrom(body.status());
        if (catchUp.contains(request.status())) {
            if (!repository.moveStatus(request.id(), catchUp, body.status())) {
                throw FederationRefusal.LENDING_STEP_NOT_ALLOWED.raise();
            }
        } else {
            LoanService.requireStep(request, body.status(), partner.askingStationUid());
            if (!repository.moveStatus(request.id(), body.status())) {
                throw FederationRefusal.LENDING_STEP_NOT_ALLOWED.raise();
            }
        }
        loans.applyConsequences(request, body.status());
        if (body.status() == LendingStatus.LENT) receiveHandedOver(request, body.handedOver());
        loans.publishStatusChange(request, 0, partnerName(partner), partner.servingStationId(), body.status());
        log.info("Lending request {} moved to {} by partner {}", request.id(), body.status(), partner.partnerId());
    }

    /**
     * Writes down the gear a lending station on another instance handed over, at the borrowing
     * station of this instance. The pieces name their line by its position, which both copies of
     * a request share. A piece the lending station listed without a name is written down under the
     * label of its line, since every piece here has a name and the request has already moved on.
     *
     * @param request the borrowing station's copy of the request
     * @param pieces  what the lending station listed
     */
    private void receiveHandedOver(LendingRequest request, List<RemoteLendingPiece> pieces) {
        UUID borrowingStation = request.requestingStationUid();
        if (borrowingStation == null) return;
        Integer borrower = loans.stationHere(borrowingStation);
        if (borrower == null || pieces.isEmpty() || loans.stationHere(request.owningStationUid()) != null) return;
        var lines = repository.findItemsByRequest(request.id());
        var byLine = new LinkedHashMap<Integer, List<BorrowedPiece>>();
        for (var piece : pieces) {
            if (piece.line() < 0 || piece.line() >= lines.size()) continue;
            String sent = piece.name();
            String name =
                    sent == null || sent.isBlank() ? lines.get(piece.line()).label() : sent;
            byLine.computeIfAbsent(piece.line(), line -> new ArrayList<>())
                    .add(BorrowedPiece.named(piece.internalId(), name));
        }
        byLine.forEach((position, linePieces) -> borrowedGearService.handOver(
                linePieces,
                request.owningStationUid(),
                null,
                borrower,
                lines.get(position).id()));
    }

    /**
     * Word from the partner station that it wrote on a request, passed on to this station's managers.
     *
     * <p>A partner on this instance has notified them itself when it wrote the message, so only word
     * from another instance is passed on.
     *
     * @param partner the partnership the word arrived on
     * @param uid     the request's identity between the two stations
     * @param body    who wrote
     */
    public void serveNotice(ServingPartner partner, UUID uid, RemoteLendingNotice body) {
        var request = sharedRequest(partner, uid);
        if (stationRepository.findHereByUid(partner.askingStationUid()).isPresent()) return;
        eventBus.publish(new LendingMessageSent(
                0, partner.servingStationId(), request.id(), partnerName(partner), body.senderName()));
    }

    /**
     * The messages this station wrote on a lending request, for the partner on the other side of
     * that request.
     *
     * <p>Being a partner of this station is not the same as being a party to one of its lending
     * negotiations. Without asking whose request it is, one partner would read what this station
     * sent to another: what was asked for, what was refused, and when.
     *
     * @param partner the partnership the request arrived on
     * @param uid     the request's identity between the two stations
     * @return the messages this station wrote on it
     */
    public List<LendingMessage> serveMessages(ServingPartner partner, UUID uid) {
        var request = sharedRequest(partner, uid);
        return repository.findLocalMessages(request.id(), stationRepository.requireUid(partner.servingStationId()));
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
     * @param askingUid        the station asking
     * @param lines            the lines as asked for
     * @throws RefusalResponse when one line names gear that is not offered
     */
    private void requireOffered(int lendingStationId, UUID askingUid, List<AskedLine> lines) {
        if (lines.isEmpty()) return;
        var policy = shareService.policyFor(lendingStationId, askingUid);
        var lendable = loans.lendableBy(lendingStationId);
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
        if (target == null || !loans.ownsTarget(lendingStationId, target)) return false;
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
    private record AskedLine(
            @Nullable Integer inventoryId,
            @Nullable Integer itemId,
            @Nullable Integer artId) {}

    @Nullable
    FederationPartner findPartnerForStation(int localStationId, UUID partnerStationUid) {
        var partners = federationService.findPartners(localStationId);
        for (var p : partners) {
            if (Objects.equals(p.partnerStationId(), partnerStationUid)
                    && p.status() == FederationPartner.FederationStatus.ACTIVE) {
                return p;
            }
        }
        return null;
    }

    /**
     * The great-circle distance from a station to a partner station on this instance, computed here so
     * the partner never has to give its coordinates away.
     *
     * @param local             the asking station, or {@code null}
     * @param partnerStationUid the partner station
     * @return the distance in kilometres, or {@code null} where either station gives no location
     */
    @Nullable
    Double distanceKm(@Nullable Station local, UUID partnerStationUid) {
        if (local == null || local.latitude() == null || local.longitude() == null) return null;
        var partner = stationRepository.findHereByUid(partnerStationUid).orElse(null);
        if (partner == null || partner.latitude() == null || partner.longitude() == null) return null;
        return StationLocationService.distanceKm(
                local.latitude().doubleValue(),
                local.longitude().doubleValue(),
                partner.latitude().doubleValue(),
                partner.longitude().doubleValue());
    }

    /**
     * Asks the lending station on another instance to agree to a borrowing station's withdraw before
     * it stands. Only a lending station elsewhere is asked: one on this instance shares the row and has
     * nothing to agree to, and the other instance checks the step against its own copy, which refuses
     * once the gear is out.
     */
    @Override
    public boolean confirmStep(
            int stationId, LendingRequest before, LendingStatus status, @Nullable String reason, boolean lender) {
        if (lender || status != LendingStatus.DECLINED || loans.stationHere(before.owningStationUid()) != null) {
            return false;
        }
        var partner = partnerAcross(stationId, before);
        if (partner == null) return false;
        transport.deliver(
                partner,
                RemoteLendingRoutes.CHANGE_STATUS.at(before.uid()),
                new RemoteLendingStatus(LendingStatus.DECLINED, reason, List.of()));
        return true;
    }

    /** Hands a step to the other station of the request, wherever it lives. */
    @Override
    public void announceStep(
            int stationId,
            LendingRequest request,
            LendingStatus status,
            @Nullable String reason,
            List<RemoteLendingPiece> handedOver) {
        var partner = partnerAcross(stationId, request);
        if (partner == null) return;
        transport.notify(
                partner,
                RemoteLendingRoutes.CHANGE_STATUS.at(request.uid()),
                new RemoteLendingStatus(status, reason, handedOver));
    }

    /** Lets the other station of the request know that somebody wrote on it. */
    @Override
    public void announceMessage(int senderStationId, LendingRequest request, String senderName) {
        var partner = partnerAcross(senderStationId, request);
        if (partner == null) return;
        transport.notify(
                partner, RemoteLendingRoutes.MESSAGE_NOTICE.at(request.uid()), new RemoteLendingNotice(senderName));
    }

    /**
     * The partnership to the station on the other side of a loan between stations.
     *
     * @param stationId the station of the loan asking
     * @param request   the loan
     * @return the active partnership, or {@code null} where the loan has no other station or the two are
     * not partners
     */
    private @Nullable FederationPartner partnerAcross(int stationId, LendingRequest request) {
        if (!request.isStationLoan()) return null;
        UUID other = request.otherParty(stationRepository.requireUid(stationId));
        return other == null ? null : findPartnerForStation(stationId, other);
    }

    /** The name this station knows a partner station by, or {@code null} where it is no partner. */
    @Override
    public @Nullable String partnerStationName(int viewingStationId, UUID stationUid) {
        var partner = findPartnerForStation(viewingStationId, stationUid);
        return partner == null ? null : FederationDisplayNames.partnerName(stationRepository, partner, "Unknown");
    }

    /**
     * The messages the other station wrote on a request. Each station only stores the messages it
     * sent, so they are asked of the partner through the transport, which is the same question wherever
     * the partner lives. A partner no longer held as active contributes nothing.
     */
    @Override
    public List<LendingMessage> partnerMessages(int localStationId, LendingRequest request) {
        var partner = partnerAcross(localStationId, request);
        if (partner == null) return List.of();
        return transport.getList(partner, RemoteLendingRoutes.GET_MESSAGES.at(request.uid()), LendingMessage.class);
    }
}

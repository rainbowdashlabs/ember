/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.events.repository.EventRegistrationRepository;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.finance.service.FinanceTodos;
import dev.chojo.ember.feature.generator.service.SelfServiceDocumentService;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.inventory.service.ItemMovementService;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import dev.chojo.ember.feature.lostandfound.repository.LostAndFoundRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldChangeRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.notifications.entity.Recipient;
import dev.chojo.ember.feature.notifications.service.NotificationInbox;
import dev.chojo.ember.feature.procedure.service.ProcedureService;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.waitinglist.repository.WaitingListRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Set;

@Singleton
public class SidebarCountService {
    private final NotificationInbox notificationInbox;
    private final RequirementsService requirementsService;
    private final ProfileFieldChangeRepository profileFieldChangeRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final LendingRepository lendingRepository;
    private final LendingCartRepository lendingCartRepository;
    private final FederationRepository federationRepository;
    private final WaitingListRepository waitingListRepository;
    private final LostAndFoundRepository lostAndFoundRepository;
    private final StationRepository stationRepository;
    private final InventoryService inventoryService;
    private final ItemMovementService movementService;
    private final ProcedureService procedureService;
    private final StationMemberService stationMemberService;
    private final GuardianPolicy guardians;
    private final EventCategoryService eventCategories;
    private final SelfServiceDocumentService selfServiceDocuments;
    private final FinanceTodos financeTodos;
    private final MemberLoanService memberLoans;

    @Inject
    public SidebarCountService(
            NotificationInbox notificationInbox,
            RequirementsService requirementsService,
            ProfileFieldChangeRepository profileFieldChangeRepository,
            EventRegistrationRepository eventRegistrationRepository,
            LendingRepository lendingRepository,
            LendingCartRepository lendingCartRepository,
            FederationRepository federationRepository,
            WaitingListRepository waitingListRepository,
            LostAndFoundRepository lostAndFoundRepository,
            StationRepository stationRepository,
            InventoryService inventoryService,
            ItemMovementService movementService,
            ProcedureService procedureService,
            StationMemberService stationMemberService,
            GuardianPolicy guardians,
            EventCategoryService eventCategories,
            SelfServiceDocumentService selfServiceDocuments,
            FinanceTodos financeTodos,
            MemberLoanService memberLoans) {
        this.eventCategories = eventCategories;
        this.notificationInbox = notificationInbox;
        this.requirementsService = requirementsService;
        this.profileFieldChangeRepository = profileFieldChangeRepository;
        this.eventRegistrationRepository = eventRegistrationRepository;
        this.lendingRepository = lendingRepository;
        this.lendingCartRepository = lendingCartRepository;
        this.federationRepository = federationRepository;
        this.waitingListRepository = waitingListRepository;
        this.lostAndFoundRepository = lostAndFoundRepository;
        this.stationRepository = stationRepository;
        this.inventoryService = inventoryService;
        this.movementService = movementService;
        this.procedureService = procedureService;
        this.stationMemberService = stationMemberService;
        this.guardians = guardians;
        this.selfServiceDocuments = selfServiceDocuments;
        this.financeTodos = financeTodos;
        this.memberLoans = memberLoans;
    }

    public SidebarCounts getCounts(StationSession session) {
        int stationId = session.stationId();
        int memberId = session.member().id();
        var roles = session.user().permissions();

        int notifications = notificationInbox.countUnread(Recipient.stationMember(memberId));

        int requirements = requirementsService.countPending(
                memberId, stationId, roles.stream().map(Enum::name).toList());

        int pendingChanges = 0;
        if (roles.contains(StationPermission.MEMBER_MANAGER) || roles.contains(StationPermission.MEMBER_GUARDIAN)) {
            pendingChanges = profileFieldChangeRepository.countPendingChanges(stationId, memberId);
        }

        int pendingRegistrations = pendingRegistrations(stationId, memberId, roles);

        int lendingRequests = 0;
        if (roles.contains(StationPermission.INVENTORY_MANAGER)
                && roles.contains(StationPermission.STATION_FEDERATION)) {
            lendingRequests = lendingRepository.countActionableRequests(stationRepository.requireUid(stationId));
        }

        int lendingCart = 0;
        if (roles.contains(StationPermission.INVENTORY_LENDING_REQUEST)) {
            lendingCart = lendingCartRepository.countLines(CartOwner.station(stationId));
        }

        int ownLoans = 0;
        if (roles.contains(StationPermission.INVENTORY_LENDING_MEMBER)) {
            ownLoans = memberLoans.countOpenOwnLoans(stationId, memberId);
        }

        int federationRequests = 0;
        if (roles.contains(StationPermission.STATION_FEDERATION)) {
            federationRequests = federationRepository.countPendingRequests(stationRepository.requireUid(stationId));
        }

        // TODO: count open events; the sidebar shows 0 until the query exists.
        int openEvents = 0;

        int waitingListEntries = 0;
        if (roles.contains(StationPermission.WAITLIST_READ)) {
            waitingListEntries = waitingListRepository.countUnseenEntries(stationId, memberId);
        }

        int lostAndFoundPending = 0;
        if (roles.contains(StationPermission.LOST_AND_FOUND_MANAGER)) {
            lostAndFoundPending = lostAndFoundRepository.countClaimedNotProvided(stationId);
        }

        int myInventoryCount = myInventoryCount(memberId, roles.contains(StationPermission.MEMBER_GUARDIAN));

        int openMovements = 0;
        if (roles.contains(StationPermission.INVENTORY_EDIT)) {
            openMovements = movementService.countOpenByStation(stationId);
        }

        int procedureCount;
        if (roles.contains(StationPermission.PROCEDURE_EDIT)) {
            procedureCount = procedureService.countOpenByStation(stationId);
        } else {
            procedureCount = procedureService.countOpenRunByWithAvailableItems(stationId, memberId)
                    + procedureService.countOpenPublicAboutNotRunBy(
                            stationId, memberId, guardians.householdOf(memberId));
        }

        var finance = financeTodos.countsOf(session);

        return new SidebarCounts(
                notifications,
                requirements,
                pendingChanges,
                pendingRegistrations,
                lendingRequests,
                lendingCart,
                ownLoans,
                federationRequests,
                openEvents,
                waitingListEntries,
                lostAndFoundPending,
                myInventoryCount,
                openMovements,
                procedureCount,
                selfServiceDocuments.countOffered(session),
                finance.invoices(),
                finance.reimbursements(),
                finance.own());
    }

    /**
     * The member's own item count. A guardian who owns nothing still gets a non-zero count as soon as
     * one of their managed members owns something, so the entry shows for them.
     */
    private int myInventoryCount(int memberId, boolean guardian) {
        int own = inventoryService.countItemsByMember(memberId);
        if (own > 0 || !guardian) return own;
        for (var managed : stationMemberService.findManaged(memberId)) {
            if (inventoryService.countItemsByMember(managed.id()) > 0) return 1;
        }
        return 0;
    }

    public record SidebarCounts(
            int notifications,
            int requirements,
            int pendingChanges,
            int pendingRegistrations,
            int lendingRequests,
            /** The lines in the station's cart of gear to borrow from partners. */
            int lendingCart,
            /** The open loans the reader and the members in their care borrow from the station. */
            int ownLoans,
            int federationRequests,
            int openEvents,
            int waitingListEntries,
            int lostAndFoundPending,
            int myInventoryCount,
            /** The station's movements that are still walking a chain, whatever they are for. */
            int openMovements,
            int procedureCount,
            /** The documents the reader may generate for themselves and the members in their care. */
            int selfServiceDocuments,
            /** The invoices in the finance inbox to sort and the incoming invoices to pay soon. */
            int financeInvoices,
            /** The reimbursements waiting to be sorted, approved or paid by the reader. */
            int financeReimbursements,
            /** The open amounts the reader and the members in their care owe. */
            int financeOwn) {}

    /**
     * The sign-ups waiting for the reader's decision: the whole station's for whoever runs events or handles
     * every sign-up, those of the categories they manage for a category manager, none for anybody else.
     */
    private int pendingRegistrations(int stationId, int memberId, Set<StationPermission> roles) {
        if (roles.contains(StationPermission.EVENT_MANAGER) || roles.contains(StationPermission.EVENT_REGISTRATION)) {
            return eventRegistrationRepository.countPendingByStation(stationId);
        }
        var managed = eventCategories.managedBy(stationId, memberId);
        if (managed.isEmpty()) return 0;
        return eventRegistrationRepository.countPendingByStationInCategories(stationId, managed);
    }
}

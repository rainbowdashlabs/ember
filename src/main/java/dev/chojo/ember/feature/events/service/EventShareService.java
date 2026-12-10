/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.AppointmentOwner;
import dev.chojo.ember.feature.events.entity.EventFederationShare;
import dev.chojo.ember.feature.events.entity.PlacesKind;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.generator.service.EventRequirementService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * How this station shares its own appointments with partner stations: the share and its targets, what
 * each partner was given to decide, and the names partners' members are shown under here.
 *
 * <p>What each partner was given goes with the share: an arrangement with a partner the share no longer
 * covers is dropped in the same transaction ({@link PartnerPlacesService#retainSharedWith}).
 *
 * <p>Every share of an appointment on its own is written here, whether a manager shares it, a cluster
 * shares it on its own or the demo seeds it, and the share and its targets are written as one. The parts
 * of an event group are shared with their event group, which writes their shares itself. Which appointments a
 * serving partner may see is answered here too, for every serving function that holds a partner to
 * them.
 */
@Singleton
public class EventShareService {
    private static final Logger log = LoggerFactory.getLogger(EventShareService.class);

    private final EventFederationRepository federationRepository;
    private final EventSharingGuards sharingGuards;
    private final EventRequirementService requirements;
    private final PartnerPlacesService places;
    private final ShareGroupTargets groupTargets;

    @Inject
    public EventShareService(
            EventFederationRepository federationRepository,
            EventSharingGuards sharingGuards,
            EventRequirementService requirements,
            PartnerPlacesService places,
            ShareGroupTargets groupTargets) {
        this.federationRepository = federationRepository;
        this.sharingGuards = sharingGuards;
        this.requirements = requirements;
        this.places = places;
        this.groupTargets = groupTargets;
    }

    /**
     * Hands one of this station's appointments to partner stations, after asking whether it may be.
     *
     * <p>A part of an event group is shared with its event group and not on its own. An appointment that
     * not every member here may know about is not handed over: its audiences name groups, tags and members
     * of this station, none of which mean anything at the partner, so a shared appointment would stand
     * open to everybody there, the opposite of what restricting it meant. Nor is one whose documents to
     * bring partners could not sign alike: such a document names a person, or reads differently for some
     * members, and the partner's members would each need their own.
     *
     * @param event      the appointment, already checked to be the station's
     * @param scope      every partner, or the ones named
     * @param partnerIds the partners named, used when the scope is {@link ShareScope#SPECIFIC}
     * @return the share as written
     */
    public EventFederationShare share(StationEvent event, ShareScope scope, List<Integer> partnerIds) {
        return share(event, scope, partnerIds, List.of());
    }

    /**
     * Hands one of this station's appointments to partner stations and federation groups, after asking
     * whether it may be, as {@link #share(StationEvent, ShareScope, List)} does.
     *
     * @param event      the appointment, already checked to be the station's
     * @param scope      every partner, or the ones named
     * @param partnerIds the partners named, used when the scope is {@link ShareScope#SPECIFIC}
     * @param groupUids  the federation groups named, used when the scope is {@link ShareScope#SPECIFIC}
     * @return the share as written
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station is no member of a group named
     */
    public EventFederationShare share(
            StationEvent event, ShareScope scope, List<Integer> partnerIds, @Nullable Collection<UUID> groupUids) {
        var groupIds = scope == ShareScope.SPECIFIC
                ? groupTargets.resolve(event.stationId(), groupUids, storedGroups(event.id()))
                : List.<Integer>of();
        return Transactions.call(() -> {
            sharingGuards.requireSharedOnItsOwn(event.id());
            if (event.restricted()) {
                throw EventRefusal.RESTRICTED_EVENT_NOT_SHARED.raise();
            }
            requirements.requireShareable(event.id());
            return setShare(event.id(), scope, partnerIds, groupIds);
        });
    }

    /**
     * Writes the share of an appointment and its targets as one, without asking whether it may be shared,
     * and drops what partners the share no longer names were given.
     * For the callers that decided that already, such as a cluster sharing every appointment of its
     * stations.
     *
     * @param eventId    the event ID
     * @param scope      the sharing scope
     * @param partnerIds the partner IDs to target (used when scope is SPECIFIC)
     * @return the created or updated share
     */
    public EventFederationShare setShare(int eventId, ShareScope scope, List<Integer> partnerIds) {
        return setShare(eventId, scope, partnerIds, List.of());
    }

    /**
     * Writes the share of an appointment with its partners and federation groups as one, as
     * {@link #setShare(int, ShareScope, List)} does.
     *
     * @param eventId    the event ID
     * @param scope      the sharing scope
     * @param partnerIds the partner IDs to target (used when scope is SPECIFIC)
     * @param groupIds   the local ids of the federation groups to target, already checked to have the station
     *                   as a member (used when scope is SPECIFIC)
     * @return the created or updated share
     */
    public EventFederationShare setShare(
            int eventId, ShareScope scope, List<Integer> partnerIds, List<Integer> groupIds) {
        var groups = scope == ShareScope.SPECIFIC ? groupIds : List.<Integer>of();
        var share = Transactions.call(() -> {
            places.lockOwner(PlacesKind.APPOINTMENT, eventId);
            var written = federationRepository.setShare(eventId, scope);
            federationRepository.setShareTargets(written.id(), partnerIds);
            federationRepository.setShareGroups(AppointmentOwner.EVENT, written.id(), groups);
            places.retainSharedWith(PlacesKind.APPOINTMENT, eventId, scope, partnerIds, groups);
            return written;
        });
        log.info(
                "Set federation share for event {} (scope {}, {} partner(s), {} group(s))",
                eventId,
                scope,
                partnerIds.size(),
                groups.size());
        return share;
    }

    /**
     * Removes federation sharing for an event, and with it what each partner was given.
     *
     * @param eventId the event ID
     */
    public void removeShare(int eventId) {
        Transactions.run(() -> {
            places.lockOwner(PlacesKind.APPOINTMENT, eventId);
            federationRepository.removeShare(eventId);
            places.retainSharedWith(PlacesKind.APPOINTMENT, eventId, null, List.of(), List.of());
        });
        log.info("Removed federation share for event {}", eventId);
    }

    /**
     * Finds the federation share configuration for an event.
     *
     * @param eventId the event ID
     * @return the share, if configured
     */
    public Optional<EventFederationShare> findShareByEvent(int eventId) {
        return federationRepository.findShareByEvent(eventId);
    }

    /**
     * Retrieves the partner IDs targeted by a share.
     *
     * @param shareId the share ID
     * @return the list of partner IDs
     */
    public List<Integer> findShareTargets(int shareId) {
        return federationRepository.findShareTargets(shareId);
    }

    private List<UUID> storedGroups(int eventId) {
        return federationRepository
                .findShareByEvent(eventId)
                .map(share -> federationRepository.findShareGroups(AppointmentOwner.EVENT, share.id()))
                .orElse(List.of());
    }

    /**
     * The federation groups a share is aimed at.
     *
     * @param shareId the share ID
     * @return the group uids
     */
    public List<UUID> findShareGroups(int shareId) {
        return federationRepository.findShareGroups(AppointmentOwner.EVENT, shareId);
    }

    /**
     * The appointments this station shares with the partner a request arrived on, each with the federation
     * groups its share is aimed at that hold the pair.
     *
     * @param partner the partnership the request arrived on
     * @return the group uids per shared appointment
     */
    public Map<Integer, List<UUID>> sharedWithGroups(ServingPartner partner) {
        return federationRepository.findSharedEventGroups(partner.partnerId(), partner.servingStationId());
    }

    /**
     * Finds event IDs shared with a partner for a given station.
     *
     * @param partnerId the federation partner ID
     * @param stationId the station ID
     * @return the list of shared event IDs
     */
    public List<Integer> findSharedEventIds(int partnerId, int stationId) {
        return federationRepository.findSharedEventIds(partnerId, stationId);
    }

    /**
     * Confirms the partner is allowed to see the given event, i.e. it is in the set this station
     * shares with that partner. Guards every read and write so a partner cannot address
     * never-federated events by enumerating ids.
     *
     * @param partner the partnership the request arrived on
     * @param eventId the appointment it names
     */
    public void requireSharedWith(ServingPartner partner, int eventId) {
        if (!sharedWith(partner).contains(eventId)) {
            throw EventRefusal.EVENT_NOT_SHARED_WITH_PARTNER.raise();
        }
    }

    /**
     * The appointments this station shares with the partner a request arrived on.
     *
     * @param partner the partnership the request arrived on
     * @return the ids of the appointments shared with it
     */
    public List<Integer> sharedWith(ServingPartner partner) {
        return findSharedEventIds(partner.partnerId(), partner.servingStationId());
    }

    /**
     * Caches the display name for a federated member.
     *
     * @param partnerId      the federation partner ID
     * @param remoteMemberId the remote member UUID
     * @param displayName    the display name to cache
     */
    public void cacheName(int partnerId, UUID remoteMemberId, String displayName) {
        federationRepository.cacheName(partnerId, remoteMemberId, displayName);
    }

    /**
     * Retrieves the cached display name for a federated member.
     *
     * @param partnerId      the federation partner ID
     * @param remoteMemberId the remote member UUID
     * @return the display name, if cached
     */
    public Optional<String> getCachedName(int partnerId, UUID remoteMemberId) {
        return federationRepository.getCachedName(partnerId, remoteMemberId);
    }

    /**
     * Invalidates the cached name for a federated member.
     *
     * @param partnerId      the federation partner ID
     * @param remoteMemberId the remote member UUID
     */
    public void invalidateName(int partnerId, UUID remoteMemberId) {
        federationRepository.invalidateName(partnerId, remoteMemberId);
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.InventoryGroupTarget;
import dev.chojo.ember.feature.federation.entity.InventoryShare;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository.GroupGrant;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository.HeldGroupTarget;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * What a station offers its lending partners, and the answer to "is this piece of gear on offer to
 * that station".
 *
 * <p>Sharing is opt-in: gear nobody has said anything about is not offered. The resolution runs on
 * the owning station's rows, never the asking station's, because a predicate the asking side applies
 * is a predicate the asking side can decline to apply.
 */
@Singleton
public class InventoryShareService {
    private static final Logger log = LoggerFactory.getLogger(InventoryShareService.class);

    /** The most changes one bulk call takes. */
    static final int MAX_BULK_CHANGES = 1000;

    private final InventoryShareRepository repository;
    private final FederationService federationService;
    private final InventoryRepository inventoryRepository;
    private final InventoryArtRepository artRepository;
    private final ShareGroupTargets groupTargets;

    @Inject
    public InventoryShareService(
            InventoryShareRepository repository,
            FederationService federationService,
            InventoryRepository inventoryRepository,
            InventoryArtRepository artRepository,
            ShareGroupTargets groupTargets) {
        this.repository = repository;
        this.federationService = federationService;
        this.inventoryRepository = inventoryRepository;
        this.artRepository = artRepository;
        this.groupTargets = groupTargets;
    }

    /**
     * Resolves everything one station offers one partner into a policy that answers single items
     * without further queries.
     *
     * @param ownerStationId     the station whose gear it is
     * @param partnerStationUid  the station that would like to borrow it
     */
    public SharePolicy policyFor(int ownerStationId, UUID partnerStationUid) {
        return policyFrom(ownerStationId, findPartnership(ownerStationId, partnerStationUid));
    }

    /**
     * The same policy for a partnership already in hand, which is what a request arriving over
     * federation carries instead of the asking station's uid.
     *
     * @param ownerStationId the station whose gear it is
     * @param partnerId      the partnership the request arrived on
     */
    public SharePolicy policyForPartnership(int ownerStationId, int partnerId) {
        var partner = federationService.findPartners(ownerStationId).stream()
                .filter(p -> p.id() == partnerId)
                .filter(p -> p.status() == FederationPartner.FederationStatus.ACTIVE)
                .findFirst()
                .orElse(null);
        return policyFrom(ownerStationId, partner);
    }

    private SharePolicy policyFrom(int ownerStationId, FederationPartner partner) {
        if (partner == null) return SharePolicy.closed();
        if (!federationService.hasCapability(partner, CapabilityType.INVENTORY_LEND, Direction.EXPORT)) {
            return SharePolicy.closed();
        }

        return reachOf(ownerStationId)
                .policyFor(repository.findByStation(ownerStationId, LendingAudience.PARTNERS), partner.id());
    }

    /**
     * Who a station's rules reach, by name and through federation groups, read once.
     *
     * @param stationId the station whose rules these are
     * @return the reach
     */
    InventoryReach reachOf(int stationId) {
        return InventoryReach.of(findTargetsByStation(stationId), findHeldGroupTargets(stationId));
    }

    /**
     * The group targets of a station's rules with each partner their group holds, read at once.
     *
     * @param stationId the station whose rules these are
     * @return one row per group target and held partner
     */
    public List<HeldGroupTarget> findHeldGroupTargets(int stationId) {
        return repository.findHeldGroupTargets(stationId);
    }

    private FederationPartner findPartnership(int ownerStationId, UUID partnerStationUid) {
        return federationService.findPartners(ownerStationId).stream()
                .filter(p -> Objects.equals(p.partnerStationId(), partnerStationUid))
                .filter(p -> p.status() == FederationPartner.FederationStatus.ACTIVE)
                .findFirst()
                .orElse(null);
    }

    /** Every statement a station has made about what it offers. */
    public List<InventoryShare> findShares(int stationId) {
        return findShares(stationId, LendingAudience.PARTNERS);
    }

    /**
     * The rules a station set for one level.
     *
     * @param stationId the station
     * @param audience  the level
     * @return the rules of that level, every other level left out
     */
    public List<InventoryShare> findShares(int stationId, LendingAudience audience) {
        return repository.findByStation(stationId, audience);
    }

    /**
     * What a station offers its members or the public. Neither names single partners or groups, so every rule of
     * the level reaches everybody of it.
     *
     * @param ownerStationId the station that lends
     * @param audience       the level, {@link LendingAudience#MEMBERS} or {@link LendingAudience#PUBLIC}
     * @return the policy built from that level's rules alone
     */
    public SharePolicy policyFor(int ownerStationId, LendingAudience audience) {
        if (audience == LendingAudience.PARTNERS) {
            throw new IllegalArgumentException("A partner's policy depends on the partner");
        }
        return SharePolicy.of(repository.findByStation(ownerStationId, audience), share -> true);
    }

    /** The partnerships every share of a station is aimed at, by share, read at once. */
    public Map<Integer, List<Integer>> findTargetsByStation(int stationId) {
        var targets = new HashMap<Integer, List<Integer>>();
        for (var target : repository.findTargetsByStation(stationId)) {
            targets.computeIfAbsent(target.shareId(), id -> new ArrayList<>()).add(target.partnerId());
        }
        return targets;
    }

    /** The partners one share names, empty when it reaches everybody. */
    public List<Integer> findTargets(int shareId) {
        return repository.findTargets(shareId);
    }

    /** The federation groups one share targets, each with its grant, empty when it reaches everybody. */
    public List<ShareGroup> findGroupTargets(int shareId) {
        return repository.findGroupTargets(shareId).stream()
                .map(target -> new ShareGroup(target.groupUid(), target.grant()))
                .toList();
    }

    /** The federation groups every share of a station targets, by share, read at once. */
    public Map<Integer, List<ShareGroup>> findGroupTargetsByStation(int stationId) {
        var groups = new HashMap<Integer, List<ShareGroup>>();
        for (var target : repository.findGroupTargetsByStation(stationId)) {
            groups.computeIfAbsent(target.shareId(), id -> new ArrayList<>())
                    .add(new ShareGroup(target.groupUid(), target.grant()));
        }
        return groups;
    }

    public Optional<InventoryShare> findForInventory(int stationId, int inventoryId) {
        return findForInventory(stationId, LendingAudience.PARTNERS, inventoryId);
    }

    /** The rule one level has for this gear, if any. */
    public Optional<InventoryShare> findForInventory(int stationId, LendingAudience audience, int inventoryId) {
        return repository.findForInventory(stationId, audience, inventoryId);
    }

    public Optional<InventoryShare> findForArt(int stationId, int artId) {
        return findForArt(stationId, LendingAudience.PARTNERS, artId);
    }

    /** The rule one level has for this gear, if any. */
    public Optional<InventoryShare> findForArt(int stationId, LendingAudience audience, int artId) {
        return repository.findForArt(stationId, audience, artId);
    }

    public Optional<InventoryShare> findForItem(int stationId, int itemId) {
        return findForItem(stationId, LendingAudience.PARTNERS, itemId);
    }

    /** The rule one level has for this gear, if any. */
    public Optional<InventoryShare> findForItem(int stationId, LendingAudience audience, int itemId) {
        return repository.findForItem(stationId, audience, itemId);
    }

    /**
     * Puts a whole inventory on offer, or takes it back out of one.
     *
     * @throws RefusalResponse when the inventory is not this station's
     */
    public InventoryShare setInventoryShare(
            int stationId, int inventoryId, ShareScope scope, ShareGrant grant, List<Integer> partnerIds) {
        return setInventoryShare(stationId, inventoryId, scope, grant, partnerIds, List.of());
    }

    /**
     * The same, aimed at federation groups as well, each with its own grant.
     *
     * @param groups the groups named, read only with a specific scope
     * @throws RefusalResponse when the station is no member of a group named
     */
    public InventoryShare setInventoryShare(
            int stationId,
            int inventoryId,
            ShareScope scope,
            ShareGrant grant,
            List<Integer> partnerIds,
            @Nullable List<ShareGroup> groups) {
        return setInventoryShare(stationId, LendingAudience.PARTNERS, inventoryId, scope, grant, partnerIds, groups);
    }

    /** Sets the rule of one level for this gear; only the partner level names partners or groups. */
    public InventoryShare setInventoryShare(
            int stationId,
            LendingAudience audience,
            int inventoryId,
            ShareScope scope,
            ShareGrant grant,
            List<Integer> partnerIds,
            @Nullable List<ShareGroup> groups) {
        requireReach(audience, scope);
        requireOwnInventory(stationId, inventoryId);
        var grants = groupGrants(
                stationId, scope, grant, groups, repository.findForInventory(stationId, audience, inventoryId));
        var share = repository.upsertInventoryShare(stationId, audience, inventoryId, scope, grant);
        writeTargets(share, partnerIds, grants);
        log.info("Station {} set lending share {} on inventory {}", stationId, grant, inventoryId);
        return share;
    }

    /**
     * Puts one kind of thing on offer, or takes it back out of whatever its inventory offers. It is
     * the level the drawer of odds and ends is really described at: the good radios go, the cheap
     * ones stay, and neither choice has to be made again when a piece is added.
     *
     * @throws RefusalResponse when the kind is not in one of this station's inventories
     */
    public InventoryShare setArtShare(
            int stationId, int artId, ShareScope scope, ShareGrant grant, List<Integer> partnerIds) {
        return setArtShare(stationId, artId, scope, grant, partnerIds, List.of());
    }

    /**
     * The same, aimed at federation groups as well, each with its own grant.
     *
     * @param groups the groups named, read only with a specific scope
     * @throws RefusalResponse when the station is no member of a group named
     */
    public InventoryShare setArtShare(
            int stationId,
            int artId,
            ShareScope scope,
            ShareGrant grant,
            List<Integer> partnerIds,
            @Nullable List<ShareGroup> groups) {
        return setArtShare(stationId, LendingAudience.PARTNERS, artId, scope, grant, partnerIds, groups);
    }

    /** Sets the rule of one level for this gear; only the partner level names partners or groups. */
    public InventoryShare setArtShare(
            int stationId,
            LendingAudience audience,
            int artId,
            ShareScope scope,
            ShareGrant grant,
            List<Integer> partnerIds,
            @Nullable List<ShareGroup> groups) {
        requireReach(audience, scope);
        requireOwnArt(stationId, artId);
        var grants = groupGrants(stationId, scope, grant, groups, repository.findForArt(stationId, audience, artId));
        var share = repository.upsertArtShare(stationId, audience, artId, scope, grant);
        writeTargets(share, partnerIds, grants);
        log.info("Station {} set lending share {} on kind {}", stationId, grant, artId);
        return share;
    }

    /**
     * Puts one item on offer, or takes it back out of whatever its inventory offers.
     *
     * @throws RefusalResponse when the item is not in one of this station's inventories
     */
    public InventoryShare setItemShare(
            int stationId, int itemId, ShareScope scope, ShareGrant grant, List<Integer> partnerIds) {
        return setItemShare(stationId, itemId, scope, grant, partnerIds, List.of());
    }

    /**
     * The same, aimed at federation groups as well, each with its own grant.
     *
     * @param groups the groups named, read only with a specific scope
     * @throws RefusalResponse when the station is no member of a group named
     */
    public InventoryShare setItemShare(
            int stationId,
            int itemId,
            ShareScope scope,
            ShareGrant grant,
            List<Integer> partnerIds,
            @Nullable List<ShareGroup> groups) {
        return setItemShare(stationId, LendingAudience.PARTNERS, itemId, scope, grant, partnerIds, groups);
    }

    /** Sets the rule of one level for this gear; only the partner level names partners or groups. */
    public InventoryShare setItemShare(
            int stationId,
            LendingAudience audience,
            int itemId,
            ShareScope scope,
            ShareGrant grant,
            List<Integer> partnerIds,
            @Nullable List<ShareGroup> groups) {
        requireReach(audience, scope);
        requireOwnItem(stationId, itemId);
        var grants = groupGrants(stationId, scope, grant, groups, repository.findForItem(stationId, audience, itemId));
        var share = repository.upsertItemShare(stationId, audience, itemId, scope, grant);
        writeTargets(share, partnerIds, grants);
        log.info("Station {} set lending share {} on item {}", stationId, grant, itemId);
        return share;
    }

    private static void requireReach(LendingAudience audience, ShareScope scope) {
        if (audience != LendingAudience.PARTNERS && scope != ShareScope.ALL_PARTNERS) {
            throw FederationRefusal.SHARE_NAMES_PARTNERS_ONLY.raise();
        }
    }

    private List<GroupGrant> groupGrants(
            int stationId,
            ShareScope scope,
            ShareGrant grant,
            @Nullable List<ShareGroup> groups,
            Optional<InventoryShare> existing) {
        if (scope != ShareScope.SPECIFIC || groups == null || groups.isEmpty()) return List.of();
        var stored = existing.map(share -> repository.findGroupTargets(share.id()).stream()
                        .map(InventoryGroupTarget::groupUid)
                        .toList())
                .orElse(List.of());
        var ids = groupTargets.resolveByUid(
                stationId, groups.stream().map(ShareGroup::groupUid).toList(), stored);
        var grants = new ArrayList<GroupGrant>();
        for (var group : groups) {
            Integer id = ids.get(group.groupUid());
            if (id == null || grants.stream().anyMatch(known -> known.groupId() == id)) continue;
            grants.add(new GroupGrant(id, Objects.requireNonNullElse(group.grant(), grant)));
        }
        return grants;
    }

    private void writeTargets(InventoryShare share, List<Integer> partnerIds, List<GroupGrant> grants) {
        boolean specific = share.shareScope() == ShareScope.SPECIFIC;
        repository.setTargets(share.id(), specific ? partnerIds : List.of());
        repository.setGroupTargets(share.id(), specific ? grants : List.of());
    }

    /**
     * Several changes in one transaction, each under the same checks as its own call: all are saved, or
     * none where one is refused. A change without a grant removes the setting. Removing an inventory's
     * also removes what its kinds grant and, in an inventory of different things, what its single pieces
     * grant, which is withdrawing the product from the offer; what they hold back stays.
     *
     * @param stationId the station
     * @param changes   the changes, applied in order
     * @throws RefusalResponse when there are more than {@value #MAX_BULK_CHANGES} changes, or a change names
     *                         no level, misses its scope, or names gear that is not the station's
     */
    public void applyAll(int stationId, List<ShareChange> changes) {
        applyAll(stationId, LendingAudience.PARTNERS, changes);
    }

    /** Applies changes to the rules of one level, all or none. */
    public void applyAll(int stationId, LendingAudience audience, List<ShareChange> changes) {
        if (changes.size() > MAX_BULK_CHANGES) throw FederationRefusal.SHARE_BULK_TOO_LARGE.raise();
        Transactions.run(() -> {
            for (var change : changes) apply(stationId, audience, change);
        });
    }

    private void apply(int stationId, LendingAudience audience, ShareChange change) {
        ShareLevel level = change.level();
        if (level == null) throw FederationRefusal.SHARE_LEVEL_MISSING.raise();
        ShareGrant grant = change.grant();
        if (grant == null) {
            remove(stationId, audience, level, change.id());
            return;
        }
        ShareScope scope = change.scope();
        if (scope == null) throw FederationRefusal.SHARE_SCOPE_MISSING.raise();
        List<Integer> partners = Objects.requireNonNullElse(change.partnerIds(), List.of());
        switch (level) {
            case INVENTORY ->
                setInventoryShare(stationId, audience, change.id(), scope, grant, partners, change.groups());
            case ART -> setArtShare(stationId, audience, change.id(), scope, grant, partners, change.groups());
            case ITEM -> setItemShare(stationId, audience, change.id(), scope, grant, partners, change.groups());
        }
    }

    private void remove(int stationId, LendingAudience audience, ShareLevel level, int id) {
        switch (level) {
            case INVENTORY -> withdrawInventory(stationId, audience, id);
            case ART -> removeArtShare(stationId, audience, id);
            case ITEM -> removeItemShare(stationId, audience, id);
        }
    }

    private void withdrawInventory(int stationId, LendingAudience audience, int inventoryId) {
        Inventory inventory = requireOwnInventory(stationId, inventoryId);
        removeInventoryShare(stationId, audience, inventoryId);
        int removed = repository.deleteGrantsBelow(stationId, audience, inventoryId, !inventory.homogeneous());
        if (removed > 0)
            log.info("Station {} took back {} grant(s) below inventory {}", stationId, removed, inventoryId);
    }

    /**
     * One change of a bulk call.
     *
     * @param level      what the change is about
     * @param id         the inventory, kind or piece
     * @param grant      what to set, or {@code null} to remove the setting
     * @param scope      who it reaches, needed with a grant
     * @param partnerIds the partnerships a specific scope reaches
     * @param groups     the federation groups a specific scope reaches, each with its own grant
     */
    public record ShareChange(
            @Nullable ShareLevel level,
            int id,
            @Nullable ShareGrant grant,
            @Nullable ShareScope scope,
            @Nullable List<Integer> partnerIds,
            @Nullable List<ShareGroup> groups) {

        /** A change aimed at partners only. */
        public ShareChange(
                @Nullable ShareLevel level,
                int id,
                @Nullable ShareGrant grant,
                @Nullable ShareScope scope,
                @Nullable List<Integer> partnerIds) {
            this(level, id, grant, scope, partnerIds, null);
        }
    }

    /**
     * A federation group a lending rule is aimed at. A partner the rule targets directly follows the rule's own grant
     * even where it is a member of the group, so one piece can be held back from one member of a group it is
     * offered to.
     *
     * @param groupUid the group, one the station is a member of
     * @param grant    whether the gear goes to the group's members or is held back from them; absent for the
     *                 rule's own grant
     */
    public record ShareGroup(UUID groupUid, @Nullable ShareGrant grant) {}

    /** Removes what was set for an inventory, which leaves it unshared unless a row is written again. */
    public boolean removeInventoryShare(int stationId, int inventoryId) {
        return removeInventoryShare(stationId, LendingAudience.PARTNERS, inventoryId);
    }

    /** Removes what one level set for this gear. */
    public boolean removeInventoryShare(int stationId, LendingAudience audience, int inventoryId) {
        boolean removed = repository.deleteInventoryShare(stationId, audience, inventoryId);
        if (removed) log.info("Station {} stopped offering inventory {}", stationId, inventoryId);
        return removed;
    }

    /** Removes what was set for a kind, which puts it back under whatever its inventory defines. */
    public boolean removeArtShare(int stationId, int artId) {
        return removeArtShare(stationId, LendingAudience.PARTNERS, artId);
    }

    /** Removes what one level set for this gear. */
    public boolean removeArtShare(int stationId, LendingAudience audience, int artId) {
        boolean removed = repository.deleteArtShare(stationId, audience, artId);
        if (removed) log.info("Station {} cleared the lending share on kind {}", stationId, artId);
        return removed;
    }

    /** Removes what was set for an item, which puts it back under whatever its kind defines. */
    public boolean removeItemShare(int stationId, int itemId) {
        return removeItemShare(stationId, LendingAudience.PARTNERS, itemId);
    }

    /** Removes what one level set for this gear. */
    public boolean removeItemShare(int stationId, LendingAudience audience, int itemId) {
        boolean removed = repository.deleteItemShare(stationId, audience, itemId);
        if (removed) log.info("Station {} cleared the lending share on item {}", stationId, itemId);
        return removed;
    }

    /**
     * The inventory an offer may be written on, which is one this station owns and may lend out of.
     *
     * <p>An external inventory holds nothing but gear of the body above the station, and a station
     * lends only what is its own, so an offer written there could never be filled. A mixed one is a
     * different case and stays open: the station's own pieces stand in it beside the body's, and the
     * pieces that are not the station's are dropped where the offer is read rather than here.
     */
    Inventory requireOwnInventory(int stationId, int inventoryId) {
        Inventory inventory = inventoryRepository.findByStation(stationId).stream()
                .filter(inv -> inv.id() == inventoryId)
                .findFirst()
                .orElseThrow(FederationRefusal.SHARE_INVENTORY_NOT_HERE::raise);
        if (inventory.inventoryType() == InventoryType.EXTERNAL) {
            throw FederationRefusal.SHARE_INVENTORY_NOT_THE_STATIONS.raise();
        }
        return inventory;
    }

    void requireOwnArt(int stationId, int artId) {
        var art = artRepository.findById(artId).orElseThrow(FederationRefusal.SHARE_ITEM_KIND_NOT_HERE::raise);
        requireOwnInventory(stationId, art.inventoryId());
    }

    void requireOwnItem(int stationId, int itemId) {
        var item = inventoryRepository.findItemById(itemId).orElseThrow(FederationRefusal.SHARE_ITEM_NOT_HERE::raise);
        requireOwnInventory(stationId, item.inventoryId());
    }

    /** The pieces of one inventory that are on offer to a partner. */
    public List<InventoryItem> filterShared(SharePolicy policy, List<InventoryItem> items) {
        return items.stream()
                .filter(item -> policy.allows(item.inventoryId(), item.artId(), item.id()))
                .toList();
    }
}

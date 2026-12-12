/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import dev.chojo.ember.feature.federation.entity.InventoryGroupTarget;
import dev.chojo.ember.feature.federation.entity.InventoryShare;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What one station offers one partner, resolved into a form that answers a single piece of gear
 * without going back to the database.
 *
 * <p>The narrowest row that exists decides. A piece's own row beats its kind's, and a kind's beats
 * its inventory's, whether they grant or withhold; a row that exists but names other partners is
 * still the narrowest row: "the trailer goes to A but not to B" is written as a grant to A on the
 * trailer, and B is refused by that same row rather than by the inventory above it.
 *
 * <p>Within one row, {@link Reach#of} decides who it reaches and how: a partner the row targets directly
 * follows the row's own grant, before any federation group the row targets, so a station can hold one piece
 * back from one member of a group it offers the piece to. A partner reached through groups only follows the
 * groups, and between two groups the offer wins.
 *
 * <p>Above all of it sits the partnership itself. A partner the station has turned lending off for
 * is offered nothing, whatever any row defines.
 *
 * @param lendingEnabled whether the partnership still permits lending at all
 * @param byInventory    per inventory, whether the row that exists grants to this partner
 * @param byArt          per kind of thing, whether the row that exists grants to this partner
 * @param byItem         per piece, whether the row that exists grants to this partner
 * @param viaInventory   per inventory whose row grants, the uids of the offered groups it targets that hold the pair
 * @param viaArt         per kind whose row grants, the uids of the offered groups it targets that hold the pair
 * @param viaItem        per piece whose row grants, the uids of the offered groups it targets that hold the pair
 */
public record SharePolicy(
        boolean lendingEnabled,
        Map<Integer, Boolean> byInventory,
        Map<Integer, Boolean> byArt,
        Map<Integer, Boolean> byItem,
        Map<Integer, List<UUID>> viaInventory,
        Map<Integer, List<UUID>> viaArt,
        Map<Integer, List<UUID>> viaItem) {

    /** A policy whose grants reach nobody through a federation group. */
    public SharePolicy(
            boolean lendingEnabled,
            Map<Integer, Boolean> byInventory,
            Map<Integer, Boolean> byArt,
            Map<Integer, Boolean> byItem) {
        this(lendingEnabled, byInventory, byArt, byItem, Map.of(), Map.of(), Map.of());
    }

    /**
     * The policy a station's rules make for whoever they reach. A rule counts where it grants and the
     * test says it reaches the one asking; a rule that does not still decides its level, as holding back.
     *
     * @param shares  the station's rules
     * @param reaches whether a rule is for the one asking
     * @return the policy
     */
    public static SharePolicy of(List<InventoryShare> shares, Predicate<InventoryShare> reaches) {
        return resolve(shares, share -> reaches.test(share) ? Reach.with(share.shareGrant()) : Reach.NONE);
    }

    /**
     * The policy a station's rules make for one partner, each rule's reach worked out by the caller. A rule
     * that does not reach the partner still decides its level, as holding back.
     *
     * @param shares the station's rules
     * @param reach  how each rule reaches the one asking
     * @return the policy
     */
    public static SharePolicy resolve(List<InventoryShare> shares, Function<InventoryShare, Reach> reach) {
        var byInventory = new HashMap<Integer, Boolean>();
        var byArt = new HashMap<Integer, Boolean>();
        var byItem = new HashMap<Integer, Boolean>();
        var viaInventory = new HashMap<Integer, List<UUID>>();
        var viaArt = new HashMap<Integer, List<UUID>>();
        var viaItem = new HashMap<Integer, List<UUID>>();
        for (var share : shares) {
            var reached = reach.apply(share);
            boolean grants = reached.grant() == ShareGrant.GRANT;
            List<UUID> via = grants ? reached.viaGroups() : List.of();
            switch (share.level()) {
                case ITEM -> record(byItem, viaItem, share.itemId(), grants, via);
                case ART -> record(byArt, viaArt, share.artId(), grants, via);
                case INVENTORY -> record(byInventory, viaInventory, share.inventoryId(), grants, via);
            }
        }
        return new SharePolicy(
                true,
                Map.copyOf(byInventory),
                Map.copyOf(byArt),
                Map.copyOf(byItem),
                Map.copyOf(viaInventory),
                Map.copyOf(viaArt),
                Map.copyOf(viaItem));
    }

    private static void record(
            Map<Integer, Boolean> grants,
            Map<Integer, List<UUID>> vias,
            @Nullable Integer key,
            boolean grant,
            List<UUID> via) {
        if (key == null) return;
        grants.put(key, grant);
        if (!via.isEmpty()) vias.put(key, via);
    }

    /**
     * Offers every piece of the given inventories, which is what a station sees of its own stock when it
     * sets gear aside for itself: no share rule applies, since nobody else is asking.
     *
     * @param inventoryIds the station's inventories
     * @return the policy
     */
    public static SharePolicy granting(Collection<Integer> inventoryIds) {
        var byInventory = new HashMap<Integer, Boolean>();
        for (int inventoryId : inventoryIds) byInventory.put(inventoryId, true);
        return new SharePolicy(true, Map.copyOf(byInventory), Map.of(), Map.of());
    }

    /** Offers nothing at all, which is what a station that is not a partner gets. */
    public static SharePolicy closed() {
        return new SharePolicy(false, Map.of(), Map.of(), Map.of());
    }

    /**
     * Whether one piece of gear is on offer to this partner.
     *
     * @param inventoryId the inventory holding it
     * @param artId       the kind it is, or {@code null} when nobody has said
     * @param itemId      the piece itself
     */
    public boolean allows(int inventoryId, @Nullable Integer artId, int itemId) {
        if (!lendingEnabled) return false;
        Boolean forItem = byItem.get(itemId);
        if (forItem != null) return forItem;
        if (artId != null) {
            Boolean forArt = byArt.get(artId);
            if (forArt != null) return forArt;
        }
        return Boolean.TRUE.equals(byInventory.get(inventoryId));
    }

    /**
     * The federation groups the row deciding one piece of gear targets that hold the pair with this partner,
     * also where the row targets the partner directly; empty where the piece is not on offer.
     *
     * @param inventoryId the inventory holding it
     * @param artId       the kind it is, or {@code null} when nobody has said
     * @param itemId      the piece itself
     */
    public List<UUID> viaGroups(int inventoryId, @Nullable Integer artId, int itemId) {
        if (!allows(inventoryId, artId, itemId)) return List.of();
        if (byItem.containsKey(itemId)) return viaItem.getOrDefault(itemId, List.of());
        if (artId != null && byArt.containsKey(artId)) return viaArt.getOrDefault(artId, List.of());
        return viaInventory.getOrDefault(inventoryId, List.of());
    }

    /**
     * Whether the whole inventory is on offer, which is the answer for a listing that has no single
     * piece in hand yet.
     */
    public boolean allowsInventory(int inventoryId) {
        return lendingEnabled && Boolean.TRUE.equals(byInventory.get(inventoryId));
    }

    /**
     * Whether this partner is offered anything at all. It separates the two empty answers a browse
     * screen may give, and shows nothing finer than that on purpose.
     */
    public boolean offersAnything() {
        if (!lendingEnabled) return false;
        return byInventory.containsValue(Boolean.TRUE)
                || byArt.containsValue(Boolean.TRUE)
                || byItem.containsValue(Boolean.TRUE);
    }

    /**
     * How one rule reaches one partner.
     *
     * @param grant     what the rule does for the partner, or {@code null} where it does not reach the
     *                  partner at all
     * @param viaGroups the uids of the federation groups the rule targets and offers the gear to that hold the
     *                  pair with the partner, also where the rule targets the partner directly; empty for a rule
     *                  for every partner
     */
    public record Reach(@Nullable ShareGrant grant, List<UUID> viaGroups) {
        /** A rule that does not reach the partner. */
        public static final Reach NONE = new Reach(null, List.of());

        public Reach {
            viaGroups = List.copyOf(viaGroups);
        }

        /**
         * A rule that reaches the partner with the given grant and through no federation group.
         *
         * @param grant what it does for the partner
         * @return the reach
         */
        public static Reach with(ShareGrant grant) {
            return new Reach(grant, List.of());
        }

        /**
         * How a rule reaches one partner. A rule for every partner reaches it with its own grant. So does a rule
         * that targets the partner directly, whatever grant its groups carry. A rule that reaches the partner only
         * through groups that hold the pair offers where one of those groups is offered the gear, and holds back
         * where every one of them is held back. The groups the rule reaches the partner through are the targeted
         * groups that hold the pair and are offered the gear.
         *
         * @param share  the rule
         * @param named  whether the rule targets the partner directly
         * @param groups the rule's group targets whose group holds the pair
         * @return the reach
         */
        public static Reach of(InventoryShare share, boolean named, Collection<InventoryGroupTarget> groups) {
            if (share.shareScope() == ShareScope.ALL_PARTNERS) return with(share.shareGrant());
            var via = groups.stream()
                    .filter(group -> group.grant() == ShareGrant.GRANT)
                    .map(InventoryGroupTarget::groupUid)
                    .distinct()
                    .sorted()
                    .toList();
            if (named) return new Reach(share.shareGrant(), via);
            if (groups.isEmpty()) return NONE;
            return new Reach(via.isEmpty() ? ShareGrant.WITHHOLD : ShareGrant.GRANT, via);
        }
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.entity;

import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * <p>Above all of it sits the partnership itself. A partner the station has turned lending off for
 * is offered nothing, whatever any row defines.
 *
 * @param lendingEnabled whether the partnership still permits lending at all
 * @param byInventory    per inventory, whether the row that exists grants to this partner
 * @param byArt          per kind of thing, whether the row that exists grants to this partner
 * @param byItem         per piece, whether the row that exists grants to this partner
 */
public record SharePolicy(
        boolean lendingEnabled,
        Map<Integer, Boolean> byInventory,
        Map<Integer, Boolean> byArt,
        Map<Integer, Boolean> byItem) {

    /**
     * The policy a station's rules make for whoever they reach. A rule counts where it grants and the
     * test says it reaches the one asking; a rule that does not still decides its level, as holding back.
     *
     * @param shares  the station's rules
     * @param reaches whether a rule is for the one asking
     * @return the policy
     */
    public static SharePolicy of(List<InventoryShare> shares, Predicate<InventoryShare> reaches) {
        var byInventory = new HashMap<Integer, Boolean>();
        var byArt = new HashMap<Integer, Boolean>();
        var byItem = new HashMap<Integer, Boolean>();
        for (var share : shares) {
            boolean grants = share.shareGrant() == ShareGrant.GRANT && reaches.test(share);
            switch (share.level()) {
                case ITEM -> byItem.put(share.itemId(), grants);
                case ART -> byArt.put(share.artId(), grants);
                case INVENTORY -> byInventory.put(share.inventoryId(), grants);
            }
        }
        return new SharePolicy(true, Map.copyOf(byInventory), Map.copyOf(byArt), Map.copyOf(byItem));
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
}

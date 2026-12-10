/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.feature.federation.entity.InventoryGroupTarget;
import dev.chojo.ember.feature.federation.entity.InventoryShare;
import dev.chojo.ember.feature.federation.entity.SharePolicy;
import dev.chojo.ember.feature.federation.repository.InventoryShareRepository.HeldGroupTarget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Who a station's lending rules reach, read once for the station: the partners each rule targets, and the
 * partners each rule reaches through a federation group with the grant that group gets.
 *
 * @param named   per rule, the partners it targets
 * @param grouped per partner, per rule, the group targets whose group holds that partner
 */
record InventoryReach(
        Map<Integer, Set<Integer>> named, Map<Integer, Map<Integer, List<InventoryGroupTarget>>> grouped) {

    /**
     * Gathers the reach from the rows a station's rules have.
     *
     * @param targets the partners each of the station's rules targets, by rule
     * @param held    the group targets of the station's rules with each partner their groups hold
     * @return the reach
     */
    static InventoryReach of(Map<Integer, List<Integer>> targets, List<HeldGroupTarget> held) {
        var named = new HashMap<Integer, Set<Integer>>();
        targets.forEach((shareId, partners) -> named.put(shareId, new TreeSet<>(partners)));
        var grouped = new HashMap<Integer, Map<Integer, List<InventoryGroupTarget>>>();
        for (var row : held) {
            grouped.computeIfAbsent(row.partnerId(), id -> new HashMap<>())
                    .computeIfAbsent(row.target().shareId(), id -> new ArrayList<>())
                    .add(row.target());
        }
        return new InventoryReach(named, grouped);
    }

    /**
     * What the rules offer one partner.
     *
     * @param shares    the station's rules
     * @param partnerId the station's row of the partner
     * @return the policy
     */
    SharePolicy policyFor(List<InventoryShare> shares, int partnerId) {
        var groups = grouped.getOrDefault(partnerId, Map.of());
        return SharePolicy.resolve(
                shares,
                share -> SharePolicy.Reach.of(
                        share,
                        named.getOrDefault(share.id(), Set.of()).contains(partnerId),
                        groups.getOrDefault(share.id(), List.of())));
    }

    /** Every partner some rule targets directly or reaches through a group, each once, in order. */
    Set<Integer> partners() {
        var partners = new TreeSet<Integer>(grouped.keySet());
        named.values().forEach(partners::addAll);
        return partners;
    }
}

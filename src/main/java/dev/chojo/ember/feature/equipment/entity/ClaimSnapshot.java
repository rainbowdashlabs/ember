/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.entity;

import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.inventory.entity.ResolvedTarget;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every claim on a station's stock over a span, read once, so that any window inside the span can be
 * counted without reading again. The arithmetic is that of a single availability question: the stock
 * less what the claims touching the window take, a block taking everything it covers.
 *
 * @param claims the claims over the span
 */
public record ClaimSnapshot(List<EquipmentClaim> claims) {

    /**
     * What is free of one thing over a window inside the span.
     *
     * @param question what is asked about, with its stock
     * @param from     the first moment of the window
     * @param to       the last moment of the window
     * @return the free count, negative where more is spoken for than there is
     */
    public int free(Question question, Instant from, Instant to) {
        int claimed = against(question.resolved(), question.stock(), from, to).stream()
                .mapToInt(EquipmentClaim::quantity)
                .sum();
        return question.stock() - claimed;
    }

    /**
     * The claims that take some of one thing over a window, each with its count as it counts against
     * the stock.
     *
     * @param target what is asked about
     * @param stock  how much of it the station has
     * @param from   the first moment of the window
     * @param to     the last moment of the window
     * @return the claims, in the snapshot's order
     */
    public List<EquipmentClaim> against(ResolvedTarget target, int stock, Instant from, Instant to) {
        return claims.stream()
                .filter(claim -> claim.touches(target, from, to))
                .map(claim -> sized(claim, target, stock))
                .toList();
    }

    /**
     * A claim as it counts against a stock. A block takes everything it covers, however much that is,
     * which is what setting a period aside means, so where it covers the whole of what is asked about its
     * count follows the stock rather than being written down. A block covering only part of it, one kind
     * of an inventory, counts the pieces of that part it was read with. Every other claim counts what it
     * says.
     *
     * @param claim    the claim
     * @param question what is asked about
     * @param stock    the stock it counts against
     * @return the claim with its count as it counts
     */
    public static EquipmentClaim sized(EquipmentClaim claim, ResolvedTarget question, int stock) {
        if (!blocksWhole(claim, question)) return claim;
        return new EquipmentClaim(
                claim.origin(),
                claim.target(),
                claim.label(),
                claim.eventId(),
                claim.eventDate(),
                stock,
                claim.from(),
                claim.to(),
                claim.firm(),
                claim.needId());
    }

    /**
     * The pieces a claim names over a window: handed over for another date, set aside for a partner or
     * named by a block.
     *
     * @param from the first moment of the window
     * @param to   the last moment of the window
     * @return their ids
     */
    public Set<Integer> named(Instant from, Instant to) {
        return claims.stream()
                .filter(claim -> claim.from().isBefore(to) && claim.to().isAfter(from))
                .map(EquipmentClaim::target)
                .filter(target -> target != null && target.itemId() != null)
                .map(ResolvedTarget::itemId)
                .collect(Collectors.toSet());
    }

    /**
     * The kinds a block takes whole over a window. Their pieces name no claim of their own, so a question
     * about the inventory around them leaves them out by kind.
     *
     * @param from the first moment of the window
     * @param to   the last moment of the window
     * @return the ids of the kinds
     */
    public Set<Integer> blockedKinds(Instant from, Instant to) {
        return claims.stream()
                .filter(claim -> claim.origin() == ClaimOrigin.BLOCK)
                .filter(claim -> claim.from().isBefore(to) && claim.to().isAfter(from))
                .map(EquipmentClaim::target)
                .filter(target -> target != null && target.itemId() == null && target.artId() != null)
                .map(ResolvedTarget::artId)
                .collect(Collectors.toSet());
    }

    /**
     * Whether a block takes the whole of something over a window: one on the station, on its inventory,
     * on its kind, or on the very piece asked about. A block takes everything it covers, so nothing of it
     * is free then. A block on one kind or on chosen pieces leaves the rest of the inventory, and a block
     * of a number of pieces never takes the whole.
     *
     * @param question what is asked about
     * @param from     the first moment of the window
     * @param to       the last moment of the window
     * @return {@code true} when a block covers it
     */
    public boolean blocked(ResolvedTarget question, Instant from, Instant to) {
        return claims.stream()
                .filter(claim -> blocksWhole(claim, question))
                .anyMatch(claim -> claim.touches(question, from, to));
    }

    private static boolean blocksWhole(EquipmentClaim claim, ResolvedTarget question) {
        ResolvedTarget target = claim.target();
        return claim.origin() == ClaimOrigin.BLOCK && (target == null || target.covers(question));
    }

    /**
     * One thing a snapshot is asked about, resolved once together with how much of it the station has.
     *
     * @param target   what is asked about
     * @param resolved the same, resolved to its place in the inventory
     * @param stock    how many pieces of it the station has
     */
    public record Question(LineTarget target, ResolvedTarget resolved, int stock) {}
}

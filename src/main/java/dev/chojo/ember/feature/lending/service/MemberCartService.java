/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.LendingCart;
import dev.chojo.ember.feature.federation.entity.LendingCartLine;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.service.LendingCartService.CartLineCheck;
import dev.chojo.ember.feature.lending.service.LendingCartService.CartLineState;
import dev.chojo.ember.feature.lending.service.LendingCartService.NewCartLine;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A member's own list of gear to borrow from their station: what is put in it, capped at the most one request
 * may ask for, and whether it is still free.
 *
 * <p>Every line names the member's own station, so the line shape and the list code stay those of the station's
 * list for its partners. Each member reaches only their own list: the owner is built from the session, never from
 * the request.
 */
@Singleton
public class MemberCartService {
    private final LendingCartService carts;
    private final OwnCatalogService catalog;
    private final StationRepository stations;

    @Inject
    public MemberCartService(LendingCartService carts, OwnCatalogService catalog, StationRepository stations) {
        this.carts = carts;
        this.catalog = catalog;
        this.stations = stations;
    }

    public LendingCart cart(CartOwner owner) {
        return carts.cart(owner);
    }

    public List<LendingCartLine> lines(CartOwner owner) {
        return carts.lines(owner);
    }

    /**
     * Sets the days, the occasion and the note of the member's list.
     *
     * @throws RefusalResponse when the last day comes before the first, or a text is too long
     */
    public void setDetails(
            CartOwner owner, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo, String occasion, String note) {
        carts.setDetails(owner, dateFrom, dateTo, occasion, note);
    }

    /**
     * Puts gear of the member's own station in their list, adding to the same line where there is one.
     *
     * @throws RefusalResponse when the line counts nothing or names more than one thing, names another station, or
     *                         would ask for more than one request may
     */
    public void add(CartOwner owner, NewCartLine line) {
        LendingCartService.requireValid(line);
        UUID own = stations.requireUid(owner.stationId());
        if (!own.equals(line.lendingStationUid())) throw FederationRefusal.LENDING_OWN_STATION_ONLY.raise();
        int held = carts.lines(owner).stream()
                .filter(other -> sameTarget(other, line))
                .mapToInt(LendingCartLine::quantity)
                .sum();
        int wanted = line.itemId() == null ? held + line.quantity() : 1;
        requireWithinMaximum(owner.stationId(), line.inventoryId(), line.artId(), line.itemId(), line.setId(), wanted);
        carts.put(owner, line);
    }

    /**
     * Sets how many of a counted line of the member's list are wanted.
     *
     * @throws RefusalResponse when the count is below one or above what one request may ask for, or the line is not a
     *                         counted line of the list
     */
    public void setQuantity(CartOwner owner, int lineId, int quantity) {
        var line = carts.lines(owner).stream()
                .filter(found -> found.id() == lineId)
                .findFirst()
                .orElseThrow(FederationRefusal.LENDING_CART_LINE_NOT_HERE::raise);
        requireWithinMaximum(
                owner.stationId(), line.inventoryId(), line.artId(), line.itemId(), line.setId(), quantity);
        carts.setQuantity(owner, lineId, quantity);
    }

    /**
     * Takes a line out of the member's list.
     *
     * @throws RefusalResponse when the line is not one of the list
     */
    public void remove(CartOwner owner, int lineId) {
        carts.remove(owner, lineId);
    }

    /**
     * What of the member's list is free on its days, today where none are chosen, read from the station's own
     * stock at the members' level. A line of gear the members are no longer offered is gone.
     *
     * @return one answer per line, in the list's order
     */
    public List<CartLineCheck> check(CartOwner owner) {
        LendingCart cart = carts.cart(owner);
        var lines = carts.lines(owner);
        if (lines.isEmpty()) return List.of();
        UUID own = stations.requireUid(owner.stationId());
        var products = catalog.productsOf(
                owner.stationId(),
                lines.stream().map(LendingCartLine::inventoryId).distinct().toList(),
                cart.dateFrom(),
                cart.dateTo());
        return lines.stream()
                .map(line -> own.equals(line.lendingStationUid())
                        ? LendingCartService.checkLine(line, products.get(line.inventoryId()), lines)
                        : new CartLineCheck(line.id(), 0, CartLineState.GONE))
                .toList();
    }

    /**
     * Refuses a count above the most the members' terms let one request ask for. A whole set has no terms of its
     * own and is held only by its parts' counts when the list is checked.
     */
    private void requireWithinMaximum(
            int stationId,
            int inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId,
            @Nullable Integer setId,
            int quantity) {
        if (setId != null) return;
        Integer maximum = catalog.maxPerRequest(stationId, inventoryId, artId, itemId);
        if (maximum != null && quantity > maximum) {
            throw FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST.raise(RefusalDetail.count(maximum));
        }
    }

    private static boolean sameTarget(LendingCartLine line, NewCartLine added) {
        return line.inventoryId() == added.inventoryId()
                && Objects.equals(line.artId(), added.artId())
                && Objects.equals(line.itemId(), added.itemId())
                && Objects.equals(line.setId(), added.setId());
    }
}

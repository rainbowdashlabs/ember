/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.PieceMarked;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Notifies the members who can act on a newly damaged or lost piece.
 *
 * <p>A damaged piece goes to whoever may open the damaged list and repair it, which is inventory
 * editing or checking. A lost piece goes to whoever may book it as replaced or found again, which is
 * inventory editing. The member who marked the piece already knows and is left out.
 */
@Singleton
public class PieceMarkedHandler implements DomainEventHandler<PieceMarked> {
    private final Notifier notifier;
    private final InventoryRepository inventoryRepository;

    @Inject
    public PieceMarkedHandler(Notifier notifier, InventoryRepository inventoryRepository) {
        this.notifier = notifier;
        this.inventoryRepository = inventoryRepository;
    }

    @Override
    public Class<PieceMarked> eventType() {
        return PieceMarked.class;
    }

    @Override
    public void handle(PieceMarked event) {
        String inventoryName = inventoryRepository
                .findById(event.inventoryId())
                .map(Inventory::name)
                .orElse("");
        String piece = event.pieceLabel();
        switch (event.mark()) {
            case DAMAGED ->
                notifier.notify(
                        StationAudience.holders(event.stationId(), StationPermission.INVENTORY_EDIT)
                                .and(StationAudience.holders(event.stationId(), StationPermission.INVENTORY_CHECK))
                                .except(event.markedBy()),
                        NotificationType.PIECE_DAMAGED,
                        NotificationData.of(
                                new NotificationParams.PieceDamaged(piece, inventoryName),
                                new NotificationData.NotificationLink("inventory-damaged")),
                        Delivery.EVERY_TIME);
            case LOST ->
                notifier.notify(
                        StationAudience.holders(event.stationId(), StationPermission.INVENTORY_EDIT)
                                .except(event.markedBy()),
                        NotificationType.PIECE_LOST,
                        NotificationData.of(
                                new NotificationParams.PieceLost(piece, inventoryName),
                                new NotificationData.NotificationLink("inventory-lost")),
                        Delivery.EVERY_TIME);
        }
    }
}

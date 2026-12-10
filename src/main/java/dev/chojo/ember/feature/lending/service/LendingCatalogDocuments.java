/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * The documents a product of the lending catalog shows to one level: the open documents of its offered kinds and
 * pieces that are marked for partner stations, or marked public for members and the public.
 */
@Singleton
public class LendingCatalogDocuments {
    private final LendingCatalog catalog;
    private final InventoryAttachmentService attachments;

    @Inject
    public LendingCatalogDocuments(LendingCatalog catalog, InventoryAttachmentService attachments) {
        this.catalog = catalog;
        this.attachments = attachments;
    }

    /**
     * The documents of one product as one level sees it.
     *
     * @param stationId   the lending station
     * @param policy      what the level may see
     * @param audience    the level, which decides which mark counts
     * @param inventoryId the product
     * @return the documents, kind documents first
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the product is not offered under the policy
     */
    public List<InventoryAttachment> documents(
            int stationId, SharePolicy policy, LendingAudience audience, int inventoryId) {
        var product = catalog.product(stationId, policy, inventoryId, null, null);
        return audience == LendingAudience.PARTNERS
                ? attachments.lendable(product.kindIds(), product.pieceIds())
                : attachments.shownPublicly(product.kindIds(), product.pieceIds());
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Gear of one inventory a lending station offers partner stations as one set, such as a tent with its
 * benches and tables. A set is only ever offered whole; sending a request turns it into the lines of its
 * parts.
 *
 * @param id          the set
 * @param inventoryId the inventory whose gear it bundles
 * @param name        what partner stations see it as
 * @param description what partner stations read about it, in Markdown, empty for none
 * @param pictureKey  the key of its own photo, or {@code null}
 * @param position    its sort position among the sets of the inventory
 * @param parts       what one set holds, empty where every part has gone
 */
public record InventorySet(
        int id,
        int inventoryId,
        String name,
        String description,
        @Nullable String pictureKey,
        int position,
        List<InventorySetPart> parts) {}

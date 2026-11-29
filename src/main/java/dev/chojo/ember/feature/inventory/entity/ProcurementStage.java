/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

/** How far an open procurement has come. */
public enum ProcurementStage {
    /** Wanted, but not yet ordered anywhere. */
    PLANNED,
    /** Ordered, waiting to arrive. */
    ORDERED
}

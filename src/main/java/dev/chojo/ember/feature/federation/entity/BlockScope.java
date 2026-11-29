/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.entity;

/** What a lending block holds back. */
public enum BlockScope {
    /** Everything the station lends. */
    STATION,
    /** One inventory, all of it or a number of its pieces. */
    PRODUCT,
    /** One kind of an inventory, all of it or a number of its pieces. */
    KIND,
    /** Chosen pieces of one inventory, by name. */
    PIECES
}

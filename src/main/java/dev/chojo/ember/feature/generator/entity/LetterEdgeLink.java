/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import dev.chojo.ember.owner.Owner;

/**
 * The shared header or footer a letter prints instead of rows of its own.
 *
 * @param id      the variant
 * @param owner   the station or the association that keeps it, whose media library its pictures come from
 * @param spacing the space it brings, which replaces the letter's own where it is set
 */
public record LetterEdgeLink(int id, Owner owner, EdgeSpacing spacing) {

    /**
     * A link to a variant that keeps the letter's own spacing.
     *
     * @param id    the variant
     * @param owner the station or the association that keeps it
     */
    public LetterEdgeLink(int id, Owner owner) {
        this(id, owner, EdgeSpacing.NONE);
    }
}

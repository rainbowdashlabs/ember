/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

/**
 * How far a group looking after a profile field reaches into its answers.
 */
public enum FieldCareAccess {
    /** Reads the answers of every member the field is asked of. */
    READ,
    /** Reads them and writes them, past the field's own lock. */
    EDIT;

    /**
     * Whether this access writes answers.
     *
     * @return {@code true} for {@link #EDIT}
     */
    public boolean writes() {
        return this == EDIT;
    }
}

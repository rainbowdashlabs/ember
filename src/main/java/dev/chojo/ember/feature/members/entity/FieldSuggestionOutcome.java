/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

/**
 * How a suggested answer to a read-only profile field ended.
 */
public enum FieldSuggestionOutcome {
    /** Somebody who writes the field accepted it, and the answer carries the suggested value. */
    APPROVED,
    /** Somebody who writes the field turned it down; the answer stays as it was. */
    DENIED,
    /** Whoever suggested it took it back before anybody decided. */
    WITHDRAWN,
    /** A newer suggestion for the same answer took its place before anybody decided. */
    REPLACED
}

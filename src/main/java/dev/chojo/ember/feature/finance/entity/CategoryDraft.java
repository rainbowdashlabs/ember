/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/** A category as somebody enters it. */
public record CategoryDraft(
        @Nullable Integer parentId,
        @Nullable String name,
        @Nullable CategoryDirection direction) {}

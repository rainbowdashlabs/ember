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
 * @param id    the variant
 * @param owner the station or the association that keeps it, whose media library its pictures come from
 */
public record LetterEdgeLink(int id, Owner owner) {}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

/**
 * One reason a member cannot be marked former yet.
 *
 * @param kind  what holds them
 * @param count how many pieces they still hold, zero where nothing is counted
 */
public record FormerBlock(FormerBlockKind kind, int count) {}

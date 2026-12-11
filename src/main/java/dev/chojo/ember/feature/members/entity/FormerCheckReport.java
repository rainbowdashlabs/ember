/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import java.util.List;

/**
 * What marking a member former would meet: what keeps it from happening, and what stays open afterwards.
 *
 * @param canMarkFormer whether nothing keeps it from happening
 * @param blocks        what keeps it from happening
 * @param points        what stays open, which never keeps it from happening
 */
public record FormerCheckReport(boolean canMarkFormer, List<FormerBlock> blocks, List<LeavingPoint> points) {}

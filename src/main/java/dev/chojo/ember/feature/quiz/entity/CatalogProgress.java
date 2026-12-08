/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import java.util.List;

/**
 * How far a member has got in one training catalog.
 *
 * @param catalogId the training catalog
 * @param unseen    how many of its questions the member never answered
 * @param boxes     how many lie in each box, from the first to the last
 * @param due       how many are due now, the never seen ones included
 */
public record CatalogProgress(int catalogId, int unseen, List<Integer> boxes, int due) {}

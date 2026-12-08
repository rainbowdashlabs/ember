/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import java.util.List;

/**
 * How far a member has got in one training catalog, and the categories it can be trained by.
 *
 * @param catalogId  the training catalog
 * @param unseen     how many of its questions the member never answered
 * @param boxes      how many lie in each box, from the first to the last
 * @param due        how many are due now, the never seen ones included
 * @param levels     the difficulties its questions carry, lowest first; questions without one leave none
 * @param categories the categories its questions fall into, with how many each holds
 */
public record CatalogProgress(
        int catalogId,
        int unseen,
        List<Integer> boxes,
        int due,
        List<Integer> levels,
        List<TrainingCategory> categories) {

    /**
     * @param id        the category
     * @param name      its name
     * @param questions how many questions of the catalog fall into it
     */
    public record TrainingCategory(int id, String name, int questions) {}

    /** The same progress with the categories it can be trained by. */
    public CatalogProgress withCategories(List<TrainingCategory> categories) {
        return new CatalogProgress(catalogId, unseen, boxes, due, levels, List.copyOf(categories));
    }
}

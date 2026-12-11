/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * What a budget is called, for a reader who reads it.
 *
 * @param budgetId     the budget
 * @param name         its own name, empty where it goes by its category
 * @param categoryName the name of its category
 * @param year         its financial year
 */
public record BudgetLabel(int budgetId, String name, String categoryName, int year) {}

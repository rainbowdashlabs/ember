/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A standing fee as somebody enters it.
 *
 * @param categoryId   the category of income the payments are booked on, the partner's where collected there
 * @param name         what the fee is called
 * @param amountCents  the full amount a member owes, in euro cents
 * @param requestMonth the month of the day each year the period opens
 * @param requestDay   that day of the month
 * @param dueMonth     the month of the day each year the fee is due
 * @param dueDay       that day of the month
 * @param rates        other amounts for the members of some groups or the carriers of some tags
 * @param payers       who pays the fee; naming nobody means every member
 * @param joinRule     whether a member joining after the due date pays in the year of joining; the due date cuts
 *                     off when left out
 * @param membersRaise whether a member may set their own open dues higher
 */
public record DuesFeeDraft(
        @Nullable Integer categoryId,
        @Nullable String name,
        long amountCents,
        int requestMonth,
        int requestDay,
        int dueMonth,
        int dueDay,
        @Nullable List<FinanceDuesRate> rates,
        @Nullable RestrictionAudience payers,
        @Nullable DuesJoinRule joinRule,
        boolean membersRaise) {}

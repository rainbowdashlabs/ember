/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

/**
 * One recorded change to a station's finances, as the history shows it.
 *
 * @param id            the entry
 * @param accountId     the account it happened on, or null
 * @param fundId        the fund it happened on, or null
 * @param budgetId      the budget it happened on, or null
 * @param subject       the kind of thing changed
 * @param subjectId     the thing changed, or null
 * @param subjectMemberId the member the entry is about, or null
 * @param bookingYear   the financial year of the booking concerned, or null
 * @param bookingNumber the number of that booking, or null
 * @param bookingReference that booking's number as it is printed, such as {@code 2026/27-0007}, or null
 * @param action        what was done
 * @param actorKind     who acted
 * @param actorName     their name as it was then, as the partner reported it for a partner's person
 * @param partnerName   the partner station's name for a partner's person, empty otherwise
 * @param label         the thing as it read then
 * @param before        the changed fields before, or null
 * @param after         the changed fields after, or null
 * @param happenedAt    when it happened
 */
public record FinanceChange(
        int id,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer budgetId,
        ChangeSubject subject,
        @Nullable Integer subjectId,
        @Nullable Integer subjectMemberId,
        @Nullable Integer bookingYear,
        @Nullable Integer bookingNumber,
        @Nullable String bookingReference,
        ChangeAction action,
        ChangeActorKind actorKind,
        String actorName,
        String partnerName,
        String label,
        @Nullable Map<String, Object> before,
        @Nullable Map<String, Object> after,
        Instant happenedAt) {}

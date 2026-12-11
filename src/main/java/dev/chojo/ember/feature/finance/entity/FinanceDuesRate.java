/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A different amount dues set for the members of a group or the carriers of a tag, never for both at once.
 *
 * @param groupId     the group, or null for a rate of a tag
 * @param tagId       the tag, or null for a rate of a group
 * @param amountCents what its members owe, in euro cents
 */
public record FinanceDuesRate(
        @Nullable Integer groupId, @Nullable Integer tagId, long amountCents) {

    /** Reads a rate row with its group, tag and amount. */
    public static RowMapping<FinanceDuesRate> map() {
        return row -> new FinanceDuesRate(
                row.getObject("group_id", Integer.class),
                row.getObject("tag_id", Integer.class),
                row.getLong("amount_cents"));
    }

    /**
     * A rate for the members of a group.
     *
     * @param groupId     the group
     * @param amountCents what they owe
     * @return the rate
     */
    public static FinanceDuesRate group(int groupId, long amountCents) {
        return new FinanceDuesRate(groupId, null, amountCents);
    }

    /**
     * A rate for the carriers of a tag.
     *
     * @param tagId       the tag
     * @param amountCents what they owe
     * @return the rate
     */
    public static FinanceDuesRate tag(int tagId, long amountCents) {
        return new FinanceDuesRate(null, tagId, amountCents);
    }

    /**
     * Whether the rate is for exactly one group or one tag.
     *
     * @return true for a rate of one group or one tag
     */
    public boolean forOneGroupOrTag() {
        return (groupId == null) != (tagId == null);
    }

    /**
     * Whether a member owes this rate.
     *
     * @param groupIds the member's groups
     * @param tagIds   the member's tags
     * @return true where the member is in the rate's group or carries its tag
     */
    public boolean matches(List<Integer> groupIds, List<Integer> tagIds) {
        Integer group = groupId;
        Integer tag = tagId;
        return (group != null && groupIds.contains(group)) || (tag != null && tagIds.contains(tag));
    }

    /**
     * What a member owes: the lowest of the rates matching their groups and tags, or the full amount where none
     * matches. A matching rate applies even where it is above the full amount, since it is what its members pay
     * instead.
     *
     * @param fullCents the full amount
     * @param rates     the rates
     * @param groupIds  the member's groups
     * @param tagIds    the member's tags
     * @return the amount in euro cents
     */
    public static long lowestFor(
            long fullCents, List<FinanceDuesRate> rates, List<Integer> groupIds, List<Integer> tagIds) {
        return rates.stream()
                .filter(rate -> rate.matches(groupIds, tagIds))
                .mapToLong(FinanceDuesRate::amountCents)
                .min()
                .orElse(fullCents);
    }
}

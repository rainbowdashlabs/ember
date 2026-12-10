/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.entity;

import dev.chojo.ember.api.auth.StationUserType;

import java.util.List;

/**
 * How caregivers are billed against the children present: a fixed number of caregivers for the first group of
 * children, and one more per started group beyond it. Ten children per caregiver with two for the first group bills
 * two caregivers up to ten children, three from eleven and four from twenty-one.
 *
 * @param childTypes           the kinds of member that count as children
 * @param childGroupIds        the groups whose members count as children
 * @param childrenPerCaregiver how many children one billable caregiver stands for, at least one
 * @param firstGroupCaregivers how many caregivers are billable for the first group of children, at least one
 * @param listParticipants     whether each session names the children present
 */
public record CaregiverKey(
        List<StationUserType> childTypes,
        List<Integer> childGroupIds,
        int childrenPerCaregiver,
        int firstGroupCaregivers,
        boolean listParticipants) {
    public static final int DEFAULT_CHILDREN_PER_CAREGIVER = 10;
    public static final int DEFAULT_FIRST_GROUP_CAREGIVERS = 2;

    /**
     * The caregivers billable for so many children: the first group's caregivers, plus one per started group beyond
     * it, none without children.
     */
    public static int billableCaregivers(int children, int childrenPerCaregiver, int firstGroupCaregivers) {
        if (children <= 0 || childrenPerCaregiver <= 0) return 0;
        int startedGroups = (children + childrenPerCaregiver - 1) / childrenPerCaregiver;
        return startedGroups - 1 + Math.max(1, firstGroupCaregivers);
    }

    /** Whether the key bills at least one caregiver per child group and at least one for the first group. */
    public boolean valid() {
        return childrenPerCaregiver >= 1 && firstGroupCaregivers >= 1;
    }

    /**
     * A caregiver's billable hours as billed: only full hours count, so the exact shares of all sessions are
     * added up first and the sum is rounded up once, which keeps the gap to the real time as small as it gets.
     * A sum a hair above a whole number from adding fractions is taken as that number.
     */
    public static double fullHours(double exactHours) {
        if (exactHours <= 0) return 0;
        return Math.ceil(exactHours - 1e-9);
    }

    /**
     * The share of their hours each present caregiver is billed for: all of them while no more were present than
     * are billable, otherwise the billable ones spread over everybody present.
     */
    public static double share(int billableCaregivers, int presentCaregivers) {
        if (presentCaregivers <= 0) return 0;
        return Math.min(1.0, (double) billableCaregivers / presentCaregivers);
    }
}

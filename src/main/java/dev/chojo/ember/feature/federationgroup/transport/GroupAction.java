/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

/** What a station asks of the instance hosting a federation group. */
public enum GroupAction {
    /** Ask to join; a manager answers later. */
    REQUEST,
    /** Join at once with an invite. */
    JOIN,
    /** Leave the group. */
    LEAVE,
    /** Fetch the current roster. */
    PULL,
    /** Act as a managing station. */
    MANAGE,
    /** Mark or unmark another member as not to be paired with. */
    EXCLUDE,
    /** Tell the host the station moved to another instance. */
    ANNOUNCE
}

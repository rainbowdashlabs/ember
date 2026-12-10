/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

/** Whether a request to join a federation group was answered, and how. */
public enum GroupRequestStatus {
    /** Waiting for a manager. */
    PENDING,
    /** A manager let the station in. */
    ACCEPTED,
    /** A manager turned the station away, or the request waited too long. */
    DECLINED
}

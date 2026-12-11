/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Who made a change to a station's finances. */
public enum ChangeActorKind {
    /** A member of the station. */
    MEMBER,
    /** A person of a partner station, as the partner reported them. */
    PARTNER,
    /** The system, doing work nobody started by hand. */
    SYSTEM
}

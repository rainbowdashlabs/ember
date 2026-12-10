/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import java.util.UUID;

/**
 * A member's mark, or its withdrawal, that it does not want a pair with another member.
 *
 * @param otherStationUid the member it names
 * @param notPaired       whether the two are not to be paired
 */
public record ExcludePayload(UUID otherStationUid, boolean notPaired) {}

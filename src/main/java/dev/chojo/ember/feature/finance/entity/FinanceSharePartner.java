/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.UUID;

/**
 * A partner station the finances can be shared with: an active pair that has the finances switched on.
 *
 * @param partnerId  the station's partner row
 * @param stationUid the public identity of the partner station
 * @param name       its name as last known
 */
public record FinanceSharePartner(int partnerId, UUID stationUid, String name) {}

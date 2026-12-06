/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * An account shared with a partner station, as the keeping station sees it: the partner, not its people.
 *
 * @param partnerId         the keeping station's partner row of the station it is shared with
 * @param partnerStationUid the public identity of that station
 * @param partnerName       the name of that station as last known, or null
 */
public record FinanceAccountShare(
        int accountId,
        int partnerId,
        UUID partnerStationUid,
        @Nullable String partnerName,
        FinanceShareLevel level) {}

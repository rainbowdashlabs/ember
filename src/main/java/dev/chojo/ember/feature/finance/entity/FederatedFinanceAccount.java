/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.UUID;

/**
 * An account a partner station shares with the reader's station, as the reader reaches it.
 *
 * @param stationUid  the public identity of the station keeping it
 * @param stationName that station's name
 * @param accountUid  the public identity of the account
 * @param readable    the account as the keeping station names it, with the reader's access; its id is the one the
 *                    keeping station's bookings and invoices name
 * @param level       how far the keeping station shares it
 */
public record FederatedFinanceAccount(
        UUID stationUid, String stationName, UUID accountUid, ReadableAccount readable, FinanceShareLevel level) {}

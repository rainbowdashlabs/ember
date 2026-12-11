/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.UUID;

/**
 * An account a partner station shares with this station, as a member reaches it here, without asking the partner:
 * what dues plans collected on it name, and what decides who reads and keeps them.
 *
 * @param id          the account as this station knows it, which dues plans collected on it name
 * @param stationUid  the partner station keeping it
 * @param stationName the partner station's name
 * @param accountUid  the account's public identity at the partner, a fund's where only a fund is shared
 * @param name        its name as the partner last listed it
 * @param access      what the member may do: read, or keep its books where it is shared as manager
 */
public record FinanceReachedPartnerAccount(
        int id, UUID stationUid, String stationName, UUID accountUid, String name, AccountAccess access) {}

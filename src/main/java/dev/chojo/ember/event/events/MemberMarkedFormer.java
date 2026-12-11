/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.feature.members.entity.SoleHolding;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A member was marked former, by the station or by its cluster.
 *
 * @param stationId    the station
 * @param memberId     the member
 * @param soleHoldings the roles they held alone right before leaving
 * @param mailAddress  the real mail address of the account they were linked to, read before the link went; null where
 *                     there was none
 */
public record MemberMarkedFormer(
        int stationId,
        int memberId,
        List<SoleHolding> soleHoldings,
        @Nullable String mailAddress) implements DomainEvent {}

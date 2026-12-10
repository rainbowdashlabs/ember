/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import org.jspecify.annotations.Nullable;

/**
 * Somebody who keeps the books changed or removed a member's bank details for them.
 *
 * @param stationId     the station
 * @param memberId      the member whose bank details changed
 * @param actorMemberId the member who changed them
 * @param actorName     their name
 * @param maskedIban    the new IBAN masked to its last digits, or null where the details were removed
 */
public record MemberBankChanged(
        int stationId,
        int memberId,
        int actorMemberId,
        String actorName,
        @Nullable String maskedIban) implements DomainEvent {}

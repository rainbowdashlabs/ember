/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/** The payments on a member's dues now add up to what they owe. */
public record DuesPaid(int stationId, int entryId, int memberId, String planName) implements DomainEvent {}

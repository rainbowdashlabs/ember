/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/** An invoice was paid by a booking. */
public record FinanceInvoicePaid(int stationId, int invoiceId) implements DomainEvent {}

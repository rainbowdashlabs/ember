/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/** The amount of an invoice that left the inbox was changed. */
public record FinanceInvoiceAmountChanged(int stationId, int invoiceId) implements DomainEvent {}

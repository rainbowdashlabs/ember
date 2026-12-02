/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/** An invoice left the inbox and waits for payment. */
public record FinanceInvoiceApproved(int stationId, int invoiceId) implements DomainEvent {}

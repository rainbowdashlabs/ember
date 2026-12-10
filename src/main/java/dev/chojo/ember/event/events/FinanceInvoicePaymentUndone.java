/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/**
 * A payment of an invoice was taken back.
 *
 * @param stationId the station
 * @param invoiceId the invoice
 */
public record FinanceInvoicePaymentUndone(int stationId, int invoiceId) implements DomainEvent {}

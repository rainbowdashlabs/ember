/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * Where an issued invoice stands for the feature that issued it: what it bills, what was paid on it, what is still
 * open and whether it was cancelled. It is read without any bookkeeping right, so it carries nothing about the
 * recipient, the account or the bookings.
 *
 * @param invoiceId   the invoice
 * @param amountCents what the invoice bills in full
 * @param paidCents   what was paid on it so far
 * @param openCents   what is still owed, never below zero
 * @param state       where its claim stands: open, settled or let go
 * @param cancelled   whether the invoice was cancelled
 */
public record InvoiceClaimState(
        int invoiceId, long amountCents, long paidCents, long openCents, ClaimState state, boolean cancelled) {}

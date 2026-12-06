/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * What one person gave one holder in one year: the reader themselves, or a child in their care.
 *
 * @param memberId         the member the money was given for
 * @param name             their official name
 * @param ward             whether it is a child the reader looks after, not the reader
 * @param totalCents       all of it, in euro cents
 * @param unconfirmedCents the part no receipt confirms yet, in euro cents
 */
public record FinanceDonationShare(int memberId, String name, boolean ward, long totalCents, long unconfirmedCents) {}

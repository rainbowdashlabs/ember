/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.generator.entity.PlaceholderContributor;
import org.jspecify.annotations.Nullable;

/**
 * What a feature issuing an invoice through finance adds to it.
 *
 * @param placeholders the values its template prints beyond the invoice's own, by key
 * @param link         the mark the list of outgoing invoices shows on it, or null for none
 */
public record InvoiceIssueExtras(
        PlaceholderContributor placeholders, @Nullable InvoiceFeatureLink link) {
    /** Nothing added, as finance's own invoices are issued. */
    public static final InvoiceIssueExtras NONE = new InvoiceIssueExtras(PlaceholderContributor.NONE, null);
}

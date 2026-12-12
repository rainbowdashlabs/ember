/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * An outgoing invoice issued by another feature as the list of outgoing invoices marks it. Served on the station's
 * own pages only, never to a partner station.
 *
 * @param invoiceId the invoice
 * @param feature   the key of the feature that issued it
 * @param label     what the list shows, such as the name of the rental in the station's language
 * @param link      the page in that feature the invoice belongs to, or null where the reader may not open it or the
 *                  feature no longer knows it
 */
public record InvoiceFeatureMark(
        int invoiceId,
        String feature,
        String label,
        @Nullable String link) {}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;

import java.util.Collection;
import java.util.Map;

/**
 * What a feature that issues invoices through finance provides, so the list of outgoing invoices links each of its
 * invoices to the page it belongs to without finance reading that feature's tables. Implementations are bound in a
 * set, one per feature.
 */
public interface InvoiceFeatureLinks {
    /**
     * The key the feature's invoices are marked with.
     *
     * @return the key, as in {@link dev.chojo.ember.feature.finance.entity.InvoiceFeatureLink#feature()}
     */
    String feature();

    /**
     * The pages some of the feature's invoices belong to, for the reader.
     *
     * @param session    the reader, who reads every one of these invoices
     * @param invoiceIds the invoices, all of the reader's station and marked with this feature
     * @return the path of the page by invoice; an invoice the reader may not follow, or the feature no longer knows,
     *         is left out
     */
    Map<Integer, String> links(StationSession session, Collection<Integer> invoiceIds);
}

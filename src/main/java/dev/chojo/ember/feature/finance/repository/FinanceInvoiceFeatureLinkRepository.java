/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.InvoiceFeatureLink;
import jakarta.inject.Singleton;

import java.util.Map;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Stores which outgoing invoices another feature issued, which the list of outgoing invoices marks. */
@Singleton
public class FinanceInvoiceFeatureLinkRepository {

    /**
     * Marks an invoice as issued by a feature.
     *
     * @param invoiceId the invoice
     * @param link      the feature and the label shown
     */
    public void add(int invoiceId, InvoiceFeatureLink link) {
        query("""
                INSERT INTO finance_invoice_feature_link(invoice_id, feature, label)
                VALUES (:invoice_id, :feature, :label);""")
                .single(call().bind("invoice_id", invoiceId)
                        .bind("feature", link.feature())
                        .bind("label", link.label()))
                .insert();
    }

    /**
     * The marks of a station's outgoing invoices.
     *
     * @param stationId the station
     * @return the marks by invoice
     */
    public Map<Integer, InvoiceFeatureLink> outgoingOf(int stationId) {
        return query("""
                SELECT l.invoice_id, l.feature, l.label
                FROM finance_invoice_feature_link l
                     JOIN finance_invoice i ON i.id = l.invoice_id
                WHERE i.station_id = :station_id
                  AND i.direction = 'OUTGOING';""")
                .single(call().bind("station_id", stationId))
                .map(row -> Map.entry(
                        row.getInt("invoice_id"),
                        new InvoiceFeatureLink(row.getString("feature"), row.getString("label"))))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}

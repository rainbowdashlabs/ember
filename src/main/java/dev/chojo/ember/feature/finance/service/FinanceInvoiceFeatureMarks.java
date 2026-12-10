/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.InvoiceFeatureLink;
import dev.chojo.ember.feature.finance.entity.InvoiceFeatureMark;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceFeatureLinkRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Marks the outgoing invoices another feature issued, for the station's own list of outgoing invoices: the label the
 * feature gave each one, and the page it belongs to as that feature links it. Finance reads none of the feature's
 * tables; each feature answers for its own invoices through its {@link InvoiceFeatureLinks}. A partner station never
 * gets these marks.
 */
@Singleton
public class FinanceInvoiceFeatureMarks {
    private final FinanceInvoiceFeatureLinkRepository links;
    private final FinanceInvoiceService invoices;
    private final Map<String, InvoiceFeatureLinks> features;

    /**
     * Creates the service.
     *
     * @param links    the marks stored with the invoices
     * @param invoices the invoices, for which of them the reader reads
     * @param features the features that issue invoices, one each
     */
    @Inject
    public FinanceInvoiceFeatureMarks(
            FinanceInvoiceFeatureLinkRepository links,
            FinanceInvoiceService invoices,
            Set<InvoiceFeatureLinks> features) {
        this.links = links;
        this.invoices = invoices;
        this.features = features.stream()
                .collect(Collectors.toUnmodifiableMap(InvoiceFeatureLinks::feature, Function.identity()));
    }

    /**
     * The marks of the outgoing invoices of the reader's station that the reader reads, the oldest invoice first.
     *
     * @param session the reader
     * @return the marks, each with its link where the feature gives the reader one
     */
    public List<InvoiceFeatureMark> marks(StationSession session) {
        var stored = links.outgoingOf(session.stationId());
        if (stored.isEmpty()) return List.of();
        var readable = invoices.readableAmong(session, stored.keySet());
        var byFeature = readable.stream()
                .collect(Collectors.groupingBy(id -> stored.get(id).feature()));
        return byFeature.entrySet().stream()
                .flatMap(entry -> marksOf(session, entry.getKey(), entry.getValue(), stored).stream())
                .sorted(Comparator.comparingInt(InvoiceFeatureMark::invoiceId))
                .toList();
    }

    private List<InvoiceFeatureMark> marksOf(
            StationSession session, String feature, List<Integer> invoiceIds, Map<Integer, InvoiceFeatureLink> stored) {
        var provider = features.get(feature);
        Map<Integer, String> paths = provider == null ? Map.of() : provider.links(session, invoiceIds);
        return invoiceIds.stream()
                .map(id -> new InvoiceFeatureMark(id, feature, stored.get(id).label(), paths.get(id)))
                .toList();
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentTemplateRequest;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.generator.service.TemplateLibrary;
import dev.chojo.ember.owner.Owner;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The starter template for collective donation receipts, which every holder of a station issues them from.
 *
 * <p>Once a holder may issue donation receipts, a station without a collective receipt template in use gets the
 * library's collective receipt: a collective receipt after the official form for money donations and membership
 * fees, filled by the finance placeholders and headed by the station's logo and name. A station gets it once, and
 * every holder fills it with its own data. Whoever sets up the finances changes or replaces it like any other finance
 * template, and loads it from the library again to start over.
 */
@Singleton
public class FinanceReceiptTemplates {
    /** What the starter template is called, by which a station that already has it is recognised. */
    public static final String STARTER_NAME =
            TemplateLibrary.require(TemplateLibrary.COLLECTIVE_RECEIPT).name();

    private static final Logger log = LoggerFactory.getLogger(FinanceReceiptTemplates.class);

    private final DocumentTemplateService templates;

    @Inject
    public FinanceReceiptTemplates(DocumentTemplateService templates) {
        this.templates = templates;
    }

    /**
     * The starter template as the template editor sends it.
     *
     * @return the request creating it
     */
    public static DocumentTemplateRequest starter() {
        return TemplateLibrary.require(TemplateLibrary.COLLECTIVE_RECEIPT).template();
    }

    /**
     * Gives a station the starter template when it has no collective receipt template in use, so a holder that may
     * issue donation receipts can issue them at once. A station that has one, the starter or another, keeps it.
     *
     * @param stationId the station
     */
    public void ensureStarter(int stationId) {
        var station = new Owner.Station(stationId);
        if (templates
                .financeTemplate(station, TemplateFinanceKind.COLLECTIVE_RECEIPT)
                .isPresent()) return;
        int templateId = templates.createStarter(station, starter()).id();
        log.info("Created the starter collective receipt template {} for station {}", templateId, stationId);
    }
}

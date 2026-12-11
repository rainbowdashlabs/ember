/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;

import java.util.Locale;

/**
 * What an outgoing finance document is. Invoices are numbered in one series per holder and year, both kinds of
 * donation receipt together in another.
 */
public enum FinanceDocumentKind {
    /** An invoice the holder sends, open until a booking settles it. */
    INVOICE("RE"),
    /** A donation receipt for one donation. */
    DONATION_RECEIPT("SP"),
    /** A donation receipt for every donation of one donor in a year. */
    COLLECTIVE_RECEIPT("SP");

    private final String prefix;

    FinanceDocumentKind(String prefix) {
        this.prefix = prefix;
    }

    /** @return the kind of template that draws it */
    public TemplateFinanceKind template() {
        return TemplateFinanceKind.valueOf(name());
    }

    /** @return the series its numbers count in: invoices on their own, both kinds of receipt together */
    public FinanceDocumentKind series() {
        return this == INVOICE ? INVOICE : DONATION_RECEIPT;
    }

    /**
     * The number as printed, such as {@code RE-2026-0012}.
     *
     * @param year   the year it is issued in
     * @param number its running number within holder, series and year
     * @return the reference
     */
    public String reference(int year, int number) {
        return String.format(Locale.ROOT, "%s-%d-%04d", prefix, year, number);
    }

    /** @return whether it is a donation receipt of either kind */
    public boolean receipt() {
        return this != INVOICE;
    }
}

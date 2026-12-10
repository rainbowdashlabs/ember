/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * The CSV layouts of banks that are recognised without naming any column. A file is taken for a layout
 * when every column the layout names is among its headings; the layouts are tried in their order here.
 */
public enum FinanceCsvPreset {
    /** The DKB, which lists payer and payee apart. */
    DKB(new FinanceCsvMapping(
            null,
            "Buchungsdatum",
            null,
            "Betrag (€)",
            null,
            "Verwendungszweck",
            null,
            "Zahlungspflichtige*r",
            "Zahlungsempfänger*in",
            "IBAN",
            null,
            null)),
    /** The Volksbanken and Raiffeisenbanken. */
    VOLKSBANK(new FinanceCsvMapping(
            null,
            "Buchungstag",
            null,
            "Betrag",
            null,
            "Verwendungszweck",
            "Name Zahlungsbeteiligter",
            null,
            null,
            "IBAN Zahlungsbeteiligter",
            null,
            "Waehrung")),
    /** The Sparkassen, in their CSV-CAMT layout. */
    SPARKASSE(new FinanceCsvMapping(
            null,
            "Buchungstag",
            null,
            "Betrag",
            null,
            "Verwendungszweck",
            "Beguenstigter/Zahlungspflichtiger",
            null,
            null,
            "Kontonummer/IBAN",
            "Kundenreferenz (End-to-End)",
            "Waehrung")),
    /** The ING. */
    ING(new FinanceCsvMapping(
            null,
            "Buchung",
            null,
            "Betrag",
            null,
            "Verwendungszweck",
            "Auftraggeber/Empfänger",
            null,
            null,
            null,
            null,
            null));

    private final FinanceCsvMapping mapping;

    FinanceCsvPreset(FinanceCsvMapping mapping) {
        this.mapping = mapping;
    }

    /**
     * The columns of the layout.
     *
     * @return the mapping
     */
    public FinanceCsvMapping mapping() {
        return mapping;
    }
}

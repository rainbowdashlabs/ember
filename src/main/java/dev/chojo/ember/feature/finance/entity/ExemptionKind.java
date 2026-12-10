/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * What kind of notice a holder's tax privilege rests on. Each kind has its own sentence on the official form for
 * donation receipts, and carries receipts for its own number of years.
 */
public enum ExemptionKind {
    /** A Freistellungsbescheid for the last assessment period. */
    EXEMPTION_NOTICE(5, true),
    /** The annex to the corporation tax assessment (Anlage zum Körperschaftsteuerbescheid) for the last period. */
    TAX_ASSESSMENT_ANNEX(5, true),
    /** A separate finding under § 60a AO that the statutes meet the requirements, for a newly founded body. */
    SEPARATE_FINDING_60A(3, false);

    private final int years;
    private final boolean coversPeriod;

    ExemptionKind(int years, boolean coversPeriod) {
        this.years = years;
        this.coversPeriod = coversPeriod;
    }

    /** @return how many years after its date the notice carries donation receipts */
    public int years() {
        return years;
    }

    /** @return whether the notice covers an assessment period, which receipts then print */
    public boolean coversPeriod() {
        return coversPeriod;
    }
}

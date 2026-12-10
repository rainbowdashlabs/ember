/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

/**
 * Which sentence of the official donation receipt form states what an issuer's tax privilege rests on. The issuer
 * of a finance document picks it by the kind of its notice.
 */
public enum ExemptionStatement {
    /** Exempt by a Freistellungsbescheid for the last assessment period. */
    EXEMPTION_NOTICE,
    /** Exempt by the annex to the corporation tax assessment for the last assessment period. */
    TAX_ASSESSMENT_ANNEX,
    /** The statutes found to meet the requirements by a separate finding under § 60a AO, without a period. */
    SEPARATE_FINDING
}

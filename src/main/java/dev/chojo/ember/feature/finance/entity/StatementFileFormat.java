/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** The kinds of statement file a bank offers for download. */
public enum StatementFileFormat {
    /** The XML statement of the CAMT.053 standard, which every German bank offers. */
    CAMT053,
    /** A table of comma or semicolon separated values, read by a bank's known layout or by named columns. */
    CSV
}

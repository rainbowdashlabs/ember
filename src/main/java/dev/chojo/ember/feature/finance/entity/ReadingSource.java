/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Where the values read from an invoice's file came from. */
public enum ReadingSource {
    /** The structured data of an e-invoice: ZUGFeRD or Factur-X inside a PDF, or an XRechnung as plain XML. */
    E_INVOICE,
    /** The payment code (EPC069-12, "GiroCode") printed on the first page. */
    PAYMENT_CODE
}

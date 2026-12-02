/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * An invoice with the file it is kept in.
 *
 * @param title     what the document is called
 * @param fileName  the name it was uploaded under
 * @param mimeType  what kind of file it is
 * @param sizeBytes how large the file is
 */
public record InvoiceView(FinanceInvoice invoice, String title, String fileName, String mimeType, long sizeBytes) {}

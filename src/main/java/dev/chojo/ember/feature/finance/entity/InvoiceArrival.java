/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.documents.entity.Uploader;
import org.jspecify.annotations.Nullable;

/**
 * A file arriving in the finance inbox, past the intake already: an upload or an attachment taken by a mail
 * rule.
 *
 * @param title      what the invoice's document is called
 * @param fileName   the name its file is kept under
 * @param mimeType   the type the intake settled on, or null where there is none
 * @param data       the file
 * @param uploader   the member who put it in, or nobody for a file that arrived by mail
 * @param direction  which way its money goes
 * @param accountId  the account it should be put on, or null; left off when it is not usable
 * @param categoryId what its money should be for, or null; left off when it is not usable
 */
public record InvoiceArrival(
        String title,
        String fileName,
        @Nullable String mimeType,
        byte[] data,
        Uploader uploader,
        InvoiceDirection direction,
        @Nullable Integer accountId,
        @Nullable Integer categoryId) {}

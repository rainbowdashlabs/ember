/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * The document an invoice issued here is, as the invoice's page shows it.
 *
 * @param documentId the issued document
 * @param reference  its number as printed, such as RE-2026-0012
 * @param lastSentAt when it was last mailed, null where it never was
 */
public record IssuedDocument(
        int documentId, String reference, @Nullable Instant lastSentAt) {}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * An invoice issued to a member, which they download from their own finances.
 *
 * @param documentId the issued document
 * @param reference  its number as printed, such as {@code RE-2026-0012}
 */
public record FinanceOwnInvoice(int documentId, String reference) {}

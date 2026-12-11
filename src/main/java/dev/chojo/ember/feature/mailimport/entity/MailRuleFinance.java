/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.entity;

import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import org.jspecify.annotations.Nullable;

/**
 * What a rule filing into the finance inbox gives every invoice it files.
 *
 * <p>The account and category are defaults and nothing more: one that is archived or gone by the time a mail
 * arrives is left off the invoice, which then waits in the inbox without it.
 *
 * @param direction  which way the money of its invoices goes
 * @param accountId  the account its invoices are put on, or null for none
 * @param categoryId the category its invoices are given, or null for none
 */
public record MailRuleFinance(
        InvoiceDirection direction,
        @Nullable Integer accountId,
        @Nullable Integer categoryId) {}

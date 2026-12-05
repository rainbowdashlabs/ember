/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * Which columns of a CSV statement hold what, named by their headings.
 *
 * <p>Headings are compared without regard to case, surrounding spaces and the spelling of umlauts, so
 * {@code Währung} and {@code Waehrung} name the same column. Only the day and the amount are needed.
 *
 * @param delimiter       the character between the values, found from the heading line when left out
 * @param dateColumn      the day the bank booked the money
 * @param datePattern     how the day is written, such as {@code dd.MM.yyyy}; the usual forms are tried when left
 *                        out
 * @param amountColumn    the amount, signed, or unsigned together with a direction column
 * @param directionColumn a column marking money going out with {@code S}, {@code Soll}, {@code D} or
 *                        {@code Debit}, for a bank that writes amounts without a sign; or null
 * @param purposeColumn   the purpose text, or null
 * @param nameColumn      who paid or was paid, or null
 * @param payerColumn     who paid, for a bank that lists payer and payee apart; used for money coming in
 * @param payeeColumn     who was paid, for a bank that lists payer and payee apart; used for money going out
 * @param ibanColumn      the IBAN of whoever paid or was paid, or null
 * @param referenceColumn the reference the bank or the payer gave the line, or null
 * @param currencyColumn  the currency, which has to be the euro wherever it is named; or null
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FinanceCsvMapping(
        @Nullable String delimiter,
        @Nullable String dateColumn,
        @Nullable String datePattern,
        @Nullable String amountColumn,
        @Nullable String directionColumn,
        @Nullable String purposeColumn,
        @Nullable String nameColumn,
        @Nullable String payerColumn,
        @Nullable String payeeColumn,
        @Nullable String ibanColumn,
        @Nullable String referenceColumn,
        @Nullable String currencyColumn) {}

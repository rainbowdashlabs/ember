/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * A transfer a banking app can fill in from a payment code: who receives the money, to which IBAN,
 * how much and what for.
 *
 * <p>{@link #epcPayload()} writes it in the European Payments Council's quick response format
 * (EPC069-12, version 002, the one printed on invoices as "GiroCode"). A banking app reads the payee,
 * the IBAN, the amount and the text from it and shows the transfer for confirming; nothing is paid by
 * scanning.
 *
 * @param name        the payee, cut to the 70 characters the format takes
 * @param iban        where the money goes
 * @param bic         the payee's BIC, optional inside the euro payments area
 * @param amountCents the amount in euro cents, null to let the payer type it
 * @param text        the purpose shown on both statements, cut to the 140 characters the format takes
 */
public record PaymentOrder(
        String name,
        Iban iban,
        @Nullable String bic,
        @Nullable Long amountCents,
        @Nullable String text) {
    private static final int NAME_LIMIT = 70;
    private static final int TEXT_LIMIT = 140;

    /**
     * The payment order as the content of a payment code.
     *
     * @return the lines of the EPC format, joined by line feeds
     */
    public String epcPayload() {
        return String.join(
                "\n",
                "BCD",
                "002",
                "1",
                "SCT",
                bic == null ? "" : oneLine(bic, 11),
                oneLine(name, NAME_LIMIT),
                iban.value(),
                amountCents == null ? "" : amount(amountCents),
                "",
                "",
                text == null ? "" : oneLine(text, TEXT_LIMIT));
    }

    private static String amount(long cents) {
        return String.format(Locale.ROOT, "EUR%d.%02d", cents / 100, cents % 100);
    }

    private static String oneLine(String value, int limit) {
        String flat = value.replaceAll("[\\r\\n]+", " ").strip();
        return flat.length() > limit ? flat.substring(0, limit) : flat;
    }
}

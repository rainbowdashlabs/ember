/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * What was read from an invoice's file as it arrived: the values of an e-invoice, or of the payment code on its
 * first page. Nothing is guessed from text; a value the file does not carry exactly is left out.
 *
 * <p>The values prefill an invoice in the inbox and are kept beside it, so the invoice can show what came from the
 * file. They never replace what a person entered.
 *
 * @param source          where the values came from
 * @param invoiceNumber   the number printed on the invoice, or null
 * @param invoiceDate     the day of the invoice, or null
 * @param dueDate         the day it has to be paid by, or null
 * @param amountCents     the gross amount in euro cents, or null where the invoice is in another currency
 * @param vatCents        the VAT contained in the gross amount in euro cents, or null
 * @param vatRatePermille the VAT rate in tenths of a percent where the invoice has one rate only, or null
 * @param partyName       whoever the invoice is from (incoming) or to (outgoing), or null
 * @param iban            the IBAN the money goes to, for an incoming invoice only, or null
 * @param bic             the BIC belonging to that IBAN, or null
 * @param lines           the positions of an e-invoice, empty for a payment code or a reading kept before they
 *                        were read
 */
public record InvoiceReading(
        ReadingSource source,
        @Nullable String invoiceNumber,
        @Nullable LocalDate invoiceDate,
        @Nullable LocalDate dueDate,
        @Nullable Long amountCents,
        @Nullable Long vatCents,
        @Nullable Integer vatRatePermille,
        @Nullable String partyName,
        @Nullable String iban,
        @Nullable String bic,
        List<InvoiceLine> lines) {

    /** Takes a reading kept before positions were read, which arrives without them, as one without positions. */
    public InvoiceReading {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }

    /** A reading without positions, such as that of a payment code. */
    public InvoiceReading(
            ReadingSource source,
            @Nullable String invoiceNumber,
            @Nullable LocalDate invoiceDate,
            @Nullable LocalDate dueDate,
            @Nullable Long amountCents,
            @Nullable Long vatCents,
            @Nullable Integer vatRatePermille,
            @Nullable String partyName,
            @Nullable String iban,
            @Nullable String bic) {
        this(
                source,
                invoiceNumber,
                invoiceDate,
                dueDate,
                amountCents,
                vatCents,
                vatRatePermille,
                partyName,
                iban,
                bic,
                List.of());
    }

    /**
     * Whether nothing at all could be read, which is kept as no reading.
     *
     * @return true when every value is missing
     */
    public boolean carriesNothing() {
        return invoiceNumber == null
                && invoiceDate == null
                && dueDate == null
                && amountCents == null
                && vatCents == null
                && vatRatePermille == null
                && partyName == null
                && iban == null
                && bic == null;
    }
}

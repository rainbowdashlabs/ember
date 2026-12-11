/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What an invoice or a donation receipt a finance template draws states, beyond the station.
 *
 * @param number           the document's number as printed, such as RE-2026-0012
 * @param issuedOn         the day it is issued
 * @param dueDate          the day an invoice is due, null for a receipt
 * @param amountCents      the amount it states, in euro cents
 * @param purpose          what it is for
 * @param recipientName    the name it is addressed to
 * @param recipientAddress the postal address it is addressed to, empty where none is known
 * @param year             the year a collective receipt covers, null otherwise
 * @param donations        the donations a receipt confirms, the earliest first; empty for an invoice
 * @param holder           the holder that issues it
 * @param iban             the IBAN of the account an invoice is paid into, null where none is kept
 * @param bankName         the bank of that account, null where none is kept
 * @param invoice          the positions of an invoice with what they add up to, null for a receipt
 */
public record FinanceFacts(
        String number,
        LocalDate issuedOn,
        @Nullable LocalDate dueDate,
        long amountCents,
        String purpose,
        String recipientName,
        String recipientAddress,
        @Nullable Integer year,
        List<Donation> donations,
        Issuer holder,
        @Nullable String iban,
        @Nullable String bankName,
        @Nullable Invoice invoice) {

    public FinanceFacts {
        donations = List.copyOf(donations);
    }

    /**
     * What an invoice charges, as finance worked it out: every position with its net amount, the VAT per rate and the
     * totals. The gross is the amount the invoice states.
     *
     * @param positions  the positions in the order of the invoice
     * @param vat        the VAT per rate that occurs, the lowest rate first
     * @param netCents   the sum of the net amounts
     * @param vatCents   the sum of the VAT
     * @param grossCents the net total plus the VAT
     */
    public record Invoice(List<Position> positions, List<Vat> vat, long netCents, long vatCents, long grossCents) {
        public Invoice {
            positions = List.copyOf(positions);
            vat = List.copyOf(vat);
        }
    }

    /**
     * One position an invoice charges.
     *
     * @param text           what is charged
     * @param quantity       how many units
     * @param unit           what one unit is, or null
     * @param unitPriceCents the net price of one unit in euro cents
     * @param vatRate        the VAT rate in percent
     * @param netCents       the quantity times the unit price, in euro cents
     */
    public record Position(
            String text, BigDecimal quantity, @Nullable String unit, long unitPriceCents, int vatRate, long netCents) {}

    /**
     * The VAT of one rate.
     *
     * @param rate     the rate in percent
     * @param netCents the net amounts at that rate
     * @param vatCents the VAT on them
     */
    public record Vat(int rate, long netCents, long vatCents) {}

    /**
     * One donation a receipt confirms.
     *
     * @param day           the day the money came in
     * @param amountCents   what came in, in euro cents
     * @param membershipFee whether it is a membership fee rather than a gift of money
     * @param givenFor      the name of the person the money was given for where it is not the receipt's donor, such
     *                      as a child whose guardian is the donor; null where it is the donor
     */
    public record Donation(
            LocalDate day,
            long amountCents,
            boolean membershipFee,
            @Nullable String givenFor) {

        /** A donation given for the receipt's donor themselves. */
        public Donation(LocalDate day, long amountCents, boolean membershipFee) {
            this(day, amountCents, membershipFee, null);
        }
    }

    /**
     * The holder that issues a document, with what a donation receipt has to state of it.
     *
     * @param name                the holder's name
     * @param address             its postal address
     * @param taxNumber           its tax number, or null
     * @param taxOffice           the tax office that granted its exemption, or null
     * @param exemptionStatement  which official sentence states what its tax privilege rests on, or null
     * @param exemptionNoticeDate the day of its exemption notice, or null
     * @param exemptionPeriodFrom the first year of the assessment period the notice covers, or null
     * @param exemptionPeriodTo   the last year of that period, or null
     * @param exemptPurposes      the purposes it is exempt for, or null
     * @param signatory           who signs its receipts, or null
     * @param vatNote             what its invoices state about VAT, or null
     */
    public record Issuer(
            String name,
            String address,
            @Nullable String taxNumber,
            @Nullable String taxOffice,
            @Nullable ExemptionStatement exemptionStatement,
            @Nullable LocalDate exemptionNoticeDate,
            @Nullable Integer exemptionPeriodFrom,
            @Nullable Integer exemptionPeriodTo,
            @Nullable String exemptPurposes,
            @Nullable String signatory,
            @Nullable String vatNote) {}
}

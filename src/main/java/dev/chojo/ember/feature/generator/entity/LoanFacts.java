/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * What a document drawn for a loan of the station states about it: who borrows, for which days and what. A rental
 * agreement draws it, and an invoice issued for a loan prints it too.
 *
 * @param borrowerName   the name of the guest or member who borrows
 * @param billingAddress the postal address an invoice for the loan goes to, or null where none is known
 * @param phone          a phone number of the borrower, or null where none was given
 * @param dateFrom       the first day of the loan
 * @param dateTo         the last day of the loan
 * @param occasion       what the gear is for, empty where nothing was given
 * @param lines          what is lent, in the order of the loan
 * @param pieces         the pieces handed out for it, empty before any is set aside
 * @param priced         what the loan charges, as an invoice's positions with what they add up to, or null while it
 *                       charges nothing
 * @param depositCents   the deposit the loan asks, or null where it asks none
 */
public record LoanFacts(
        String borrowerName,
        @Nullable String billingAddress,
        @Nullable String phone,
        LocalDate dateFrom,
        LocalDate dateTo,
        String occasion,
        List<Line> lines,
        List<Piece> pieces,
        FinanceFacts.@Nullable Invoice priced,
        @Nullable Integer depositCents) {

    /** Keeps copies of the lines and the pieces, and a loan that charges nothing as one without a price. */
    public LoanFacts(
            String borrowerName,
            @Nullable String billingAddress,
            @Nullable String phone,
            LocalDate dateFrom,
            LocalDate dateTo,
            String occasion,
            List<Line> lines,
            List<Piece> pieces,
            FinanceFacts.@Nullable Invoice priced,
            @Nullable Integer depositCents) {
        this.borrowerName = borrowerName;
        this.billingAddress = billingAddress;
        this.phone = phone;
        this.dateFrom = dateFrom;
        this.dateTo = dateTo;
        this.occasion = occasion;
        this.lines = List.copyOf(lines);
        this.pieces = List.copyOf(pieces);
        this.priced = priced;
        this.depositCents = depositCents;
    }

    /** A loan without a deposit. */
    public LoanFacts(
            String borrowerName,
            @Nullable String billingAddress,
            @Nullable String phone,
            LocalDate dateFrom,
            LocalDate dateTo,
            String occasion,
            List<Line> lines,
            List<Piece> pieces,
            FinanceFacts.@Nullable Invoice priced) {
        this(borrowerName, billingAddress, phone, dateFrom, dateTo, occasion, lines, pieces, priced, null);
    }

    /** A loan that charges nothing. */
    public LoanFacts(
            String borrowerName,
            @Nullable String billingAddress,
            @Nullable String phone,
            LocalDate dateFrom,
            LocalDate dateTo,
            String occasion,
            List<Line> lines,
            List<Piece> pieces) {
        this(borrowerName, billingAddress, phone, dateFrom, dateTo, occasion, lines, pieces, null, null);
    }

    /**
     * One line of the loan.
     *
     * @param name     what is lent, by the name of its inventory, kind or piece
     * @param quantity how many
     */
    public record Line(String name, int quantity) {}

    /**
     * One piece set aside for the loan.
     *
     * @param name       its name
     * @param internalId its identifier at the station, or null
     */
    public record Piece(String name, @Nullable String internalId) {}
}

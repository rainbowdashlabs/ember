/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

/**
 * What kind of document about no member a template draws: one of the outgoing finance documents, or the rental
 * agreement of a loan. A template of any of these kinds is kept by a station only and is never offered for members,
 * self service or appointments. Only a finance kind may use the finance placeholders; only an invoice and a rental
 * agreement may use the values of a loan.
 *
 * <p>A finance kind is set up by whoever sets up the station's finances, one template in use per kind, and is never
 * signed. A rental agreement is set up by whoever edits templates, any number of them, and may ask for signatures.
 */
public enum TemplateFinanceKind {
    /** No finance document: a template of member documents. Sent by the editor to take a finance kind away. */
    NONE,
    /** An invoice a holder sends, open until a booking settles it. */
    INVOICE,
    /** A donation receipt for one donation. */
    DONATION_RECEIPT,
    /** A donation receipt for every donation of one donor in a year. */
    COLLECTIVE_RECEIPT,
    /** The agreement a guest signs for a loan, drawn for the loan and filed with it. */
    RENTAL_AGREEMENT;

    /**
     * Reads a stored finance kind.
     *
     * @param stored the column's value, null for a template of member documents
     * @return the kind, {@link #NONE} for none
     */
    public static TemplateFinanceKind of(@Nullable String stored) {
        return stored == null ? NONE : valueOf(stored);
    }

    /** @return the value to store, null for {@link #NONE} */
    public @Nullable String stored() {
        return this == NONE ? null : name();
    }

    /** @return whether the template draws a finance document */
    public boolean drawsFinance() {
        return this == INVOICE || this == DONATION_RECEIPT || this == COLLECTIVE_RECEIPT;
    }

    /** @return whether the template draws documents about no member, which are never offered for members */
    public boolean aboutNoMember() {
        return this != NONE;
    }

    /** @return whether the template may print the values of a loan: an invoice and a rental agreement */
    public boolean printsLoan() {
        return this == INVOICE || this == RENTAL_AGREEMENT;
    }
}

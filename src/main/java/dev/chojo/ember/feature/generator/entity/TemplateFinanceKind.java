/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

/**
 * Which outgoing finance document a template draws. A template with a finance kind draws documents about no
 * member: it is never offered for members, self service or appointments, and only it may use the finance
 * placeholders.
 */
public enum TemplateFinanceKind {
    /** No finance document: a template of member documents. Sent by the editor to take a finance kind away. */
    NONE,
    /** An invoice a holder sends, open until a booking settles it. */
    INVOICE,
    /** A donation receipt for one donation. */
    DONATION_RECEIPT,
    /** A donation receipt for every donation of one donor in a year. */
    COLLECTIVE_RECEIPT;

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
        return this != NONE;
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * The feature an outgoing invoice was issued by, such as the rental of gear, which the list of outgoing invoices
 * marks it with.
 *
 * @param feature the feature's key, the one its {@link dev.chojo.ember.feature.finance.service.InvoiceFeatureLinks}
 *                answers to
 * @param label   what the list shows, such as the name of the rental in the station's language
 */
public record InvoiceFeatureLink(String feature, String label) {
    /** The longest key and label kept. */
    public static final int LIMIT = 100;

    /**
     * A link with its key and label stripped and checked.
     *
     * @throws IllegalArgumentException where the key or the label is blank or longer than {@link #LIMIT}
     */
    public InvoiceFeatureLink {
        feature = checked(feature);
        label = checked(label);
    }

    private static String checked(String value) {
        String stripped = value == null ? "" : value.strip();
        if (stripped.isEmpty() || stripped.length() > LIMIT) {
            throw new IllegalArgumentException("An invoice feature link needs a key and a label of at most " + LIMIT);
        }
        return stripped;
    }
}

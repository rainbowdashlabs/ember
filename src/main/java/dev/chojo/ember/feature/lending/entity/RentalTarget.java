/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import java.util.Locale;
import java.util.Optional;

/**
 * One row of the catalog a guest asks about, written in the address as {@code inventory-<id>}, {@code art-<id>},
 * {@code item-<id>} or {@code set-<id>}.
 *
 * @param kind what the row is
 * @param id   the inventory, kind, piece or set
 */
public record RentalTarget(Kind kind, int id) {

    /** What a row of the catalog is. */
    public enum Kind {
        /** An inventory of copies, counted as a whole. */
        INVENTORY,
        /** A kind of an inventory, counted. */
        ART,
        /** One single piece. */
        ITEM,
        /** A set, counted in whole sets. */
        SET
    }

    /**
     * Reads a row as the address writes it.
     *
     * @param text the row, such as {@code art-12}
     * @return the row, empty when the text is none
     */
    public static Optional<RentalTarget> parse(String text) {
        int dash = text.indexOf('-');
        if (dash <= 0) return Optional.empty();
        String name = text.substring(0, dash).toUpperCase(Locale.ROOT);
        String number = text.substring(dash + 1);
        if (!number.matches("\\d{1,9}")) return Optional.empty();
        for (var kind : Kind.values()) {
            if (kind.name().equals(name)) return Optional.of(new RentalTarget(kind, Integer.parseInt(number)));
        }
        return Optional.empty();
    }

    /** The row as the address writes it. */
    @Override
    public String toString() {
        return kind.name().toLowerCase(Locale.ROOT) + "-" + id;
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

/**
 * What a form field the uploaded PDF brings is filled with.
 *
 * <p>A text field takes the text with its placeholders filled in; a check box is ticked where that
 * text means yes, or where it matches the value to compare with, the same way a check field drawn on
 * the page decides.
 *
 * @param fieldName   the fully qualified name of the form field
 * @param text        the text with placeholders
 * @param checkEquals for a check box: the value its filled text has to match, ignoring case, for the box
 *                    to be ticked, or null where any text meaning yes ticks it
 */
public record FormBinding(
        String fieldName, String text, @Nullable String checkEquals) {

    /** The columns {@link #map()} reads, in a form a query can splice in. */
    public static final String COLUMNS = "field_name, text, check_equals";

    /**
     * A binding that ticks a check box on any text meaning yes.
     *
     * @param fieldName the fully qualified name of the form field
     * @param text      the text with placeholders
     */
    public FormBinding(String fieldName, String text) {
        this(fieldName, text, null);
    }

    public static RowMapping<FormBinding> map() {
        return row ->
                new FormBinding(row.getString("field_name"), row.getString("text"), row.getString("check_equals"));
    }
}

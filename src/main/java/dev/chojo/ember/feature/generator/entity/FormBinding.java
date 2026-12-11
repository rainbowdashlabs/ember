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
 * <p>A text field takes the text with its placeholders filled in. A check box is ticked where its
 * condition holds, or without one where that text means yes, the same way a check field drawn on the page
 * decides ({@link #checkText()}).
 *
 * @param fieldName   the fully qualified name of the form field
 * @param text        the text with placeholders
 * @param checkCondition for a check box: the formula that ticks it where it holds ({@link TemplateFormula}),
 *                       or null where any text meaning yes ticks it
 */
public record FormBinding(
        String fieldName, String text, @Nullable String checkCondition) {

    /** The columns {@link #map()} reads, in a form a query can splice in. */
    public static final String COLUMNS = "field_name, text, check_condition";

    /**
     * A binding that ticks a check box on any text meaning yes.
     *
     * @param fieldName the fully qualified name of the form field
     * @param text      the text with placeholders
     */
    public FormBinding(String fieldName, String text) {
        this(fieldName, text, null);
    }

    /**
     * @return the text whose filled value decides whether a check box is ticked: the condition as its
     *     placeholder where there is one, the text otherwise
     */
    public String checkText() {
        return checkCondition == null ? text : PlaceholderExpression.Check.placeholder(checkCondition);
    }

    public static RowMapping<FormBinding> map() {
        return row ->
                new FormBinding(row.getString("field_name"), row.getString("text"), row.getString("check_condition"));
    }
}

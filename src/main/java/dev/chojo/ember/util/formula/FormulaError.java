/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

/** Why a formula could not be read. */
public enum FormulaError {
    /** A character that starts nothing a formula knows. */
    UNEXPECTED_CHARACTER,
    /** A text in quotes that is not closed. */
    UNCLOSED_TEXT,
    /** A reference that is opened and not closed, such as a bracket without its end. */
    UNCLOSED_REFERENCE,
    /** A name that is neither a function, a reference nor a truth value. */
    UNKNOWN_NAME,
    /** A function the formula calls that does not exist. */
    UNKNOWN_FUNCTION,
    /** A function called with too few or too many arguments. */
    ARGUMENT_COUNT,
    /** Something where a value was expected, or a value where an operator was. */
    UNEXPECTED_TOKEN,
    /** The formula ends where something still has to follow. */
    UNEXPECTED_END,
    /** A parenthesis that is not closed. */
    UNCLOSED_PARENTHESIS,
    /** A reference the caller does not know. */
    UNKNOWN_REFERENCE,
    /** Parentheses, negations or conditions nested deeper than a formula may go. */
    TOO_DEEP
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

/**
 * A formula that cannot be read, with where and why, so an editor can mark the place.
 *
 * <p>Only reading a formula fails. Evaluating one never does: a value of the wrong kind reads as missing.
 */
public final class FormulaException extends IllegalArgumentException {
    private final FormulaError error;
    private final int position;
    private final String detail;

    /**
     * @param error    why it cannot be read
     * @param position the index in the formula where the trouble starts
     * @param detail   what stands there, such as the unknown name, or empty
     */
    public FormulaException(FormulaError error, int position, String detail) {
        super(error + " at " + position + (detail.isEmpty() ? "" : ": " + detail));
        this.error = error;
        this.position = position;
        this.detail = detail;
    }

    /** @return why the formula cannot be read */
    public FormulaError error() {
        return error;
    }

    /** @return the index in the formula where the trouble starts */
    public int position() {
        return position;
    }

    /** @return what stands there, such as the unknown name, or empty */
    public String detail() {
        return detail;
    }
}

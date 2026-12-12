/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.jspecify.annotations.Nullable;

/**
 * The check behind a hidden form field that people never see and scripts fill in.
 *
 * <p>A public form carries one field that is hidden from sight, from screen readers and from the
 * keyboard. A person leaves it empty; a script that fills every field it finds does not. A route that
 * finds it filled answers exactly as it would on success and keeps nothing, so the script learns
 * nothing it could adjust to.
 */
public final class Honeypot {

    private Honeypot() {}

    /**
     * Whether the hidden field was filled in, which no person does.
     *
     * @param value what arrived in the hidden field, null when it was left out
     * @return true when the value holds anything besides whitespace
     */
    public static boolean caught(@Nullable String value) {
        return value != null && !value.isBlank();
    }
}

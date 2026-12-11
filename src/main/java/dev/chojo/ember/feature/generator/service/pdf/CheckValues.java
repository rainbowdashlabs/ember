/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service.pdf;

import dev.chojo.ember.util.YesWords;
import org.jspecify.annotations.Nullable;

/**
 * Whether a check field drawn on the page or a check box of an uploaded form is ticked.
 *
 * <p>Without a value to compare with, a box is ticked where its filled text means yes ({@link YesWords}).
 * With one, it is ticked exactly where the filled text, without surrounding blanks, is that value,
 * whatever the case: three boxes "weiblich", "männlich" and "divers" bound to the same gender answer tick
 * one of them.
 */
public final class CheckValues {
    private CheckValues() {}

    /**
     * @param filled the text of the box with its placeholders filled in
     * @param equals the value the filled text has to match, or null or blank where any yes ticks the box
     * @return whether the box is ticked
     */
    public static boolean ticks(String filled, @Nullable String equals) {
        if (equals == null || equals.isBlank()) return YesWords.saysYes(filled);
        return filled.strip().equalsIgnoreCase(equals.strip());
    }
}

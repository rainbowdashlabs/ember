/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/** The text a group message is signed over: its parts as a JSON array, so no value can run into the next. */
final class SignedText {
    private SignedText() {}

    static String of(@Nullable Object... parts) {
        return Json.MAPPER.writeValueAsString(Arrays.stream(parts)
                .map(part -> part == null ? "" : part.toString())
                .toList());
    }
}

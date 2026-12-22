/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

/**
 * How text from the wiki stands in what the model reads: angle brackets, double quotes and ampersands are written as
 * entities, so no title, path or passage can close a tag or an attribute or pass as an instruction of its own.
 */
public final class WikiMarkup {
    private WikiMarkup() {}

    /** Text from the wiki made safe to stand inside a tag or an attribute. */
    public static String escaped(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    /** Text as {@link #escaped} wrote it, with its entities turned back into characters, as a model quotes it. */
    public static String unescaped(String text) {
        return text.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&amp;", "&");
    }
}

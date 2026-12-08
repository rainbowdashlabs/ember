/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import java.util.Arrays;
import java.util.Locale;

/**
 * A flaw an AI check found in a question.
 *
 * @param kind what kind of flaw it is
 * @param text the flaw in one or two sentences, so that it can be fixed
 */
public record QuizFinding(Kind kind, String text) {

    /** The kinds of flaws a check looks for. */
    public enum Kind {
        UNCLEAR("Unklar", "Unclear"),
        SEVERAL_CORRECT("Mehrere richtig", "Several right"),
        FACTUAL_ERROR("Sachlich falsch", "Factual error"),
        GUESSABLE("Erratbar", "Guessable"),
        LEVEL("Schwierigkeit", "Level"),
        OTHER("Sonstiges", "Other");

        private final String german;
        private final String english;

        Kind(String german, String english) {
            this.german = german;
            this.english = english;
        }

        /** The kind the AI named, another flaw when it named none of these. */
        static Kind of(String name) {
            return Arrays.stream(values())
                    .filter(kind -> kind.name().equals(name.strip().toUpperCase(Locale.ROOT)))
                    .findFirst()
                    .orElse(OTHER);
        }

        /** How the kind is named at the start of the note it is filed as, in the catalog's language. */
        String label(String locale) {
            return "en".equals(locale) ? english : german;
        }
    }

    /** The note the finding is filed as: its kind, then its text. */
    String note(String locale) {
        return kind.label(locale) + ": " + text;
    }
}

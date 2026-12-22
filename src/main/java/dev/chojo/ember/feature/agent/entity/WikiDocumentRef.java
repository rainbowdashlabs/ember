/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * A wiki document as the agent names it: one of the station's own, written {@code wiki:12}, or one a partner shares,
 * written {@code partner:<station uid>:12}.
 *
 * @param partner the partner station sharing the document, or {@code null} for one of the station's own
 * @param fileId  the document's number at the station that holds it
 */
public record WikiDocumentRef(@Nullable UUID partner, int fileId) {
    private static final Pattern OWN = Pattern.compile("wiki:(\\d{1,9})");
    private static final Pattern SHARED = Pattern.compile("partner:([0-9a-fA-F-]{36}):(\\d{1,9})");

    /** One of the station's own documents. */
    public static WikiDocumentRef own(int fileId) {
        return new WikiDocumentRef(null, fileId);
    }

    /** A document a partner station shares. */
    public static WikiDocumentRef shared(UUID partner, int fileId) {
        return new WikiDocumentRef(partner, fileId);
    }

    /**
     * Reads a reference the model wrote.
     *
     * @return the reference, or empty for text in neither form
     */
    public static Optional<WikiDocumentRef> parse(@Nullable String text) {
        if (text == null) return Optional.empty();
        String value = text.strip();
        var own = OWN.matcher(value);
        if (own.matches()) return Optional.of(own(Integer.parseInt(own.group(1))));
        var shared = SHARED.matcher(value);
        if (!shared.matches()) return Optional.empty();
        try {
            return Optional.of(shared(UUID.fromString(shared.group(1)), Integer.parseInt(shared.group(2))));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Whether a partner shares the document rather than the station holding it itself. */
    public boolean isShared() {
        return partner != null;
    }

    /** The reference as the model is shown it and writes it back. */
    public String text() {
        return partner == null ? "wiki:" + fileId : "partner:" + partner + ":" + fileId;
    }
}

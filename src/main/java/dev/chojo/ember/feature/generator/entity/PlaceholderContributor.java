/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import java.util.Optional;

/**
 * Values another feature adds to a finance document it has issued, such as the loan an invoice bills, by the keys a
 * template uses. A key the built-in values of the document already fill keeps that value; the contributor is asked
 * only for the keys left without one.
 */
@FunctionalInterface
public interface PlaceholderContributor {
    /** A contributor that adds nothing. */
    PlaceholderContributor NONE = (key, language) -> Optional.empty();

    /**
     * The value of a key, as the template prints it.
     *
     * @param key      the key, a date with the format written after it
     * @param language the language the template writes in
     * @return the value, empty where the contributor knows no such key
     */
    Optional<String> value(String key, DocumentLanguage language);
}

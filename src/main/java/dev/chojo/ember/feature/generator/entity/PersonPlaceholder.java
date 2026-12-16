/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * One value of one person a document names, such as {@code guardian1.email}: every person has every field
 * ({@link PersonField}) under the prefix of their role ({@link PersonRole}).
 *
 * <p>In the picker a person's values stand below the {@link PlaceholderSubgroup#DETAILS details} of their
 * category. Every person but the member is named in front of the label, "Erziehungsberechtigte 1: Vorname", so a
 * label shows whose value it is wherever it stands.
 *
 * @param role  whose value it is
 * @param field which value it is
 */
public record PersonPlaceholder(PersonRole role, PersonField field) {

    /** @return the key a template writes */
    public String key() {
        return role.prefix() + field.suffix();
    }

    /**
     * @param role  whose value it is
     * @param field which value it is
     * @return the key a template writes for it
     */
    public static String key(PersonRole role, PersonField field) {
        return new PersonPlaceholder(role, field).key();
    }

    /**
     * @param language the language the picker speaks
     * @param values   the answers the value can have, such as those of the gender field, or none
     * @return the placeholder as the catalogue offers it
     */
    public Placeholder in(DocumentLanguage language, List<String> values) {
        String name = field.word(language);
        String categoryWord = role.category().word(language);
        return new Placeholder(
                key(),
                role == PersonRole.MEMBER ? name : categoryWord + ": " + name,
                role.category(),
                List.of(categoryWord, PlaceholderSubgroup.DETAILS.word(language), name),
                field.informal(),
                false,
                field.dateKind(),
                values);
    }

    /** @return every value of every person, by person and then by field */
    public static List<PersonPlaceholder> all() {
        return Arrays.stream(PersonRole.values())
                .flatMap(role -> Arrays.stream(PersonField.values()).map(field -> new PersonPlaceholder(role, field)))
                .toList();
    }

    /**
     * @param key a key a template wrote, with or without a format
     * @return the person's value it names, or empty where it names none
     */
    public static Optional<PersonPlaceholder> of(String key) {
        String base = PlaceholderKey.parse(key).base();
        return PersonRole.of(base)
                .flatMap(role -> PersonField.of(base.substring(role.prefix().length()))
                        .map(field -> new PersonPlaceholder(role, field)));
    }
}

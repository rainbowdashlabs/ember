/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Optional;

/**
 * A value every person a document names has ({@link PersonRole}), whoever they are.
 *
 * <p>Names are official names: the register's first name and surname. The called name is the one exception and
 * only an informal template may name it. The birth date and the gender are the person's answers to the station's
 * birth date field and gender field; member since and the member type are those of the person's membership.
 */
public enum PersonField {
    /** The official first name. */
    FIRST_NAME("firstName", "Vorname", "First name", null, false),
    /** The surname. */
    LAST_NAME("lastName", "Nachname", "Last name", null, false),
    /** First name and surname. */
    FULL_NAME("fullName", "Vor- und Nachname", "First and last name", null, false),
    /** The name the person is called by. */
    CALLED_NAME("calledName", "Rufname", "Called name", null, true),
    /** The answer to the station's birth date field. */
    BIRTH_DATE("birthDate", "Geburtsdatum", "Date of birth", DateKind.DATE, false),
    /** The full years since the birth date. */
    AGE("age", "Alter", "Age", null, false),
    /** The day the person joined. */
    JOIN_DATE("joinDate", "Mitglied seit", "Member since", DateKind.DATE, false),
    /** The kind of membership. */
    USER_TYPE("userType", "Mitgliedsart", "Member type", null, false),
    /** The mail address of the person's account, where mail can reach it. */
    EMAIL("email", "E-Mail-Adresse", "Email address", null, false),
    /** The answer to the station's gender field. */
    GENDER("gender", "Geschlecht", "Gender", null, false);

    private final String suffix;
    private final String german;
    private final String english;
    private final @Nullable DateKind dateKind;
    private final boolean informal;

    PersonField(String suffix, String german, String english, @Nullable DateKind dateKind, boolean informal) {
        this.suffix = suffix;
        this.german = german;
        this.english = english;
        this.dateKind = dateKind;
        this.informal = informal;
    }

    /** @return what a template writes after the person's prefix, such as {@code email} */
    public String suffix() {
        return suffix;
    }

    /**
     * @param language the language the picker speaks
     * @return what the value is called
     */
    public String word(DocumentLanguage language) {
        return language.pick(german, english);
    }

    /** @return what kind of date it holds, or null where it holds none */
    public @Nullable DateKind dateKind() {
        return dateKind;
    }

    /** @return whether only an informal template may name it */
    public boolean informal() {
        return informal;
    }

    /**
     * @param suffix what a template wrote after a person's prefix
     * @return the field, or empty where it is none
     */
    public static Optional<PersonField> of(String suffix) {
        return Arrays.stream(values())
                .filter(field -> field.suffix.equals(suffix))
                .findFirst();
    }
}

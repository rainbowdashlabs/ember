/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import java.util.Arrays;
import java.util.Optional;

/**
 * A person a document can name, each with the same values ({@link PersonField}) under its own prefix.
 *
 * <p>The member and the guardians are known only from the member a document is about; the issuer and the person
 * who creates the document are known without one, which is how an invoice or a donation receipt names them.
 */
public enum PersonRole {
    /** The member the document is about. */
    MEMBER("member.", PlaceholderCategory.MEMBER, SubjectRole.MEMBER, true),
    /** The member's first guardian. */
    GUARDIAN1("guardian1.", PlaceholderCategory.GUARDIAN1, SubjectRole.GUARDIAN, true),
    /** The member's second guardian. */
    GUARDIAN2("guardian2.", PlaceholderCategory.GUARDIAN2, SubjectRole.GUARDIAN, true),
    /** The member who issues the document for the station ({@link DocumentIssuer}). */
    ISSUER("issuer.", PlaceholderCategory.ISSUER, SubjectRole.ISSUER, false),
    /** The member who creates the document. */
    CREATOR("generatedBy.", PlaceholderCategory.CREATOR, SubjectRole.CREATOR, false);

    private final String prefix;
    private final PlaceholderCategory category;
    private final SubjectRole subject;
    private final boolean ofTheMember;

    PersonRole(String prefix, PlaceholderCategory category, SubjectRole subject, boolean ofTheMember) {
        this.prefix = prefix;
        this.category = category;
        this.subject = subject;
        this.ofTheMember = ofTheMember;
    }

    /** @return what a template writes before the field, such as {@code guardian1.} */
    public String prefix() {
        return prefix;
    }

    /** @return the category the picker shows the person's values under */
    public PlaceholderCategory category() {
        return category;
    }

    /** @return why the person's data is in a document that reads one of their values */
    public SubjectRole subject() {
        return subject;
    }

    /** @return whether the person is known only from the member a document is about */
    public boolean ofTheMember() {
        return ofTheMember;
    }

    /**
     * @param key a key a template wrote, without a format
     * @return the role whose prefix the key starts with, or empty where it names no person
     */
    public static Optional<PersonRole> of(String key) {
        return Arrays.stream(values())
                .filter(role -> key.startsWith(role.prefix))
                .findFirst();
    }
}

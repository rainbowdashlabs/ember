/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One set of values for every person a document names, written under each person's prefix. */
class PersonPlaceholderTest {

    /** Every person has every field, and the keys templates wrote before keep their spelling. */
    @Test
    void everyPersonHasEveryFieldUnderTheirPrefix() {
        assertEquals(
                PersonRole.values().length * PersonField.values().length,
                PersonPlaceholder.all().size());
        assertEquals("member.firstName", PersonPlaceholder.key(PersonRole.MEMBER, PersonField.FIRST_NAME));
        assertEquals("guardian1.fullName", PersonPlaceholder.key(PersonRole.GUARDIAN1, PersonField.FULL_NAME));
        assertEquals("issuer.fullName", PersonPlaceholder.key(PersonRole.ISSUER, PersonField.FULL_NAME));
        assertEquals("generatedBy.fullName", PersonPlaceholder.key(PersonRole.CREATOR, PersonField.FULL_NAME));
        assertEquals("guardian2.email", PersonPlaceholder.key(PersonRole.GUARDIAN2, PersonField.EMAIL));
    }

    /** A key with a format reads as its person and field; a profile answer or the issuer's function is none. */
    @Test
    void aKeyReadsAsItsPersonAndField() {
        assertEquals(
                Optional.of(new PersonPlaceholder(PersonRole.ISSUER, PersonField.BIRTH_DATE)),
                PersonPlaceholder.of("issuer.birthDate|long"));
        assertTrue(PersonPlaceholder.of("guardian1.profile.16").isEmpty());
        assertTrue(PersonPlaceholder.of("issuer.function").isEmpty());
        assertTrue(PersonPlaceholder.of("station.name").isEmpty());
    }

    /** The member's values stand under Stammdaten; every other person's label shows whose value it is. */
    @Test
    void theLabelShowsWhoseValueItIs() {
        var member = new PersonPlaceholder(PersonRole.MEMBER, PersonField.GENDER).in(DocumentLanguage.DE, List.of("w"));
        var creator = new PersonPlaceholder(PersonRole.CREATOR, PersonField.EMAIL).in(DocumentLanguage.DE, List.of());

        assertEquals("Geschlecht", member.label());
        assertEquals(List.of("Mitglied", "Stammdaten", "Geschlecht"), member.path());
        assertEquals(List.of("w"), member.values());
        assertEquals("Erstellt von: E-Mail-Adresse", creator.label());
        assertTrue(new PersonPlaceholder(PersonRole.GUARDIAN1, PersonField.CALLED_NAME)
                .in(DocumentLanguage.DE, List.of())
                .informal());
    }

    /** A pronoun is written under its person; a key without a person is the member's. */
    @Test
    void aPronounBelongsToAPerson() {
        var pronoun = PronounKey.parse("guardian1.pronoun.possessive.start.en").orElseThrow();

        assertEquals(PersonRole.GUARDIAN1, pronoun.person());
        assertEquals("guardian1.pronoun.possessive.start.en", pronoun.key());
        assertEquals(
                PersonRole.MEMBER,
                PronounKey.parse("pronoun.salutation").orElseThrow().person());
        assertEquals(
                "member.pronoun.salutation",
                PronounKey.parse("pronoun.salutation").orElseThrow().key());
    }
}

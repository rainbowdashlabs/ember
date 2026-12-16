/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service.wordform;

import dev.chojo.ember.feature.generator.entity.BuiltInPlaceholder;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.PersonPlaceholder;
import dev.chojo.ember.feature.generator.entity.PersonRole;
import dev.chojo.ember.feature.generator.entity.PronounKey;
import dev.chojo.ember.feature.generator.entity.TemplateQuestionKind;
import dev.chojo.ember.feature.generator.service.Pronouns;
import dev.chojo.ember.feature.members.entity.PronounPreset;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/**
 * The example values the preview of a Word form fills its places with, so the text in a field can be
 * compared with the text around it. They are as long as real values usually are: a name, a date, a short
 * text. A place keeps what the form holds in it already, a box is ticked and a list shows its first entry.
 */
final class FormSamples {
    /** What a ticked box holds. */
    static final String YES = "Ja";

    private static final String DAY = "30.09.2026";

    private static final Map<String, String> BUILT_IN = Map.of(
            BuiltInPlaceholder.STATION_NAME.key(), "Jugendfeuerwehr Musterstadt", BuiltInPlaceholder.TODAY.key(), DAY);

    private FormSamples() {}

    /**
     * @param spot      a place of the form
     * @param memberKey the member's value it prints, or null where it is asked
     * @param kind      how it is asked where it is
     * @return what the preview fills it with
     */
    static String of(FormSpot spot, @Nullable String memberKey, TemplateQuestionKind kind) {
        if (memberKey != null) {
            return PersonPlaceholder.of(memberKey)
                    .map(FormSamples::personSample)
                    .or(() -> PronounKey.parse(memberKey).map(FormSamples::pronounSample))
                    .orElseGet(() -> BUILT_IN.getOrDefault(memberKey, "A-12345"));
        }
        String preset = spot.preset();
        return switch (kind) {
            case CHECK -> YES;
            case DATE -> DAY;
            case NUMBER -> preset == null ? "12" : preset;
            case CHOICE ->
                preset != null
                        ? preset
                        : spot.limits().choices().stream().findFirst().orElse("Auswahl");
            case TEXT -> preset == null ? "Beispieltext" : preset;
        };
    }

    /** A value of a person as long as a real one: the member is Max, a guardian Maria, anyone else Erika. */
    private static String personSample(PersonPlaceholder placeholder) {
        boolean member = placeholder.role() == PersonRole.MEMBER;
        boolean guardian = placeholder.role().ofTheMember() && !member;
        String first = member ? "Max" : guardian ? "Maria" : "Erika";
        String last = member || guardian ? "Mustermann" : "Musterfrau";
        return switch (placeholder.field()) {
            case FIRST_NAME, CALLED_NAME -> first;
            case LAST_NAME -> last;
            case FULL_NAME -> first + " " + last;
            case BIRTH_DATE -> member ? "01.04.2012" : "12.06.1984";
            case AGE -> member ? "14" : "42";
            case JOIN_DATE -> "15.09.2020";
            case USER_TYPE -> "Mitglied";
            case EMAIL -> first.toLowerCase(Locale.ROOT) + "@example.org";
            case GENDER -> member ? "männlich" : "weiblich";
        };
    }

    /** A pronoun or salutation as the male preset writes it in German: er, seinen, Herr. */
    private static String pronounSample(PronounKey pronoun) {
        return Pronouns.of(pronoun, PronounPreset.MALE.in(DocumentLanguage.DE), "Max", DocumentLanguage.DE);
    }
}

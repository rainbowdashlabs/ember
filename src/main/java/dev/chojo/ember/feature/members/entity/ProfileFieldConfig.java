/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.question.QuestionConfigs;
import dev.chojo.ember.feature.question.QuestionSettings;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * What a profile field's question is made of, parsed from JSON.
 *
 * <p>Only the meaning lives here. How the question is put to one audience, which is its place on the
 * form, its width, whether that audience may write it and whether that audience must answer, belongs
 * to the assignment instead: the same question is asked of several, and they do not have to agree
 * about any of those.
 *
 * <p>The five expiry settings are all optional, and what a missing one means is decided in one place:
 * {@link ExpirySettings#of(ProfileFieldConfig)}.
 *
 * @param description   a sentence describing what the question is after, shown under its label. A
 *                       field name has to be short enough for a table column, which leaves no room
 *                       to spell out what counts as an answer, and the person filling it in is the one
 *                       who needs to know.
 * @param notifyOnChange whether changes to this field require manager acknowledgement
 * @param overview       whether the field is shown in the member overview table
 * @param options        the list of allowed values for ENUM fields
 * @param defaultValue   the default value for new members
 * @param computed       whether this field is computed from another field
 * @param sourceField    the name of the question a computed field counts from, which is what was
 *                       written down before questions could be pointed at, and is still what an
 *                       older field carries
 * @param sourceFieldId  the question a computed field counts from. Preferred over the name, because
 *                       renaming a question used to leave the age counting from nothing
 * @param ageMode        the age calculation mode (e.g. for AGE-type fields)
 * @param showAge        whether a date of birth is shown with the age it makes. Only a switched off
 *                       age is written down, so a missing value means shown, which is what every
 *                       date of birth saved before there was a switch still does
 * @param warnFromDays     how many days before an expiry date its value starts to show as running out
 * @param reminderDays     the days before an expiry date on which a reminder goes out, 0 meaning the
 *                         last valid day itself
 * @param repeatEveryDays  how often a reminder goes out again once an expiry date has passed, until a
 *                         new date is entered; nothing means once
 * @param remindMember     whether the member, and whoever looks after them, is reminded
 * @param remindManagement whether the member management is reminded
 * @param remindCaretakers whether the members of the groups looking after the field with writing are reminded
 * @param suggestable      whether a member, or whoever looks after them, may suggest a new answer while the
 *                         field is read-only for them. An assignment may decide otherwise for its audience.
 * @param suggestionDocumentRequired whether a suggestion has to come with a document
 * @param suggestionDocumentHint     which document is meant, shown to whoever suggests; null for no hint
 * @param pronouns         for a gender field, the pronouns each answer stands for, keyed by the answer and
 *                         then by language code ({@link DocumentLanguage#code()}). An answer or a language without
 *                         pronouns uses the member's first name.
 */
public record ProfileFieldConfig(
        @Nullable String description,
        boolean notifyOnChange,
        boolean overview,
        @Nullable List<String> options,
        @Nullable Object defaultValue,
        boolean computed,
        @Nullable String sourceField,
        @Nullable Integer sourceFieldId,
        @Nullable String ageMode,
        @Nullable Boolean showAge,
        @Nullable Integer warnFromDays,
        @Nullable List<Integer> reminderDays,
        @Nullable Integer repeatEveryDays,
        @Nullable Boolean remindMember,
        @Nullable Boolean remindManagement,
        @Nullable Boolean remindCaretakers,
        @Nullable Boolean suggestable,
        @Nullable Boolean suggestionDocumentRequired,
        @Nullable String suggestionDocumentHint,
        @Nullable Map<String, Map<String, PronounSet>> pronouns) {
    /** The longest hint on which document a suggestion needs. */
    public static final int MAX_SUGGESTION_HINT_LENGTH = 500;

    private static final ProfileFieldConfig EMPTY = new ProfileFieldConfig(
            null, false, false, null, null, false, null, null, null, null, null, null, null, null, null, null, null,
            null, null, null);

    /**
     * The pronouns one answer of a gender field stands for in one language.
     *
     * @param answer   the answer as it is stored, or null where there is none
     * @param language the language of the document
     * @return the pronouns, or empty where the member's first name stands instead
     */
    public Optional<PronounSet> pronounsOf(@Nullable String answer, DocumentLanguage language) {
        if (answer == null || pronouns == null) return Optional.empty();
        return Optional.ofNullable(pronouns.get(answer))
                .map(byLanguage -> byLanguage.get(language.code()))
                .filter(set -> !set.saysNothing());
    }

    /**
     * The settings as a gender field keeps them: pronouns only for the answers it still offers, none
     * in a language that names no word, and none for an answer that names a word in no language, which
     * all mean the member's first name.
     *
     * @return the settings with their pronouns so pruned, or as they are where they name none
     */
    public ProfileFieldConfig withPronounsOfItsAnswers() {
        if (pronouns == null) return this;
        var kept = new LinkedHashMap<String, Map<String, PronounSet>>();
        for (String answer : Objects.requireNonNullElse(options, List.<String>of())) {
            var spoken = new LinkedHashMap<String, PronounSet>();
            Objects.requireNonNullElse(pronouns.get(answer), Map.<String, PronounSet>of())
                    .forEach((language, words) -> {
                        if (words != null && !words.saysNothing()) spoken.put(language, words);
                    });
            if (!spoken.isEmpty()) kept.put(answer, spoken);
        }
        return withPronouns(kept);
    }

    /**
     * @param pronouns the pronouns of each answer, keyed by the answer and then by language code
     * @return the same settings with these pronouns
     */
    public ProfileFieldConfig withPronouns(Map<String, Map<String, PronounSet>> pronouns) {
        return new ProfileFieldConfig(
                description,
                notifyOnChange,
                overview,
                options,
                defaultValue,
                computed,
                sourceField,
                sourceFieldId,
                ageMode,
                showAge,
                warnFromDays,
                reminderDays,
                repeatEveryDays,
                remindMember,
                remindManagement,
                remindCaretakers,
                suggestable,
                suggestionDocumentRequired,
                suggestionDocumentHint,
                pronouns);
    }

    /** Whether the field takes suggested answers where it is read-only, unless an assignment decides otherwise. */
    public boolean takesSuggestions() {
        return Boolean.TRUE.equals(suggestable);
    }

    /** Whether a suggested answer has to come with a document. */
    public boolean suggestionNeedsDocument() {
        return Boolean.TRUE.equals(suggestionDocumentRequired);
    }

    /**
     * The settings of a field that names none.
     */
    public static ProfileFieldConfig empty() {
        return EMPTY;
    }

    /**
     * Parses a JSON string into a {@link ProfileFieldConfig}, returning a default empty config on failure.
     *
     * @param json the JSON configuration string, may be null or blank
     * @return the parsed config or a default empty config
     */
    public static ProfileFieldConfig parse(String json) {
        return QuestionConfigs.parse(json, ProfileFieldConfig.class, EMPTY);
    }

    public String toJson() {
        return QuestionConfigs.toJson(this);
    }

    /**
     * What this field shows about the question it asks, as everything that measures one reads it.
     *
     * @param required whether an answer is expected, which the field carries rather than its config
     */
    public QuestionSettings settings(boolean required) {
        return QuestionSettings.required(required).withDefault(defaultValue).withOptions(options);
    }

    /**
     * What this field does as an expiry date, with every setting it leaves out filled in.
     */
    public ExpirySettings expiry() {
        return ExpirySettings.of(this);
    }
}

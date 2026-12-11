/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A pronoun for a person a template names: {@code <person>pronoun.<role>}, such as
 * {@code guardian1.pronoun.subject}, followed by {@code .start} where it opens a sentence, and for a possessive by
 * the ending it takes ({@code member.pronoun.possessive.en} writes "seinen", "ihren" or "Lenas").
 *
 * <p>Which words stand there follows the person's answer to the station's gender field, in the language of the
 * template; without an answer, or for an answer without pronouns, the official first name stands, and nothing
 * for the salutation. A key without a person ({@code pronoun.subject}) is the member's, as templates wrote it
 * before every person had pronouns; the picker no longer offers it.
 *
 * @param person        whose pronoun it is
 * @param role          where in the sentence it stands
 * @param sentenceStart whether it opens a sentence and starts with a capital
 * @param ending        the ending a possessive takes, {@link PossessiveEnding#NONE} for every other role
 */
public record PronounKey(PersonRole person, PronounRole role, boolean sentenceStart, PossessiveEnding ending) {
    /** How a pronoun key starts. */
    public static final String PREFIX = "pronoun.";

    private static final String START = "start";

    /** @return the key a template writes */
    public String key() {
        var key = new StringBuilder(person.prefix()).append(PREFIX).append(role.keyPart());
        if (sentenceStart) key.append('.').append(START);
        if (ending != PossessiveEnding.NONE) key.append('.').append(ending.suffix());
        return key.toString();
    }

    /**
     * @param key a key a template wrote
     * @return the pronoun it stands for, or empty where it is no pronoun key
     */
    public static Optional<PronounKey> parse(String key) {
        var person = PersonRole.of(key);
        String rest = person.map(role -> key.substring(role.prefix().length())).orElse(key);
        if (!rest.startsWith(PREFIX)) return Optional.empty();
        var parts = List.of(rest.substring(PREFIX.length()).split("\\.", -1));
        var role = roleOf(parts.getFirst());
        if (role.isEmpty()) return Optional.empty();
        int next = 1;
        boolean start = parts.size() > next && START.equals(parts.get(next));
        if (start) next++;
        var ending = PossessiveEnding.NONE;
        if (parts.size() > next) {
            var read = PossessiveEnding.ofSuffix(parts.get(next));
            if (read.isEmpty() || role.get() != PronounRole.POSSESSIVE) return Optional.empty();
            ending = read.get();
            next++;
        }
        if (parts.size() > next) return Optional.empty();
        return Optional.of(new PronounKey(person.orElse(PersonRole.MEMBER), role.get(), start, ending));
    }

    private static Optional<PronounRole> roleOf(String part) {
        for (var role : PronounRole.values()) {
            if (role.keyPart().equals(part)) return Optional.of(role);
        }
        return Optional.empty();
    }

    /**
     * Every pronoun a template can name, person by person, in the order the picker offers them.
     *
     * @return the pronouns
     */
    public static List<PronounKey> all() {
        var out = new ArrayList<PronounKey>();
        for (var person : PersonRole.values()) out.addAll(of(person));
        return out;
    }

    /**
     * @param person whose pronouns they are
     * @return every pronoun of the person, in the order the picker offers them
     */
    private static List<PronounKey> of(PersonRole person) {
        var out = new ArrayList<PronounKey>();
        for (var role : PronounRole.values()) {
            for (boolean start : new boolean[] {false, true}) {
                if (role != PronounRole.POSSESSIVE) {
                    out.add(new PronounKey(person, role, start, PossessiveEnding.NONE));
                    continue;
                }
                for (var ending : PossessiveEnding.values()) out.add(new PronounKey(person, role, start, ending));
            }
        }
        return out;
    }

    /**
     * The pronoun as the catalogue offers it.
     *
     * <p>The picker reaches it through its role. A possessive, which has six endings in each place, is
     * then split by whether it opens a sentence, and named by its words alone; every other role offers its
     * two forms right below the role.
     *
     * @param language the language the editor speaks
     * @return the pronoun as the catalogue offers it
     */
    public Placeholder in(DocumentLanguage language) {
        boolean english = language == DocumentLanguage.EN;
        var words = role.examples(language);
        boolean declined = !english && ending != PossessiveEnding.NONE;
        String male = shaped(words[0] + (declined ? ending.suffix() : ""));
        String female = shaped(words[1] + (declined ? ending.suffix() : ""));
        String name =
                switch (role) {
                    case POSSESSIVE -> language.pick("Vornamens", "first name's");
                    case SALUTATION -> language.pick("nichts", "nothing");
                    case SUBJECT, OBJECT, DATIVE -> language.pick("Vorname", "first name");
                };
        var forms = new StringBuilder(male + " / " + female + " / " + name);
        if (english && ending != PossessiveEnding.NONE)
            forms.append(" (+").append(ending.suffix()).append(')');
        String shown = sentenceStart ? forms + language.pick(" (Satzanfang)", " (sentence start)") : forms.toString();
        String category = person.category().word(language);
        String pronouns = PlaceholderSubgroup.PRONOUNS.word(language);
        var path = role == PronounRole.POSSESSIVE
                ? List.of(category, pronouns, role.title(language), place(language), forms.toString())
                : List.of(category, pronouns, role.title(language), shown);
        String label = person == PersonRole.MEMBER ? shown : category + ": " + shown;
        return new Placeholder(key(), label, person.category(), path, false, false, null);
    }

    private String place(DocumentLanguage language) {
        if (sentenceStart) return language.pick("Am Satzanfang", "At the start of a sentence");
        return language.pick("Im Satz", "Within a sentence");
    }

    private String shaped(String word) {
        if (!sentenceStart) return word;
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }
}

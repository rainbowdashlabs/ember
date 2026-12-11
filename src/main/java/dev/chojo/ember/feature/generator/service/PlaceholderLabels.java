/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.Placeholder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Words for the placeholders of one template that are never the same for two of them, so the picker, the chips and
 * the list of missing values show which one is meant.
 *
 * <p>Labels that are the same but for their case count as the same. Each placeholder whose label another one shares
 * gets in parentheses the step of the picker it stands under: the part of a person's data ("Stammdaten", "Profil",
 * "Profil des Verbands") where there is one, its category otherwise ("Wache", "Abfragen"). Where that step is shared
 * as well, every step before its name is given. Where even those are the same, as for two questions of the
 * association of one name asked of two groups of its stations, each gets its running number among them after the
 * steps. A label nobody shares stays as it is.
 *
 * <p>The frontend applies the same rule to the answers of the template's questions it adds while the template is
 * written ({@code distinctLabels} in the template editor).
 */
final class PlaceholderLabels {
    private PlaceholderLabels() {}

    /**
     * @param placeholders the placeholders one template is offered
     * @return the same placeholders in the same order, each shared label made distinct
     */
    static List<Placeholder> distinct(List<Placeholder> placeholders) {
        var shared = new LinkedHashMap<String, List<Placeholder>>();
        placeholders.forEach(
                placeholder -> shared.computeIfAbsent(normal(placeholder.label()), ignored -> new ArrayList<>())
                        .add(placeholder));
        var out = new ArrayList<Placeholder>(placeholders.size());
        for (var placeholder : placeholders) {
            var group = shared.get(normal(placeholder.label()));
            out.add(group.size() < 2 ? placeholder : placeholder.withLabel(distinguished(placeholder, group)));
        }
        return out;
    }

    private static String distinguished(Placeholder placeholder, List<Placeholder> group) {
        if (sharedBy(group, placeholder, PlaceholderLabels::step).size() < 2) {
            return within(placeholder, step(placeholder));
        }
        String path = String.join(" › ", parents(placeholder));
        var samePath = sharedBy(group, placeholder, other -> String.join(" › ", parents(other)));
        if (samePath.size() < 2) return within(placeholder, path);
        String number = String.valueOf(samePath.indexOf(placeholder) + 1);
        return within(placeholder, path.isEmpty() ? number : path + ", " + number);
    }

    private static String within(Placeholder placeholder, String what) {
        return what.isEmpty() ? placeholder.label() : placeholder.label() + " (" + what + ")";
    }

    /** The members of the group that the way of reading gives the same text as the placeholder, in their order. */
    private static List<Placeholder> sharedBy(
            List<Placeholder> group, Placeholder placeholder, Function<Placeholder, String> read) {
        String own = normal(read.apply(placeholder));
        return group.stream()
                .filter(other -> normal(read.apply(other)).equals(own))
                .toList();
    }

    /** The step the picker offers it under: the part of a person's data where there is one, else its category. */
    private static String step(Placeholder placeholder) {
        var path = placeholder.path();
        if (path.size() > 2) return path.get(1);
        return path.isEmpty() ? "" : path.getFirst();
    }

    private static List<String> parents(Placeholder placeholder) {
        var path = placeholder.path();
        return path.isEmpty() ? List.of() : path.subList(0, path.size() - 1);
    }

    private static String normal(String label) {
        return label.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * @param label a label
     * @return the label as labels are compared: in lower case without surrounding blanks
     */
    static String compared(String label) {
        return normal(label);
    }
}

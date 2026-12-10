/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.Placeholder;
import dev.chojo.ember.feature.generator.entity.PlaceholderCategory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A label two placeholders of one template share is distinguished by the step of the picker they stand under. */
class PlaceholderLabelsTest {

    private static Placeholder placeholder(String key, String label, PlaceholderCategory category, String... path) {
        return new Placeholder(key, label, category, List.of(path), false, false, null);
    }

    private static List<String> labels(List<Placeholder> placeholders) {
        return PlaceholderLabels.distinct(placeholders).stream()
                .map(Placeholder::label)
                .toList();
    }

    @Test
    void aLabelNobodySharesStaysAsItIs() {
        assertEquals(
                List.of("Vorname", "Telefon"),
                labels(List.of(
                        placeholder(
                                "member.firstName",
                                "Vorname",
                                PlaceholderCategory.MEMBER,
                                "Mitglied",
                                "Stammdaten",
                                "Vorname"),
                        placeholder(
                                "profile.1", "Telefon", PlaceholderCategory.MEMBER, "Mitglied", "Profil", "Telefon"))));
    }

    @Test
    void sharedLabelsGetThePartOfTheDataOrTheCategoryWhateverTheirCase() {
        assertEquals(
                List.of(
                        "Vorname (Stammdaten)",
                        "vorname (Profil)",
                        "Vorname (Profil des Verbands)",
                        "Vorname (Abfragen)"),
                labels(List.of(
                        placeholder(
                                "member.firstName",
                                "Vorname",
                                PlaceholderCategory.MEMBER,
                                "Mitglied",
                                "Stammdaten",
                                "Vorname"),
                        placeholder(
                                "profile.1", "vorname", PlaceholderCategory.MEMBER, "Mitglied", "Profil", "vorname"),
                        placeholder(
                                "associationProfile.2",
                                "Vorname",
                                PlaceholderCategory.MEMBER,
                                "Mitglied",
                                "Profil des Verbands",
                                "Vorname"),
                        placeholder("ask.vorname", "Vorname", PlaceholderCategory.QUESTION, "Abfragen", "Vorname"))));
    }

    @Test
    void aSharedStepGivesEveryStepBeforeTheName() {
        assertEquals(
                List.of(
                        "Dienstgrad (Mitglied › Profil des Verbands › Jugend)",
                        "Dienstgrad (Mitglied › Profil des Verbands › Aktive)"),
                labels(List.of(
                        placeholder(
                                "associationProfile.3",
                                "Dienstgrad",
                                PlaceholderCategory.MEMBER,
                                "Mitglied",
                                "Profil des Verbands",
                                "Jugend",
                                "Dienstgrad"),
                        placeholder(
                                "associationProfile.4",
                                "Dienstgrad",
                                PlaceholderCategory.MEMBER,
                                "Mitglied",
                                "Profil des Verbands",
                                "Aktive",
                                "Dienstgrad"))));
    }

    @Test
    void placeholdersAlikeInEveryStepAreNumbered() {
        assertEquals(
                List.of(
                        "Dienstgrad (Mitglied › Profil des Verbands, 1)",
                        "Dienstgrad (Mitglied › Profil des Verbands, 2)"),
                labels(List.of(
                        placeholder(
                                "associationProfile.5",
                                "Dienstgrad",
                                PlaceholderCategory.MEMBER,
                                "Mitglied",
                                "Profil des Verbands",
                                "Dienstgrad"),
                        placeholder(
                                "associationProfile.6",
                                "Dienstgrad",
                                PlaceholderCategory.MEMBER,
                                "Mitglied",
                                "Profil des Verbands",
                                "Dienstgrad"))));
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteFieldValue;
import dev.chojo.ember.feature.inventory.entity.FieldConfig;
import dev.chojo.ember.feature.inventory.entity.InventoryFieldDefinition;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemFieldValues;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.question.FieldType;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shared values a lending station writes out for its pieces and kinds. */
class SharedFieldValuesTest {

    private static InventoryFieldDefinition field(
            String key, String label, FieldType type, FieldConfig config, boolean shared, @Nullable Integer artId) {
        return new InventoryFieldDefinition(
                key.hashCode(), 1, artId, null, key, label, type, false, label.length(), config, shared);
    }

    private static InventoryItem piece(
            int id, @Nullable Integer artId, Map<String, ItemFieldValues.FieldValue> values) {
        return new InventoryItem(
                id,
                1,
                null,
                "Teil " + id,
                null,
                artId,
                new InventoryItemMetadata(new ItemFieldValues(new LinkedHashMap<>(values))),
                null,
                null,
                null,
                null,
                ItemOwner.STATION,
                null,
                null,
                null,
                ItemCustody.WITH_OWNER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    private static final InventoryFieldDefinition SIZE =
            field("size", "Größe", FieldType.TEXT, new FieldConfig.TextConfig(false, 50), true, 7);

    @Test
    void aPieceShowsItsSharedValuesInTheStationsNotation() {
        var shared = SharedFieldValues.of(
                List.of(
                        field("checked", "Geprüft", FieldType.DATE, new FieldConfig.DateConfig(), true, null),
                        field(
                                "dry",
                                "Trocken",
                                FieldType.BOOLEAN,
                                new FieldConfig.BooleanConfig("Yes", "No"),
                                true,
                                null),
                        field(
                                "inside",
                                "Innen",
                                FieldType.BOOLEAN,
                                new FieldConfig.BooleanConfig("drin", "draußen"),
                                true,
                                null),
                        field("note", "Notiz", FieldType.TEXT, new FieldConfig.TextConfig(false, 50), false, null),
                        field("holder", "Halter", FieldType.MEMBER, new FieldConfig.TextConfig(false, 50), true, null)),
                Locale.GERMAN);

        var values = shared.ofPiece(piece(
                1,
                null,
                Map.of(
                        "checked", new ItemFieldValues.ItemDateValue(LocalDate.of(2030, 6, 1)),
                        "dry", new ItemFieldValues.ItemBooleanValue(true),
                        "inside", new ItemFieldValues.ItemBooleanValue(false),
                        "note", new ItemFieldValues.ItemTextValue("intern"),
                        "holder", new ItemFieldValues.ItemTextValue("12"))));

        assertEquals(
                List.of(
                        new RemoteFieldValue("Innen", List.of("draußen"), false),
                        new RemoteFieldValue("Geprüft", List.of("01.06.2030"), false),
                        new RemoteFieldValue("Trocken", List.of("Ja"), false)),
                values);
    }

    @Test
    void aKindListsAtMostFiveValuesTheMostFrequentFirst() {
        var shared = SharedFieldValues.of(List.of(SIZE), Locale.GERMAN);
        var pieces = new ArrayList<InventoryItem>();
        for (int index = 0; index < 8; index++) {
            String size = index < 3 ? "M" : "S" + index;
            pieces.add(piece(index, 7, Map.of("size", new ItemFieldValues.ItemTextValue(size))));
        }

        var values = shared.ofKind(pieces);

        assertEquals(1, values.size());
        assertEquals("M", values.getFirst().values().getFirst());
        assertEquals(5, values.getFirst().values().size());
        assertTrue(values.getFirst().more());
    }

    @Test
    void piecesDifferWhereAnySharedValueDiffersOrIsMissing() {
        var shared = SharedFieldValues.of(List.of(SIZE), Locale.US);
        var medium = piece(1, 7, Map.of("size", new ItemFieldValues.ItemTextValue("M")));
        var alsoMedium = piece(2, 7, Map.of("size", new ItemFieldValues.ItemTextValue("M")));
        var bare = piece(3, 7, Map.of());

        assertFalse(shared.differ(List.of(medium, alsoMedium)));
        assertTrue(shared.differ(List.of(medium, bare)));
        assertFalse(shared.differ(List.of(medium)));
    }

    @Test
    void aNumberCarriesItsUnitInTheStationsNotation() {
        var length = field(
                "length", "Länge", FieldType.NUMBER, new FieldConfig.NumberConfig(null, null, null, "m"), true, null);
        var value = new ItemFieldValues.ItemNumberValue(new BigDecimal("2.50"));

        assertEquals(
                "2,5 m", SharedFieldValues.of(List.of(length), Locale.GERMAN).text(length, value));
        assertEquals("2.5 m", SharedFieldValues.of(List.of(length), Locale.US).text(length, value));
    }

    @Test
    void aDateFollowsTheStationsLocale() {
        var checked = field("checked", "Geprüft", FieldType.DATE, new FieldConfig.DateConfig(), true, null);
        var value = new ItemFieldValues.ItemDateValue(LocalDate.of(2030, 6, 1));

        assertEquals(
                "01.06.2030",
                SharedFieldValues.of(List.of(checked), Locale.GERMAN).text(checked, value));
        assertEquals(
                LocalDate.of(2030, 6, 1)
                        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                                .withLocale(Locale.US)),
                SharedFieldValues.of(List.of(checked), Locale.US).text(checked, value));
    }

    @Test
    void aYesOrNoOfAnEnglishStationIsWrittenInEnglish() {
        var dry = field("dry", "Dry", FieldType.BOOLEAN, new FieldConfig.BooleanConfig("Yes", "No"), true, null);

        assertEquals(
                "No",
                SharedFieldValues.of(List.of(dry), Locale.US).text(dry, new ItemFieldValues.ItemBooleanValue(false)));
    }
}

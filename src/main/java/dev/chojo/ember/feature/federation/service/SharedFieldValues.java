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
import dev.chojo.ember.feature.inventory.entity.ItemFieldValues;
import dev.chojo.ember.feature.inventory.service.InventoryFieldDefinitionService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.util.DocumentWord;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The values of the fields an inventory shows to partner stations in lending, written out as text.
 *
 * <p>Only a field switched to be shown in lending is read, and never one that names members. The
 * values are written by the lending station in its own locale, so a date reads as a day and a number
 * in that notation with its unit, a choice by the label of its option and a yes or no as a word: the asking
 * station shows them as they come.
 *
 * <p>A kind holds many pieces whose values may differ. A kind's value of a field lists the distinct
 * values of its offered pieces, the most frequent first, at most {@value #MOST_VALUES} of them.
 */
public final class SharedFieldValues {

    /** How many distinct values of one field a kind lists before it marks that there are more. */
    static final int MOST_VALUES = 5;

    /** The most fraction digits a number is written with, more than any field's step asks for. */
    private static final int MAX_FRACTION_DIGITS = 10;

    private final List<InventoryFieldDefinition> inventoryFields;
    private final String language;
    private final DateTimeFormatter day;
    private final NumberFormat number;

    private SharedFieldValues(List<InventoryFieldDefinition> inventoryFields, Locale locale) {
        this.inventoryFields = inventoryFields;
        this.language = StationFormat.languageOfLocale(locale.toLanguageTag());
        this.day = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale);
        this.number = NumberFormat.getNumberInstance(locale);
        this.number.setGroupingUsed(false);
        this.number.setMaximumFractionDigits(MAX_FRACTION_DIGITS);
    }

    /**
     * The shared values of one inventory.
     *
     * @param inventoryFields every field of the inventory, at all three levels
     * @param locale          the lending station's locale, which its dates, numbers and words follow
     * @return the values
     */
    public static SharedFieldValues of(List<InventoryFieldDefinition> inventoryFields, Locale locale) {
        return new SharedFieldValues(inventoryFields, locale);
    }

    /**
     * The shared values of one piece, one entry per field that describes it and holds a value.
     *
     * @param piece the piece
     * @return the values in the fields' order
     */
    public List<RemoteFieldValue> ofPiece(InventoryItem piece) {
        var values = new ArrayList<RemoteFieldValue>();
        for (var entry : written(piece).values()) {
            values.add(new RemoteFieldValue(entry.label(), List.of(entry.text()), false));
        }
        return values;
    }

    /**
     * The shared values of a kind: per field, the distinct values its pieces hold, the most frequent
     * first and at most {@value #MOST_VALUES}, marked where there are more.
     *
     * @param pieces the pieces of the kind on offer
     * @return the values in the fields' order
     */
    public List<RemoteFieldValue> ofKind(List<InventoryItem> pieces) {
        Map<String, Written> first = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> counts = new HashMap<>();
        for (InventoryItem piece : pieces) {
            for (var entry : written(piece).entrySet()) {
                first.putIfAbsent(entry.getKey(), entry.getValue());
                counts.computeIfAbsent(entry.getKey(), key -> new LinkedHashMap<>())
                        .merge(entry.getValue().text(), 1, Integer::sum);
            }
        }
        var values = new ArrayList<RemoteFieldValue>();
        first.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, Written> entry) ->
                                entry.getValue().sortOrder())
                        .thenComparing(Map.Entry::getKey))
                .forEach(entry -> {
                    var held = new ArrayList<>(
                            counts.getOrDefault(entry.getKey(), Map.of()).entrySet());
                    held.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
                    values.add(new RemoteFieldValue(
                            entry.getValue().label(),
                            held.stream()
                                    .limit(MOST_VALUES)
                                    .map(Map.Entry::getKey)
                                    .toList(),
                            held.size() > MOST_VALUES));
                });
        return values;
    }

    /**
     * Whether the pieces differ in at least one shared field, a field one of them holds no value in
     * counting as a difference to one that holds one.
     *
     * @param pieces the pieces of a kind on offer
     * @return {@code true} where telling them apart says something
     */
    public boolean differ(List<InventoryItem> pieces) {
        if (pieces.size() < 2) return false;
        List<Map<String, String>> texts = pieces.stream()
                .map(piece -> {
                    Map<String, String> byKey = new HashMap<>();
                    written(piece).forEach((key, entry) -> byKey.put(key, entry.text()));
                    return byKey;
                })
                .toList();
        Set<String> keys = new HashSet<>();
        texts.forEach(byKey -> keys.addAll(byKey.keySet()));
        for (String key : keys) {
            String one = texts.getFirst().getOrDefault(key, "");
            if (texts.stream().anyMatch(byKey -> !byKey.getOrDefault(key, "").equals(one))) return true;
        }
        return false;
    }

    /**
     * The shared fields of a piece that hold a value, by key, in the fields' order.
     *
     * @param piece the piece
     * @return label, text and order per key
     */
    private Map<String, Written> written(InventoryItem piece) {
        Map<String, Written> byKey = new LinkedHashMap<>();
        Map<String, ItemFieldValues.FieldValue> held = piece.metadata().fields().values();
        for (InventoryFieldDefinition definition : InventoryFieldDefinitionService.describing(inventoryFields, piece)) {
            if (!definition.sharedInLending() || definition.fieldType().namesMembers()) continue;
            ItemFieldValues.FieldValue value = held.get(definition.key());
            if (value == null) continue;
            String text = text(definition, value);
            if (text.isBlank()) continue;
            byKey.put(definition.key(), new Written(definition.label(), text, definition.sortOrder()));
        }
        return byKey;
    }

    /**
     * One value as text in the lending station's notation.
     *
     * @param definition the field describing it
     * @param value      the value
     * @return the text, empty where the value holds nothing
     */
    String text(InventoryFieldDefinition definition, ItemFieldValues.FieldValue value) {
        return switch (value) {
            case ItemFieldValues.ItemDateValue(var date) -> date == null ? "" : date.format(day);
            case ItemFieldValues.ItemEnumValue(var picked) -> optionLabel(definition.config(), picked);
            case ItemFieldValues.ItemTextValue(var text) -> text == null ? "" : text.strip();
            case ItemFieldValues.ItemNumberValue(var amount) -> number(definition.config(), amount);
            case ItemFieldValues.ItemBooleanValue(var yes) -> yesOrNo(definition.config(), yes);
        };
    }

    private static String optionLabel(FieldConfig config, String picked) {
        if (picked == null) return "";
        if (config instanceof FieldConfig.EnumConfig(List<FieldConfig.EnumConfig.EnumOption> options)) {
            for (var option : options) {
                if (option.value().equals(picked)) return option.label();
            }
        }
        return picked;
    }

    private String number(FieldConfig config, BigDecimal amount) {
        if (amount == null) return "";
        String written = number.format(amount);
        if (config instanceof FieldConfig.NumberConfig numberConfig) {
            String unit = numberConfig.unit();
            if (unit != null && !unit.isBlank()) return written + " " + unit.strip();
        }
        return written;
    }

    /**
     * A yes or no: the words the field defines for itself, or the station's words where the field
     * keeps the ones every field starts with.
     */
    private String yesOrNo(FieldConfig config, boolean yes) {
        if (config instanceof FieldConfig.BooleanConfig(String trueLabel, String falseLabel)) {
            String own = yes ? trueLabel : falseLabel;
            boolean started = yes ? "Yes".equals(own) : "No".equals(own);
            if (own != null && !own.isBlank() && !started) return own;
        }
        return (yes ? DocumentWord.YES : DocumentWord.NO).in(language);
    }

    /**
     * One shared value of a piece.
     *
     * @param label     the field's label
     * @param text      the value as text
     * @param sortOrder the field's place in the order
     */
    private record Written(String label, String text, int sortOrder) {}
}

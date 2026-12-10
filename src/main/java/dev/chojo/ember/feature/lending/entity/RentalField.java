/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.Question;
import dev.chojo.ember.feature.question.QuestionConfigs;
import dev.chojo.ember.feature.question.QuestionSettings;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A question a station asks every guest who requests gear.
 *
 * @param id        the question
 * @param stationId the station asking
 * @param name      the question as the guest reads it
 * @param fieldType what kind of answer it takes
 * @param config    its options and placeholder
 * @param position  where it stands
 * @param required  whether a guest has to answer it
 */
public record RentalField(
        int id, int stationId, String name, FieldType fieldType, Config config, int position, boolean required) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = "id, station_id, name, field_type, config::TEXT AS config, position, required";

    /** This field as everything that checks a question reads it. */
    @JsonIgnore
    public Question question() {
        return config.settings()
                .withRequired(required)
                .asQuestion(name, fieldType)
                .orElseThrow(() -> new IllegalStateException("Every rental question holds a value: " + fieldType));
    }

    /** Reads one row. */
    public static RowMapping<RentalField> map() {
        return row -> new RentalField(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getString("name"),
                row.getEnum("field_type", FieldType.class),
                Config.parse(row.getString("config")),
                row.getInt("position"),
                row.getBoolean("required"));
    }

    /**
     * The options and placeholder of a rental question.
     *
     * @param options     the choices of a choice question, or {@code null}
     * @param placeholder the hint shown in an empty answer, or {@code null}
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Config(
            @Nullable List<String> options, @Nullable String placeholder) {
        /** No options and no placeholder. */
        public static final Config EMPTY = new Config(null, null);

        /** Reads the stored JSON. */
        public static Config parse(String json) {
            return QuestionConfigs.parse(json, Config.class, EMPTY);
        }

        /** The JSON to store. */
        public String toJson() {
            return QuestionConfigs.toJson(this);
        }

        /** What the config defines about the question; whether it is required is a column of its own. */
        public QuestionSettings settings() {
            return QuestionSettings.none().withOptions(options);
        }
    }
}

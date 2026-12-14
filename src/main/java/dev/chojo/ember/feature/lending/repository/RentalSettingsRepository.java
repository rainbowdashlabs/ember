/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.lending.entity.RentalField;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.question.FieldType;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Data access for how a station rents gear out to the public and the questions it asks its guests. */
@Singleton
public class RentalSettingsRepository {

    /**
     * A station's rental settings, if it has any.
     *
     * @param stationId the station
     * @return the settings
     */
    public Optional<RentalSettings> find(int stationId) {
        return query("SELECT %s FROM lending_rental_settings WHERE station_id = :station_id;", RentalSettings.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(RentalSettings.map())
                .first();
    }

    /**
     * Writes a station's rental settings, replacing what was there. The longest period is not among them: it is the
     * station's for all lending and written with the lending settings.
     *
     * @param settings the settings
     * @return the settings as written
     */
    public RentalSettings save(RentalSettings settings) {
        return insertReturning(
                """
                INSERT INTO lending_rental_settings(station_id, enabled, terms_text, privacy_link, notice_days,
                    horizon_months, default_max_per_request, notify_member_ids, embed_origins, guest_retention_days,
                    deposit_cap_cents)
                VALUES (:station_id, :enabled, :terms_text, :privacy_link, :notice_days, :horizon_months,
                    :default_max, :notify, :origins, :retention, :deposit_cap)
                ON CONFLICT (station_id) DO UPDATE SET enabled = :enabled, terms_text = :terms_text,
                    privacy_link = :privacy_link, notice_days = :notice_days,
                    horizon_months = :horizon_months, default_max_per_request = :default_max,
                    notify_member_ids = :notify, embed_origins = :origins, guest_retention_days = :retention,
                    deposit_cap_cents = :deposit_cap, updated_at = now()
                RETURNING %s;""",
                call().bind("station_id", settings.stationId())
                        .bind("enabled", settings.enabled())
                        .bind("terms_text", settings.termsText())
                        .bind("privacy_link", settings.privacyLink())
                        .bind("notice_days", settings.noticeDays())
                        .bind("horizon_months", settings.horizonMonths())
                        .bind("default_max", settings.defaultMaxPerRequest())
                        .bind("notify", settings.notifyMemberIds(), PostgreSqlTypes.INTEGER)
                        .bind("origins", settings.embedOrigins(), PostgreSqlTypes.TEXT)
                        .bind("retention", settings.guestRetentionDays())
                        .bind("deposit_cap", settings.depositCapCents()),
                RentalSettings.map(),
                RentalSettings.COLUMNS);
    }

    /**
     * Opens or closes a station's rental and touches nothing else.
     *
     * @param stationId the station
     * @param enabled   whether it is open
     * @return whether the station had settings to change
     */
    public boolean setEnabled(int stationId, boolean enabled) {
        return query(
                        "UPDATE lending_rental_settings SET enabled = :enabled, updated_at = now() WHERE station_id = :station_id;")
                .single(call().bind("enabled", enabled).bind("station_id", stationId))
                .update()
                .changed();
    }

    /**
     * The questions a station asks its guests, in their order.
     *
     * @param stationId the station
     * @return the questions
     */
    public List<RentalField> fields(int stationId) {
        return query(
                        "SELECT %s FROM lending_rental_field WHERE station_id = :station_id ORDER BY position, id;",
                        RentalField.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(RentalField.map())
                .all();
    }

    /**
     * Adds a question at the end.
     *
     * @return the question as written
     */
    public RentalField addField(
            int stationId, String name, FieldType type, RentalField.Config config, boolean required) {
        return insertReturning(
                """
                INSERT INTO lending_rental_field(station_id, name, field_type, config, required, position)
                VALUES (:station_id, :name, :type, CAST(:config AS JSONB), :required,
                        COALESCE((SELECT max(position) + 1 FROM lending_rental_field WHERE station_id = :station_id), 0))
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("name", name)
                        .bind("type", type)
                        .bind("config", config.toJson())
                        .bind("required", required),
                RentalField.map(),
                RentalField.COLUMNS);
    }

    /**
     * Rewrites a question of a station.
     *
     * @return whether the station has that question
     */
    public boolean updateField(
            int stationId, int fieldId, String name, FieldType type, RentalField.Config config, boolean required) {
        return query("""
                        UPDATE lending_rental_field
                        SET name = :name, field_type = :type, config = CAST(:config AS JSONB), required = :required
                        WHERE id = :id AND station_id = :station_id;""")
                .single(call().bind("id", fieldId)
                        .bind("station_id", stationId)
                        .bind("name", name)
                        .bind("type", type)
                        .bind("config", config.toJson())
                        .bind("required", required))
                .update()
                .changed();
    }

    /**
     * Removes a question of a station.
     *
     * @return whether the station had that question
     */
    public boolean deleteField(int stationId, int fieldId) {
        return query("DELETE FROM lending_rental_field WHERE id = :id AND station_id = :station_id;")
                .single(call().bind("id", fieldId).bind("station_id", stationId))
                .delete()
                .changed();
    }

    /**
     * Writes the order of a station's questions; ids of other stations are ignored.
     *
     * @param stationId the station
     * @param fieldIds  its questions in their new order
     */
    public void reorder(int stationId, List<Integer> fieldIds) {
        for (int index = 0; index < fieldIds.size(); index++) {
            query("UPDATE lending_rental_field SET position = :position WHERE id = :id AND station_id = :station_id;")
                    .single(call().bind("position", index)
                            .bind("id", fieldIds.get(index))
                            .bind("station_id", stationId))
                    .update();
        }
    }
}

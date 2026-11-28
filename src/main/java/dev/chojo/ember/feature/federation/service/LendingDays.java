/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** How a day of a lending question is read from an address, the same for every route and partner call. */
public final class LendingDays {

    private LendingDays() {}

    /**
     * A day as an address carries it.
     *
     * @param value the value, {@code yyyy-MM-dd}
     * @return the day, or {@code null} where none or a blank one is given
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the value is not a day
     */
    public static @Nullable LocalDate parse(@Nullable String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.strip());
        } catch (DateTimeParseException e) {
            throw FederationRefusal.LENDING_DAY_NOT_A_DAY.raise();
        }
    }

    /**
     * A day an address has to carry.
     *
     * @param value the value, {@code yyyy-MM-dd}
     * @return the day
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the value is missing or not a day
     */
    public static LocalDate require(@Nullable String value) {
        LocalDate day = parse(value);
        if (day == null) throw FederationRefusal.LENDING_DAY_NOT_A_DAY.raise();
        return day;
    }
}

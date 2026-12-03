/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.station.entity;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Locale;

/**
 * How a station's stored timezone and locale turn into the values an export or a report formats with.
 *
 * <p>Both fields are free text a station wrote, so both can be unusable, and every caller answers that the
 * same way: fall back and report it. Kept in one place because a station whose timezone stops parsing should
 * not print times one way in the attendance report and another in the inventory list.
 */
public final class StationFormat {
    private static final Logger log = LoggerFactory.getLogger(StationFormat.class);

    private StationFormat() {}

    /**
     * The zone a station's times are printed in, UTC when it has none or holds one that will not parse.
     *
     * @param station the station, or {@code null} when it could not be loaded
     * @return the zone to format with
     */
    public static ZoneId timezoneOf(@Nullable Station station) {
        return station == null ? ZoneOffset.UTC : timezoneOf(station.id(), station.timezone());
    }

    /**
     * The day it is at a station, in its own time zone.
     *
     * @param station the station, or {@code null} for UTC
     * @return today there
     */
    public static LocalDate today(@Nullable Station station) {
        return LocalDate.now(timezoneOf(station));
    }

    /**
     * The same, for a statement that read only the station's id and its timezone column.
     *
     * @param stationId the station, named in the warning when its timezone will not parse
     * @param timezone  what the station stored, or {@code null}
     * @return the zone to format with
     */
    public static ZoneId timezoneOf(int stationId, @Nullable String timezone) {
        if (timezone == null) return ZoneOffset.UTC;
        try {
            return ZoneId.of(timezone);
        } catch (Exception e) {
            log.warn("Station {} holds the unusable timezone '{}', UTC is used", stationId, timezone, e);
            return ZoneOffset.UTC;
        }
    }

    /**
     * The station's zone written as a name a browser will accept, which is not always the name Java
     * gives it.
     *
     * <p>A station that named no zone falls back to UTC, and Java spells that offset {@code Z}. No
     * browser's date formatter knows that spelling and refuses it outright, so a page handed it falls
     * back to the clock of whichever machine was writing, which is the one thing naming the zone was
     * meant to prevent.
     *
     * @param station the station, or {@code null} when it could not be loaded
     * @return the zone name to hand to a browser
     */
    public static String timezoneNameOf(@Nullable Station station) {
        ZoneId zone = timezoneOf(station);
        return ZoneOffset.UTC.equals(zone) ? "UTC" : zone.getId();
    }

    /**
     * The language a station's documents are built in, which is German or English and nothing else,
     * because those are the two every template ships in.
     *
     * <p>English is asked for, never arrived at: a station that has set nothing for its language
     * gets German, which is the language of the people using this and of the interface they pressed
     * the button in. A station wanting its documents in English does so by setting its locale.
     *
     * @param station the station, or {@code null} when it could not be loaded
     * @return {@code de} or {@code en}
     */
    public static String languageOf(@Nullable Station station) {
        return languageOfLocale(station == null ? null : station.locale());
    }

    /**
     * The language a station locale is written in, "en" or "de", for text the server writes.
     */
    public static String languageOfLocale(@Nullable String locale) {
        if (locale == null) return "de";
        return locale.startsWith("en") ? "en" : "de";
    }

    /**
     * Whether the address of this installation belongs at the foot of the station's exported PDFs.
     *
     * <p>A station that hands its sheets to people who have no account here, or one nobody outside can
     * reach anyway, can leave it off. Everything else the footer carries stays: who made the document,
     * when, and which page it is.
     *
     * @param station the station, or {@code null} when it could not be loaded, which prints the
     *                address the way every export did before the setting existed
     * @return whether the address is printed
     */
    public static boolean showsInstanceUrl(@Nullable Station station) {
        return station == null || !station.pdfHidesInstanceUrl();
    }

    /**
     * The locale a station's numbers and dates are formatted with, German when it has none or holds
     * one that will not parse.
     *
     * @param station the station, or {@code null} when it could not be loaded
     * @return the locale to format with
     */
    public static Locale localeOf(@Nullable Station station) {
        String locale = station == null ? null : station.locale();
        if (station == null || locale == null) return Locale.GERMAN;
        try {
            return Locale.forLanguageTag(locale);
        } catch (Exception e) {
            log.warn("Station {} holds the unusable locale '{}', German is used", station.id(), locale, e);
            return Locale.GERMAN;
        }
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

/**
 * The longest a loan may last. Every loan of a station is bounded, to a member, a guest or a partner organisation
 * alike: by the station's own bound, or, for members and guests, by the bound an offer sets for its gear, which may be
 * shorter or longer. A loan of several lines lasts at most as long as the shortest bound among them. Partner
 * organisations borrow without terms, so the station's bound is theirs.
 */
@Singleton
public class LendingPeriods {
    /** What a station lends by while it set nothing, as the public rental did before. */
    public static final int DEFAULT_DAYS = RentalSettings.DEFAULT_LONGEST_DAYS;

    /** The longest bound a station or an offer may set. */
    public static final int MAX_DAYS = 365;

    private static final Logger log = LoggerFactory.getLogger(LendingPeriods.class);

    private final LendingSettingsRepository settings;

    @Inject
    public LendingPeriods(LendingSettingsRepository settings) {
        this.settings = settings;
    }

    /**
     * The longest a loan of the station may last where no offer sets its own bound.
     *
     * @param stationId the station
     * @return the days
     */
    public int stationDays(int stationId) {
        return settings.findLongestDays(stationId).orElse(DEFAULT_DAYS);
    }

    /**
     * Sets the longest a loan of the station may last.
     *
     * @param stationId   the station
     * @param longestDays the days, from 1 to {@value #MAX_DAYS}
     * @return the days as stored
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the days lie outside that range
     */
    public int setStationDays(int stationId, @Nullable Integer longestDays) {
        if (longestDays == null || longestDays < 1 || longestDays > MAX_DAYS) {
            throw FederationRefusal.LENDING_LONGEST_PERIOD_INVALID.raise();
        }
        settings.saveLongestDays(stationId, longestDays);
        log.info("Station {} lends for {} days at most", stationId, longestDays);
        return longestDays;
    }

    /**
     * The longest a loan of the given lines may last: the shortest of the bounds their terms set, the station's for a
     * line whose terms set none.
     *
     * @param stationId the station that lends
     * @param lineTerms the terms that apply to each line, empty for a line without terms
     * @return the days
     */
    public int daysFor(int stationId, Collection<Optional<LendingTerms>> lineTerms) {
        int station = stationDays(stationId);
        return lineTerms.stream()
                .map(terms -> terms.map(LendingTerms::longestDays).orElse(null))
                .map(days -> Objects.requireNonNullElse(days, station))
                .min(Integer::compare)
                .orElse(station);
    }

    /**
     * Refuses days longer than a loan may last.
     *
     * @param longestDays the longest a loan may last
     * @param from        the first day
     * @param to          the last day
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the days are longer, its detail holding the bound
     */
    public static void require(int longestDays, LocalDate from, LocalDate to) {
        if (ChronoUnit.DAYS.between(from, to) + 1 > longestDays) {
            throw FederationRefusal.LENDING_PERIOD_TOO_LONG.raise(
                    RefusalDetail.count(longestDays, RefusalDetail.CountUnit.DAYS));
        }
    }
}

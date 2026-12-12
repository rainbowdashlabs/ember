/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.lending.service.LoanService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;

/**
 * What has to happen to held stock when an appointment stops happening.
 *
 * <p>Cancelling is the common case: it is the moment held stock must be released, own gear reserved for
 * the appointment given back and requests sent to a partner withdrawn, because the appointment they were
 * for is not going to happen and the partner has no other way of learning that.
 *
 * <p>It lives in the write path rather than in a domain event handler on purpose. Dispatch is
 * synchronous and handler exceptions are swallowed, so a release that failed would fail silently and
 * leave a partner's shelf blocked for a weekend nobody is coming.
 */
@Singleton
public class EquipmentReleaseService {

    private static final Logger log = LoggerFactory.getLogger(EquipmentReleaseService.class);

    private final EquipmentNeedRepository needRepository;
    private final LoanService loans;

    @Inject
    public EquipmentReleaseService(EquipmentNeedRepository needRepository, LoanService loans) {
        this.needRepository = needRepository;
        this.loans = loans;
    }

    /**
     * Releases everything an appointment holds, own gear reserved for it included, and withdraws what it
     * has asked of a partner.
     *
     * @param eventId   the appointment
     * @param stationId the station it belongs to
     */
    public void release(int eventId, int stationId) {
        int withdrawn = loans.withdrawForEvent(eventId, stationId);
        int blocks = loans.releaseBlocksOfEvent(eventId);
        int lines = needRepository.deleteByEvent(eventId);
        if (lines > 0 || withdrawn > 0 || blocks > 0) {
            log.info(
                    "Appointment {} released {} equipment lines and {} reservations and withdrew {} requests",
                    eventId,
                    lines,
                    blocks,
                    withdrawn);
        }
    }

    /**
     * Withdraws what an appointment has asked of a partner and gives back the own gear reserved for it,
     * leaving its lines standing.
     *
     * <p>What a cancellation does: the appointment is still there and may be reinstated, so its lines
     * are worth keeping, but nothing should stay held at a partner or on the own shelf over a date that is
     * off.
     *
     * @param eventId   the appointment
     * @param stationId the station it belongs to
     */
    public void withdrawRequests(int eventId, int stationId) {
        int withdrawn = loans.withdrawForEvent(eventId, stationId);
        int blocks = loans.releaseBlocksOfEvent(eventId);
        if (withdrawn > 0 || blocks > 0) {
            log.info(
                    "Appointment {} withdrew {} lending requests and released {} reservations",
                    eventId,
                    withdrawn,
                    blocks);
        }
    }

    /**
     * Withdraws what an appointment has asked of a partner for one date and gives back the own gear
     * reserved for that date, leaving the other dates alone.
     *
     * <p>What calling off one date does. A date called off can be brought back, and the lines are
     * the appointment's for every date, so they stay as they are.
     *
     * @param eventId   the appointment
     * @param stationId the station it belongs to
     * @param date      the date called off
     */
    public void withdrawRequestsOn(int eventId, int stationId, LocalDate date) {
        int withdrawn = loans.withdrawForEventDate(eventId, stationId, date);
        int blocks = loans.releaseBlocksOfEventDate(eventId, date);
        if (withdrawn > 0 || blocks > 0) {
            log.info(
                    "Appointment {} withdrew {} lending requests and released {} reservations for {}",
                    eventId,
                    withdrawn,
                    blocks,
                    date);
        }
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.RentalSettingsService.GivenAnswer;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * What the lending managers read about the guest of a loan: how to reach them, their answers to the station's
 * questions, and when they agreed to the terms. Once the guest's data is deleted, the loan keeps only the name.
 */
@Singleton
public class GuestDetails {
    private static final TypeReference<List<GivenAnswer>> ANSWERS = new TypeReference<>() {};

    private final LendingGuestRepository guests;
    private final LendingRepository loans;

    @Inject
    public GuestDetails(LendingGuestRepository guests, LendingRepository loans) {
        this.guests = guests;
        this.loans = loans;
    }

    /**
     * The guest of a loan, for its lending managers.
     *
     * @param loan the loan, already checked to be the reader's
     * @return the guest, or {@code null} where the loan is no guest's or the guest's data is deleted
     */
    public @Nullable GuestDetail of(LendingRequest loan) {
        Integer guestId = loan.borrowerGuestId();
        if (loan.borrowerKind() != BorrowerKind.GUEST || guestId == null) return null;
        return guests.findById(guestId)
                .map(guest -> new GuestDetail(
                        guest.name(),
                        guest.mail(),
                        guest.phone(),
                        Objects.requireNonNullElse(
                                Json.MAPPER.readValue(guest.answers(), ANSWERS), List.<GivenAnswer>of()),
                        loans.findGuestConsentAt(loan.id())))
                .orElse(null);
    }

    /**
     * The guest of a loan as its lending managers read it.
     *
     * @param name      the guest's name
     * @param mail      the guest's mail address
     * @param phone     a phone number, or {@code null}
     * @param answers   the answers to the station's questions, each with its question as it was asked
     * @param consentAt when the guest agreed to the rental terms and the privacy notice, or {@code null} for a loan
     *                  the management entered
     */
    public record GuestDetail(
            String name,
            String mail,
            @Nullable String phone,
            List<GivenAnswer> answers,
            @Nullable Instant consentAt) {}
}

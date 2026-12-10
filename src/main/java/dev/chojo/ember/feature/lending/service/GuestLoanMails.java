/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Writes a guest when something happens to their loan: agreed, declined or withdrawn, handed over, taken back, or
 * a message from the station. A loan is written about only once it carries the guest's link, so a loan the
 * management enters, which is agreed before its link exists, sends only the mail that hands the link out.
 */
@Singleton
public class GuestLoanMails {
    private final LendingRepository loans;
    private final LendingGuestRepository guests;
    private final StationRepository stations;
    private final EmailService mail;

    @Inject
    public GuestLoanMails(
            LendingRepository loans, LendingGuestRepository guests, StationRepository stations, EmailService mail) {
        this.loans = loans;
        this.guests = guests;
        this.stations = stations;
        this.mail = mail;
    }

    /**
     * Writes the guest of a loan that moved on, where the step is one a guest hears of. A decline names the
     * station's reason; a withdrawal by the guest is confirmed as theirs.
     *
     * @param loanId          the loan
     * @param status          where it moved to
     * @param actingStationId the station that took the step, {@code 0} where the guest took it
     * @param reason          why, or {@code null}
     */
    public void statusChanged(int loanId, LendingStatus status, int actingStationId, @Nullable String reason) {
        String kind =
                switch (status) {
                    case APPROVED -> "approved";
                    case DECLINED -> actingStationId == 0 ? "withdrawn" : "declined";
                    case LENT -> "lent";
                    case RETURNED -> "returned";
                    default -> null;
                };
        if (kind != null) write(loanId, kind, "declined".equals(kind) ? reason : null);
    }

    /**
     * Writes the guest of a loan that the lending station wrote on it.
     *
     * @param loanId          the loan
     * @param senderStationId the station that wrote, {@code 0} where the borrower wrote
     */
    public void stationWrote(int loanId, int senderStationId) {
        if (senderStationId == 0) return;
        guestLoan(loanId)
                .filter(loan -> stations.findById(senderStationId)
                        .map(station -> station.uid().equals(loan.owningStationUid()))
                        .orElse(false))
                .ifPresent(loan -> write(loanId, "message", null));
    }

    private void write(int loanId, String kind, @Nullable String reason) {
        var loan = guestLoan(loanId)
                .filter(found -> loans.hasGuestToken(found.id()))
                .orElse(null);
        Integer guestId = loan == null ? null : loan.borrowerGuestId();
        if (loan == null || guestId == null) return;
        var guest = guests.findById(guestId).orElse(null);
        if (guest == null) return;
        var station = stations.findHereByUid(loan.owningStationUid()).orElse(null);
        if (station == null) return;
        mail.sendLendingGuestEmail(
                station.id(),
                guest.mail(),
                guest.name(),
                kind,
                station.name(),
                GuestLoanService.window(loan, station),
                null,
                reason == null || reason.isBlank() ? null : reason.strip(),
                StationFormat.languageOf(station));
    }

    private Optional<LendingRequest> guestLoan(int loanId) {
        return loans.findRequestById(loanId).filter(loan -> loan.borrowerKind() == BorrowerKind.GUEST);
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.mail.entity.ReimbursementMailStep;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.MailAddress;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

/**
 * The plain mails a member who left while a reimbursement of theirs still ran gets about it: approved, paid out or
 * turned down, at the address kept on the reimbursement, since they can no longer sign in. Turned down ends it, so the
 * address is removed with that mail. Paid out keeps the address until the daily sweep of {@link FinanceLeavers}, so a
 * payment undone and made again still reaches the member. A reimbursement without a kept address gets no mail, and an
 * address that fails the strict check is removed without one.
 */
@Singleton
public class FormerClaimantMail {
    private static final Logger log = LoggerFactory.getLogger(FormerClaimantMail.class);

    private final FinanceReimbursementRepository reimbursements;
    private final EmailService mail;
    private final StationRepository stations;
    private final MemberNameResolver names;

    @Inject
    public FormerClaimantMail(
            FinanceReimbursementRepository reimbursements,
            EmailService mail,
            StationRepository stations,
            MemberNameResolver names) {
        this.reimbursements = reimbursements;
        this.mail = mail;
        this.stations = stations;
        this.names = names;
    }

    /**
     * Mails the member of a reimbursement how it moved on, where an address is kept on it.
     *
     * @param stationId       the station it was filed with
     * @param reimbursementId the reimbursement
     * @param memberId        the member who filed it
     * @param step            how it moved on
     * @param description     what the money was laid out for
     * @param reason          why it was turned down, empty otherwise
     */
    public void send(
            int stationId,
            int reimbursementId,
            int memberId,
            ReimbursementMailStep step,
            String description,
            String reason) {
        var address = reimbursements.formerMailOf(reimbursementId).orElse(null);
        if (address == null) return;
        if (!MailAddress.isValid(address)) {
            reimbursements.clearFormerMail(reimbursementId);
            return;
        }
        var station = stations.findById(stationId).orElse(null);
        if (station != null) {
            mail.sendReimbursementProgress(
                    address,
                    Objects.requireNonNullElse(names.greeting(memberId), ""),
                    stationId,
                    station.name(),
                    step,
                    description,
                    reason,
                    station.locale().startsWith("de") ? "de" : "en");
            log.info("Mailed reimbursement {} {} to its former member", reimbursementId, step);
        }
        if (step == ReimbursementMailStep.REJECTED) reimbursements.clearFormerMail(reimbursementId);
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.lending.entity.AgreementSignature;
import dev.chojo.ember.feature.lending.entity.DocumentFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * The rental agreement of a guest loan signed on site: the guest signs on a device of the station in front of a
 * member, who confirms with their own step-up that the guest signed in front of them. The signature is recorded the
 * way a signature by link is ({@link AgreementSignatures}), with the witness as its evidence.
 */
@Singleton
public class WitnessedAgreements {
    private final AgreementSignatures signatures;
    private final SubmitterHashService submitters;
    private final LoanPaperwork paperwork;

    @Inject
    public WitnessedAgreements(
            AgreementSignatures signatures, SubmitterHashService submitters, LoanPaperwork paperwork) {
        this.signatures = signatures;
        this.submitters = submitters;
        this.paperwork = paperwork;
    }

    /**
     * A guest loan as the witness's device shows it before the guest signs.
     *
     * @param loanId       the loan
     * @param borrowerName the guest's name as the loan keeps it
     * @param dateFrom     the first day of the loan
     * @param dateTo       the last day of the loan
     * @param agreement    the current rental agreement, or null while none is drawn
     * @param canSign      whether the guest may sign it now
     */
    public record WitnessedLoan(
            int loanId,
            String borrowerName,
            LocalDate dateFrom,
            LocalDate dateTo,
            @Nullable WitnessedAgreement agreement,
            boolean canSign) {}

    /**
     * The rental agreement as the device shows it.
     *
     * @param documentId the agreement, which the signature carries so the guest signs the one shown
     * @param title      what it is called
     * @param statement  what the guest confirms by signing it
     * @param signedAt   when it was signed, or null while unsigned
     * @param signerName the name it was signed under, or null while unsigned
     */
    public record WitnessedAgreement(
            int documentId,
            String title,
            String statement,
            @Nullable Instant signedAt,
            @Nullable String signerName) {}

    /**
     * The guest's signature as the device sends it.
     *
     * @param documentId the agreement shown and signed
     * @param signerName the name the guest signs under
     * @param confirmed  whether the guest ticked the statement
     * @param picture    the drawn signature, Base64 encoded PNG, JPEG or WebP
     */
    public record WitnessedSigning(
            int documentId,
            @Nullable String signerName,
            boolean confirmed,
            @Nullable String picture) {}

    /**
     * A guest loan of the station with its rental agreement, for the witness's device.
     *
     * @param stationId the witness's station
     * @param loanId    the loan
     * @return the loan
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's (X-161) or no guest's
     *                                                     (X-205)
     */
    public WitnessedLoan loan(int stationId, int loanId) {
        var loan = paperwork.requireOwnGuestLoan(stationId, loanId);
        var state = signatures.stateOf(loanId).orElse(null);
        WitnessedAgreement agreement = null;
        if (state != null) {
            var signature = state.signature();
            agreement = new WitnessedAgreement(
                    state.agreement().documentId(),
                    state.agreement().title(),
                    state.statement(),
                    signature == null ? null : signature.signedAt(),
                    signature == null ? null : signature.signerName());
        }
        boolean canSign = state != null && !state.signed() && AgreementSignatures.signable(loan);
        return new WitnessedLoan(
                loan.id(),
                Objects.requireNonNullElse(loan.borrowerName(), ""),
                loan.requestedDateFrom(),
                loan.requestedDateTo(),
                agreement,
                canSign);
    }

    /**
     * The file of a guest loan's current rental agreement, for the guest to read on the device before signing.
     *
     * @param stationId the witness's station
     * @param loanId    the loan
     * @return the file
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's (X-161), no guest's
     *                                                     (X-205), or has no agreement (X-222)
     */
    public DocumentFile agreementFile(int stationId, int loanId) {
        paperwork.requireOwnGuestLoan(stationId, loanId);
        var state = signatures.stateOf(loanId).orElseThrow(FederationRefusal.LENDING_AGREEMENT_MISSING::raise);
        return paperwork.fileOf(stationId, loanId, state.agreement().documentId());
    }

    /**
     * Records the guest's signature given on site, with the witness who confirmed it and the hashed network address of
     * the witness's device. The caller has the witness's step-up confirmed and spent before.
     *
     * @param stationId       the witness's station
     * @param loanId          the loan
     * @param witnessMemberId the witness
     * @param clientIp        the network address of the witness's device, kept only hashed
     * @param signing         what the device sent
     * @return the signature as recorded
     */
    public AgreementSignature sign(
            int stationId, int loanId, int witnessMemberId, String clientIp, WitnessedSigning signing) {
        paperwork.requireOwnGuestLoan(stationId, loanId);
        return signatures.record(
                stationId,
                loanId,
                new AgreementSignatures.Signing(
                        signing.documentId(),
                        Objects.requireNonNullElse(signing.signerName(), ""),
                        AgreementSignatures.pictureOf(signing.picture()),
                        signing.confirmed(),
                        new AgreementSignatures.Way.Witnessed(
                                witnessMemberId, AgreementSignatures.submitterHash(submitters, clientIp, stationId))));
    }
}

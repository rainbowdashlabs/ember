/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceOwnIssuedInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The invoices the organisation issued to a member or to somebody in their care, which the member finds under their
 * own finances with what is still open and a payment code for it.
 *
 * <p>An invoice billing dues is left out: the dues show it themselves. A cancelled invoice is left out too, and so is
 * one whose claim cannot be read. Reading takes no bookkeeping right; it rests on the invoice being addressed to the
 * member or a ward ({@link FinanceOwnDonationGuards#requireOwnDocument}).
 */
@Singleton
public class FinanceOwnInvoiceService {
    private final FinanceDocumentRepository stored;
    private final FinanceClaimService claims;
    private final InvoicePaymentCodes paymentCodes;
    private final GuardianPolicy guardians;

    @Inject
    public FinanceOwnInvoiceService(
            FinanceDocumentRepository stored,
            FinanceClaimService claims,
            InvoicePaymentCodes paymentCodes,
            GuardianPolicy guardians) {
        this.stored = stored;
        this.claims = claims;
        this.paymentCodes = paymentCodes;
        this.guardians = guardians;
    }

    /**
     * The invoices issued to the caller and the people in their care, open ones first, then the newest.
     *
     * @param session the caller
     * @return the invoices
     */
    public List<FinanceOwnIssuedInvoice> own(StationSession session) {
        int stationId = session.stationId();
        int me = session.member().id();
        return guardians.household(session.user()).stream()
                .flatMap(memberId -> stored.findByParty(stationId, FinanceParty.member(memberId)).stream())
                .filter(FinanceOwnInvoiceService::issuedInvoice)
                .flatMap(document -> claimOf(stationId, document).stream()
                        .filter(claim -> claim.duesEntryId() == null)
                        .map(claim -> view(document, claim, !Objects.equals(document.memberId(), me))))
                .sorted(Comparator.comparing((FinanceOwnIssuedInvoice invoice) -> !invoice.payable())
                        .thenComparing(FinanceOwnIssuedInvoice::issuedOn, Comparator.reverseOrder())
                        .thenComparing(FinanceOwnIssuedInvoice::documentId, Comparator.reverseOrder()))
                .toList();
    }

    /**
     * The payment code for what is still open of an invoice issued to the caller or somebody in their care.
     *
     * @param session  the caller
     * @param document the issued invoice, already found as addressed to the caller or somebody in their care by
     *                 {@link FinanceOwnDonationGuards#requireOwnDocument}
     * @return the code as a picture
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the document is no invoice of the caller's that is
     *                                                     issued and not cancelled, or nothing of it is open
     */
    public byte[] paymentCode(StationSession session, FinanceDocument document) {
        if (!issuedInvoice(document)) throw FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE.raise();
        var claim = claimOf(session.stationId(), document)
                .filter(found -> found.duesEntryId() == null)
                .orElseThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE::raise);
        return paymentCodes.codeForReceivable(claim);
    }

    private static boolean issuedInvoice(FinanceDocument document) {
        return document.kind() == FinanceDocumentKind.INVOICE
                && document.invoiceId() != null
                && document.invoiceStatus() != InvoiceStatus.CANCELLED;
    }

    private Optional<FinanceClaim> claimOf(int stationId, FinanceDocument document) {
        Integer invoiceId = document.invoiceId();
        return invoiceId == null ? Optional.empty() : claims.ofOutgoingInvoice(stationId, invoiceId);
    }

    private static FinanceOwnIssuedInvoice view(FinanceDocument document, FinanceClaim claim, boolean ward) {
        long amount = Objects.requireNonNullElse(claim.amountCents(), document.amountCents());
        long open = claim.openCents();
        boolean payable = open > 0 && (claim.state() == ClaimState.OPEN);
        return new FinanceOwnIssuedInvoice(
                document.id(),
                document.reference(),
                document.issuedOn(),
                claim.dueOn(),
                document.purpose(),
                document.recipientName(),
                ward,
                amount,
                open,
                claim.state(),
                payable);
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.ClaimView;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.entity.FinancePartyPanel;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Objects;

/**
 * The finance panel of one member or address book entry: what is open and settled with them, what they filed, what
 * was issued to them and what was booked naming them, each as far as the reader reaches.
 *
 * <p>Claims and bookings show on the accounts and funds the reader reads, documents where the reader keeps all their
 * books, reimbursements where the reader sorts or handles them. The panel carries no IBAN and records no read, so it
 * also opens while the station is being moved; the bank details open on their own through {@link FinanceBankReads},
 * which records the reads of fund bookkeepers.
 */
@Singleton
public class FinancePartyService {
    private static final int CLAIM_LIMIT = 100;
    private static final int BOOKING_LIMIT = 20;

    private final FinanceAccessService access;
    private final FinanceClaimRepository claims;
    private final FinanceBookingRepository bookings;
    private final FinanceDocumentService documents;
    private final FinanceReimbursementService reimbursements;
    private final FinanceAddressBookRepository book;
    private final FinanceBankReads bankReads;
    private final PayeeNames names;

    @Inject
    public FinancePartyService(
            FinanceAccessService access,
            FinanceClaimRepository claims,
            FinanceBookingRepository bookings,
            FinanceDocumentService documents,
            FinanceReimbursementService reimbursements,
            FinanceAddressBookRepository book,
            FinanceBankReads bankReads,
            PayeeNames names) {
        this.access = access;
        this.claims = claims;
        this.bookings = bookings;
        this.documents = documents;
        this.reimbursements = reimbursements;
        this.book = book;
        this.bankReads = bankReads;
        this.names = names;
    }

    /**
     * The panel of a member or an address book entry as the caller reads it.
     *
     * @param session the caller, checked by {@link FinancePartyGuards}
     * @param party   the member or the entry, at the caller's station
     * @return the panel
     */
    public FinancePartyPanel panel(StationSession session, FinanceParty party) {
        int stationId = session.stationId();
        var reach = access.reachOf(session);
        var claimViews = claims.ofParty(stationId, party, reach.accountIds(), reach.fundIds(), CLAIM_LIMIT).stream()
                .filter(claim -> reach.reads(Objects.requireNonNull(claim.accountId()), claim.fundId()))
                .map(claim -> ClaimView.of(claim, List.of(), List.of()))
                .toList();
        Integer memberId = party.memberId();
        List<FinanceReimbursement> filed = memberId == null ? List.of() : reimbursements.handledOf(session, memberId);
        return new FinancePartyPanel(
                names.nameOf(stationId, party.counterpartyId(), memberId, null),
                claimViews,
                filed,
                documents.documentsOf(reach, stationId, party),
                bookings.namingParty(stationId, party, reach.accountIds(), reach.fundIds(), BOOKING_LIMIT),
                hasBankDetails(party),
                bankReads.mayRead(session, party));
    }

    private boolean hasBankDetails(FinanceParty party) {
        Integer memberId = party.memberId();
        if (memberId != null) return book.bankOf(memberId).isPresent();
        Integer counterpartyId = party.counterpartyId();
        return counterpartyId != null
                && book.findById(counterpartyId).map(Counterparty::iban).isPresent();
    }
}

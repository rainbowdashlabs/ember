/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the routes of a member's own donation receipts: the receipt of the path belongs to the
 * caller's station and is addressed to the caller or to a child they look after. Anything else answers as not being
 * there.
 */
@Singleton
public class FinanceOwnDonationGuards {
    private final FinanceDocumentRepository stored;
    private final GuardianPolicy guardians;

    @Inject
    public FinanceOwnDonationGuards(FinanceDocumentRepository stored, GuardianPolicy guardians) {
        this.stored = stored;
        this.guardians = guardians;
    }

    /**
     * The donation receipt of the path, addressed to the caller or to a child they look after.
     *
     * @param session    the caller
     * @param documentId the receipt
     * @return the receipt
     */
    public FinanceDocument requireOwnReceipt(StationSession session, int documentId) {
        return stored.findById(session.stationId(), documentId)
                .filter(document -> document.kind().receipt())
                .filter(document -> {
                    Integer memberId = document.memberId();
                    return memberId != null && guardians.mayActFor(session.user(), memberId);
                })
                .orElseThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE::raise);
    }
}

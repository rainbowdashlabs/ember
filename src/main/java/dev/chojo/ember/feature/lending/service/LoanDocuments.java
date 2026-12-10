/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The documents a member or a guest reads while they hold gear on a loan: every open document of the kinds and
 * the pieces on the loan, whatever it is marked for, from the handover until the gear is back. A document kept
 * internal never reaches a borrower, and a loan between stations has no such documents: partners read what is
 * marked for them in the catalog.
 *
 * <p>The files are served through the loan, never by a bare document id, so a borrower can only ever open a
 * document of a loan they hold.
 */
@Singleton
public class LoanDocuments {
    private final LendingRepository loans;
    private final InventoryRepository inventory;
    private final InventoryAttachmentService attachments;

    @Inject
    public LoanDocuments(
            LendingRepository loans, InventoryRepository inventory, InventoryAttachmentService attachments) {
        this.loans = loans;
        this.inventory = inventory;
        this.attachments = attachments;
    }

    /**
     * The documents of a loan its borrower reads now.
     *
     * @param loanId the loan
     * @return the open documents of its kinds and pieces while it is handed over, otherwise none
     */
    public List<InventoryAttachment> forLoan(int loanId) {
        var loan = loans.findRequestById(loanId).orElse(null);
        if (loan == null || loan.isStationLoan() || loan.status() != LendingStatus.LENT) return List.of();
        var kinds = new LinkedHashSet<Integer>();
        var pieces = new LinkedHashSet<Integer>();
        for (var line : loans.findItemsByRequest(loanId)) {
            if (line.artId() != null) kinds.add(line.artId());
            for (int itemId : loans.findAssignedItems(line.id())) {
                pieces.add(itemId);
                inventory
                        .findItemById(itemId)
                        .map(InventoryItem::artId)
                        .filter(Objects::nonNull)
                        .ifPresent(kinds::add);
            }
        }
        return attachments.openOf(kinds, pieces);
    }

    /**
     * One document of a loan, if its borrower reads it now.
     *
     * @param loanId       the loan
     * @param attachmentId the document
     * @return the document, empty where it is no document of the loan or the loan is not handed over
     */
    public Optional<InventoryAttachment> documentOf(int loanId, int attachmentId) {
        return forLoan(loanId).stream()
                .filter(document -> document.id() == attachmentId)
                .findFirst();
    }
}

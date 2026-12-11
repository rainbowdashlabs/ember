/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.List;

/**
 * What a reader may see of the finances of one member or address book entry: the claims, reimbursements, issued
 * documents and bookings naming them, each by the reader's reach, and whether bank details are stored. It carries no
 * IBAN; the bank details open one at a time through their own read.
 *
 * @param name           the member's or the entry's name
 * @param claims         the open and settled claims on the accounts and funds the reader reads, the open ones first
 * @param reimbursements the reimbursements of a member the reader sorts or handles, the newest first; always empty
 *                       for an address book entry
 * @param documents      the documents addressed to the party of whose accounts and funds the reader keeps all the
 *                       books, the newest first
 * @param bookings       the latest bookings naming the party on the accounts and funds the reader reads
 * @param bankDetails    whether bank details are stored for the party
 * @param bankReadable   whether the reader may open those bank details
 */
public record FinancePartyPanel(
        String name,
        List<ClaimView> claims,
        List<FinanceReimbursement> reimbursements,
        List<FinanceDocument> documents,
        List<FinancePartyBooking> bookings,
        boolean bankDetails,
        boolean bankReadable) {}

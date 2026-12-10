/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.FinanceSearchHit;
import dev.chojo.ember.feature.finance.entity.FinanceSearchKind;
import dev.chojo.ember.feature.finance.repository.FinanceSearchRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The finances' part of the quick search: invoices by their number, dues and invoices by their payment reference,
 * bookings by their number such as {@code 2026-0007}, {@code 2026/27-0007} or the file name form {@code 2026-27-0007},
 * and donation receipts by their number. Nothing is searched for fewer than two characters.
 *
 * <p>Only what the reader reaches is found: records of the accounts read as a whole and the funds read on their own,
 * invoices by the rule of the invoice list, so the receipt of a reimbursement only for whoever sorts or handles it,
 * and the receipts read on the issued documents. A hit on a fund the reader reads without its account names that
 * fund, so it opens the account at it. Dues collected on a partner station's account are not found: their money is
 * booked there.
 */
@Singleton
public class FinanceSearchService {
    /** The fewest characters searched for. */
    public static final int MIN_LENGTH = 2;
    /** How many hits of each kind at most. */
    public static final int LIMIT = 8;

    /**
     * How many invoices are read before the invoice rule leaves out the receipts of reimbursements the reader neither
     * sorts nor handles; they are found on any account, so they must not take every place.
     */
    private static final int INVOICE_WINDOW = LIMIT * 3;

    private static final int TEXT_LIMIT = 100;
    private static final Pattern BOOKING = Pattern.compile("(?:(\\d{4})(?:[/-]\\d{2})?-)?0*(\\d{1,6})");

    private final FinanceSearchRepository search;
    private final FinanceAccessService access;
    private final FinanceInvoiceService invoices;
    private final FinanceDocumentService documents;

    @Inject
    public FinanceSearchService(
            FinanceSearchRepository search,
            FinanceAccessService access,
            FinanceInvoiceService invoices,
            FinanceDocumentService documents) {
        this.search = search;
        this.access = access;
        this.invoices = invoices;
        this.documents = documents;
    }

    /**
     * What the reader finds for a text.
     *
     * @param session the reader
     * @param text    what was typed, or null
     * @return the hits, invoices first, then dues, bookings and receipts, at most {@link #LIMIT} of each kind
     */
    public List<FinanceSearchHit> search(StationSession session, @Nullable String text) {
        String typed = text == null ? "" : text.strip();
        if (typed.length() < MIN_LENGTH || typed.length() > TEXT_LIMIT) return List.of();
        var reach = access.reachOf(session);
        if (reach.accountIds().isEmpty() && reach.fundIds().isEmpty()) return List.of();
        int stationId = session.stationId();
        var searched = new FinanceSearchRepository.Reach(reach.accountIds(), reach.fundIds());
        List<FinanceSearchHit> hits = new ArrayList<>();
        hits.addAll(readableInvoices(session, search.invoices(stationId, typed, searched, INVOICE_WINDOW)));
        hits.addAll(search.dues(stationId, typed, searched, LIMIT));
        hits.addAll(bookings(stationId, typed, searched));
        List<FinanceSearchHit> found = new ArrayList<>(hits.stream()
                .filter(hit -> reaches(reach, hit))
                .map(hit -> openedFor(reach, hit))
                .toList());
        found.addAll(receipts(session, typed));
        return List.copyOf(found);
    }

    private List<FinanceSearchHit> readableInvoices(StationSession session, List<FinanceSearchHit> found) {
        var readable = invoices.readableAmong(
                session, found.stream().map(FinanceSearchHit::id).toList());
        return found.stream()
                .filter(hit -> readable.contains(hit.id()))
                .limit(LIMIT)
                .toList();
    }

    private List<FinanceSearchHit> bookings(int stationId, String typed, FinanceSearchRepository.Reach reach) {
        var matcher = BOOKING.matcher(typed);
        if (!matcher.matches()) return List.of();
        String year = matcher.group(1);
        return search.bookings(
                stationId,
                year == null ? null : Integer.valueOf(year),
                Integer.parseInt(matcher.group(2)),
                reach,
                LIMIT);
    }

    private List<FinanceSearchHit> receipts(StationSession session, String typed) {
        String wanted = typed.toLowerCase(Locale.ROOT);
        return documents.documents(session).stream()
                .filter(document ->
                        document.reference().toLowerCase(Locale.ROOT).contains(wanted))
                .limit(LIMIT)
                .map(document -> new FinanceSearchHit(
                        FinanceSearchKind.RECEIPT,
                        document.id(),
                        document.reference(),
                        document.recipientName(),
                        null,
                        null,
                        null))
                .toList();
    }

    /**
     * Whether the reader reaches a hit on an account: the search keeps to their accounts and funds, and only a
     * receipt of a reimbursement on another account, which the invoice rule admitted, passes beyond them.
     */
    private static boolean reaches(FinanceReach reach, FinanceSearchHit hit) {
        Integer accountId = hit.accountId();
        if (accountId == null) return false;
        return hit.kind() == FinanceSearchKind.INVOICE || reach.reads(accountId, hit.fundId());
    }

    /** The hit as it opens for the reader: at its fund where they read that fund without its account. */
    private static FinanceSearchHit openedFor(FinanceReach reach, FinanceSearchHit hit) {
        Integer accountId = hit.accountId();
        boolean fundOnly = accountId != null && !reach.accountIds().contains(accountId);
        return new FinanceSearchHit(
                hit.kind(),
                hit.id(),
                hit.reference(),
                hit.label(),
                accountId,
                fundOnly ? hit.fundId() : null,
                hit.year());
    }
}

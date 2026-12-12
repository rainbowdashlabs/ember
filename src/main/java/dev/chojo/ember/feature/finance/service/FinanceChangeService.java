/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The change log as its readers see it: the activity of an account, the history of one thing, and the bookings
 * removed in a year. Every entry passes {@link ChangeReaders}, so a reader sees only what they may.
 *
 * <p>The activity of an account adds what the account's own records hold beside the log, its financial years closed
 * and reopened and the documents its holders issued and mailed, without copying them into the log. The history of an
 * invoice includes its claim's, and the history of a reimbursement its invoice's and that invoice's claim's.
 */
@Singleton
public class FinanceChangeService {
    private static final int ACTIVITY_LIMIT = 200;
    private static final int READ_LIMIT = ACTIVITY_LIMIT * 4;
    private static final Comparator<FinanceChange> LATEST_FIRST = Comparator.comparing(FinanceChange::happenedAt)
            .thenComparing(FinanceChange::id)
            .reversed();

    private final FinanceChangeRepository changes;
    private final FinanceAccessService access;
    private final FinanceInvoiceService invoices;
    private final FinanceInvoiceRepository invoiceRepository;
    private final FinanceClaimRepository claims;
    private final FinanceReimbursementRepository reimbursementRepository;
    private final FinanceReimbursementService reimbursements;
    private final MemberNameResolver names;

    /**
     * Creates the service.
     *
     * @param changes                 the change log
     * @param access                  who reaches what
     * @param invoices                the invoices as their readers see them
     * @param invoiceRepository       the invoices, for the claim of a reimbursement's invoice
     * @param claims                  the claims
     * @param reimbursementRepository the reimbursements
     * @param reimbursements          who reads a reimbursement
     * @param names                   the names of members who closed years and issued documents
     */
    @Inject
    public FinanceChangeService(
            FinanceChangeRepository changes,
            FinanceAccessService access,
            FinanceInvoiceService invoices,
            FinanceInvoiceRepository invoiceRepository,
            FinanceClaimRepository claims,
            FinanceReimbursementRepository reimbursementRepository,
            FinanceReimbursementService reimbursements,
            MemberNameResolver names) {
        this.changes = changes;
        this.access = access;
        this.invoices = invoices;
        this.invoiceRepository = invoiceRepository;
        this.claims = claims;
        this.reimbursementRepository = reimbursementRepository;
        this.reimbursements = reimbursements;
        this.names = names;
    }

    /**
     * What was changed on an account and on its holder, by members of the station, by the people of
     * partner stations and by the system, the latest first. Whoever reads the whole account also sees its years closed
     * and reopened, and whoever keeps the books of every account a document concerns sees that document issued and
     * mailed. A reader of one fund sees what was changed on that fund.
     *
     * @param session  the caller
     * @param readable the account as the caller reads it
     * @return the entries the caller reads
     */
    public List<FinanceChange> activityOf(StationSession session, ReadableAccount readable) {
        var readers = ChangeReaders.of(access.actorOf(session));
        var account = readable.account();
        Integer fundId = readable.fundId();
        if (fundId != null) {
            return changes.ofFund(account.id(), fundId, READ_LIMIT).stream()
                    .filter(entry -> readers.reads(entry, true))
                    .limit(ACTIVITY_LIMIT)
                    .toList();
        }
        var entries = new ArrayList<FinanceChange>(
                changes.ofAccount(account.id(), Set.of(account.holderId()), READ_LIMIT).stream()
                        .filter(entry -> readers.reads(entry, true))
                        .toList());
        var kept = changes.keptOn(account.stationId(), account.id(), ACTIVITY_LIMIT).stream()
                .filter(entry -> readers.keepsWholeBooksOfAll(entry.accounts()))
                .toList();
        var names = namesOf(kept);
        kept.forEach(entry -> entries.add(named(entry, names)));
        entries.sort(LATEST_FIRST);
        return entries.size() > ACTIVITY_LIMIT ? List.copyOf(entries.subList(0, ACTIVITY_LIMIT)) : entries;
    }

    /**
     * What was changed on one thing, the latest first, as far as the caller reads it.
     *
     * @param session   the caller
     * @param subject   the kind of thing
     * @param subjectId the thing
     * @return the entries the caller reads
     */
    public List<FinanceChange> historyOf(StationSession session, ChangeSubject subject, int subjectId) {
        var actor = access.actorOf(session);
        var readers = ChangeReaders.of(actor);
        int stationId = session.stationId();
        var entries = new ArrayList<FinanceChange>();
        boolean reached;
        switch (subject) {
            case INVOICE -> {
                reached = invoiceReached(actor, subjectId);
                entries.addAll(invoiceHistory(stationId, subjectId));
            }
            case REIMBURSEMENT -> {
                var reimbursement = reimbursementRepository.findById(stationId, subjectId);
                reached = reimbursement
                        .flatMap(found -> reimbursements.readBy(session, found))
                        .isPresent();
                entries.addAll(changes.ofSubject(stationId, subject, subjectId));
                Integer invoiceId =
                        reimbursement.map(found -> found.invoiceId()).orElse(null);
                if (invoiceId != null) entries.addAll(invoiceHistory(stationId, invoiceId));
            }
            case CLAIM -> {
                reached = claims.findById(subjectId)
                        .filter(claim -> claim.stationId() == stationId)
                        .map(claim -> claimReached(actor, readers, claim))
                        .orElse(false);
                entries.addAll(changes.ofSubject(stationId, subject, subjectId));
            }
            default -> {
                reached = false;
                entries.addAll(changes.ofSubject(stationId, subject, subjectId));
            }
        }
        return entries.stream()
                .filter(entry -> readers.reads(entry, reached))
                .sorted(LATEST_FIRST)
                .toList();
    }

    /**
     * The bookings of an account removed in a financial year, by number, each with its last content.
     *
     * @param session  the caller
     * @param readable the account as the caller reads it
     * @param year     the financial year
     * @return the removals the caller reads
     */
    public List<FinanceChange> deletedBookings(StationSession session, ReadableAccount readable, int year) {
        var readers = ChangeReaders.of(access.actorOf(session));
        return changes.deletedBookings(readable.account().id(), readable.fundId(), year).stream()
                .filter(entry -> readers.reads(entry, false))
                .toList();
    }

    private boolean claimReached(FinanceActor actor, ChangeReaders readers, FinanceClaim claim) {
        Integer invoiceId = claim.invoiceId();
        if (invoiceId != null) return invoiceReached(actor, invoiceId);
        Integer accountId = claim.accountId();
        return accountId != null && readers.reach().reads(accountId, claim.fundId());
    }

    private boolean invoiceReached(FinanceActor actor, int invoiceId) {
        return invoices.findReadable(actor, invoiceId).isPresent();
    }

    private List<FinanceChange> invoiceHistory(int stationId, int invoiceId) {
        var entries = new ArrayList<>(changes.ofSubject(stationId, ChangeSubject.INVOICE, invoiceId));
        invoiceRepository
                .findById(invoiceId)
                .filter(invoice -> invoice.stationId() == stationId)
                .ifPresent(invoice ->
                        entries.addAll(changes.ofSubject(stationId, ChangeSubject.CLAIM, invoice.claimId())));
        return entries;
    }

    private Map<Integer, String> namesOf(List<FinanceChangeRepository.KeptEntry> kept) {
        return names.identified(kept.stream()
                .map(FinanceChangeRepository.KeptEntry::actorMemberId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
    }

    private static FinanceChange named(FinanceChangeRepository.KeptEntry kept, Map<Integer, String> names) {
        var change = kept.change();
        Integer memberId = kept.actorMemberId();
        String name = memberId == null ? "" : names.getOrDefault(memberId, "");
        return new FinanceChange(
                change.id(),
                change.accountId(),
                change.fundId(),
                change.budgetId(),
                change.subject(),
                change.subjectId(),
                change.subjectMemberId(),
                change.bookingYear(),
                change.bookingNumber(),
                change.bookingReference(),
                change.action(),
                change.actorKind(),
                name,
                change.partnerName(),
                change.label(),
                change.before(),
                change.after(),
                change.happenedAt());
    }
}

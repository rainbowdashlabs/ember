/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.DuesOwed;
import dev.chojo.ember.event.events.DuesPaid;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDues;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.PrivateTags;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Membership dues: a plan sets what the members owe for a year, and one entry per member keeps what each owes
 * and has paid.
 *
 * <p>A plan is paid into one account. Its readers read the plan with every entry and payment, and its bookkeepers
 * set it up, change it and book what comes in. A payment is an income booking on the plan's category naming the
 * member; several payments add up, and dues are paid once they reach the amount owed. Undoing a payment removes
 * its booking. A booking that paid dues is changed and removed through the dues only. A member reads their own
 * dues with what they need to pay them.
 *
 * <p>Dues may carry an invoice issued for them. Paying the dues in full, or setting their amount to what was paid,
 * settles that invoice with the booking that completed them, and undoing a payment opens it again.
 *
 * <p>Creating a plan makes an entry for every current member its payers take in, or for every current member
 * when it names nobody. A member in a group with a lower rate owes the lowest rate of their groups. Members are
 * notified of what they owe and of dues paid in full. Every write that locks entries takes the lock on the bookings
 * of the plan's account first, as paying dues does, so writers never wait on each other in a circle.
 */
@Singleton
public class FinanceDuesService {
    private static final Logger log = LoggerFactory.getLogger(FinanceDuesService.class);
    private static final int NAME_LIMIT = 100;
    private static final int REASON_LIMIT = 500;
    private static final long AMOUNT_LIMIT_CENTS = 99_999_999_999L;

    private final FinanceDuesRepository dues;
    private final FinanceInvoiceRepository invoices;
    private final FinanceAccessService access;
    private final FinanceAccountRepository accounts;
    private final FinanceHolderRepository holders;
    private final FinanceCategoryRepository categories;
    private final FinanceBookingService bookings;
    private final PayeeNames payees;
    private final RestrictionService restrictions;
    private final PrivateTags privateTags;
    private final PaymentCodeService codes;
    private final GuardianPolicy guardians;

    private static final Comparator<FinanceOwnDues> OPEN_FIRST_THEN_NEWEST = Comparator.<FinanceOwnDues>comparingInt(
                    own -> own.entry().status() == DuesStatus.OPEN ? 0 : 1)
            .thenComparing(own -> own.entry().year(), Comparator.reverseOrder())
            .thenComparing(own -> own.entry().dueOn(), Comparator.reverseOrder())
            .thenComparing(own -> own.entry().id(), Comparator.reverseOrder());
    private final DomainEventBus eventBus;

    @Inject
    public FinanceDuesService(
            FinanceDuesRepository dues,
            FinanceInvoiceRepository invoices,
            FinanceAccessService access,
            FinanceAccountRepository accounts,
            FinanceHolderRepository holders,
            FinanceCategoryRepository categories,
            FinanceBookingService bookings,
            PayeeNames payees,
            RestrictionService restrictions,
            PrivateTags privateTags,
            PaymentCodeService codes,
            GuardianPolicy guardians,
            DomainEventBus eventBus) {
        this.dues = dues;
        this.invoices = invoices;
        this.access = access;
        this.accounts = accounts;
        this.holders = holders;
        this.categories = categories;
        this.bookings = bookings;
        this.payees = payees;
        this.restrictions = restrictions;
        this.privateTags = privateTags;
        this.codes = codes;
        this.guardians = guardians;
        this.eventBus = eventBus;
    }

    /**
     * The plans paid into the accounts the caller reads.
     *
     * @param session the caller
     * @return the plans, the latest year first
     */
    public List<FinanceDuesPlan> plans(StationSession session) {
        var reach = access.reachOf(session);
        return dues.findPlans(session.stationId(), reach.accountIds(), reach.fundIds());
    }

    /**
     * The payment requests of one date of an appointment, paid into accounts the caller reads.
     *
     * @param session the caller
     * @param eventId the appointment
     * @param date    its date
     * @return the plans following that date, with their totals
     */
    public List<FinanceDuesPlan> plansFollowing(StationSession session, int eventId, LocalDate date) {
        var reach = access.reachOf(session);
        return dues.findFollowing(eventId, date).stream()
                .filter(plan -> plan.stationId() == session.stationId())
                .filter(plan -> reach.reads(plan.accountId(), plan.fundId()))
                .toList();
    }

    /**
     * A plan paid into an account the caller reads.
     *
     * @param session the caller
     * @param planId  the plan
     * @return the plan
     */
    public FinanceDuesPlan requirePlan(StationSession session, int planId) {
        var plan = dues.findPlan(session.stationId(), planId).orElseThrow(FinanceRefusal.DUES_PLAN_NOT_HERE::raise);
        if (!access.reachOf(session).reads(plan.accountId(), plan.fundId())) {
            throw FinanceRefusal.DUES_PLAN_NOT_HERE.raise();
        }
        return plan;
    }

    /**
     * Dues the caller or a member in their care owes or owed, or dues under a plan the caller reads.
     *
     * @param session the caller
     * @param entryId the entry
     * @return the entry
     */
    public FinanceDuesEntry requireEntry(StationSession session, int entryId) {
        var entry = dues.findEntry(session.stationId(), entryId).orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
        if (actsFor(session, entry)) return entry;
        if (!access.reachOf(session).reads(entry.accountId(), entry.fundId())) {
            throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        }
        return entry;
    }

    /**
     * Sets up a plan and makes an entry for every current member its payers take in.
     *
     * @param session   the caller, who keeps the books of the account
     * @param accountId the account the dues are paid into
     * @param draft     the plan entered
     * @param payers    who owes the dues; naming nobody means every current member
     * @return the plan
     */
    public FinanceDuesPlan create(
            StationSession session, int accountId, DuesPlanDraft draft, @Nullable RestrictionAudience payers) {
        var audience = Objects.requireNonNullElse(payers, RestrictionAudience.empty());
        requirePeople(session.stationId(), List.of(), audience);
        return createFor(session, accountId, draft, restrictions.membersIn(session.stationId(), audience), null);
    }

    /**
     * Sets up a plan with an entry for each of some members, optionally tied to the date of an appointment whose
     * accepted sign-ups it then follows.
     *
     * @param session   the caller, who keeps the books of the account
     * @param accountId the account the dues are paid into
     * @param draft     the plan entered
     * @param memberIds the members who owe the dues
     * @param source    the appointment and date the plan follows, or null
     * @return the plan
     */
    FinanceDuesPlan createFor(
            StationSession session,
            int accountId,
            DuesPlanDraft draft,
            List<Integer> memberIds,
            @Nullable EventSource source) {
        var account = access.requireBookkeeperOfFund(session, accountId, draft.fundId())
                .account();
        if (account.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        var checked = checked(session.stationId(), draft, true);
        Integer fundId = access.fundOf(accountId, draft.fundId());
        requirePeople(session.stationId(), checked.rates(), RestrictionAudience.empty());
        var added = new ArrayList<Integer>();
        int planId = Transactions.call(() -> {
            int id = dues.createPlan(
                    session.stationId(),
                    accountId,
                    checked.categoryId(),
                    checked.name(),
                    checked.year(),
                    checked.amountCents(),
                    checked.dueOn(),
                    session.member().id());
            dues.setRates(id, checked.rates());
            dues.setFund(id, fundId);
            dues.setMembersRaise(id, draft.membersRaise());
            if (source != null) dues.setSource(id, source.eventId(), source.date());
            added.addAll(addEntries(requireStored(session.stationId(), id), memberIds));
            return id;
        });
        announceOwed(session.stationId(), planId, checked.name(), added);
        log.info("Set up dues plan {} on finance account {} for {} member(s)", planId, accountId, added.size());
        return requireStored(session.stationId(), planId);
    }

    /**
     * Changes a plan. Where its amount or its rates change, dues without payments that were neither let go nor
     * set by hand take the new amount of their member; any other change leaves every amount as it is.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param plan    the plan, already checked by {@link FinanceDuesGuards}
     * @param draft   the plan entered
     * @return the plan
     */
    public FinanceDuesPlan update(StationSession session, FinanceDuesPlan plan, DuesPlanDraft draft) {
        access.requireBookkeeperOfFund(session, plan.accountId(), plan.fundId()).account();
        var checked = checked(session.stationId(), draft, !Objects.equals(draft.categoryId(), plan.categoryId()));
        requirePeople(session.stationId(), checked.rates(), RestrictionAudience.empty());
        boolean repriced = checked.amountCents() != plan.amountCents() || !sameRates(checked.rates(), plan.rates());
        Transactions.run(() -> {
            bookings.lockAccount(plan.accountId());
            if (repriced) dues.lockEntriesOf(plan.id());
            dues.updatePlan(
                    plan.id(),
                    checked.categoryId(),
                    checked.name(),
                    checked.year(),
                    checked.amountCents(),
                    checked.dueOn());
            dues.setRates(plan.id(), checked.rates());
            dues.setMembersRaise(plan.id(), draft.membersRaise());
            if (repriced) reprice(requireStored(session.stationId(), plan.id()));
        });
        return requireStored(session.stationId(), plan.id());
    }

    /**
     * Removes a plan with its entries, as long as nothing was paid under it.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param plan    the plan, already checked by {@link FinanceDuesGuards}
     */
    public void delete(StationSession session, FinanceDuesPlan plan) {
        access.requireBookkeeperOfFund(session, plan.accountId(), plan.fundId()).account();
        Transactions.run(() -> {
            bookings.lockAccount(plan.accountId());
            dues.lockEntriesOf(plan.id());
            if (dues.planHasPayments(plan.id())) throw FinanceRefusal.DUES_HAVE_PAYMENTS.raise();
            dues.deletePlan(plan.id());
        });
        log.info("Removed dues plan {}", plan.id());
    }

    /**
     * The dues owed under a plan. Why dues were let go is shown to whoever keeps the books of the plan's account
     * and to the member themselves only.
     *
     * @param session the caller
     * @param plan    the plan, already checked by {@link FinanceDuesGuards}
     * @return the entries, by the members' names
     */
    public List<FinanceDuesEntry> entries(StationSession session, FinanceDuesPlan plan) {
        return forReader(session, dues.findEntries(plan.id()));
    }

    /**
     * The plans paid into one account, for those keeping its books at a partner station it is shared with.
     *
     * @param account the account
     * @return the plans, the latest year first
     */
    public List<FinanceDuesPlan> plansOn(FinanceAccount account) {
        return dues.findPlans(account.stationId(), List.of(account.id()));
    }

    /**
     * One plan paid into an account.
     *
     * @param account the account
     * @param planId  the plan
     * @return the plan
     */
    public FinanceDuesPlan planOn(FinanceAccount account, int planId) {
        return dues.findPlan(account.stationId(), planId)
                .filter(plan -> plan.accountId() == account.id())
                .orElseThrow(FinanceRefusal.DUES_PLAN_NOT_HERE::raise);
    }

    /**
     * The entries of a plan paid into an account, with why dues were let go, for those keeping its books.
     *
     * @param plan the plan
     * @return the entries, by the members' names
     */
    public List<FinanceDuesEntry> entriesOf(FinanceDuesPlan plan) {
        return dues.findEntries(plan.id());
    }

    /**
     * One entry of a plan paid into an account.
     *
     * @param account the account
     * @param entryId the entry
     * @return the entry
     */
    public FinanceDuesEntry entryOn(FinanceAccount account, int entryId) {
        return dues.findEntry(account.stationId(), entryId)
                .filter(entry -> entry.accountId() == account.id())
                .orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
    }

    /**
     * The open dues of every plan the caller reads: who has not paid in full yet.
     *
     * @param session the caller
     * @return the open entries, the latest year first
     */
    public List<FinanceDuesEntry> missing(StationSession session) {
        var reach = access.reachOf(session);
        return forReader(session, reach, dues.findOpenOn(session.stationId(), reach.accountIds(), reach.fundIds()));
    }

    /**
     * Adds the current members an audience takes in to a plan, each who has no entry under it yet.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param plan    the plan, already checked by {@link FinanceDuesGuards}
     * @param members who to add; naming nobody means every current member
     * @return the entries of the plan
     */
    public List<FinanceDuesEntry> addMembers(
            StationSession session, FinanceDuesPlan plan, @Nullable RestrictionAudience members) {
        access.requireBookkeeperOfFund(session, plan.accountId(), plan.fundId()).account();
        var audience = Objects.requireNonNullElse(members, RestrictionAudience.empty());
        requirePeople(session.stationId(), List.of(), audience);
        var memberIds = restrictions.membersIn(session.stationId(), audience);
        var added = Transactions.call(() -> addEntries(plan, memberIds));
        announceOwed(session.stationId(), plan.id(), plan.name(), added);
        return forReader(session, dues.findEntries(plan.id()));
    }

    /**
     * Brings the dues of one member under a plan that follows an appointment in line with their sign-up: accepted,
     * they owe the dues (again, where they were let go because they left), unless the plan's account is archived;
     * no longer accepted, unpaid dues without an invoice are let go as left. Paid dues stay for a person to refund,
     * and dues a person let go or owed again by hand change only with the member's next sign-up.
     *
     * @param plan     the plan, which follows an appointment
     * @param memberId the member whose sign-up changed, one of the station's current members
     * @param accepted whether they are accepted on the plan's date
     */
    void followSignUp(FinanceDuesPlan plan, int memberId, boolean accepted) {
        var added = Transactions.call(() -> {
            bookings.lockAccount(plan.accountId());
            dues.lockEntriesOf(plan.id());
            var entry = dues.findEntryOf(plan.id(), memberId).orElse(null);
            if (entry == null) {
                boolean archived = accounts.findById(plan.accountId())
                        .map(FinanceAccount::archived)
                        .orElse(true);
                if (!accepted || archived) return List.<Integer>of();
                return addEntries(plan, List.of(memberId));
            }
            if (accepted && entry.unregistered()) {
                dues.setUnregistered(entry.id(), false);
            } else if (!accepted && leavable(entry)) {
                dues.setUnregistered(entry.id(), true);
            }
            return List.<Integer>of();
        });
        announceOwed(plan.stationId(), plan.id(), plan.name(), added);
    }

    /** Whether dues may be let go for a member who left: open, nothing paid, no invoice issued for them. */
    private static boolean leavable(FinanceDuesEntry entry) {
        return entry.status() == DuesStatus.OPEN && entry.paidCents() == 0 && entry.documentId() == null;
    }

    /**
     * The appointment and date a plan follows.
     *
     * @param eventId the appointment
     * @param date    its date
     */
    record EventSource(int eventId, LocalDate date) {}

    /**
     * Sets by hand what a member owes, on open dues and never below what was paid on them. A later change of the
     * plan's amounts leaves it alone. Where the new amount is what was paid, the dues are paid in full and the
     * member is notified.
     *
     * @param session     the caller, who keeps the books of the plan's account
     * @param entry       the entry, already checked by {@link FinanceDuesGuards}
     * @param amountCents what the member owes
     * @return the entry
     */
    public FinanceDuesEntry changeAmount(StationSession session, FinanceDuesEntry entry, long amountCents) {
        access.requireBookkeeperOfFund(session, entry.accountId(), entry.fundId())
                .account();
        long amount = checkedAmount(amountCents);
        var changed = Transactions.call(() -> {
            var current = lockedOpen(session, entry);
            boolean keepsChoice =
                    requireStored(session.stationId(), current.planId()).membersRaise();
            return storeAmount(session, current, amount, keepsChoice ? AmountChange.LEAST : AmountChange.LEAST_ONLY);
        });
        announcePaid(session, changed);
        return changed;
    }

    /** How an amount set on dues relates to what the member chose to pay. */
    private enum AmountChange {
        /** The member's own choice above the least they owe. */
        CHOICE,
        /** The least, set by hand, keeping a higher choice of the member. */
        LEAST,
        /** The least, set by hand where the plan no longer lets members choose, which drops their choice. */
        LEAST_ONLY
    }

    /** Locks the account and the entry of open dues and reads them again, refusing dues no longer open. */
    private FinanceDuesEntry lockedOpen(StationSession session, FinanceDuesEntry entry) {
        bookings.lockAccount(entry.accountId());
        dues.lockEntry(entry.id());
        var current = reread(session, entry);
        if (current.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
        return current;
    }

    /**
     * Sets the amount of locked open dues, never below what was paid on them, and settles their invoice where the new
     * amount is what was paid: by hand as the least the member owes, or as what the member chose to pay above it.
     */
    private FinanceDuesEntry storeAmount(
            StationSession session, FinanceDuesEntry current, long amount, AmountChange change) {
        boolean memberChoseMore = current.amountCents() > current.minimumCents();
        long owed = change == AmountChange.LEAST && memberChoseMore ? Math.max(current.amountCents(), amount) : amount;
        if (owed < current.paidCents()) throw FinanceRefusal.DUES_BELOW_PAID.raise();
        switch (change) {
            case CHOICE -> dues.chooseAmount(current.id(), amount);
            case LEAST -> dues.setAmount(current.id(), amount, true);
            case LEAST_ONLY -> dues.setAmount(current.id(), amount, false);
        }
        var after = reread(session, current);
        if (after.status() == DuesStatus.PAID) {
            var last = dues.findPayments(after.id()).getLast();
            settleInvoice(after, last.bookingId(), last.bookedOn());
        }
        return after;
    }

    /**
     * Lets open dues go, whatever was paid on them so far. An open invoice issued for them is cancelled.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param entry   the entry, already checked by {@link FinanceDuesGuards}
     * @param reason  why, optional
     * @return the entry
     */
    public FinanceDuesEntry waive(StationSession session, FinanceDuesEntry entry, @Nullable String reason) {
        access.requireBookkeeperOfFund(session, entry.accountId(), entry.fundId())
                .account();
        String text = Objects.requireNonNullElse(reason, "").strip();
        if (text.length() > REASON_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        Transactions.run(() -> {
            bookings.lockAccount(entry.accountId());
            dues.lockEntry(entry.id());
            var current = reread(session, entry);
            if (current.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
            dues.setWaived(entry.id(), true, text);
            cancelInvoice(current);
        });
        return reread(session, entry);
    }

    /**
     * Cancels the open invoice issued for dues that were let go, and lets go of it, so dues owed again get a new
     * invoice rather than the cancelled one back.
     */
    private void cancelInvoice(FinanceDuesEntry entry) {
        var invoiceId = dues.invoiceOf(entry.id());
        if (invoiceId.isEmpty()) return;
        invoices.findById(invoiceId.get())
                .filter(invoice -> invoice.status() == InvoiceStatus.OPEN)
                .ifPresent(invoice -> invoices.setStatus(invoice.id(), InvoiceStatus.OPEN, InvoiceStatus.CANCELLED));
        dues.clearDocument(entry.id());
    }

    /**
     * Takes back that dues were let go, so they are owed again.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param entry   the entry, already checked by {@link FinanceDuesGuards}
     * @return the entry
     */
    public FinanceDuesEntry unwaive(StationSession session, FinanceDuesEntry entry) {
        access.requireBookkeeperOfFund(session, entry.accountId(), entry.fundId())
                .account();
        dues.setWaived(entry.id(), false, "");
        return reread(session, entry);
    }

    /**
     * Removes a member's dues from a plan, as long as nothing was paid on them.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param entry   the entry, already checked by {@link FinanceDuesGuards}
     */
    public void removeEntry(StationSession session, FinanceDuesEntry entry) {
        access.requireBookkeeperOfFund(session, entry.accountId(), entry.fundId())
                .account();
        Transactions.run(() -> {
            bookings.lockAccount(entry.accountId());
            dues.lockEntry(entry.id());
            if (dues.entryHasPayments(entry.id())) throw FinanceRefusal.DUES_HAVE_PAYMENTS.raise();
            dues.deleteEntry(entry.id());
        });
    }

    /**
     * The bookings that paid a member's dues.
     *
     * @param entry the entry, already checked by {@link FinanceDuesGuards}
     * @return the payments, the earliest first
     */
    public List<FinanceDuesPayment> payments(FinanceDuesEntry entry) {
        return dues.findPayments(entry.id());
    }

    /**
     * Books a payment on open dues: income on the plan's account and category, naming the member.
     *
     * @param session     the caller, who keeps the books of the plan's account
     * @param entry       the entry, already checked by {@link FinanceDuesGuards}
     * @param paidOn      the day the money came in
     * @param amountCents what came in, everything still owed when left out
     * @param purpose     what the statement shows, the plan's name when left out
     * @return the booking
     */
    public FinanceBooking pay(
            StationSession session,
            FinanceDuesEntry entry,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {
        var account = access.requireBookkeeperOfFund(session, entry.accountId(), entry.fundId());
        return payOn(
                account, entry, paidOn, amountCents, purpose, session.member().id());
    }

    /**
     * Books a payment on open dues of an account whose books the caller keeps, a member of the station or the
     * people of a partner station the account is shared with as manager.
     *
     * @param account     the plan's account, whose books the caller keeps
     * @param entry       the entry, of a plan on that account
     * @param paidOn      the day the money came in
     * @param amountCents what came in, everything still owed when left out
     * @param purpose     what the statement shows, the plan's name when left out
     * @param createdBy   the member who books, or null for a partner station's person
     * @return the booking
     */
    public FinanceBooking payOn(
            ReadableAccount account,
            FinanceDuesEntry entry,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose,
            @Nullable Integer createdBy) {
        if (!account.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        if (account.account().id() != entry.accountId()) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        int stationId = account.account().stationId();
        var plan = requireStored(stationId, entry.planId());
        var booking = Transactions.call(() -> {
            bookings.lockAccount(entry.accountId());
            dues.lockEntry(entry.id());
            var current = reread(stationId, entry);
            if (current.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
            long amount = amountCents == null ? current.leftCents() : amountCents;
            if (amount <= 0) throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
            if (amount > current.leftCents()) throw FinanceRefusal.DUES_OVERPAID.raise();
            String text = purpose == null || purpose.isBlank() ? plan.name() : purpose;
            Integer memberId = current.memberId();
            var draft = new BookingDraft(
                    paidOn,
                    amount,
                    plan.categoryId(),
                    null,
                    memberId,
                    memberId == null ? current.memberName() : null,
                    text,
                    plan.fundId());
            var created = bookings.createForPlan(account, draft, createdBy);
            dues.addPayment(created.id(), current.id());
            if (reread(stationId, current).status() == DuesStatus.PAID) {
                settleInvoice(current, created.id(), created.bookedOn());
            }
            return created;
        });
        announcePaid(stationId, reread(stationId, entry));
        log.info("Booked {} as a payment of dues {}", booking.id(), entry.id());
        return booking;
    }

    /**
     * Undoes a payment of dues by removing its booking.
     *
     * @param session   the caller, who keeps the books of the plan's account
     * @param entry     the entry, already checked by {@link FinanceDuesGuards}
     * @param bookingId the booking that paid it
     */
    public void undoPayment(StationSession session, FinanceDuesEntry entry, int bookingId) {
        undoOn(
                access.requireBookkeeperOfFund(session, entry.accountId(), entry.fundId())
                        .account(),
                entry,
                bookingId);
    }

    /**
     * Undoes a payment of dues on an account whose books the caller keeps.
     *
     * @param account   the plan's account, whose books the caller keeps
     * @param entry     the entry, of a plan on that account
     * @param bookingId the booking that paid it
     */
    public void undoOn(FinanceAccount account, FinanceDuesEntry entry, int bookingId) {
        if (account.id() != entry.accountId()) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        boolean paysEntry =
                dues.entryPaidBy(bookingId).filter(paid -> paid == entry.id()).isPresent();
        if (!paysEntry) throw FinanceRefusal.BOOKING_NOT_HERE.raise();
        Transactions.run(() -> {
            bookings.removePayment(bookingId);
            if (reread(account.stationId(), entry).status() == DuesStatus.OPEN) {
                dues.invoiceOf(entry.id()).ifPresent(invoices::markUnpaid);
            }
        });
        log.info("Undid payment {} of dues {}", bookingId, entry.id());
    }

    /**
     * The dues the caller owes or owed, with where to pay them.
     *
     * @param session the caller
     * @return their dues, the latest year first
     */
    public List<FinanceOwnDues> own(StationSession session) {
        int stationId = session.stationId();
        int me = session.member().id();
        var payees = new Payees(stationId);
        var household = guardians.household(session.user());
        var plans = new HashMap<Integer, FinanceDuesPlan>();
        return household.stream()
                .flatMap(memberId -> dues.findByMember(stationId, memberId).stream()
                        .map(entry -> payees.of(
                                entry,
                                plans.computeIfAbsent(entry.planId(), id -> requireStored(stationId, id)),
                                memberId != me)))
                .sorted(OPEN_FIRST_THEN_NEWEST)
                .toList();
    }

    /**
     * Sets the amount of open dues the caller owes or owes for a member in their care, where the plan lets members
     * choose: never below the least the member owes, nor below what was already paid, and not while an
     * invoice issued for the dues is open, since the invoice keeps its amount. Where the new amount is what was paid,
     * the dues are paid in full.
     *
     * @param session     the caller, who owes the dues or looks after the member who does
     * @param entry       the entry, already checked by {@link FinanceDuesGuards}
     * @param amountCents what the member means to pay
     * @return their dues with where to pay them
     */
    public FinanceOwnDues setOwnAmount(StationSession session, FinanceDuesEntry entry, long amountCents) {
        if (!actsFor(session, entry)) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        int memberId = Objects.requireNonNull(entry.memberId());
        long amount = checkedAmount(amountCents);
        var changed = Transactions.call(() -> {
            var current = lockedOpen(session, entry);
            var plan = requireStored(session.stationId(), current.planId());
            if (!plan.membersRaise()) throw FinanceRefusal.DUES_RAISE_NOT_OFFERED.raise();
            if (current.documentId() != null) throw FinanceRefusal.DUES_INVOICED.raise();
            if (amount < current.minimumCents()) throw FinanceRefusal.DUES_BELOW_PLAN.raise();
            return storeAmount(session, current, amount, AmountChange.CHOICE);
        });
        announcePaid(session, changed);
        return new Payees(session.stationId())
                .of(
                        changed,
                        requireStored(session.stationId(), changed.planId()),
                        memberId != session.member().id());
    }

    /** Whether the caller owes these dues or looks after the member who does. */
    private boolean actsFor(StationSession session, FinanceDuesEntry entry) {
        return entry.memberId() != null && guardians.mayActFor(session.user(), entry.memberId());
    }

    /**
     * The payment code for dues the caller owes: the holder of the plan's account as payee, its IBAN, the amount
     * and the purpose, by default what is left and the plan's name with the member's.
     *
     * @param session     the caller, who owes the dues
     * @param entry       the entry, already checked by {@link FinanceDuesGuards}
     * @param amountCents the amount, what is left when left out
     * @param text        the purpose, the default one when left out
     * @return the PNG image
     */
    public byte[] ownCode(
            StationSession session, FinanceDuesEntry entry, @Nullable Long amountCents, @Nullable String text) {
        if (!actsFor(session, entry)) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        if (entry.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
        var own = new Payees(session.stationId()).of(entry);
        String iban = own.iban();
        if (iban == null) throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
        long amount = amountCents == null ? entry.leftCents() : checkedAmount(amountCents);
        String purpose = text == null || text.isBlank() ? purposeOf(entry) : text;
        return codes.png(new PaymentOrder(own.payee(), new Iban(iban), own.bic(), amount, purpose));
    }

    /**
     * What a member writes on the transfer of their dues: the reference first, which matches the payment whatever
     * else the bank keeps of the text, then the plan's name and their own.
     *
     * @param entry the entry
     * @return the purpose
     */
    public static String purposeOf(FinanceDuesEntry entry) {
        return entry.reference() + " " + entry.planName() + " " + entry.memberName();
    }

    /**
     * Marks the invoice issued for dues paid, while it is open, by the booking that completed them: the payment
     * just booked, or the latest one when a lower amount set by hand completed them.
     */
    private void settleInvoice(FinanceDuesEntry entry, int bookingId, LocalDate paidOn) {
        dues.invoiceOf(entry.id())
                .flatMap(invoices::findById)
                .filter(invoice -> invoice.status() == InvoiceStatus.OPEN)
                .ifPresent(invoice -> invoices.markPaid(invoice, bookingId, paidOn));
    }

    /** Where the dues of a station are paid to, reading its accounts and holders once. */
    private final class Payees {
        private final Map<Integer, FinanceAccount> accountsById = new HashMap<>();
        private final Map<Integer, String> holderNames = new HashMap<>();

        Payees(int stationId) {
            accounts.findByStation(stationId).forEach(account -> accountsById.put(account.id(), account));
            holders.findByStation(stationId).forEach(holder -> holderNames.put(holder.id(), holder.name()));
        }

        FinanceOwnDues of(FinanceDuesEntry entry) {
            return of(entry, entry.amountCents(), false, false);
        }

        FinanceOwnDues of(FinanceDuesEntry entry, FinanceDuesPlan plan, boolean ward) {
            boolean mayRaise = plan.membersRaise() && entry.status() == DuesStatus.OPEN && entry.documentId() == null;
            return of(entry, entry.minimumCents(), mayRaise, ward);
        }

        private FinanceOwnDues of(FinanceDuesEntry entry, long minimum, boolean mayRaise, boolean ward) {
            var account = accountsById.get(entry.accountId());
            if (account == null) {
                return new FinanceOwnDues(entry, "", null, null, purposeOf(entry), minimum, mayRaise, ward);
            }
            String payee = holderNames.getOrDefault(account.holderId(), account.name());
            return new FinanceOwnDues(
                    entry, payee, account.iban(), account.bic(), purposeOf(entry), minimum, mayRaise, ward);
        }
    }

    private List<Integer> addEntries(FinanceDuesPlan plan, List<Integer> memberIds) {
        var known = dues.memberIdsOf(plan.id());
        var fresh = memberIds.stream().filter(id -> !known.contains(id)).toList();
        var members = restrictions.membersOf(fresh);
        var names = payees.officialNames(fresh);
        var added = new ArrayList<Integer>();
        for (int memberId : fresh) {
            String name = Objects.requireNonNullElse(names.get(memberId), "");
            long amount = plan.amountFor(groupsOf(members.get(memberId)));
            dues.createEntry(plan.id(), memberId, name, amount).ifPresent(id -> added.add(memberId));
        }
        return added;
    }

    private void reprice(FinanceDuesPlan plan) {
        var unpaid = dues.findEntries(plan.id()).stream()
                .filter(entry -> entry.status() == DuesStatus.OPEN && entry.paidCents() == 0 && !entry.amountSet())
                .filter(entry -> entry.memberId() != null)
                .toList();
        var members = restrictions.membersOf(unpaid.stream()
                .map(FinanceDuesEntry::memberId)
                .filter(Objects::nonNull)
                .toList());
        for (var entry : unpaid) {
            long amount = plan.amountFor(groupsOf(members.get(entry.memberId())));
            if (amount != entry.minimumCents()) dues.reprice(entry.id(), amount);
        }
    }

    /** Notifies the member once their dues are paid in full. */
    private void announcePaid(StationSession session, FinanceDuesEntry entry) {
        announcePaid(session.stationId(), entry);
    }

    /** Tells the member their dues are paid once what paid them is stored, never for a payment rolled back. */
    private void announcePaid(int stationId, FinanceDuesEntry entry) {
        Integer memberId = entry.memberId();
        if (entry.status() != DuesStatus.PAID || memberId == null) return;
        Transactions.afterCommit(
                () -> eventBus.publish(new DuesPaid(stationId, entry.id(), memberId, entry.planName())));
    }

    /** The entries as a reader sees them: why dues were let go only for the books' keepers and the member. */
    private List<FinanceDuesEntry> forReader(StationSession session, List<FinanceDuesEntry> entries) {
        return forReader(session, access.reachOf(session), entries);
    }

    private List<FinanceDuesEntry> forReader(
            StationSession session, FinanceReach reach, List<FinanceDuesEntry> entries) {
        int me = session.member().id();
        return entries.stream()
                .map(entry -> reach.books(entry.accountId(), entry.fundId()) || Objects.equals(entry.memberId(), me)
                        ? entry
                        : entry.withoutWaiveReason())
                .toList();
    }

    private static boolean sameRates(List<FinanceDuesRate> first, List<FinanceDuesRate> second) {
        return new HashSet<>(first).equals(new HashSet<>(second));
    }

    private static List<Integer> groupsOf(@Nullable RestrictionMember member) {
        return member == null ? List.of() : member.groupIds();
    }

    private void announceOwed(int stationId, int planId, String planName, List<Integer> memberIds) {
        if (memberIds.isEmpty()) return;
        eventBus.publish(new DuesOwed(stationId, planId, planName, List.copyOf(memberIds)));
    }

    private FinanceDuesPlan requireStored(int stationId, int planId) {
        return dues.findPlan(stationId, planId).orElseThrow(FinanceRefusal.DUES_PLAN_NOT_HERE::raise);
    }

    private FinanceDuesEntry reread(StationSession session, FinanceDuesEntry entry) {
        return reread(session.stationId(), entry);
    }

    private FinanceDuesEntry reread(int stationId, FinanceDuesEntry entry) {
        return dues.findEntry(stationId, entry.id()).orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
    }

    private void requirePeople(int stationId, List<FinanceDuesRate> rates, RestrictionAudience members) {
        privateTags.requireChoosable(members.tagIds());
        var groups = rates.stream().map(FinanceDuesRate::groupId).toList();
        var named = new RestrictionAudience(
                members.userTypes(),
                concat(groups, members.groupIds()),
                members.tagIds(),
                members.memberIds(),
                RestrictionMode.OR);
        if (!restrictions.ofStation(stationId, named)) throw FinanceRefusal.DUES_PEOPLE_ELSEWHERE.raise();
    }

    private static List<Integer> concat(List<Integer> first, List<Integer> second) {
        var all = new ArrayList<Integer>(first);
        all.addAll(second);
        return all;
    }

    private CheckedPlan checked(int stationId, DuesPlanDraft draft, boolean newCategory) {
        String name = Objects.requireNonNullElse(draft.name(), "").strip();
        if (name.isEmpty()) throw FinanceRefusal.DUES_NAME_MISSING.raise();
        if (name.length() > NAME_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        FinanceBookingService.requireYearInRange(draft.year());
        LocalDate dueOn = draft.dueOn();
        if (dueOn == null) throw FinanceRefusal.DUES_DUE_DATE_MISSING.raise();
        FinanceBookingService.requireYearInRange(dueOn.getYear());
        long amount = checkedAmount(draft.amountCents());
        Integer categoryId = draft.categoryId();
        if (categoryId == null) throw FinanceRefusal.BOOKING_CATEGORY_MISSING.raise();
        var category = categories
                .findById(categoryId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
        if (category.direction() == CategoryDirection.EXPENSE) throw FinanceRefusal.BOOKING_CATEGORY_DIRECTION.raise();
        if (newCategory && category.archived()) throw FinanceRefusal.BOOKING_CATEGORY_ARCHIVED.raise();
        var rates = checkedRates(Objects.requireNonNullElse(draft.rates(), List.of()));
        return new CheckedPlan(category.id(), name, draft.year(), amount, dueOn, rates);
    }

    private static List<FinanceDuesRate> checkedRates(List<FinanceDuesRate> rates) {
        var seen = new HashSet<Integer>();
        var checked = new ArrayList<FinanceDuesRate>();
        for (var rate : rates) {
            checkedAmount(rate.amountCents());
            if (seen.add(rate.groupId())) checked.add(rate);
        }
        return checked;
    }

    private static long checkedAmount(long amountCents) {
        if (amountCents <= 0) throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
        if (amountCents > AMOUNT_LIMIT_CENTS) throw FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH.raise();
        return amountCents;
    }

    private record CheckedPlan(
            int categoryId, String name, int year, long amountCents, LocalDate dueOn, List<FinanceDuesRate> rates) {}
}

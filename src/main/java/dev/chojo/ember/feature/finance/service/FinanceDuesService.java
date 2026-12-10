/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.DuesOverdue;
import dev.chojo.ember.event.events.DuesOwed;
import dev.chojo.ember.event.events.DuesPaid;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimReleaseKind;
import dev.chojo.ember.feature.finance.entity.DuesEntryAction;
import dev.chojo.ember.feature.finance.entity.DuesKind;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDays;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDues;
import dev.chojo.ember.feature.finance.entity.FinanceOwnInvoice;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAccount;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.PrivateTags;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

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
 * <p>A member who leaves the payers of a standing fee's period before its due date with nothing paid is freed of the
 * year, so their dues are let go and an open invoice for them is cancelled, as waiving by hand does. Dues following
 * an appointment keep an invoice instead, since a sign-up withdrawn is not a release from a fee already billed.
 *
 * <p>Dues may carry an invoice issued for them. Paying the dues in full, or setting their amount to what was paid,
 * settles that invoice with the booking that completed them, and undoing a payment opens it again.
 *
 * <p>Creating a plan makes an entry for every current member its payers take in, or for every current member
 * when no payers are given. A member matching rates of groups or tags owes the lowest of them, as
 * {@link FinanceDuesRate#lowestFor} decides. Members are
 * notified of what they owe and of dues paid in full. Every write that locks entries takes the lock on the bookings
 * of the plan's account first, as paying dues does, so writers never wait on each other in a circle.
 */
@Singleton
public class FinanceDuesService {
    /** The longest purpose a booking takes, which the default purpose of dues is cut to. */
    private static final int PURPOSE_LIMIT = 140;

    private static final Logger log = LoggerFactory.getLogger(FinanceDuesService.class);
    /** The longest name of dues. */
    static final int NAME_LIMIT = 100;

    private static final int REASON_LIMIT = 500;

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
    private final FinancePartnerRepository partnerAccounts;
    private final FinanceDuesFeeRepository standingFees;
    private final @Nullable FinanceCollectedService collected;

    private static final Comparator<FinanceOwnDues> OPEN_FIRST_THEN_NEWEST = Comparator.<FinanceOwnDues>comparingInt(
                    own -> own.entry().status() == DuesStatus.OPEN ? 0 : 1)
            .thenComparing(own -> own.entry().year(), Comparator.reverseOrder())
            .thenComparing(own -> own.entry().dueOn(), Comparator.reverseOrder())
            .thenComparing(own -> own.entry().id(), Comparator.reverseOrder());
    private final DomainEventBus eventBus;
    private final FinanceChangeLog changes;
    private final FinanceClaimService claims;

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
            DomainEventBus eventBus,
            FinancePartnerRepository partnerAccounts,
            FinanceDuesFeeRepository standingFees,
            @Nullable FinanceCollectedService collected,
            FinanceChangeLog changes,
            FinanceClaimService claims) {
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
        this.partnerAccounts = partnerAccounts;
        this.standingFees = standingFees;
        this.collected = collected;
        this.changes = changes;
        this.claims = claims;
    }

    /**
     * Builds the service for a caller that collects no dues on partners' accounts, as most tests do.
     *
     * @param dues         the dues
     * @param invoices     the invoices
     * @param access       who reaches which account
     * @param accounts     the accounts
     * @param holders      the holders
     * @param categories   the categories
     * @param bookings     the bookings
     * @param payees       the names of payees
     * @param restrictions the people named
     * @param privateTags  the private tags
     * @param codes        the payment codes
     * @param guardians    who acts for whom
     * @param eventBus     the domain events
     */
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
        this(
                dues,
                invoices,
                access,
                accounts,
                holders,
                categories,
                bookings,
                payees,
                restrictions,
                privateTags,
                codes,
                guardians,
                eventBus,
                new FinancePartnerRepository(),
                new FinanceDuesFeeRepository(),
                null,
                new FinanceChangeLog(new FinanceChangeRepository(), categories, new FinanceFundRepository()),
                new FinanceClaimService(
                        new FinanceClaimRepository(),
                        bookings,
                        new FinanceChangeLog(new FinanceChangeRepository(), categories, new FinanceFundRepository()),
                        new StationRepository(),
                        invoices));
    }

    /**
     * The plans paid into the accounts the caller reads.
     *
     * @param session the caller
     * @return the plans, the latest year first
     */
    public List<FinanceDuesPlan> plans(StationSession session) {
        var reach = reachOf(session);
        return dues.findPlans(
                session.stationId(),
                reach.own().accountIds(),
                reach.own().fundIds(),
                reach.partner().keySet(),
                reach.manager());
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
        var reach = reachOf(session);
        return dues.findFollowing(eventId, date).stream()
                .filter(plan -> plan.stationId() == session.stationId())
                .filter(reach::reads)
                .toList();
    }

    /**
     * The fees a sign-up for one date of an appointment of the caller's station owes, paid into accounts the caller
     * reads: those of the date and, for a part of an event group, the group's own.
     *
     * @param session the caller
     * @param eventId the appointment
     * @param date    its date
     * @return the plans
     */
    public List<FinanceDuesPlan> plansFollowingWithGroup(StationSession session, int eventId, LocalDate date) {
        var reach = reachOf(session);
        return dues.findFollowingWithGroup(eventId, date).stream()
                .filter(plan -> plan.stationId() == session.stationId())
                .filter(reach::reads)
                .toList();
    }

    /**
     * The fees following the sign-ups of an event group of the caller's station, paid into accounts the caller reads.
     *
     * @param session the caller
     * @param groupId the event group
     * @return the plans
     */
    public List<FinanceDuesPlan> plansFollowingGroup(StationSession session, int groupId) {
        var reach = reachOf(session);
        return dues.findFollowingGroup(groupId).stream()
                .filter(plan -> plan.stationId() == session.stationId())
                .filter(reach::reads)
                .toList();
    }

    /**
     * Whether the caller reads a plan of their station: one paid into an account or fund they read, or collected on a
     * partner's account this station names them for.
     *
     * @param session the caller
     * @param plan    the plan, of the caller's station
     * @return true when it is theirs to read
     */
    public boolean reads(StationSession session, FinanceDuesPlan plan) {
        return reachOf(session).reads(plan);
    }

    /**
     * Whether the caller reads dues of their station: owed by them or a member in their care, or under a plan they
     * read.
     *
     * @param session the caller
     * @param entry   the entry, of the caller's station
     * @return true when they are theirs to read
     */
    public boolean reads(StationSession session, FinanceDuesEntry entry) {
        return actsFor(session, entry) || reachOf(session).reads(entry);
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
        return create(session, DuesTarget.own(accountId), draft, payers);
    }

    /**
     * Sets up a plan paid into an own account or collected on a partner's, and makes an entry for every current
     * member its payers take in.
     *
     * @param session the caller, who keeps the books of the account
     * @param target  where the dues are paid
     * @param draft   the plan entered
     * @param payers  who owes the dues; naming nobody means every current member
     * @return the plan
     */
    public FinanceDuesPlan create(
            StationSession session, DuesTarget target, DuesPlanDraft draft, @Nullable RestrictionAudience payers) {
        var audience = Objects.requireNonNullElse(payers, RestrictionAudience.empty());
        requirePeople(session.stationId(), List.of(), audience);
        return createFor(session, target, draft, restrictions.membersIn(session.stationId(), audience), null);
    }

    /**
     * Where a plan's dues are paid: an own account, or an account of a partner station as this station knows it,
     * where they are collected and booked by the partner.
     *
     * @param accountId        the own account, or null
     * @param partnerAccountId the partner's account, or null
     */
    public record DuesTarget(
            @Nullable Integer accountId, @Nullable Integer partnerAccountId) {

        /**
         * An own account.
         *
         * @param accountId the account
         * @return the target
         */
        public static DuesTarget own(int accountId) {
            return new DuesTarget(accountId, null);
        }

        /**
         * The target a request names: a partner's account where it names one, else the own account it names.
         *
         * @param accountId        the own account named, or null
         * @param partnerAccountId the partner's account named, or null
         * @return the target
         */
        public static DuesTarget of(@Nullable Integer accountId, @Nullable Integer partnerAccountId) {
            if (partnerAccountId != null) return new DuesTarget(null, partnerAccountId);
            if (accountId == null) throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
            return own(accountId);
        }
    }

    /**
     * Sets up a plan with an entry for each of some members, optionally tied to the date of an appointment whose
     * accepted sign-ups it then follows.
     *
     * @param session   the caller, who keeps the books of the account
     * @param target    where the dues are paid
     * @param draft     the plan entered
     * @param memberIds the members who owe the dues
     * @param source    the appointment and date the plan follows, or null
     * @return the plan
     */
    FinanceDuesPlan createFor(
            StationSession session,
            DuesTarget target,
            DuesPlanDraft draft,
            List<Integer> memberIds,
            @Nullable EventSource source) {
        Integer own = target.accountId();
        if (own != null) return createFor(session, own.intValue(), draft, memberIds, source);
        int partnerAccountId = Objects.requireNonNull(target.partnerAccountId());
        requireKeeps(session, null, null, partnerAccountId);
        var checked = checked(session.stationId(), draft, true, false);
        collected().requireCategory(partnerAccountId, checked.categoryId());
        requirePeople(session.stationId(), checked.rates(), RestrictionAudience.empty());
        var stored = Transactions.call(() -> store(
                session.stationId(),
                PlanTarget.partner(partnerAccountId),
                checked,
                new PlanOrigin(
                        draft.membersRaise(), source, null, session.member().id()),
                memberIds));
        var plan = stored.plan();
        collectedChanged(plan);
        announceOwed(plan, stored.added());
        log.info(
                "Set up dues plan {} collected on partner account {} for {} member(s)",
                plan.id(),
                partnerAccountId,
                stored.added().size());
        return plan;
    }

    private FinanceDuesPlan createFor(
            StationSession session,
            int accountId,
            DuesPlanDraft draft,
            List<Integer> memberIds,
            @Nullable EventSource source) {
        int fundId = requireOwnTarget(session, accountId, draft.fundId());
        var checked = checked(session.stationId(), draft, true, true);
        requirePeople(session.stationId(), checked.rates(), RestrictionAudience.empty());
        var stored = Transactions.call(() -> store(
                session.stationId(),
                PlanTarget.own(accountId, fundId),
                checked,
                new PlanOrigin(
                        draft.membersRaise(), source, null, session.member().id()),
                memberIds));
        announceOwed(stored.plan(), stored.added());
        log.info(
                "Set up dues plan {} on finance account {} for {} member(s)",
                stored.plan().id(),
                accountId,
                stored.added().size());
        return stored.plan();
    }

    /**
     * Opens one year's period of a standing fee: a plan on the fee's target with its name and the year, its amount,
     * rates and members raising, due on its due day of that year, with an entry for each payer. The plan is the fee's
     * period in the same transaction, which holds the fee and reads it again, so a period already open for the year is
     * left as it is, none opens twice, and the plan follows the fee as it is then. A fee archived or removed meanwhile,
     * or whose partner category changed, opens nothing this time. Nothing opens on an own account or fund that is
     * archived, nor for a fee whose partner account is gone; on a partner's account the partner checks its category
     * first, and refuses while it does not answer, so the period is left for a later run.
     *
     * @param fee       the fee, active
     * @param year      the year whose period opens
     * @param memberIds the payers
     * @return the period, empty where it was open already or the target takes no dues
     */
    Optional<FinanceDuesPlan> openPeriod(FinanceDuesFee fee, int year, List<Integer> memberIds) {
        return openPeriod(fee, year, memberIds, true);
    }

    /**
     * Opens one year's period of a standing fee as {@link #openPeriod(FinanceDuesFee, int, List)} does, telling the
     * payers what they owe only where asked to.
     *
     * @param fee       the fee, active
     * @param year      the year whose period opens
     * @param memberIds the payers
     * @param announce  whether the payers are told what they owe
     * @return the period, empty where it was open already or the target takes no dues
     */
    Optional<FinanceDuesPlan> openPeriod(FinanceDuesFee fee, int year, List<Integer> memberIds, boolean announce) {
        if (periodTarget(fee).isEmpty()) return Optional.empty();
        Integer partnerAccountId = fee.partnerAccountId();
        Integer partnerCategoryId = fee.partnerCategoryId();
        if (partnerAccountId != null && partnerCategoryId != null) {
            collected().requireCategory(partnerAccountId, partnerCategoryId);
        }
        var stored = Transactions.call(() -> {
            dues.lockFee(fee.id());
            var current = standingFees
                    .findFee(fee.stationId(), fee.id())
                    .filter(FinanceDuesFee::active)
                    .filter(found -> Objects.equals(found.partnerCategoryId(), partnerCategoryId))
                    .orElse(null);
            if (current == null || dues.hasPeriod(fee.id(), year)) return null;
            var target = periodTarget(current).orElse(null);
            if (target == null) return null;
            return store(
                    current.stationId(),
                    target,
                    periodOf(current, year),
                    new PlanOrigin(current.membersRaise(), null, current.id(), null),
                    memberIds);
        });
        if (stored == null) return Optional.empty();
        collectedChanged(stored.plan());
        if (announce) announceOwed(stored.plan(), stored.added());
        log.info(
                "Opened period {} of standing fee {} as dues plan {} for {} member(s)",
                year,
                fee.id(),
                stored.plan().id(),
                stored.added().size());
        return Optional.of(stored.plan());
    }

    /** A year's period of a fee as a plan: its name with the year, amount, rates and due day of that year. */
    private static CheckedPlan periodOf(FinanceDuesFee fee, int year) {
        Integer categoryId = fee.collectedByPartner() ? fee.partnerCategoryId() : fee.categoryId();
        return new CheckedPlan(
                Objects.requireNonNull(categoryId),
                fee.name() + " " + year,
                year,
                fee.amountCents(),
                LocalDate.of(year, fee.dueMonth(), fee.dueDay()),
                fee.rates());
    }

    /** Where a fee's period goes, empty for a target that takes no dues now: archived, or a partner's that is gone. */
    private Optional<PlanTarget> periodTarget(FinanceDuesFee fee) {
        Integer accountId = fee.accountId();
        if (accountId == null) {
            Integer partnerAccountId = fee.partnerAccountId();
            if (partnerAccountId != null) return Optional.of(PlanTarget.partner(partnerAccountId));
            log.info("Standing fee {} opens no period: its partner account is gone", fee.id());
            return Optional.empty();
        }
        int fundId = Objects.requireNonNull(fee.fundId());
        boolean archived =
                accounts.findById(accountId).map(FinanceAccount::archived).orElse(true) || access.fundArchived(fundId);
        if (!archived) return Optional.of(PlanTarget.own(accountId, fundId));
        log.info("Standing fee {} opens no period: its account or fund is archived", fee.id());
        return Optional.empty();
    }

    /**
     * Where a plan's dues go: an own account and fund, or a partner's account.
     *
     * @param accountId        the own account, or null
     * @param fundId           the fund of the own account, or null
     * @param partnerAccountId the partner's account as this station knows it, or null
     */
    private record PlanTarget(
            @Nullable Integer accountId,
            @Nullable Integer fundId,
            @Nullable Integer partnerAccountId) {
        static PlanTarget own(int accountId, int fundId) {
            return new PlanTarget(accountId, fundId, null);
        }

        static PlanTarget partner(int partnerAccountId) {
            return new PlanTarget(null, null, partnerAccountId);
        }
    }

    /**
     * How a plan came about, beside what it asks.
     *
     * @param membersRaise whether members may raise their own dues
     * @param source       the appointment date it follows, or null
     * @param feeId        the standing fee it is the period of, or null
     * @param createdBy    the member who set it up, or null for a period the fee opened
     */
    private record PlanOrigin(
            boolean membersRaise,
            @Nullable EventSource source,
            @Nullable Integer feeId,
            @Nullable Integer createdBy) {}

    /**
     * A plan just stored with the members it took in.
     *
     * @param plan  the plan
     * @param added the members who owe dues under it
     */
    private record StoredPlan(FinanceDuesPlan plan, List<Integer> added) {}

    /** Records a checked plan on its target with its rates and origin, and an entry for each of the members. */
    private StoredPlan store(
            int stationId, PlanTarget target, CheckedPlan checked, PlanOrigin origin, List<Integer> memberIds) {
        Integer partnerAccountId = target.partnerAccountId();
        int id = dues.createPlan(
                stationId,
                target.accountId(),
                partnerAccountId == null ? checked.categoryId() : null,
                checked.name(),
                checked.year(),
                checked.amountCents(),
                checked.dueOn(),
                origin.createdBy());
        if (partnerAccountId != null) {
            dues.setPartnerTarget(id, partnerAccountId, checked.categoryId());
        } else {
            dues.setFund(id, target.fundId());
        }
        dues.setRates(id, checked.rates());
        dues.setMembersRaise(id, origin.membersRaise());
        var source = origin.source();
        if (source != null) {
            Integer groupId = source.groupId();
            Integer eventId = source.eventId();
            LocalDate date = source.date();
            if (groupId != null) dues.setGroupSource(id, groupId);
            else if (eventId != null && date != null) dues.setSource(id, eventId, date);
            dues.setRequestedFrom(id, source.requestedFrom());
            if (source.requestedFrom() != null && asked(source.requestedFrom())) dues.claimRequestedNotice(id);
        }
        Integer feeId = origin.feeId();
        if (feeId != null && !dues.setFee(id, feeId)) throw FinanceRefusal.DUES_FEE_NOT_HERE.raise();
        var added = addEntries(requireStored(stationId, id), memberIds);
        return new StoredPlan(requireStored(stationId, id), added);
    }

    /**
     * Refuses an own account dues cannot be newly paid into: one whose books, or those of the fund named, the caller
     * does not keep, or one that is archived.
     *
     * @param session   the caller
     * @param accountId the account
     * @param fundId    the fund named, or null for the account's first
     * @return the fund the dues are paid into
     */
    int requireOwnTarget(StationSession session, int accountId, @Nullable Integer fundId) {
        var account = access.requireBookkeeperOfFund(session, accountId, fundId).account();
        if (account.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        return access.fundOf(accountId, fundId);
    }

    /**
     * Changes a plan and, for a fee of an appointment, the day from which it is asked; see
     * {@link #update(StationSession, FinanceDuesPlan, DuesPlanDraft)}. A plan of no appointment ignores the day. A fee
     * whose payers were notified that it is asked keeps being asked, so a day still to come is refused for it; a fee
     * not asked yet whose day is cleared or comes forward to a day that has come is asked now, and its payers are
     * notified at once.
     *
     * @param session       the caller, who keeps the books of the plan's account
     * @param plan          the plan, already checked by {@link FinanceDuesGuards}
     * @param draft         the plan entered
     * @param requestedFrom the day from which the fee is asked, not after its due date; null for asked at once
     * @return the plan
     */
    public FinanceDuesPlan update(
            StationSession session, FinanceDuesPlan plan, DuesPlanDraft draft, @Nullable LocalDate requestedFrom) {
        if (!plan.followsSignUps()) return update(session, plan, draft);
        EventDuesService.requireRequestedBeforeDue(requestedFrom, draft.dueOn());
        boolean notified = asked(plan);
        boolean later = requestedFrom != null && !asked(requestedFrom);
        if (notified && later) throw FinanceRefusal.DUES_ALREADY_ASKED.raise();
        update(session, plan, draft);
        if (notified) {
            dues.setRequestedFrom(plan.id(), requestedFrom);
            return requireStored(session.stationId(), plan.id());
        }
        var from = requestedFrom == null ? LocalDate.now(ZoneOffset.UTC) : requestedFrom;
        dues.setRequestedFrom(plan.id(), from);
        var stored = requireStored(session.stationId(), plan.id());
        if (asked(from)) announceRequested(stored);
        return requireStored(session.stationId(), plan.id());
    }

    /**
     * Changes a plan; a period of a standing fee keeps its year. Where its amount or its rates change, dues without
     * payments that were neither let go nor set by hand take the new amount of their member; any other change leaves
     * every amount as it is.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param plan    the plan, already checked by {@link FinanceDuesGuards}
     * @param draft   the plan entered
     * @return the plan
     */
    public FinanceDuesPlan update(StationSession session, FinanceDuesPlan plan, DuesPlanDraft draft) {
        requireKeeps(session, plan);
        boolean partner = plan.collectedByPartner();
        Integer storedCategory = partner ? plan.partnerCategoryId() : plan.categoryId();
        boolean newCategory = !Objects.equals(draft.categoryId(), storedCategory);
        var checked = checked(session.stationId(), draft, newCategory, !partner);
        if (plan.feeId() != null && checked.year() != plan.year()) throw FinanceRefusal.DUES_PERIOD_YEAR_FIXED.raise();
        Integer partnerAccountId = plan.partnerAccountId();
        if (partner && newCategory) {
            if (partnerAccountId == null) throw FinanceRefusal.DUES_TARGET_GONE.raise();
            collected().requireCategory(partnerAccountId, checked.categoryId());
        }
        requirePeople(session.stationId(), checked.rates(), RestrictionAudience.empty());
        boolean repriced = checked.amountCents() != plan.amountCents() || !sameRates(checked.rates(), plan.rates());
        Transactions.run(() -> {
            lockTarget(plan.accountId());
            if (repriced) dues.lockEntriesOf(plan.id());
            dues.updatePlan(
                    plan.id(),
                    partner ? null : checked.categoryId(),
                    checked.name(),
                    checked.year(),
                    checked.amountCents(),
                    checked.dueOn());
            if (partner && partnerAccountId != null) {
                dues.setPartnerTarget(plan.id(), partnerAccountId, checked.categoryId());
            }
            dues.setRates(plan.id(), checked.rates());
            dues.setMembersRaise(plan.id(), draft.membersRaise());
            if (repriced) reprice(requireStored(session.stationId(), plan.id()));
        });
        var changed = requireStored(session.stationId(), plan.id());
        collectedChanged(changed);
        return changed;
    }

    /**
     * Removes a plan with its entries, as long as nothing was paid under it. A period of a standing fee stays, or the
     * fee would open it again.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param plan    the plan, already checked by {@link FinanceDuesGuards}
     */
    public void delete(StationSession session, FinanceDuesPlan plan) {
        requireKeeps(session, plan);
        if (plan.feeId() != null) throw FinanceRefusal.DUES_PERIOD_STAYS.raise();
        if (plan.partnerAccountId() != null) {
            if (dues.planHasPayments(plan.id())) throw FinanceRefusal.DUES_HAVE_PAYMENTS.raise();
            collected().withdraw(plan);
        }
        try {
            Transactions.run(() -> {
                lockTarget(plan.accountId());
                dues.lockEntriesOf(plan.id());
                if (dues.planHasPayments(plan.id())) throw FinanceRefusal.DUES_HAVE_PAYMENTS.raise();
                if (dues.planInvoiced(plan.id())) throw FinanceRefusal.DUES_INVOICE_EXISTS.raise();
                dues.deletePlan(plan.id());
            });
        } catch (RuntimeException e) {
            collectedChanged(plan);
            throw e;
        }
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
        var reach = reachOf(session);
        boolean period = plan.feeId() != null;
        var invoiced = dues.invoicedEntries(plan.id());
        return forReader(session, reach, dues.findEntries(plan.id())).stream()
                .map(entry -> entry.withActions(
                        actionsOf(reach.books(entry), entry, period || invoiced.contains(entry.id()))))
                .toList();
    }

    /**
     * What a reader may do with dues, each action allowed exactly where its request passes the checks of this
     * service: paying, changing and letting open dues go, owing dues let go again, an invoice for open dues not billed
     * yet on an own account, and removing dues nothing was paid or billed on outside a standing fee's period, all for
     * whoever keeps their books.
     *
     * @param books  whether the reader keeps the books of the dues
     * @param entry  the dues
     * @param stays  whether they stay whatever was paid: they belong to a period of a standing fee, whose payers decide
     *               who owes, or an invoice was ever issued for them
     * @return the actions
     */
    static List<DuesEntryAction> actionsOf(boolean books, FinanceDuesEntry entry, boolean stays) {
        if (!books) return List.of();
        var allowed = EnumSet.noneOf(DuesEntryAction.class);
        boolean open = entry.status() == DuesStatus.OPEN;
        if (open) {
            allowed.add(DuesEntryAction.PAY);
            allowed.add(DuesEntryAction.RELEASE);
            if (entry.documentId() == null) allowed.add(DuesEntryAction.CHANGE_AMOUNT);
            if (entry.documentId() == null && entry.accountId() != null) allowed.add(DuesEntryAction.ISSUE_INVOICE);
        }
        if (entry.status() == DuesStatus.WAIVED) allowed.add(DuesEntryAction.REOPEN);
        if (!stays && entry.paidCents() == 0 && entry.documentId() == null) allowed.add(DuesEntryAction.REMOVE);
        return List.copyOf(allowed);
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
                .filter(plan -> Objects.equals(plan.accountId(), account.id()))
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
     * The entries of a plan paid into an account, for the people of a partner station keeping its books, each with
     * what they may do from there: pay open dues, which they do through the dues' claim. The rest of the dues stays
     * with the station that owns them.
     *
     * @param plan the plan
     * @return the entries, by the members' names
     */
    public List<FinanceDuesEntry> entriesKept(FinanceDuesPlan plan) {
        return dues.findEntries(plan.id()).stream()
                .map(entry ->
                        entry.withActions(entry.status() == DuesStatus.OPEN ? List.of(DuesEntryAction.PAY) : List.of()))
                .toList();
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
                .filter(entry -> Objects.equals(entry.accountId(), account.id()))
                .orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
    }

    /**
     * The open dues of every plan the caller reads: who has not paid in full yet, each with what the caller may do.
     * Across plans removing is never offered, since whether a standing fee decides who pays is a matter of each plan.
     *
     * @param session the caller
     * @return the open entries, the latest year first
     */
    public List<FinanceDuesEntry> missing(StationSession session) {
        var reach = reachOf(session);
        return forReader(
                        session,
                        reach,
                        dues.findOpenOn(
                                session.stationId(),
                                reach.own().accountIds(),
                                reach.own().fundIds(),
                                reach.partner().keySet(),
                                reach.manager()))
                .stream()
                .map(entry -> entry.withActions(actionsOf(reach.books(entry), entry, true)))
                .toList();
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
        requireKeeps(session, plan);
        if (plan.feeId() != null) throw FinanceRefusal.DUES_PERIOD_PAYERS_FROM_FEE.raise();
        var audience = Objects.requireNonNullElse(members, RestrictionAudience.empty());
        requirePeople(session.stationId(), List.of(), audience);
        var memberIds = restrictions.membersIn(session.stationId(), audience);
        var added = Transactions.call(() -> addEntries(plan, memberIds));
        collectedChanged(plan);
        announceOwed(plan, added);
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
            lockTarget(plan.accountId());
            dues.lockEntriesOf(plan.id());
            var entry = dues.findEntryOf(plan.id(), memberId).orElse(null);
            if (entry == null) {
                Integer ownAccount = plan.accountId();
                boolean archived = ownAccount == null
                        ? plan.partnerAccountId() == null
                        : accounts.findById(ownAccount)
                                .map(FinanceAccount::archived)
                                .orElse(true);
                if (!accepted || archived) return List.<Integer>of();
                return addEntries(plan, List.of(memberId));
            }
            if (accepted && entry.unregistered()) {
                claims.reopen(ChangeActor.system("signed up again"), claims.ofDuesEntry(entry.id()));
            } else if (!accepted && leavable(entry)) {
                claims.release(
                        ChangeActor.system("signed off"),
                        claims.ofDuesEntry(entry.id()),
                        ClaimReleaseKind.UNREGISTERED,
                        "");
            }
            return List.<Integer>of();
        });
        collectedChanged(plan);
        announceOwed(plan, added);
    }

    /**
     * Keeps a member's dues under a plan following an appointment owed after whoever handles its sign-ups took the
     * member off the date: dues let go because the member was signed off are owed again, as a person's own decision,
     * which holds until the member's sign-up changes once more. Dues not let go are left as they are.
     *
     * @param plan     the plan, which follows the appointment
     * @param memberId the member taken off the date
     * @param actor    whoever took them off
     */
    void keepAfterSignOff(FinanceDuesPlan plan, int memberId, ChangeActor actor) {
        Transactions.run(() -> {
            lockTarget(plan.accountId());
            dues.lockEntriesOf(plan.id());
            dues.findEntryOf(plan.id(), memberId)
                    .filter(FinanceDuesEntry::unregistered)
                    .ifPresent(entry -> claims.reopen(actor, claims.ofDuesEntry(entry.id())));
        });
        collectedChanged(plan);
    }

    /** Whether dues may be let go for a member who left: open, nothing paid, no invoice issued for them. */
    private static boolean leavable(FinanceDuesEntry entry) {
        return entry.status() == DuesStatus.OPEN && entry.paidCents() == 0 && entry.documentId() == null;
    }

    /**
     * The sign-ups a fee follows: those of one date of an appointment, or those of an event group whichever of its
     * appointments each member chose.
     *
     * @param eventId       the appointment, null for an event group's fee
     * @param date          its date, null for an event group's fee
     * @param groupId       the event group, null for an appointment's fee
     * @param requestedFrom the day from which the fee is asked of its payers, null for asked from the start
     */
    record EventSource(
            @Nullable Integer eventId,
            @Nullable LocalDate date,
            @Nullable Integer groupId,
            @Nullable LocalDate requestedFrom) {

        /** The sign-ups of one date of an appointment. */
        static EventSource ofDate(int eventId, LocalDate date, @Nullable LocalDate requestedFrom) {
            return new EventSource(eventId, date, null, requestedFrom);
        }

        /** The sign-ups of an event group. */
        static EventSource ofGroup(int groupId, @Nullable LocalDate requestedFrom) {
            return new EventSource(null, null, groupId, requestedFrom);
        }
    }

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
        requireKeeps(session, entry);
        long amount = FinanceAmounts.requirePositive(amountCents);
        var changed = Transactions.call(() -> {
            var current = lockedOpen(session, entry);
            boolean keepsChoice =
                    requireStored(session.stationId(), current.planId()).membersRaise();
            return storeAmount(session, current, amount, keepsChoice ? AmountChange.LEAST : AmountChange.LEAST_ONLY);
        });
        collectedChanged(session.stationId(), changed.planId());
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
        lockTarget(entry.accountId());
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
        claims.changeAmount(ChangeActor.of(session), claims.ofDuesEntry(current.id()), owed);
        if (change != AmountChange.CHOICE) dues.setMinimum(current.id(), amount);
        return reread(session, current);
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
        requireKeeps(session, entry);
        String text = Texts.strip(reason);
        if (text.length() > REASON_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        Transactions.run(() -> {
            lockTarget(entry.accountId());
            dues.lockEntry(entry.id());
            var current = reread(session, entry);
            if (current.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
            claims.release(ChangeActor.of(session), claims.ofDuesEntry(current.id()), ClaimReleaseKind.WAIVED, text);
        });
        collectedChanged(session.stationId(), entry.planId());
        return reread(session, entry);
    }

    private ChangeEntry duesEntry(int stationId, FinanceDuesEntry entry, ChangeAction action) {
        return ChangeEntry.of(
                        stationId,
                        ChangeSubject.CLAIM,
                        claims.ofDuesEntry(entry.id()).id(),
                        action,
                        entry.reference() + " " + entry.planName())
                .on(entry.accountId(), entry.fundId())
                .about(entry.memberId());
    }

    /**
     * Takes back that dues were let go, so they are owed again.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param entry   the entry, already checked by {@link FinanceDuesGuards}
     * @return the entry
     */
    public FinanceDuesEntry unwaive(StationSession session, FinanceDuesEntry entry) {
        requireKeeps(session, entry);
        Transactions.run(() -> {
            lockTarget(entry.accountId());
            dues.lockEntry(entry.id());
            claims.reopen(ChangeActor.of(session), claims.ofDuesEntry(entry.id()));
        });
        collectedChanged(session.stationId(), entry.planId());
        return reread(session, entry);
    }

    /**
     * Removes a member's dues from a plan, as long as nothing was paid on them.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param entry   the entry, already checked by {@link FinanceDuesGuards}
     */
    public void removeEntry(StationSession session, FinanceDuesEntry entry) {
        requireKeeps(session, entry);
        if (requireStored(session.stationId(), entry.planId()).feeId() != null) {
            throw FinanceRefusal.DUES_PERIOD_PAYERS_FROM_FEE.raise();
        }
        Transactions.run(() -> {
            lockTarget(entry.accountId());
            dues.lockEntry(entry.id());
            if (dues.entryHasPayments(entry.id())) throw FinanceRefusal.DUES_HAVE_PAYMENTS.raise();
            if (dues.entryInvoiced(entry.id())) throw FinanceRefusal.DUES_INVOICE_EXISTS.raise();
            var removed = duesEntry(session.stationId(), entry, ChangeAction.DELETED)
                    .fields(Map.of("amountCents", entry.amountCents(), "reference", entry.reference()), null);
            dues.deleteEntry(entry.id());
            changes.record(ChangeActor.of(session), removed);
        });
        collectedChanged(session.stationId(), entry.planId());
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
     * The bookings that paid a member's dues, each with whether the caller may take it back: a keeper of the dues'
     * books, for a booking in a year that is not closed and that no donation receipt confirms.
     *
     * @param session the caller
     * @param entry   the entry, already checked by {@link FinanceDuesGuards}
     * @return the payments, the earliest first
     */
    public List<FinanceDuesPayment> payments(StationSession session, FinanceDuesEntry entry) {
        return undoable(entry, reachOf(session).books(entry));
    }

    /**
     * The bookings that paid a member's dues, each with whether those keeping the books of the dues' account may take
     * it back, as a partner station keeping them does.
     *
     * @param entry the entry, of a plan on an account the caller keeps the books of
     * @return the payments, the earliest first
     */
    public List<FinanceDuesPayment> paymentsKept(FinanceDuesEntry entry) {
        return undoable(entry, true);
    }

    /**
     * The payments of dues, each taken back where the reader keeps the books, the booking's year is open and no
     * donation receipt confirms it. Dues on a partner's account have no account at this station, so they ignore that
     * account's year lock.
     */
    private List<FinanceDuesPayment> undoable(FinanceDuesEntry entry, boolean books) {
        Integer accountId = entry.accountId();
        int lastClosed = books && accountId != null
                ? bookings.lastClosedYear(accountId).orElse(Integer.MIN_VALUE)
                : Integer.MIN_VALUE;
        return dues.findPayments(entry.id()).stream()
                .map(payment -> payment.undoable(books && (accountId == null || payment.year() > lastClosed)))
                .toList();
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
        Integer accountId = entry.accountId();
        if (accountId == null) {
            requireKeeps(session, entry);
            return collected().pay(session, entry, paidOn, amountCents, purpose);
        }
        var account = access.requireBookkeeperOfFund(session, accountId, entry.fundId());
        return payOn(account, entry, paidOn, amountCents, purpose, ChangeActor.of(session));
    }

    /**
     * Books a payment on open dues of an account whose books the caller keeps, a member of the station or the
     * people of a partner station the account is shared with as manager.
     *
     * @param account     the plan's account, whose books the caller keeps
     * @param entry       the entry, of a plan on that account
     * @param paidOn      the day the money came in
     * @param amountCents what came in, everything still owed when left out
     * @param purpose     what the statement shows, the dues' reference and plan when left out
     * @param actor       who books
     * @return the booking
     */
    public FinanceBooking payOn(
            ReadableAccount account,
            FinanceDuesEntry entry,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose,
            ChangeActor actor) {
        if (!account.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        if (!Objects.equals(account.account().id(), entry.accountId())) {
            throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        }
        int stationId = account.account().stationId();
        var booking = Transactions.call(() -> {
            lockTarget(entry.accountId());
            dues.lockEntry(entry.id());
            var current = reread(stationId, entry);
            if (current.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
            var created = claims.payOn(
                    actor, account, claims.ofDuesEntry(current.id()).id(), amountCents, paidOn, purpose);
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
        Integer accountId = entry.accountId();
        if (accountId == null) {
            requireKeeps(session, entry);
            collected().undo(session, entry, bookingId);
            return;
        }
        undoOn(
                access.requireBookkeeperOfFund(session, accountId, entry.fundId())
                        .account(),
                entry,
                bookingId,
                ChangeActor.of(session));
    }

    /**
     * Undoes a payment of dues on an account whose books the caller keeps.
     *
     * @param account   the plan's account, whose books the caller keeps
     * @param entry     the entry, of a plan on that account
     * @param bookingId the booking that paid it
     * @param actor     who undoes it
     */
    public void undoOn(FinanceAccount account, FinanceDuesEntry entry, int bookingId, ChangeActor actor) {
        if (!Objects.equals(account.id(), entry.accountId())) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        Transactions.run(() -> {
            claims.undoOn(actor, claims.ofDuesEntry(entry.id()), bookingId);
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
        long amount = FinanceAmounts.requirePositive(amountCents);
        var changed = Transactions.call(() -> {
            var current = lockedOpen(session, entry);
            var plan = requireStored(session.stationId(), current.planId());
            if (!plan.membersRaise()) throw FinanceRefusal.DUES_RAISE_NOT_OFFERED.raise();
            if (current.documentId() != null) throw FinanceRefusal.DUES_INVOICED.raise();
            if (amount < current.minimumCents()) throw FinanceRefusal.DUES_BELOW_PLAN.raise();
            return storeAmount(session, current, amount, AmountChange.CHOICE);
        });
        collectedChanged(session.stationId(), changed.planId());
        announcePaid(session, changed);
        return new Payees(session.stationId())
                .of(
                        changed,
                        requireStored(session.stationId(), changed.planId()),
                        memberId != session.member().id());
    }

    /** Whether the caller owes these dues or looks after the member who does. */
    private boolean actsFor(StationSession session, FinanceDuesEntry entry) {
        Integer memberId = entry.memberId();
        return memberId != null && guardians.mayActFor(session.user(), memberId);
    }

    /**
     * Records a member's report that their open dues, or those of somebody they look after, are paid, or takes it
     * back. The report takes the dues off the member's list of things to do and shows the treasurer that a payment
     * should have come in; the dues stay open until it is booked.
     *
     * @param session  the caller, the member or somebody who acts for them
     * @param entry    the dues, already checked by {@link FinanceDuesGuards}
     * @param reported whether they are reported as paid
     * @return the dues as they are now
     */
    public FinanceDuesEntry reportPaid(StationSession session, FinanceDuesEntry entry, boolean reported) {
        if (!actsFor(session, entry)) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        if (reported && entry.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
        if (reported && !asked(entry.requestedFrom())) throw FinanceRefusal.DUES_NOT_ASKED_YET.raise();
        dues.setReportedPaid(entry.id(), reported);
        return reread(session, entry);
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
        if (!asked(entry.requestedFrom())) throw FinanceRefusal.DUES_NOT_ASKED_YET.raise();
        var own = new Payees(session.stationId()).of(entry);
        String iban = own.iban();
        if (iban == null) throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
        long amount = amountCents == null ? entry.leftCents() : FinanceAmounts.requirePositive(amountCents);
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
        String purpose = entry.reference() + " " + entry.planName() + " " + entry.memberName();
        return purpose.length() > PURPOSE_LIMIT ? purpose.substring(0, PURPOSE_LIMIT) : purpose;
    }

    /** Where the dues of a station are paid to, reading its accounts and holders once. */
    private final class Payees {
        private final Map<Integer, FinanceAccount> accountsById = new HashMap<>();
        private final Map<Integer, String> holderNames = new HashMap<>();
        private final Map<Integer, Optional<FinancePartnerAccount>> mirrors = new HashMap<>();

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

        /**
         * The dues with where to pay them; a fee not asked yet shows who it is paid to but neither the bank details,
         * the purpose nor an invoice, since it cannot be paid before it is asked.
         */
        private FinanceOwnDues of(FinanceDuesEntry entry, long minimum, boolean mayRaise, boolean ward) {
            var own = payable(entry, minimum, mayRaise, ward);
            if (asked(entry.requestedFrom())) return own;
            return new FinanceOwnDues(entry, own.payee(), null, null, "", minimum, mayRaise, ward, null);
        }

        private FinanceOwnDues payable(FinanceDuesEntry entry, long minimum, boolean mayRaise, boolean ward) {
            var invoice = invoiceOf(entry);
            if (entry.accountId() == null) return ofPartner(entry, minimum, mayRaise, ward, invoice);
            var account = accountsById.get(entry.accountId());
            if (account == null) {
                return new FinanceOwnDues(entry, "", null, null, purposeOf(entry), minimum, mayRaise, ward, invoice);
            }
            String payee = holderNames.getOrDefault(account.holderId(), account.name());
            return new FinanceOwnDues(
                    entry, payee, account.iban(), account.bic(), purposeOf(entry), minimum, mayRaise, ward, invoice);
        }

        private FinanceOwnDues ofPartner(
                FinanceDuesEntry entry,
                long minimum,
                boolean mayRaise,
                boolean ward,
                @Nullable FinanceOwnInvoice invoice) {
            Integer id = entry.partnerAccountId();
            var mirror = id == null
                    ? null
                    : mirrors.computeIfAbsent(id, key -> partnerAccounts.findAccount(key))
                            .orElse(null);
            if (mirror == null) {
                return new FinanceOwnDues(entry, "", null, null, purposeOf(entry), minimum, mayRaise, ward, invoice);
            }
            String payee = mirror.holderName().isBlank() ? mirror.name() : mirror.holderName();
            return new FinanceOwnDues(
                    entry, payee, mirror.iban(), mirror.bic(), purposeOf(entry), minimum, mayRaise, ward, invoice);
        }

        /** The invoice billing the dues that is not cancelled, which the member downloads. */
        private @Nullable FinanceOwnInvoice invoiceOf(FinanceDuesEntry entry) {
            Integer documentId = entry.documentId();
            String reference = entry.documentReference();
            if (documentId == null || reference == null) return null;
            return new FinanceOwnInvoice(documentId, reference);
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
            long amount = amountFor(plan, members.get(memberId));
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
            long amount = amountFor(plan, members.get(entry.memberId()));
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
        String kind = DuesKind.of(dues.findPlan(stationId, entry.planId())).name();
        Transactions.afterCommit(
                () -> eventBus.publish(new DuesPaid(stationId, entry.id(), memberId, entry.planName(), kind)));
    }

    /** The entries as a reader sees them: why dues were let go only for the books' keepers and the member. */
    private List<FinanceDuesEntry> forReader(StationSession session, List<FinanceDuesEntry> entries) {
        return forReader(session, reachOf(session), entries);
    }

    private List<FinanceDuesEntry> forReader(StationSession session, DuesReach reach, List<FinanceDuesEntry> entries) {
        int me = session.member().id();
        return entries.stream()
                .map(entry ->
                        reach.books(entry) || Objects.equals(entry.memberId(), me) ? entry : entry.withoutWaiveReason())
                .toList();
    }

    private static boolean sameRates(List<FinanceDuesRate> first, List<FinanceDuesRate> second) {
        return new HashSet<>(first).equals(new HashSet<>(second));
    }

    /** What a member owes under a plan by the groups and tags they have now; nothing matches a member not found. */
    private static long amountFor(FinanceDuesPlan plan, @Nullable RestrictionMember member) {
        if (member == null) return plan.amountFor(List.of(), List.of());
        return plan.amountFor(member.groupIds(), member.tagIds());
    }

    /**
     * Tells the members who now owe dues under a plan what they owe and where to pay it: the payee, the IBAN and the
     * purpose with the reference, as their own dues show them.
     */
    private void announceOwed(FinanceDuesPlan plan, List<Integer> memberIds) {
        if (memberIds.isEmpty() || !asked(plan)) return;
        var wanted = new HashSet<>(memberIds);
        var owed = owedOf(plan, entry -> wanted.contains(entry.memberId()));
        if (owed.isEmpty()) return;
        eventBus.publish(new DuesOwed(
                plan.stationId(), plan.id(), plan.name(), DuesKind.of(plan).name(), owed));
    }

    /**
     * What the members of some entries of a plan owe and where to pay it: what is left of their dues, the payee, the
     * IBAN and the purpose with the reference, as their own dues show them. Entries of members gone are left out.
     */
    private List<DuesOwed.Owed> owedOf(FinanceDuesPlan plan, Predicate<FinanceDuesEntry> which) {
        var payees = new Payees(plan.stationId());
        var owed = new ArrayList<DuesOwed.Owed>();
        for (var entry : dues.findEntries(plan.id())) {
            Integer memberId = entry.memberId();
            if (memberId == null || !which.test(entry)) continue;
            var own = payees.of(entry);
            owed.add(new DuesOwed.Owed(
                    memberId,
                    entry.leftCents(),
                    own.payee().isBlank() ? null : own.payee(),
                    own.iban(),
                    own.purpose()));
        }
        return List.copyOf(owed);
    }

    /**
     * Brings the entries of a period in line with who pays the fee now: the members who came into its payers get
     * an entry and are told what they owe; the members who come back lose their mark as left, and dues let go
     * because they left are owed again where nothing was paid; the members who left are marked as left on a day,
     * with their dues let go for a reason where nothing was paid on them and kept for the bookkeepers where
     * something was. Dues let go by hand stay as they are. Amounts are not repriced.
     *
     * @param period   the period
     * @param joined   the members who came into its payers and owe
     * @param returned the members marked as left who belong to its payers again
     * @param left     the members who left its payers in a way that frees them from it
     * @param today    the day it is at the station, recorded as the day they left
     * @param reason   why dues of a member who left are let go, in the station's language
     */
    void reconcilePeriod(
            FinanceDuesPlan period,
            Collection<Integer> joined,
            Collection<Integer> returned,
            Collection<Integer> left,
            LocalDate today,
            String reason) {
        if (joined.isEmpty() && returned.isEmpty() && left.isEmpty()) return;
        var owedAgain = new ArrayList<Integer>();
        var added = Transactions.call(() -> {
            lockTarget(period.accountId());
            dues.lockEntriesOf(period.id());
            for (int memberId : returned) {
                dues.findEntryOf(period.id(), memberId)
                        .filter(this::comeBack)
                        .ifPresent(entry -> owedAgain.add(memberId));
            }
            for (int memberId : left) {
                dues.findEntryOf(period.id(), memberId).ifPresent(entry -> leave(entry, today, reason));
            }
            return addEntries(requireStored(period.stationId(), period.id()), List.copyOf(joined));
        });
        collectedChanged(period);
        var announced = new ArrayList<>(added);
        announced.addAll(owedAgain);
        announceOwed(period, announced);
        log.info(
                "Period {} took in {} member(s), welcomed back {} and let {} go",
                period.id(),
                added.size(),
                returned.size(),
                left.size());
    }

    /**
     * Clears the mark of a member who came back, owing again dues let go because they left with nothing paid.
     *
     * @return whether the dues are owed again, which the member is told
     */
    private boolean comeBack(FinanceDuesEntry entry) {
        dues.setLeftOn(entry.id(), null);
        if (entry.status() != DuesStatus.WAIVED || entry.paidCents() != 0) return false;
        if (claims.ofDuesEntry(entry.id()).releaseKind() != ClaimReleaseKind.LEFT) return false;
        claims.reopen(ChangeActor.system("came back to the payers"), claims.ofDuesEntry(entry.id()));
        return true;
    }

    /**
     * Marks a member as left where something is left to pay: open dues without payments are let go for the reason,
     * dues paid in part stay owing; dues paid in full or let go before stay unmarked.
     */
    private void leave(FinanceDuesEntry entry, LocalDate today, String reason) {
        if (entry.status() != DuesStatus.OPEN) return;
        if (entry.paidCents() > 0) {
            dues.setLeftOn(entry.id(), today);
            return;
        }
        claims.release(
                ChangeActor.system("left the payers"), claims.ofDuesEntry(entry.id()), ClaimReleaseKind.LEFT, reason);
        dues.setLeftOn(entry.id(), today);
    }

    /**
     * Reminds the members still owing under a period once, after its due date, with what is left and where to pay
     * it. The reminder is recorded first, in the same transaction, so it goes out once; a plan of its own gets none.
     *
     * @param period the period
     * @return whether this call sent the reminder; false where it went out before
     */
    boolean remindOverdue(FinanceDuesPlan period) {
        if (period.feeId() == null) return false;
        return Transactions.call(() -> {
            boolean claimed = dues.claimOverdueReminder(period.id());
            if (!claimed) return false;
            var owed = owedOf(period, entry -> entry.status() == DuesStatus.OPEN);
            if (!owed.isEmpty()) {
                eventBus.publish(new DuesOverdue(
                        period.stationId(),
                        period.id(),
                        period.name(),
                        DuesKind.of(period).name(),
                        owed));
            }
            log.info("Reminded {} member(s) still owing under period {}", owed.size(), period.id());
            return true;
        });
    }

    /**
     * Whether a plan's payers were notified that its fee is asked: one asked from the start, or one whose notice went
     * out on its day. Until then the notice of each new payer waits for that one, so nobody is notified twice or
     * left out around the station's midnight.
     *
     * @param plan the plan
     * @return true once its payers were notified
     */
    static boolean asked(FinanceDuesPlan plan) {
        return plan.requestedFrom() == null || plan.requestedSentAt() != null;
    }

    /**
     * Whether a fee asked from a day is open to pay by now, which is what a member sees. The day is read on UTC,
     * which may reach the station's day a couple of hours late around midnight; the notice goes out on the station's
     * own day.
     *
     * @param requestedFrom the day, null for asked from the start
     * @return true once it is asked
     */
    static boolean asked(@Nullable LocalDate requestedFrom) {
        return requestedFrom == null || !requestedFrom.isAfter(LocalDate.now(ZoneOffset.UTC));
    }

    /**
     * Notifies the payers of a plan whose fee is asked from a day that has come that it is asked now, with what each
     * owes and where to pay it, once: the notice is recorded first, in the same transaction.
     *
     * @param plan the plan
     * @return whether this call sent the notice; false where it went out before
     */
    boolean announceRequested(FinanceDuesPlan plan) {
        return Transactions.call(() -> {
            if (!dues.claimRequestedNotice(plan.id())) return false;
            var owed = owedOf(plan, entry -> entry.status() == DuesStatus.OPEN);
            if (!owed.isEmpty()) {
                eventBus.publish(new DuesOwed(
                        plan.stationId(),
                        plan.id(),
                        plan.name(),
                        DuesKind.of(plan).name(),
                        owed));
            }
            log.info("Notified {} member(s) that the fee of plan {} is asked now", owed.size(), plan.id());
            return true;
        });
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

    /**
     * Refuses rates and payers naming a group, tag or member of another station, or a private tag, which would show
     * who carries it.
     *
     * @param stationId the station
     * @param rates     the rates, each naming one group or tag
     * @param members   the payers
     */
    void requirePeople(int stationId, List<FinanceDuesRate> rates, RestrictionAudience members) {
        var selection = members.toSelection();
        var groups = rates.stream()
                .map(FinanceDuesRate::groupId)
                .filter(Objects::nonNull)
                .toList();
        var tags = concat(
                rates.stream()
                        .map(FinanceDuesRate::tagId)
                        .filter(Objects::nonNull)
                        .toList(),
                selection.tagIds());
        privateTags.requireChoosable(tags);
        var named = new RestrictionAudience(
                selection.userTypes(),
                concat(groups, selection.groupIds()),
                tags,
                selection.memberIds(),
                RestrictionMode.OR);
        if (!restrictions.ofStation(stationId, named)) throw FinanceRefusal.DUES_PEOPLE_ELSEWHERE.raise();
    }

    private static List<Integer> concat(List<Integer> first, List<Integer> second) {
        var all = new ArrayList<Integer>(first);
        all.addAll(second);
        return all;
    }

    /**
     * Checks a plan entered. An own plan's category must be an income category of the station; for dues collected on a
     * partner's account the category is the partner's, which the partner checks.
     */
    private CheckedPlan checked(int stationId, DuesPlanDraft draft, boolean newCategory, boolean ownCategory) {
        String name = checkedName(draft.name());
        FinanceDays.requireInRange(draft.year());
        LocalDate dueOn = draft.dueOn();
        if (dueOn == null) throw FinanceRefusal.DUES_DUE_DATE_MISSING.raise();
        FinanceDays.requireInRange(dueOn.getYear());
        long amount = FinanceAmounts.requirePositive(draft.amountCents());
        int categoryId = checkedCategory(stationId, draft.categoryId(), newCategory, ownCategory);
        var rates = checkedRates(Objects.requireNonNullElse(draft.rates(), List.of()));
        return new CheckedPlan(categoryId, name, draft.year(), amount, dueOn, rates);
    }

    /**
     * The name of dues as entered, trimmed, refusing one missing or too long.
     *
     * @param entered the name entered
     * @return the name
     */
    static String checkedName(@Nullable String entered) {
        return checkedName(entered, NAME_LIMIT);
    }

    /**
     * The name of dues as entered, trimmed, refusing one missing or longer than a limit.
     *
     * @param entered the name entered
     * @param limit   the most characters it may have
     * @return the name
     */
    static String checkedName(@Nullable String entered, int limit) {
        String name = Texts.strip(entered);
        if (name.isEmpty()) throw FinanceRefusal.DUES_NAME_MISSING.raise();
        if (name.length() > limit) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        return name;
    }

    /**
     * The category dues book their payments on. An own category must be an income category of the station, offered
     * still where it is newly chosen; for dues collected on a partner's account the category is the partner's,
     * which the partner checks.
     *
     * @param stationId   the station
     * @param categoryId  the category entered
     * @param newCategory whether it is newly chosen, which an archived category is refused for
     * @param ownCategory whether it is a category of the station rather than of a partner
     * @return the category's id
     */
    int checkedCategory(int stationId, @Nullable Integer categoryId, boolean newCategory, boolean ownCategory) {
        if (categoryId == null) throw FinanceRefusal.BOOKING_CATEGORY_MISSING.raise();
        if (!ownCategory) return categoryId;
        return FinanceCategoryService.requireUsable(
                        categories,
                        stationId,
                        categoryId,
                        CategoryDirection.INCOME,
                        newCategory ? null : categoryId,
                        FinanceRefusal.BOOKING_CATEGORY_DIRECTION)
                .id();
    }

    /**
     * The rates entered, each naming one group or one tag with an amount; a group or tag named twice keeps its first
     * rate.
     *
     * @param rates the rates entered
     * @return the rates
     */
    static List<FinanceDuesRate> checkedRates(List<FinanceDuesRate> rates) {
        var seen = new HashSet<List<@Nullable Integer>>();
        var checked = new ArrayList<FinanceDuesRate>();
        for (var rate : rates) {
            if (!rate.forOneGroupOrTag()) throw FinanceRefusal.DUES_RATE_ONE_GROUP_OR_TAG.raise();
            FinanceAmounts.requirePositive(rate.amountCents());
            if (seen.add(Arrays.asList(rate.groupId(), rate.tagId()))) checked.add(rate);
        }
        return checked;
    }

    private record CheckedPlan(
            int categoryId, String name, int year, long amountCents, LocalDate dueOn, List<FinanceDuesRate> rates) {}

    /**
     * What a member reaches of the station's dues: the own accounts and funds as the finances grant them, and the
     * accounts of partner stations this station names them for.
     *
     * @param own     the own accounts and funds
     * @param partner the partners' accounts as this station knows them, with the member's access
     * @param manager whether the member sets up the station's finances, who alone reaches plans whose partner
     *                account is gone, to let their dues go or remove them
     */
    record DuesReach(FinanceReach own, Map<Integer, AccountAccess> partner, boolean manager) {

        boolean reads(FinanceDuesPlan plan) {
            return reads(plan.accountId(), plan.fundId(), plan.partnerAccountId());
        }

        boolean reads(FinanceDuesEntry entry) {
            return reads(entry.accountId(), entry.fundId(), entry.partnerAccountId());
        }

        boolean books(FinanceDuesEntry entry) {
            Integer accountId = entry.accountId();
            if (accountId != null) return own.books(accountId, entry.fundId());
            Integer partnerAccountId = entry.partnerAccountId();
            if (partnerAccountId == null) return manager;
            return partner.getOrDefault(partnerAccountId, AccountAccess.NONE).books();
        }

        /**
         * Whether a record of dues paid into an own account or fund, or collected on a partner's account, is read.
         *
         * @param accountId        the own account, or null
         * @param fundId           the own fund, or null
         * @param partnerAccountId the partner's account as this station knows it, or null
         * @return true where it is; one without either is read by those setting up the finances only
         */
        boolean reads(@Nullable Integer accountId, @Nullable Integer fundId, @Nullable Integer partnerAccountId) {
            if (accountId != null) return own.reads(accountId, fundId);
            if (partnerAccountId == null) return manager;
            return partner.containsKey(partnerAccountId);
        }
    }

    /**
     * What a member reaches of the station's dues.
     *
     * @param session the member
     * @return the reach
     */
    DuesReach reachOf(StationSession session) {
        var partner = new HashMap<Integer, AccountAccess>();
        partnerAccounts
                .reachedBy(session.stationId(), session.member().id())
                .forEach(reached -> partner.put(reached.account().id(), reached.access()));
        return new DuesReach(
                access.reachOf(session), partner, session.hasPermission(StationPermission.FINANCE_MANAGER));
    }

    /**
     * Refuses a caller who keeps the books of neither the plan's own account or fund nor, for dues collected on a
     * partner's account, of that account as this station names its people.
     */
    private void requireKeeps(StationSession session, FinanceDuesPlan plan) {
        requireKeeps(session, plan.accountId(), plan.fundId(), plan.partnerAccountId());
    }

    private void requireKeeps(StationSession session, FinanceDuesEntry entry) {
        requireKeeps(session, entry.accountId(), entry.fundId(), entry.partnerAccountId());
    }

    /**
     * Refuses a caller who keeps the books of neither the own account or fund named nor of the partner's account as
     * this station grants it to its people. Where neither is given, only those setting up the finances pass.
     *
     * @param session          the caller
     * @param accountId        the own account, or null
     * @param fundId           the own fund, or null
     * @param partnerAccountId the partner's account as this station knows it, or null
     */
    void requireKeeps(
            StationSession session,
            @Nullable Integer accountId,
            @Nullable Integer fundId,
            @Nullable Integer partnerAccountId) {
        if (accountId != null) {
            access.requireBookkeeperOfFund(session, accountId, fundId);
            return;
        }
        if (partnerAccountId == null) {
            if (!session.hasPermission(StationPermission.FINANCE_MANAGER))
                throw FinanceRefusal.DUES_TARGET_GONE.raise();
            return;
        }
        var reached = partnerAccounts
                .reachedBy(session.stationId(), session.member().id())
                .stream()
                .filter(each -> each.account().id() == partnerAccountId)
                .findFirst()
                .orElseThrow(FinanceRefusal.DUES_PLAN_NOT_HERE::raise);
        if (!reached.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
    }

    /** Takes the lock on the bookings of an own account; dues collected on a partner's account have none here. */
    private void lockTarget(@Nullable Integer accountId) {
        if (accountId != null) bookings.lockAccount(accountId);
    }

    private void collectedChanged(int stationId, int planId) {
        dues.findPlan(stationId, planId).ifPresent(this::collectedChanged);
    }

    /** Sends the open dues of a plan collected on a partner's account once what changed them is stored. */
    private void collectedChanged(FinanceDuesPlan plan) {
        if (plan.partnerAccountId() == null || collected == null) return;
        var service = collected;
        Transactions.afterCommit(() -> service.changed(plan));
    }

    /**
     * The service collecting dues on partners' accounts.
     *
     * @return the service; without one, dues on a partner's account are refused as out of reach
     */
    FinanceCollectedService collected() {
        if (collected == null) throw FinanceRefusal.DUES_TARGET_GONE.raise();
        return collected;
    }
}

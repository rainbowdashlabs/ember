/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.DuesFeeDraft;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPeriod;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository.Target;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository.Terms;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.service.FinanceDuesService.DuesTarget;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Standing fees: a fee the members owe every year, such as the membership fee, set up once. Each year it opens a
 * period, a dues plan of its own, which copies the fee's amount, rates and due date; so a change of the fee reaches
 * the next period only, and archiving it leaves the periods it opened as they are.
 *
 * <p>A fee is paid into an own account and fund, or collected on a partner's account, checked the way a plan's
 * target is. Who reads and who keeps a fee follows its target exactly as for a plan: its readers list it with its
 * periods, and its bookkeepers set it up, change, archive and take it back into use.
 *
 * <p>The request and due dates are a month and a day, the due date never before the request date, so both fall in
 * the period's own year. A day not every year has, the 29th of February, is refused rather than moved. A fee opens
 * periods from its first year on, this year or the next, which stays once it opened one. Its name leaves room for
 * the year its periods add.
 */
@Singleton
public class FinanceDuesFeeService {
    private static final Logger log = LoggerFactory.getLogger(FinanceDuesFeeService.class);
    /** Room in a period's name for the space and the year after the fee's name. */
    private static final int YEAR_SUFFIX = 5;

    private final FinanceDuesFeeRepository fees;
    private final FinanceDuesRepository plans;
    private final FinanceDuesService dues;
    private final RestrictionService restrictions;
    private final StationRepository stations;
    private final Clock clock;

    @Inject
    public FinanceDuesFeeService(
            FinanceDuesFeeRepository fees,
            FinanceDuesRepository plans,
            FinanceDuesService dues,
            RestrictionService restrictions,
            StationRepository stations) {
        this(fees, plans, dues, restrictions, stations, Clock.systemUTC());
    }

    /** Builds the service with its own clock, so a test sets the day it is. */
    FinanceDuesFeeService(
            FinanceDuesFeeRepository fees,
            FinanceDuesRepository plans,
            FinanceDuesService dues,
            RestrictionService restrictions,
            StationRepository stations,
            Clock clock) {
        this.fees = fees;
        this.plans = plans;
        this.dues = dues;
        this.restrictions = restrictions;
        this.stations = stations;
        this.clock = clock;
    }

    /**
     * The fees of the caller's station on targets they read, each with its payers and periods.
     *
     * @param session the caller
     * @return the fees, the active ones first and each by name
     */
    public List<FinanceDuesFee> fees(StationSession session) {
        var reach = dues.reachOf(session);
        var readable = fees.findFees(session.stationId()).stream()
                .filter(fee -> reach.reads(fee.accountId(), fee.fundId(), fee.partnerAccountId()))
                .toList();
        return withDetails(session.stationId(), readable);
    }

    /**
     * Whether the caller reads a fee of their station: one paid into an account or fund they read, or collected on a
     * partner's account this station lets them reach.
     *
     * @param session the caller
     * @param fee     the fee, of the caller's station
     * @return true when it is theirs to read
     */
    public boolean reads(StationSession session, FinanceDuesFee fee) {
        return dues.reachOf(session).reads(fee.accountId(), fee.fundId(), fee.partnerAccountId());
    }

    /**
     * One fee with its payers and periods.
     *
     * @param fee the fee, already checked by {@link FinanceDuesFeeGuards}
     * @return the fee
     */
    public FinanceDuesFee details(FinanceDuesFee fee) {
        return withDetails(fee.stationId(), List.of(fee)).getFirst();
    }

    /**
     * Sets up a fee paid into an own account or collected on a partner's. It opens no period by itself.
     *
     * @param session the caller, who keeps the books of the target
     * @param target  where the dues are paid
     * @param fundId  the fund of an own account, its first fund when null
     * @param draft   the fee entered
     * @return the fee
     */
    public FinanceDuesFee create(
            StationSession session, DuesTarget target, @Nullable Integer fundId, DuesFeeDraft draft) {
        int stationId = session.stationId();
        var terms = checkedTerms(draft, firstYearOfNew(stationId, draft));
        var rates = FinanceDuesService.checkedRates(Objects.requireNonNullElse(draft.rates(), List.of()));
        var payers = Objects.requireNonNullElse(draft.payers(), RestrictionAudience.empty());
        dues.requirePeople(stationId, rates, payers);
        var stored = checkedTarget(session, target, fundId, draft.categoryId());
        int feeId = Transactions.call(() -> {
            int id = fees.create(stationId, stored, terms, session.member().id());
            fees.setRates(id, rates);
            restrictions.setAudience(RestrictionType.FINANCE_DUES_FEE_PAYERS, id, payers);
            return id;
        });
        log.info("Set up standing fee {} at station {}", feeId, stationId);
        return details(requireStored(stationId, feeId));
    }

    /**
     * Changes an active fee. The change reaches the next period it opens; the periods it opened keep their amounts,
     * rates and due dates. Its target stays.
     *
     * @param session the caller, who keeps the books of the fee's target
     * @param fee     the fee, already checked by {@link FinanceDuesFeeGuards}
     * @param draft   the fee entered
     * @return the fee
     */
    public FinanceDuesFee update(StationSession session, FinanceDuesFee fee, DuesFeeDraft draft) {
        requireKeeps(session, fee);
        if (!fee.active()) throw FinanceRefusal.DUES_FEE_ARCHIVED.raise();
        int stationId = session.stationId();
        var terms = checkedTerms(draft, firstYearOfChanged(fee, draft));
        var rates = FinanceDuesService.checkedRates(Objects.requireNonNullElse(draft.rates(), List.of()));
        var payers = Objects.requireNonNullElse(draft.payers(), RestrictionAudience.empty());
        dues.requirePeople(stationId, rates, payers);
        boolean partner = fee.collectedByPartner();
        Integer storedCategory = partner ? fee.partnerCategoryId() : fee.categoryId();
        boolean newCategory = !Objects.equals(draft.categoryId(), storedCategory);
        int categoryId = dues.checkedCategory(stationId, draft.categoryId(), newCategory, !partner);
        if (partner && newCategory) {
            Integer partnerAccountId = fee.partnerAccountId();
            if (partnerAccountId == null) throw FinanceRefusal.DUES_TARGET_GONE.raise();
            dues.collected().requireCategory(partnerAccountId, categoryId);
        }
        Transactions.run(() -> {
            fees.update(fee.id(), categoryId, terms);
            fees.setRates(fee.id(), rates);
            restrictions.setAudience(RestrictionType.FINANCE_DUES_FEE_PAYERS, fee.id(), payers);
        });
        log.info("Changed standing fee {}", fee.id());
        return details(requireStored(stationId, fee.id()));
    }

    /**
     * Archives a fee, so it opens no more periods. The periods it opened stay as they are.
     *
     * @param session the caller, who keeps the books of the fee's target
     * @param fee     the fee, already checked by {@link FinanceDuesFeeGuards}
     * @return the fee
     */
    public FinanceDuesFee archive(StationSession session, FinanceDuesFee fee) {
        requireKeeps(session, fee);
        fees.archive(fee.id());
        log.info("Archived standing fee {}", fee.id());
        return details(requireStored(session.stationId(), fee.id()));
    }

    /**
     * Removes a fee that never opened a period. A fee with periods stays; archiving it stops it instead.
     *
     * @param session the caller, who keeps the books of the fee's target
     * @param fee     the fee, already checked by {@link FinanceDuesFeeGuards}
     */
    public void delete(StationSession session, FinanceDuesFee fee) {
        requireKeeps(session, fee);
        if (!fees.deleteWithoutPeriods(fee.id())) throw FinanceRefusal.DUES_FEE_HAS_PERIODS.raise();
        log.info("Removed standing fee {}", fee.id());
    }

    /**
     * Takes an archived fee back into use, as long as its target still takes dues: an own account that is not
     * archived, or a partner's account still shared. The day is recorded, so the years it was archived are never
     * opened late.
     *
     * @param session the caller, who keeps the books of the fee's target
     * @param fee     the fee, already checked by {@link FinanceDuesFeeGuards}
     * @return the fee
     */
    public FinanceDuesFee reactivate(StationSession session, FinanceDuesFee fee) {
        requireKeeps(session, fee);
        Integer accountId = fee.accountId();
        if (accountId != null) {
            dues.requireOwnTarget(session, accountId, fee.fundId());
        } else if (fee.partnerAccountId() == null) {
            throw FinanceRefusal.DUES_TARGET_GONE.raise();
        }
        fees.reactivate(fee.id(), todayAt(session.stationId()));
        log.info("Took standing fee {} back into use", fee.id());
        return details(requireStored(session.stationId(), fee.id()));
    }

    /** Refuses a caller who keeps the books of neither the fee's own account or fund nor of its partner's account. */
    private void requireKeeps(StationSession session, FinanceDuesFee fee) {
        dues.requireKeeps(session, fee.accountId(), fee.fundId(), fee.partnerAccountId());
    }

    /**
     * Checks where a new fee's dues go: an own account and fund whose books the caller keeps, not archived, and an
     * income category of the station; or a partner's account whose books the caller keeps here, with a category the
     * partner offers.
     */
    private Target checkedTarget(
            StationSession session, DuesTarget target, @Nullable Integer fundId, @Nullable Integer categoryId) {
        int stationId = session.stationId();
        Integer accountId = target.accountId();
        if (accountId != null) {
            int fund = dues.requireOwnTarget(session, accountId, fundId);
            int category = dues.checkedCategory(stationId, categoryId, true, true);
            return new Target(accountId, fund, category, null, null);
        }
        int partnerAccountId = Objects.requireNonNull(target.partnerAccountId());
        var reached = dues.reachOf(session).partner().get(partnerAccountId);
        if (reached == null) throw FinanceRefusal.SHARED_ACCOUNT_NOT_HERE.raise();
        if (!reached.books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        int category = dues.checkedCategory(stationId, categoryId, true, false);
        dues.collected().requireCategory(partnerAccountId, category);
        return new Target(null, null, null, partnerAccountId, category);
    }

    /** Checks the name, the full amount and the two dates of a fee entered. */
    private static Terms checkedTerms(DuesFeeDraft draft, int firstYear) {
        String name = FinanceDuesService.checkedName(draft.name(), FinanceDuesService.NAME_LIMIT - YEAR_SUFFIX);
        long amount = FinanceAmounts.requirePositive(draft.amountCents());
        requireDates(draft);
        return new Terms(
                name,
                amount,
                draft.requestMonth(),
                draft.requestDay(),
                draft.dueMonth(),
                draft.dueDay(),
                Objects.requireNonNullElse(draft.joinRule(), DuesJoinRule.DUE_DATE_CUTS_OFF),
                draft.membersRaise(),
                firstYear);
    }

    /** Refuses request and due dates not every year has, and a due date before the request date. */
    private static void requireDates(DuesFeeDraft draft) {
        requireEveryYear(draft.requestMonth(), draft.requestDay());
        requireEveryYear(draft.dueMonth(), draft.dueDay());
        boolean dueFirst = draft.dueMonth() < draft.requestMonth()
                || (draft.dueMonth() == draft.requestMonth() && draft.dueDay() < draft.requestDay());
        if (dueFirst) throw FinanceRefusal.DUES_FEE_DUE_BEFORE_REQUEST.raise();
    }

    /**
     * The first year of a new fee: the one entered, this year or the next; left out, this year while its request
     * date has not passed at the station, else the next.
     */
    private int firstYearOfNew(int stationId, DuesFeeDraft draft) {
        var today = todayAt(stationId);
        Integer entered = draft.firstYear();
        if (entered != null) return requireStartable(entered, today);
        requireDates(draft);
        var requested = LocalDate.of(today.getYear(), draft.requestMonth(), draft.requestDay());
        return today.isAfter(requested) ? today.getYear() + 1 : today.getYear();
    }

    /** The first year of a changed fee: the one it has unless another is entered while it has opened no period. */
    private int firstYearOfChanged(FinanceDuesFee fee, DuesFeeDraft draft) {
        Integer entered = draft.firstYear();
        if (entered == null || entered == fee.firstYear()) return fee.firstYear();
        if (!plans.findPeriods(fee.stationId(), List.of(fee.id())).isEmpty()) {
            throw FinanceRefusal.DUES_FEE_FIRST_YEAR_FIXED.raise();
        }
        return requireStartable(entered, todayAt(fee.stationId()));
    }

    /** Refuses a first year gone already or later than the next. */
    private static int requireStartable(int firstYear, LocalDate today) {
        if (firstYear < today.getYear() || firstYear > today.getYear() + 1) {
            throw FinanceRefusal.DUES_FEE_FIRST_YEAR_OUT_OF_RANGE.raise();
        }
        return firstYear;
    }

    private LocalDate todayAt(int stationId) {
        var zone = StationFormat.timezoneOf(stations.findById(stationId).orElse(null));
        return LocalDate.now(clock.withZone(zone));
    }

    /** Refuses a month and day that not every year has, the 29th of February among them. */
    private static void requireEveryYear(int month, int day) {
        int length;
        try {
            length = Month.of(month).minLength();
        } catch (DateTimeException e) {
            throw FinanceRefusal.DUES_FEE_DATE_INVALID.raise();
        }
        if (day < 1 || day > length) throw FinanceRefusal.DUES_FEE_DATE_INVALID.raise();
    }

    private FinanceDuesFee requireStored(int stationId, int feeId) {
        return fees.findFee(stationId, feeId).orElseThrow(FinanceRefusal.DUES_FEE_NOT_HERE::raise);
    }

    /** The fees with who pays them and the periods they opened, read for all of them at once. */
    private List<FinanceDuesFee> withDetails(int stationId, List<FinanceDuesFee> found) {
        if (found.isEmpty()) return found;
        var periods = plans
                .findPeriods(stationId, found.stream().map(FinanceDuesFee::id).toList())
                .stream()
                .collect(Collectors.groupingBy(
                        plan -> Objects.requireNonNull(plan.feeId()),
                        Collectors.mapping(FinanceDuesPeriod::of, Collectors.toList())));
        return found.stream()
                .map(fee -> fee.with(
                        fee.rates(),
                        restrictions.audienceOf(RestrictionType.FINANCE_DUES_FEE_PAYERS, fee.id()),
                        periods.getOrDefault(fee.id(), List.of())))
                .toList();
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.i18n.Localizer;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Opens the yearly periods of the standing fees. Each run looks at every active fee on the day it is at the fee's
 * station: once that day has reached the fee's request date of the year and the fee has no period for the year yet,
 * the period opens. A run missed on the request date is made up by the next one, within the same year and at most
 * one year back: the year before is opened late where its request date passed while the fee was in use and its
 * period is missing, so a run missed over New Year loses no year. A fee taken back into use never opens the years it
 * was archived, and no year before its first year ever opens.
 *
 * <p>The payers are the members the fee's payers take in when the period opens, each whose join date allows it: on
 * or before the due date, or, where the fee takes members in the year they join, in that year or earlier. A fee that
 * cannot open now, because its partner does not answer or its target takes no dues, is logged and looked at again
 * on the next run; one fee never keeps the others from opening. A period opened late asks its payers as a timely
 * one does and sends no reminder, since its due date has passed by then.
 *
 * <p>While a period is open, a change of the station's people or of a member's join date brings its entries in line
 * with who pays now ({@link #reconcile}). From the day after its due date, the members still owing are reminded
 * once ({@link #remindDue}); both run in the same task.
 */
@Singleton
public class FinanceDuesPeriodService implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinanceDuesPeriodService.class);
    private static final Duration START_DELAY = Duration.ofMinutes(3);
    private static final Duration INTERVAL = Duration.ofHours(1);
    /** How long after its due date a period still sends its reminder, for a run that was missed. */
    private static final Period REMINDER_REACH = Period.ofDays(31);

    private static final Localizer LOCALIZER = new Localizer();

    private final FinanceDuesFeeRepository fees;
    private final FinanceDuesRepository plans;
    private final FinanceDuesService dues;
    private final RestrictionService restrictions;
    private final StationMemberRepository members;
    private final StationRepository stations;
    private final Clock clock;

    @Inject
    public FinanceDuesPeriodService(
            FinanceDuesFeeRepository fees,
            FinanceDuesRepository plans,
            FinanceDuesService dues,
            RestrictionService restrictions,
            StationMemberRepository members,
            StationRepository stations) {
        this(fees, plans, dues, restrictions, members, stations, Clock.systemUTC());
    }

    /** Builds the service with its own clock, so a test sets the day it is. */
    FinanceDuesPeriodService(
            FinanceDuesFeeRepository fees,
            FinanceDuesRepository plans,
            FinanceDuesService dues,
            RestrictionService restrictions,
            StationMemberRepository members,
            StationRepository stations,
            Clock clock) {
        this.fees = fees;
        this.plans = plans;
        this.dues = dues;
        this.restrictions = restrictions;
        this.members = members;
        this.stations = stations;
        this.clock = clock;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask("finance-dues-periods", Schedule.fixedDelay(START_DELAY, INTERVAL), () -> {
            var now = Instant.now();
            openDue(now);
            remindDue(now);
        }));
    }

    /**
     * Reminds once the members still owing under every period whose due date has passed at its station, from the
     * day after the due date on. A period that opened after its due date sends none, its members having just been
     * asked; a period due longer ago than {@link #REMINDER_REACH} is left alone, so a station
     * that was moved or restored does not remind of old dues.
     *
     * @param now the moment
     * @return how many periods sent their reminder
     */
    public int remindDue(Instant now) {
        var earliest = LocalDate.ofInstant(now, ZoneOffset.UTC).minus(REMINDER_REACH);
        return remind(plans.findUnremindedPeriods(earliest), now);
    }

    /**
     * Reminds once the members still owing under some periods whose due date has passed at their station.
     *
     * @param candidates the periods
     * @param now        the moment
     * @return how many periods sent their reminder
     */
    int remind(List<FinanceDuesPlan> candidates, Instant now) {
        var zones = new HashMap<Integer, ZoneId>();
        int reminded = 0;
        for (var period : candidates) {
            try {
                var zone = zones.computeIfAbsent(period.stationId(), this::zoneOf);
                boolean overdue = LocalDate.ofInstant(now, zone).isAfter(period.dueOn());
                boolean openedBeforeDue =
                        !LocalDate.ofInstant(period.createdAt(), zone).isAfter(period.dueOn());
                if (overdue && openedBeforeDue && dues.remindOverdue(period)) reminded++;
            } catch (RuntimeException e) {
                log.warn("Period {} sent no reminder this time", period.id(), e);
            }
        }
        return reminded;
    }

    /**
     * Brings the open periods of a station in line with who pays them now, after the station's people or a
     * member's join date changed. Only the periods of the year it is at the station count, of fees still active.
     *
     * <p>A member of the payers without dues in the period came in: they owe where the day they came in allows it
     * under the fee's join rule. That day is their join date where it lies after the period opened, or where it was
     * the join date that just changed; otherwise they came in through a group or tag today. A member with dues who
     * no longer pays left: someone gone from the payers is freed only before the due date, someone whose join date
     * no longer lets them pay is freed whenever. A member marked as left who pays again came back.
     *
     * @param stationId      the station
     * @param joinDateEdited the member whose join date just changed, or null where the station's people changed
     */
    public void reconcile(int stationId, @Nullable Integer joinDateEdited) {
        var station = stations.findById(stationId).orElse(null);
        var zone = StationFormat.timezoneOf(station);
        var today = LocalDate.now(clock.withZone(zone));
        String reason = LOCALIZER
                .get("finance", StationFormat.languageOf(station), "dues")
                .getOrDefault("leftBeforeDue", "");
        for (var period : plans.findOpenPeriods(stationId, today.getYear())) {
            try {
                var fee = fees.findFee(stationId, Objects.requireNonNull(period.feeId()))
                        .orElse(null);
                if (fee == null) continue;
                var openedOn = LocalDate.ofInstant(period.createdAt(), zone);
                reconcile(period, fee, today, openedOn, joinDateEdited, reason);
            } catch (RuntimeException e) {
                log.warn("Period {} was not brought in line with its payers this time", period.id(), e);
            }
        }
    }

    private void reconcile(
            FinanceDuesPlan period,
            FinanceDuesFee fee,
            LocalDate today,
            LocalDate openedOn,
            @Nullable Integer joinDateEdited,
            String reason) {
        int year = period.year();
        var dueOn = period.dueOn();
        var audience = restrictions.audienceOf(RestrictionType.FINANCE_DUES_FEE_PAYERS, fee.id());
        Set<Integer> payers = new HashSet<>(restrictions.membersIn(fee.stationId(), audience));
        var entries = plans.findEntries(period.id());
        var concerned = new HashSet<>(payers);
        entries.stream()
                .map(FinanceDuesEntry::memberId)
                .filter(Objects::nonNull)
                .forEach(concerned::add);
        Map<Integer, LocalDate> joined = new HashMap<>();
        for (StationMember member : members.findByIds(List.copyOf(concerned))) {
            joined.put(member.id(), member.joinDate());
        }
        var withEntry = new HashSet<Integer>();
        var returned = new ArrayList<Integer>();
        var left = new ArrayList<Integer>();
        for (var entry : entries) {
            Integer memberId = entry.memberId();
            if (memberId == null) continue;
            withEntry.add(memberId);
            var joinDate = joined.get(memberId);
            boolean paying = payers.contains(memberId);
            boolean owes = paying && joinDate != null && pays(fee.joinRule(), joinDate, year, dueOn);
            if (entry.leftOn() != null) {
                if (owes) returned.add(memberId);
            } else if (!owes && (paying || today.isBefore(dueOn))) {
                left.add(memberId);
            }
        }
        var joining = new ArrayList<Integer>();
        for (int memberId : payers) {
            var joinDate = joined.get(memberId);
            if (withEntry.contains(memberId) || joinDate == null) continue;
            boolean byJoinDate =
                    joinDate.isAfter(openedOn) || Integer.valueOf(memberId).equals(joinDateEdited);
            var cameIn = byJoinDate || joinDate.isAfter(today) ? joinDate : today;
            if (pays(fee.joinRule(), cameIn, year, dueOn)) joining.add(memberId);
        }
        dues.reconcilePeriod(period, joining, returned, left, today, reason);
    }

    /**
     * Opens every period that is due at a moment, each on the day it then is at the fee's station.
     *
     * @param now the moment
     * @return how many periods opened
     */
    public int openDue(Instant now) {
        return open(fees.findActive(), now);
    }

    /**
     * Opens the periods of some fees that are due at a moment, each on the day it then is at the fee's station.
     *
     * @param candidates the fees
     * @param now        the moment
     * @return how many periods opened
     */
    int open(List<FinanceDuesFee> candidates, Instant now) {
        var zones = new HashMap<Integer, ZoneId>();
        int opened = 0;
        for (var fee : candidates) {
            try {
                var zone = zones.computeIfAbsent(fee.stationId(), this::zoneOf);
                opened += openIfDue(fee, LocalDate.ofInstant(now, zone));
            } catch (RefusalResponse e) {
                log.info(
                        "Standing fee {} opened no period this time: {}",
                        fee.id(),
                        e.refusal().code());
            } catch (RuntimeException e) {
                log.warn("Standing fee {} opened no period this time", fee.id(), e);
            }
        }
        return opened;
    }

    /**
     * Opens the fee's periods that are due on a day: the one of the year before where it was missed, then the one of
     * the day's year once the day has reached its request date. Each opens on its own, from the fee's first year on
     * and while the fee has no period for that year. The fee is read again first, so an archive or a taking back
     * since the run read it counts.
     *
     * @param candidate the fee as the run read it; an archived one opens nothing
     * @param today     the day it is at the fee's station
     * @return how many periods opened, at most two
     */
    int openIfDue(FinanceDuesFee candidate, LocalDate today) {
        var fee = fees.findFee(candidate.stationId(), candidate.id()).orElse(null);
        if (fee == null || !fee.active()) return 0;
        int year = today.getYear();
        int opened = 0;
        if (missed(fee, year - 1) && openYearOf(fee, year - 1)) opened++;
        if (!today.isBefore(requestDateOf(fee, year)) && openYearOf(fee, year)) opened++;
        return opened;
    }

    /**
     * Whether a fee's period of a year gone was missed: its request date passed while the fee was in use, which is
     * never before the day it was last taken back into use.
     */
    private static boolean missed(FinanceDuesFee fee, int year) {
        var reactivatedOn = fee.reactivatedOn();
        return reactivatedOn == null || !requestDateOf(fee, year).isBefore(reactivatedOn);
    }

    /** Opens a fee's period of a year for the payers it has now, from its first year on and only where it is missing. */
    private boolean openYearOf(FinanceDuesFee fee, int year) {
        if (year < fee.firstYear() || plans.hasPeriod(fee.id(), year)) return false;
        var dueOn = LocalDate.of(year, fee.dueMonth(), fee.dueDay());
        return dues.openPeriod(fee, year, payersOf(fee, year, dueOn)).isPresent();
    }

    private static LocalDate requestDateOf(FinanceDuesFee fee, int year) {
        return LocalDate.of(year, fee.requestMonth(), fee.requestDay());
    }

    /**
     * Opens a fee's period of one year at once, whatever its request date and first year say, for the current members
     * its payers take in. It exists only to seed the demo with a fee and the years it already ran; no route may call
     * it, and the yearly opening goes through {@link #openDue} instead.
     *
     * @param fee      the fee, active
     * @param year     the year
     * @param announce whether the payers are told what they owe, as a request to pay for a year still running would;
     *                 a year gone is seeded without
     * @return the period, empty where the fee had it already or its target takes no dues
     */
    public Optional<FinanceDuesPlan> openYear(FinanceDuesFee fee, int year, boolean announce) {
        var audience = restrictions.audienceOf(RestrictionType.FINANCE_DUES_FEE_PAYERS, fee.id());
        return dues.openPeriod(fee, year, restrictions.membersIn(fee.stationId(), audience), announce);
    }

    /** The current members the fee's payers take in whose join date lets them pay for the year. */
    private List<Integer> payersOf(FinanceDuesFee fee, int year, LocalDate dueOn) {
        var audience = restrictions.audienceOf(RestrictionType.FINANCE_DUES_FEE_PAYERS, fee.id());
        var memberIds = restrictions.membersIn(fee.stationId(), audience);
        if (memberIds.isEmpty()) return List.of();
        Map<Integer, LocalDate> joined = new HashMap<>();
        for (StationMember member : members.findByIds(memberIds)) joined.put(member.id(), member.joinDate());
        return memberIds.stream()
                .filter(id -> {
                    var joinDate = joined.get(id);
                    return joinDate != null && pays(fee.joinRule(), joinDate, year, dueOn);
                })
                .toList();
    }

    /**
     * Whether a member who joined on a day pays a year's period: joining on or before the due date always does;
     * joining after it does only where the fee takes members in the year they join, and only for that year or later.
     *
     * @param rule     the fee's join rule
     * @param joinDate the day the member joined
     * @param year     the period's year
     * @param dueOn    the period's due date
     * @return true where the member pays
     */
    static boolean pays(DuesJoinRule rule, LocalDate joinDate, int year, LocalDate dueOn) {
        if (!joinDate.isAfter(dueOn)) return true;
        return rule == DuesJoinRule.JOINING_YEAR && joinDate.getYear() <= year;
    }

    private ZoneId zoneOf(int stationId) {
        return StationFormat.timezoneOf(stations.findById(stationId).orElse(null));
    }
}

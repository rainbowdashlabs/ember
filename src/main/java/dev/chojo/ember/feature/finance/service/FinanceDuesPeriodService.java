/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Opens the yearly periods of the standing fees. Each run looks at every active fee on the day it is at the fee's
 * station: once that day has reached the fee's request date of the year and the fee has no period for the year yet,
 * the period opens. A run missed on the request date is made up by the next one within the same year; a period of a
 * year already gone is never opened late.
 *
 * <p>The payers are the members the fee's payers take in when the period opens, each whose join date allows it: on
 * or before the due date, or, where the fee takes members in the year they join, in that year or earlier. A fee that
 * cannot open now, because its partner does not answer or its target takes no dues, is logged and looked at again
 * on the next run; one fee never keeps the others from opening.
 */
@Singleton
public class FinanceDuesPeriodService implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinanceDuesPeriodService.class);
    private static final Duration START_DELAY = Duration.ofMinutes(3);
    private static final Duration INTERVAL = Duration.ofHours(1);

    private final FinanceDuesFeeRepository fees;
    private final FinanceDuesRepository plans;
    private final FinanceDuesService dues;
    private final RestrictionService restrictions;
    private final StationMemberRepository members;
    private final StationRepository stations;

    @Inject
    public FinanceDuesPeriodService(
            FinanceDuesFeeRepository fees,
            FinanceDuesRepository plans,
            FinanceDuesService dues,
            RestrictionService restrictions,
            StationMemberRepository members,
            StationRepository stations) {
        this.fees = fees;
        this.plans = plans;
        this.dues = dues;
        this.restrictions = restrictions;
        this.members = members;
        this.stations = stations;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "finance-dues-periods", Schedule.fixedDelay(START_DELAY, INTERVAL), () -> openDue(Instant.now())));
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
                if (openIfDue(fee, LocalDate.ofInstant(now, zone))) opened++;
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
     * Opens a fee's period of the year a day falls in, once the day has reached the fee's request date, from the
     * fee's first year on, and while the fee has no period for that year.
     *
     * @param fee   the fee; an archived one opens nothing
     * @param today the day it is at the fee's station
     * @return whether the period opened
     */
    boolean openIfDue(FinanceDuesFee fee, LocalDate today) {
        if (!fee.active()) return false;
        int year = today.getYear();
        if (year < fee.firstYear()) return false;
        if (today.isBefore(LocalDate.of(year, fee.requestMonth(), fee.requestDay()))) return false;
        if (plans.hasPeriod(fee.id(), year)) return false;
        var dueOn = LocalDate.of(year, fee.dueMonth(), fee.dueDay());
        return dues.openPeriod(fee, year, payersOf(fee, year, dueOn)).isPresent();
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

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.FinanceTodoCounts;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.time.LocalDate;
import java.util.stream.Collectors;

/**
 * Counts what waits for a member in the finances, for the sidebar and the dashboard: the invoices to sort or to pay
 * soon, the reimbursements to sort, approve or pay, and the open amounts they and the members in their care owe. The
 * invoices are counted in one query over what the member keeps and the reimbursements from one lean read; nothing is
 * counted while the finances are switched off, and the counts of a role stay zero for whoever does not hold it.
 */
@Singleton
public class FinanceTodos {
    private final ModuleAvailability modules;
    private final FinanceAccessService access;
    private final FinanceClaimRepository claims;
    private final FinanceReimbursementService reimbursements;
    private final GuardianPolicy guardians;
    private final StationRepository stations;

    @Inject
    public FinanceTodos(
            ModuleAvailability modules,
            FinanceAccessService access,
            FinanceClaimRepository claims,
            FinanceReimbursementService reimbursements,
            GuardianPolicy guardians,
            StationRepository stations) {
        this.modules = modules;
        this.access = access;
        this.claims = claims;
        this.reimbursements = reimbursements;
        this.guardians = guardians;
        this.stations = stations;
    }

    /**
     * What waits for a member.
     *
     * @param session the member
     * @return the counts, all zero while the finances are switched off
     */
    public FinanceTodoCounts countsOf(StationSession session) {
        int stationId = session.stationId();
        if (!modules.isOn(stationId, StationModule.FINANCE)) return FinanceTodoCounts.NONE;
        int own = claims.countOwedBy(
                stationId, guardians.householdOf(session.member().id()));
        var actor = access.actorOf(session);
        var keptFunds = actor.funds().stream()
                .filter(fund -> fund.access().books())
                .map(fund -> fund.fund().id())
                .collect(Collectors.toSet());
        boolean works = actor.sortsInbox() || !actor.keptAccountIds().isEmpty() || !keptFunds.isEmpty();
        if (!works) return new FinanceTodoCounts(0, 0, own);
        var today = LocalDate.now(
                StationFormat.timezoneOf(stations.findById(stationId).orElse(null)));
        int invoices = claims.countWaitingInvoices(
                stationId,
                actor.sortsInbox(),
                actor.keptAccountIds(),
                keptFunds,
                today.plusDays(FinanceDueNotices.INCOMING_LEAD_DAYS));
        return new FinanceTodoCounts(invoices, reimbursements.waitingCount(stationId, actor), own);
    }
}

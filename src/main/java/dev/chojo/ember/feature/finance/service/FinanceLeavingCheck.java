/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.members.entity.LeavingPoint;
import dev.chojo.ember.feature.members.entity.LeavingPointKind;
import dev.chojo.ember.feature.members.entity.SoleHolding;
import dev.chojo.ember.feature.members.service.FormerMemberCheck;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the finances still hold open for a member about to be marked former: claims they owe or are owed, their
 * reimbursements that still run, and the accounts and funds nobody but them keeps the books of. Kinds and counts show to
 * everybody who may mark the member former; an amount shows only to a reader of every account and fund it comes from,
 * and the amount of a reimbursement not yet sorted to whoever sorts reimbursements.
 */
@Singleton
public class FinanceLeavingCheck implements FormerMemberCheck {
    private final ModuleAvailability modules;
    private final FinanceClaimRepository claims;
    private final FinanceReimbursementRepository reimbursements;
    private final FinanceAccountRepository accounts;
    private final FinanceFundRepository funds;
    private final ReimbursementHandlers handlers;
    private final FinanceAccessService access;

    @Inject
    public FinanceLeavingCheck(
            ModuleAvailability modules,
            FinanceClaimRepository claims,
            FinanceReimbursementRepository reimbursements,
            FinanceAccountRepository accounts,
            FinanceFundRepository funds,
            ReimbursementHandlers handlers,
            FinanceAccessService access) {
        this.modules = modules;
        this.claims = claims;
        this.reimbursements = reimbursements;
        this.accounts = accounts;
        this.funds = funds;
        this.handlers = handlers;
        this.access = access;
    }

    @Override
    public List<LeavingPoint> openPoints(StationSession viewer, int memberId) {
        int stationId = viewer.stationId();
        if (!modules.isOn(stationId, StationModule.FINANCE)) return List.of();
        var reach = access.reachOf(viewer);
        boolean sorts = access.sortsInbox(viewer);
        List<LeavingPoint> points = new ArrayList<>();
        var open = claims.openOfMember(stationId, memberId);
        if (!open.isEmpty()) {
            boolean readsAll = open.stream().allMatch(claim -> reads(reach, claim));
            long cents = open.stream().mapToLong(FinanceClaim::openCents).sum();
            points.add(new LeavingPoint(LeavingPointKind.OPEN_CLAIMS, open.size(), readsAll ? cents : null, null));
        }
        var running = runningOf(stationId, memberId);
        if (!running.isEmpty()) {
            boolean readsAll = running.stream().allMatch(reimbursement -> reads(reach, sorts, reimbursement));
            long cents = running.stream()
                    .mapToLong(FinanceReimbursement::amountCents)
                    .sum();
            points.add(new LeavingPoint(
                    LeavingPointKind.RUNNING_REIMBURSEMENTS, running.size(), readsAll ? cents : null, null));
        }
        var holdings = soleHoldings(stationId, memberId);
        if (!holdings.isEmpty()) {
            var accountNames = accountNames(stationId);
            holdings.forEach(holding -> points.add(soleKeeperPoint(accountNames, holding)));
        }
        return List.copyOf(points);
    }

    @Override
    public List<SoleHolding> soleHoldings(int stationId, int memberId) {
        if (!modules.isOn(stationId, StationModule.FINANCE)) return List.of();
        var keepers = handlers.keepers(stationId);
        List<SoleHolding> holdings = new ArrayList<>();
        for (FinanceAccount account : accounts.findByStation(stationId)) {
            if (!account.archived() && keptOnlyBy(keepers.byAccount(), account.id(), memberId)) {
                holdings.add(new SoleHolding(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, account.id()));
            }
        }
        for (FinanceFund fund : funds.findByStation(stationId)) {
            if (!fund.archived()
                    && keptOnlyBy(keepers.byFund(), fund.id(), memberId)
                    && ReimbursementHandlers.keepersFor(keepers.byAccount(), fund.accountId(), memberId)
                            .isEmpty()) {
                holdings.add(new SoleHolding(RestrictionType.FINANCE_FUND_BOOKKEEPERS, fund.id()));
            }
        }
        return List.copyOf(holdings);
    }

    /**
     * The reimbursements of a member that still run.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the reimbursements
     */
    List<FinanceReimbursement> runningOf(int stationId, int memberId) {
        return reimbursements.findByMember(stationId, memberId).stream()
                .filter(FinanceReimbursement::running)
                .toList();
    }

    private LeavingPoint soleKeeperPoint(Map<Integer, String> accountNames, SoleHolding holding) {
        var kind = holding.type() == RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS
                ? LeavingPointKind.SOLE_ACCOUNT_KEEPER
                : LeavingPointKind.SOLE_FUND_KEEPER;
        return new LeavingPoint(kind, 1, null, holdingName(accountNames, holding));
    }

    /**
     * The name of an account or fund held alone: the account's name, or a fund's name with its account's.
     *
     * @param accountNames the names of the station's accounts, as {@link #accountNames(int)} reads them
     * @param holding      the account or fund held alone
     * @return the name, null for one that is not there
     */
    @Nullable
    String holdingName(Map<Integer, String> accountNames, SoleHolding holding) {
        if (holding.type() == RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS) return accountNames.get(holding.entityId());
        var fund = funds.findById(holding.entityId()).orElse(null);
        if (fund == null) return null;
        String account = accountNames.get(fund.accountId());
        return account == null ? fund.name() : fund.name() + " (" + account + ")";
    }

    /**
     * The names of a station's accounts.
     *
     * @param stationId the station
     * @return the names by account id
     */
    Map<Integer, String> accountNames(int stationId) {
        var names = new HashMap<Integer, String>();
        accounts.findByStation(stationId).forEach(account -> names.put(account.id(), account.name()));
        return names;
    }

    private static boolean keptOnlyBy(Map<Integer, List<Integer>> keepers, int id, int memberId) {
        var named = keepers.getOrDefault(id, List.of());
        return named.contains(memberId) && named.stream().allMatch(keeper -> keeper == memberId);
    }

    private static boolean reads(FinanceReach reach, FinanceClaim claim) {
        Integer accountId = claim.accountId();
        return accountId != null && reach.reads(accountId, claim.fundId());
    }

    private static boolean reads(FinanceReach reach, boolean sorts, FinanceReimbursement reimbursement) {
        Integer accountId = reimbursement.accountId();
        return accountId == null ? sorts : reach.reads(accountId, reimbursement.fundId());
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceChecklist;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceOnboardingRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Starting a station's finances. Finance starts switched off; the first time a station switches it on, its Team
 * type is granted to request reimbursements, as an ordinary added permission the station can take away again. The
 * checklist then shows what is still to set up.
 *
 * <p>A station that keeps its money only on an account a partner shares with it has no holder or account of its own
 * to set up: the shared account counts for both, while a station with accounts of its own still needs a complete
 * holder; and one shared to manage needs a Kassenwart of the station like an
 * own account does. A Kassenwart counts only as a current member the account's bookkeepers take in, so an empty
 * group or a member who left keeps the step open.
 */
@Singleton
public class FinanceOnboardingService {
    private static final Logger log = LoggerFactory.getLogger(FinanceOnboardingService.class);

    private final FinanceOnboardingRepository onboarding;
    private final FinanceAccountRepository accounts;
    private final FinancePartnerRepository partners;
    private final ReimbursementHandlers handlers;
    private final RestrictionService restrictions;

    @Inject
    public FinanceOnboardingService(
            FinanceOnboardingRepository onboarding,
            FinanceAccountRepository accounts,
            FinancePartnerRepository partners,
            ReimbursementHandlers handlers,
            RestrictionService restrictions) {
        this.onboarding = onboarding;
        this.accounts = accounts;
        this.partners = partners;
        this.handlers = handlers;
        this.restrictions = restrictions;
    }

    /**
     * Grants the station's Team type to request reimbursements, unless the station switched finance on before.
     *
     * @param stationId the station that switched finance on
     */
    public void switchedOn(int stationId) {
        if (onboarding.grantOnFirstSwitchOn(stationId)) {
            log.info(
                    "Station {} switched finance on for the first time; its Team may request reimbursements",
                    stationId);
        }
    }

    /**
     * Which steps of the finance setup the station has done.
     *
     * @param stationId the station
     * @return a mark per step
     */
    public FinanceChecklist checklist(int stationId) {
        List<Integer> own = accounts.findByStation(stationId).stream()
                .filter(account -> !account.archived())
                .map(FinanceAccount::id)
                .toList();
        List<FinancePartnerAccount> shared = partners.accountsOf(stationId);
        boolean anyAccount = !own.isEmpty() || !shared.isEmpty();
        var ownKeepers = handlers.bookkeepers(stationId);
        boolean ownKept = own.stream()
                .allMatch(id -> !ownKeepers.getOrDefault(id, List.of()).isEmpty());
        return new FinanceChecklist(
                onboarding.hasCompleteHolder(stationId) || (own.isEmpty() && !shared.isEmpty()),
                anyAccount,
                anyAccount && ownKept && sharedKept(stationId, shared),
                onboarding.grantsReimburse(stationId));
    }

    private boolean sharedKept(int stationId, List<FinancePartnerAccount> shared) {
        Map<Integer, RestrictionAudience> named = new HashMap<>();
        for (var account : shared) {
            if (!account.level().books()) continue;
            var audience = restrictions.audienceOf(RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS, account.id());
            if (audience.namesNobody()) return false;
            named.put(account.id(), audience);
        }
        return restrictions.membersIn(stationId, named).values().stream().noneMatch(List::isEmpty);
    }
}

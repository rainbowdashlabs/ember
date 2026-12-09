/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.service.FederationDisplayNames;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAccountShare;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.FinanceSharePartner;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

/**
 * What a station shares of its finances with its federation partners, set up by the people who set up its
 * finances: an account shared with a partner station as viewer or manager, and a budget given to a partner
 * station. Sharing is offered only with an active pair that has the finances switched on; switching them off or
 * pausing the pair ends every partner's access at once, without anything to undo here.
 *
 * <p>The station sees which partner has access, never which of the partner's people: those the partner names
 * itself. What the partners' people change is recorded and shown to the readers of the account.
 */
@Singleton
public class FinanceShareService {
    private static final Logger log = LoggerFactory.getLogger(FinanceShareService.class);

    private final FinanceShareRepository shares;
    private final FinanceChangeLog changes;
    private final FederationService federation;
    private final StationRepository stations;
    private final Provider<ForwardedReimbursements> forwarded;

    @Inject
    public FinanceShareService(
            FinanceShareRepository shares,
            FederationService federation,
            StationRepository stations,
            FinanceChangeLog changes,
            Provider<ForwardedReimbursements> forwarded) {
        this.shares = shares;
        this.changes = changes;
        this.federation = federation;
        this.stations = stations;
        this.forwarded = forwarded;
    }

    /**
     * The partner stations a station can share its finances with.
     *
     * @param stationId the station
     * @return the active pairs with the finances switched on, by name
     */
    public List<FinanceSharePartner> partners(int stationId) {
        return federation.findPartners(stationId).stream()
                .filter(this::sharesFinances)
                .map(partner -> new FinanceSharePartner(
                        partner.id(),
                        partner.partnerStationId(),
                        FederationDisplayNames.partnerName(
                                stations, partner, partner.partnerStationId().toString())))
                .sorted((first, second) -> first.name().compareToIgnoreCase(second.name()))
                .toList();
    }

    /**
     * Who an account is shared with.
     *
     * @param account the account, already known to be at the caller's station
     * @return the shares
     */
    public List<FinanceAccountShare> sharesOf(FinanceAccount account) {
        return shares.sharesOf(account.id());
    }

    /**
     * Shares an account with a partner station, or changes how far. Lowered to reading, the reimbursements the partner
     * station forwarded to it go back to it unless they are approved.
     *
     * @param account   the account, already known to be at the caller's station
     * @param partnerId the station's partner row
     * @param level     how far
     * @param actor     who shares it
     * @return who the account is shared with now
     */
    public List<FinanceAccountShare> share(
            FinanceAccount account, int partnerId, FinanceShareLevel level, ChangeActor actor) {
        requireSharingPartner(account.stationId(), partnerId);
        Transactions.run(() -> {
            shares.share(account.id(), partnerId, level);
            changes.record(
                    actor,
                    shareEntry(account.stationId(), account.id(), null, partnerId, ChangeAction.CHANGED)
                            .fields(null, Map.of("level", level.name())));
        });
        log.info("Shared finance account {} with partner {} as {}", account.id(), partnerId, level);
        if (!level.books()) forwarded.get().shareEnded(partnerId, actor);
        return shares.sharesOf(account.id());
    }

    /**
     * Stops sharing an account with a partner station. Its people lose the access at once, and the reimbursements
     * the partner station forwarded to the account go back to it unless they are approved.
     *
     * @param account   the account, already known to be at the caller's station
     * @param partnerId the station's partner row
     * @param actor     who stops sharing it
     * @return who the account is shared with now
     */
    public List<FinanceAccountShare> unshare(FinanceAccount account, int partnerId, ChangeActor actor) {
        if (shares.unshare(account.id(), partnerId)) {
            changes.record(actor, shareEntry(account.stationId(), account.id(), null, partnerId, ChangeAction.DELETED));
            log.info("Stopped sharing finance account {} with partner {}", account.id(), partnerId);
            forwarded.get().shareEnded(partnerId, actor);
        }
        return shares.sharesOf(account.id());
    }

    /**
     * Who a fund is shared with on its own.
     *
     * @param fund the fund, already known to be at the caller's station
     * @return the shares
     */
    public List<FinanceAccountShare> sharesOfFund(FinanceFund fund) {
        return shares.sharesOfFund(fund.id());
    }

    /**
     * Shares one fund of an account with a partner station, or changes how far. The partner reaches that fund
     * only, never the rest of the account. Lowered to reading, the reimbursements the partner station forwarded to it
     * go back to it unless they are approved.
     *
     * @param stationId the caller's station, which keeps the account
     * @param fund      the fund, already known to be at the caller's station
     * @param partnerId the station's partner row
     * @param level     how far
     * @param actor     who shares it
     * @return who the fund is shared with now
     */
    public List<FinanceAccountShare> shareFund(
            int stationId, FinanceFund fund, int partnerId, FinanceShareLevel level, ChangeActor actor) {
        requireSharingPartner(stationId, partnerId);
        Transactions.run(() -> {
            shares.shareFund(fund.id(), partnerId, level);
            changes.record(
                    actor,
                    shareEntry(stationId, fund.accountId(), fund.id(), partnerId, ChangeAction.CHANGED)
                            .fields(null, Map.of("level", level.name())));
        });
        log.info("Shared fund {} with partner {} as {}", fund.id(), partnerId, level);
        if (!level.books()) forwarded.get().shareEnded(partnerId, actor);
        return shares.sharesOfFund(fund.id());
    }

    /**
     * Stops sharing a fund with a partner station. Its people lose the access at once, and the reimbursements the
     * partner station forwarded to the fund go back to it unless they are approved.
     *
     * @param fund      the fund, already known to be at the caller's station
     * @param stationId the caller's station, which keeps the account
     * @param fund      the fund
     * @param partnerId the station's partner row
     * @param actor     who stops sharing it
     * @return who the fund is shared with now
     */
    public List<FinanceAccountShare> unshareFund(int stationId, FinanceFund fund, int partnerId, ChangeActor actor) {
        if (shares.unshareFund(fund.id(), partnerId)) {
            changes.record(actor, shareEntry(stationId, fund.accountId(), fund.id(), partnerId, ChangeAction.DELETED));
            log.info("Stopped sharing fund {} with partner {}", fund.id(), partnerId);
            forwarded.get().shareEnded(partnerId, actor);
        }
        return shares.sharesOfFund(fund.id());
    }

    /**
     * Which partner stations a budget is given to.
     *
     * @param budget the budget, already known to be at the caller's station
     * @return the station's partner rows
     */
    public List<Integer> givenTo(FinanceBudget budget) {
        return shares.givenTo(budget.id());
    }

    /**
     * Gives a budget to the partner stations named and takes it from every other. The people each partner names
     * own it from then on.
     *
     * @param budget     the budget, already known to be at the caller's station
     * @param partnerIds the station's partner rows
     * @param actor      who gives it
     * @return the partner rows it is given to now
     */
    public List<Integer> give(FinanceBudget budget, List<Integer> partnerIds, ChangeActor actor) {
        var distinct = partnerIds.stream().distinct().toList();
        distinct.forEach(partnerId -> requireSharingPartner(budget.stationId(), partnerId));
        Transactions.run(() -> {
            var before = shares.givenTo(budget.id());
            shares.setGiven(budget.id(), distinct);
            for (int partnerId : distinct) {
                if (!before.contains(partnerId)) {
                    changes.record(actor, givenEntry(budget, partnerId, ChangeAction.CREATED));
                }
            }
            for (int partnerId : before) {
                if (!distinct.contains(partnerId)) {
                    changes.record(actor, givenEntry(budget, partnerId, ChangeAction.DELETED));
                }
            }
        });
        log.info("Gave finance budget {} to {} partner station(s)", budget.id(), distinct.size());
        return shares.givenTo(budget.id());
    }

    private ChangeEntry shareEntry(
            int stationId, int accountId, @Nullable Integer fundId, int partnerId, ChangeAction action) {
        return ChangeEntry.of(stationId, ChangeSubject.SHARE, partnerId, action, partnerName(partnerId))
                .on(accountId, fundId);
    }

    private String partnerName(int partnerId) {
        return federation
                .findPartner(partnerId)
                .map(partner -> FederationDisplayNames.partnerName(
                        stations, partner, partner.partnerStationId().toString()))
                .orElse("#" + partnerId);
    }

    private ChangeEntry givenEntry(FinanceBudget budget, int partnerId, ChangeAction action) {
        return ChangeEntry.of(budget.stationId(), ChangeSubject.SHARE, partnerId, action, partnerName(partnerId))
                .on(budget.accountId(), budget.fundId())
                .onBudget(budget.id());
    }

    private void requireSharingPartner(int stationId, int partnerId) {
        var partner = federation
                .findPartner(partnerId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.SHARE_PARTNER_NOT_HERE::raise);
        if (!sharesFinances(partner)) throw FinanceRefusal.SHARE_CAPABILITY_OFF.raise();
    }

    private boolean sharesFinances(FederationPartner partner) {
        return partner.status() == FederationPartner.FederationStatus.ACTIVE
                && federation.hasCapability(partner, CapabilityType.FINANCE_SHARE, Direction.EXPORT);
    }
}

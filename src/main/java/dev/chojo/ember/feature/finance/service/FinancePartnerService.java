/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.service.FederationDisplayNames;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.FinanceGivenBudgetSetup;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAccount;
import dev.chojo.ember.feature.finance.entity.FinanceReachedPartnerAccount;
import dev.chojo.ember.feature.finance.entity.FinanceSharedAccountSetup;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteGivenBudget;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The accounts partner stations share with this station and the budgets they give to it, as this station sees
 * them, and which of its own people it lets in.
 *
 * <p>The keeping station decides what it shares and how far; this station decides who of its people read a
 * shared account, who keep its books where it is shared as manager, and who own a given budget. Those are named
 * with the same audiences as on an own account and need the finance management permission here. Nothing about
 * the people reaches the keeping station but the name of whoever writes.
 *
 * <p>What is shared is noted as the partners list it, each time the people who set up the finances look; an
 * account or a budget the partner no longer lists is forgotten with the people named for it. A partner that does
 * not answer keeps what was noted of it. Access ends at once wherever the keeping station stops sharing: it
 * refuses every request, whatever is noted here.
 */
@Singleton
public class FinancePartnerService {
    private final FinancePartnerRepository partners;
    private final FederationService federation;
    private final FederationFanout fanout;
    private final FederationTransport transport;
    private final RestrictionService restrictions;
    private final StationRepository stations;

    @Inject
    public FinancePartnerService(
            FinancePartnerRepository partners,
            FederationService federation,
            FederationFanout fanout,
            FederationTransport transport,
            RestrictionService restrictions,
            StationRepository stations) {
        this.partners = partners;
        this.federation = federation;
        this.fanout = fanout;
        this.transport = transport;
        this.restrictions = restrictions;
        this.stations = stations;
    }

    /**
     * A shared account a member reaches, with the partner keeping it.
     *
     * @param partner the station's partner row of the station keeping the account
     * @param account the account as noted here
     * @param access  what the member may do on it, never {@link AccountAccess#NONE}
     */
    public record Reached(FederationPartner partner, FinancePartnerAccount account, AccountAccess access) {}

    /**
     * Asks every partner sharing its finances what it shares with this station and notes it.
     *
     * @param stationId the station
     */
    public void refresh(int stationId) {
        var sharing = sharingPartners(stationId);
        var accounts = fanout.fanOut(
                sharing,
                partner -> List.of(new Listed(
                        partner,
                        transport.getList(partner, RemoteFinanceRoutes.LIST_ACCOUNTS.at(), RemoteFinanceAccount.class),
                        transport.getList(
                                partner, RemoteFinanceRoutes.LIST_GIVEN_BUDGETS.at(), RemoteGivenBudget.class))));
        Transactions.run(() -> {
            for (var listed : accounts.items()) {
                var partner = listed.partner();
                for (var account : listed.accounts()) {
                    partners.noteAccount(
                            stationId,
                            partner.id(),
                            account.uid(),
                            account.name(),
                            account.level(),
                            account.iban(),
                            account.bic(),
                            Objects.requireNonNullElse(account.holderName(), ""));
                }
                partners.forgetAccountsBut(
                        partner.id(),
                        listed.accounts().stream()
                                .map(RemoteFinanceAccount::uid)
                                .toList());
                for (var budget : listed.budgets()) {
                    partners.noteBudget(stationId, partner.id(), budget.id(), budget.name());
                }
                partners.forgetBudgetsBut(
                        partner.id(),
                        listed.budgets().stream().map(RemoteGivenBudget::id).toList());
            }
        });
    }

    private record Listed(
            FederationPartner partner, List<RemoteFinanceAccount> accounts, List<RemoteGivenBudget> budgets) {}

    /**
     * The shared accounts of a station with the people named for them, after asking the partners afresh.
     *
     * @param stationId the station
     * @return the accounts, by name
     */
    public List<FinanceSharedAccountSetup> sharedAccounts(int stationId) {
        refresh(stationId);
        var names = partnerNames(stationId);
        return partners.accountsOf(stationId).stream()
                .filter(account -> names.containsKey(account.partnerId()))
                .map(account -> new FinanceSharedAccountSetup(
                        account.id(),
                        stationUidOf(account.partnerId()),
                        names.get(account.partnerId()),
                        account.remoteUid(),
                        account.name(),
                        account.level(),
                        restrictions.audienceOf(RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS, account.id()),
                        restrictions.audienceOf(RestrictionType.FINANCE_PARTNER_ACCOUNT_VIEWERS, account.id())))
                .toList();
    }

    /**
     * Names who of the station keeps the books of a shared account and who reads it. Bookkeepers are kept only
     * on an account shared as manager.
     *
     * @param stationId   the station
     * @param accountId   the shared account at the station
     * @param bookkeepers who keeps its books
     * @param viewers     who reads it
     */
    public void setRoles(
            int stationId,
            int accountId,
            @Nullable RestrictionAudience bookkeepers,
            @Nullable RestrictionAudience viewers) {
        var account = partners.findAccount(accountId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.SHARED_ACCOUNT_NOT_HERE::raise);
        var keepers = bookkeepers == null ? RestrictionAudience.empty() : bookkeepers.distinct();
        var readers = viewers == null ? RestrictionAudience.empty() : viewers.distinct();
        if (!restrictions.ofStation(stationId, keepers) || !restrictions.ofStation(stationId, readers)) {
            throw FinanceRefusal.ACCOUNT_AUDIENCE_ELSEWHERE.raise();
        }
        Transactions.run(() -> {
            restrictions.setAudience(RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS, account.id(), keepers);
            restrictions.setAudience(RestrictionType.FINANCE_PARTNER_ACCOUNT_VIEWERS, account.id(), readers);
        });
    }

    /**
     * The budgets partner stations give to a station with the owners named for them, after asking afresh.
     *
     * @param stationId the station
     * @return the budgets, by name
     */
    public List<FinanceGivenBudgetSetup> givenBudgets(int stationId) {
        refresh(stationId);
        var names = partnerNames(stationId);
        return partners.budgetsOf(stationId).stream()
                .filter(budget -> names.containsKey(budget.partnerId()))
                .map(budget -> new FinanceGivenBudgetSetup(
                        budget.id(),
                        stationUidOf(budget.partnerId()),
                        names.get(budget.partnerId()),
                        budget.remoteBudgetId(),
                        budget.name(),
                        restrictions.audienceOf(RestrictionType.FINANCE_PARTNER_BUDGET_OWNERS, budget.id())))
                .toList();
    }

    /**
     * Names who of the station owns a budget a partner station gives to it.
     *
     * @param stationId the station
     * @param budgetId  the given budget at the station
     * @param owners    who owns it
     */
    public void setOwners(int stationId, int budgetId, @Nullable RestrictionAudience owners) {
        var budget = partners.findBudget(budgetId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.PARTNER_BUDGET_NOT_HERE::raise);
        var named = owners == null ? RestrictionAudience.empty() : owners.distinct();
        if (!restrictions.ofStation(stationId, named)) throw FinanceRefusal.BUDGET_OWNERS_ELSEWHERE.raise();
        restrictions.setAudience(RestrictionType.FINANCE_PARTNER_BUDGET_OWNERS, budget.id(), named);
    }

    /**
     * The shared accounts a member reaches, of partners that still share their finances.
     *
     * @param session the member
     * @return the accounts with their partner and access, by name
     */
    public List<Reached> reached(StationSession session) {
        return reached(session, sharingPartners(session.stationId()));
    }

    /**
     * The shared accounts a member reaches, of the partners given as still sharing their finances, for a caller
     * that already worked them out.
     *
     * @param session the member
     * @param sharingPartners the partners sharing their finances with the member's station
     * @return the accounts with their partner and access, by name
     */
    public List<Reached> reached(StationSession session, List<FederationPartner> sharingPartners) {
        var sharing = new HashMap<Integer, FederationPartner>();
        sharingPartners.forEach(partner -> sharing.put(partner.id(), partner));
        return partners.reachedBy(session.stationId(), session.member().id()).stream()
                .filter(reached -> sharing.containsKey(reached.account().partnerId()))
                .map(reached ->
                        new Reached(sharing.get(reached.account().partnerId()), reached.account(), reached.access()))
                .toList();
    }

    /**
     * A shared account a member reaches.
     *
     * @param session    the member
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the account with its partner and the member's access
     */
    public Reached require(StationSession session, UUID stationUid, UUID accountUid) {
        var partner = sharingPartners(session.stationId()).stream()
                .filter(each -> each.partnerStationId().equals(stationUid))
                .findFirst()
                .orElseThrow(FinanceRefusal.SHARED_ACCOUNT_NOT_HERE::raise);
        return partners.reachedBy(session.stationId(), session.member().id(), partner.id(), accountUid)
                .map(reached -> new Reached(partner, reached.account(), reached.access()))
                .orElseThrow(FinanceRefusal.SHARED_ACCOUNT_NOT_HERE::raise);
    }

    /**
     * A shared account whose books a member keeps.
     *
     * @param session    the member
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the account with its partner
     */
    public Reached requireBookkeeper(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = require(session, stationUid, accountUid);
        if (!reached.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        return reached;
    }

    /**
     * A partner station sharing its finances with this station.
     *
     * @param stationId  the station
     * @param stationUid the partner station
     * @return the station's partner row of it
     */
    public FederationPartner requireSharingPartner(int stationId, UUID stationUid) {
        return sharingPartners(stationId).stream()
                .filter(partner -> partner.partnerStationId().equals(stationUid))
                .findFirst()
                .orElseThrow(FinanceRefusal.FINANCE_NOT_SHARED::raise);
    }

    /**
     * The budgets a partner station gives to this station that a member owns.
     *
     * @param partner  the station's partner row
     * @param memberId the member
     * @return the budgets' ids at the partner station
     */
    public List<Integer> ownedBudgets(FederationPartner partner, int memberId) {
        return partners.ownedRemoteBudgets(partner.id(), memberId);
    }

    /**
     * The partner stations sharing their finances with a station: active pairs with the finances switched on.
     *
     * @param stationId the station
     * @return the partners
     */
    public List<FederationPartner> sharingPartners(int stationId) {
        return federation.findPartners(stationId).stream()
                .filter(partner -> partner.status() == FederationPartner.FederationStatus.ACTIVE)
                .filter(partner -> federation.hasCapability(partner, CapabilityType.FINANCE_SHARE, Direction.IMPORT))
                .toList();
    }

    /**
     * The name of a partner station.
     *
     * @param partner the partner row
     * @return its name, or its identity where no name is known
     */
    public String nameOf(FederationPartner partner) {
        return FederationDisplayNames.partnerName(
                stations, partner, partner.partnerStationId().toString());
    }

    /**
     * The shared accounts a member reaches, as this station knows them, without asking the partners.
     *
     * @param session the member
     * @return the accounts with the member's access
     */
    public List<FinanceReachedPartnerAccount> reachedAccounts(StationSession session) {
        return reached(session).stream()
                .map(reached -> new FinanceReachedPartnerAccount(
                        reached.account().id(),
                        reached.partner().partnerStationId(),
                        nameOf(reached.partner()),
                        reached.account().remoteUid(),
                        reached.account().name(),
                        reached.access()))
                .toList();
    }

    private Map<Integer, String> partnerNames(int stationId) {
        var names = new HashMap<Integer, String>();
        sharingPartners(stationId).forEach(partner -> names.put(partner.id(), nameOf(partner)));
        return names;
    }

    private UUID stationUidOf(int partnerId) {
        return federation.findPartner(partnerId).orElseThrow().partnerStationId();
    }
}

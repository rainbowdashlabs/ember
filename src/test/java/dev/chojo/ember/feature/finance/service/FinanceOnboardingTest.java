/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.service.AccountInviteService;
import dev.chojo.ember.feature.account.service.AuthService;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federationgroup.transport.GroupDeparture;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceChecklist;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.handler.FinanceSwitchedOnHandler;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceOnboardingRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.members.service.StationMemberInviteService;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Finance starts switched off on a new station, the first switch-on grants the Team type to request reimbursements
 * once, and the checklist marks what is set up.
 */
class FinanceOnboardingTest extends RepositoryTestBase {
    private static final FinanceOnboardingRepository onboardingRepo = new FinanceOnboardingRepository();
    private static final FinancePartnerRepository partnerRepo = new FinancePartnerRepository();
    private static StationService stations;
    private static FinanceSetupService setup;
    private static FinanceOnboardingService onboarding;

    private final List<Integer> created = new ArrayList<>();
    private final List<Integer> accounts = new ArrayList<>();
    private Station station;

    @BeforeAll
    static void wire() {
        var financeAccounts = new FinanceAccountRepository();
        onboarding = new FinanceOnboardingService(
                onboardingRepo,
                financeAccounts,
                partnerRepo,
                new ReimbursementHandlers(financeAccounts, new FinanceFundRepository(), restrictionService),
                restrictionService);
        var bus = new DomainEventBus(Set.of(new FinanceSwitchedOnHandler(() -> onboarding)));
        stations = new StationService(
                stationRepo,
                stationMemberRepo,
                accountRepo,
                mock(FederationService.class),
                new StationMemberInviteService(
                        stationMemberRepo,
                        newGroupMemberships(),
                        new AccountInviteService(accountRepo, mock(AuthService.class)),
                        TestAccountLinks.service(accountRepo, stationRepo, stationMemberRepo),
                        new DomainEventBus(Set.of())),
                clusterRepo,
                new ModuleAvailability(stationRepo, clusterRepo),
                bus,
                mock(GroupDeparture.class));
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                new FinanceAccountRepository(),
                new FinanceBookingRepository(),
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
    }

    @BeforeEach
    void createStation() {
        station = stations.create("Onboarding Station");
        created.add(station.id());
    }

    @AfterEach
    void cleanup() {
        created.forEach(stationRepo::delete);
        accounts.forEach(accountRepo::delete);
        created.clear();
        accounts.clear();
    }

    /** A new station starts without finance and with nothing granted; every other module is on. */
    @Test
    void aNewStationStartsWithoutFinance() {
        assertEquals(Set.of(StationModule.FINANCE), stations.findDisabledModules(station.id()));
        assertFalse(stations.isModuleEnabled(station.id(), StationModule.FINANCE));
        assertFalse(onboardingRepo.wasGranted(station.id()));
        assertTrue(teamPermissions(station.id()).isEmpty());
    }

    /** A station created with a manager starts without finance as well. */
    @Test
    void aStationCreatedWithAManagerStartsWithoutFinance() {
        var account = accountRepo.create("onboarding-manager@test.com", "Mia", "Manager");
        accounts.add(account.id());
        var withManager = stations.createWithManager("Onboarding Managed", account.email());
        created.add(withManager.id());

        assertEquals(Set.of(StationModule.FINANCE), stations.findDisabledModules(withManager.id()));
    }

    /** Switching finance on grants the Team type to request reimbursements and records it. */
    @Test
    void theFirstSwitchOnGrantsTheTeam() {
        stations.setModuleDisabled(station.id(), StationModule.FINANCE, false);

        assertTrue(stations.isModuleEnabled(station.id(), StationModule.FINANCE));
        assertEquals(List.of(StationPermission.FINANCE_REIMBURSE.name()), teamPermissions(station.id()));
        assertTrue(onboardingRepo.wasGranted(station.id()));
    }

    /** The setup wizard switches all modules at once and grants the same way. */
    @Test
    void theWizardGrantsTheTeamToo() {
        stations.setDisabledModules(station.id(), EnumSet.of(StationModule.QUIZ));

        assertEquals(List.of(StationPermission.FINANCE_REIMBURSE.name()), teamPermissions(station.id()));
    }

    /** A grant the station took away stays away when finance is switched off and on again. */
    @Test
    void aRemovedGrantIsNotGivenAgain() {
        stations.setModuleDisabled(station.id(), StationModule.FINANCE, false);
        stationMemberRepo.setUserTypePermissions(station.id(), StationUserType.TEAM, List.of());

        stations.setModuleDisabled(station.id(), StationModule.FINANCE, true);
        stations.setModuleDisabled(station.id(), StationModule.FINANCE, false);
        stations.setDisabledModules(station.id(), EnumSet.of(StationModule.FINANCE));
        stations.setDisabledModules(station.id(), Set.of());

        assertTrue(teamPermissions(station.id()).isEmpty());
    }

    /** Switching another module on, or finance on while it is on already, grants nothing. */
    @Test
    void otherModulesGrantNothing() {
        stations.setModuleDisabled(station.id(), StationModule.QUIZ, true);
        stations.setModuleDisabled(station.id(), StationModule.QUIZ, false);

        assertTrue(teamPermissions(station.id()).isEmpty());
        assertFalse(onboardingRepo.wasGranted(station.id()));
    }

    /** A station switched on before, like the demo stations, is not granted when switched on later. */
    @Test
    void aStationMarkedGrantedIsNotGranted() {
        onboardingRepo.markGranted(station.id());

        stations.setModuleDisabled(station.id(), StationModule.FINANCE, false);

        assertTrue(teamPermissions(station.id()).isEmpty());
    }

    /**
     * The checklist marks each step once it is done: a holder with address and exemption data, an account, somebody
     * keeping the books of every account, and somebody granted to request reimbursements.
     */
    @Test
    void theChecklistFollowsTheSetup() {
        assertEquals(new FinanceChecklist(false, false, false, false), onboarding.checklist(station.id()));

        var bare = setup.createHolder(
                station.id(),
                new HolderDraft("Kasse", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        assertFalse(onboarding.checklist(station.id()).holder());
        var holder = setup.updateHolder(
                bare.id(),
                new HolderDraft(
                        "Kasse",
                        "Musterweg 1, 12345 Musterstadt",
                        "12/345/67890",
                        "Finanzamt Musterstadt",
                        ExemptionKind.EXEMPTION_NOTICE,
                        LocalDate.of(2025, 3, 1),
                        2022,
                        2024,
                        "Jugendhilfe",
                        "Kim Kasse",
                        null),
                SYSTEM_ACTOR);
        assertTrue(onboarding.checklist(station.id()).holder());

        var account = accountRepo.create("onboarding-keeper@test.com", "Kai", "Keeper");
        accounts.add(account.id());
        var keeper = stationMemberRepo.create(station.id(), account.id());
        setup.createAccount(
                station.id(),
                new AccountDraft(holder.id(), "Bar", AccountKind.CASH, null, null, null, false),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(keeper.id()), RestrictionMode.AND),
                RestrictionAudience.empty(),
                SYSTEM_ACTOR);
        assertEquals(new FinanceChecklist(true, true, true, false), onboarding.checklist(station.id()));

        var emptyGroup = memberGroupRepo.create(station.id(), "Kassenprüfung");
        var unkept = setup.createAccount(
                station.id(),
                new AccountDraft(holder.id(), "Spenden", AccountKind.CASH, null, null, null, false),
                new RestrictionAudience(List.of(), List.of(emptyGroup.id()), List.of(), List.of(), RestrictionMode.AND),
                RestrictionAudience.empty(),
                SYSTEM_ACTOR);
        assertFalse(onboarding.checklist(station.id()).bookkeepers(), "an empty group keeps no books");
        stationMemberRepo.setFormer(keeper.id(), true);
        setup.setArchived(unkept.account().id(), true, SYSTEM_ACTOR);
        assertFalse(onboarding.checklist(station.id()).bookkeepers(), "a member who left keeps no books");
        stationMemberRepo.setFormer(keeper.id(), false);
        assertTrue(onboarding.checklist(station.id()).bookkeepers());

        stations.setModuleDisabled(station.id(), StationModule.FINANCE, false);
        assertEquals(new FinanceChecklist(true, true, true, true), onboarding.checklist(station.id()));
    }

    /**
     * An organisation keeping its money on an account a partner shares with it has its holder and account through
     * the share; one shared to manage needs a Kassenwart of its own people, one shared to read needs none.
     */
    @Test
    void aSharedAccountCountsForHolderAndAccount() {
        var partner = new FederationRepository().createPartner(station.id(), UUID.randomUUID(), null, null, null);
        partnerRepo.noteAccount(
                station.id(), partner.id(), UUID.randomUUID(), "Vereinskonto", FinanceShareLevel.VIEWER);
        assertEquals(new FinanceChecklist(true, true, true, false), onboarding.checklist(station.id()));

        var managed = partnerRepo.noteAccount(
                station.id(), partner.id(), UUID.randomUUID(), "Jugendkonto", FinanceShareLevel.MANAGER);
        assertFalse(onboarding.checklist(station.id()).bookkeepers());

        var bare = setup.createHolder(
                station.id(),
                new HolderDraft("Kasse", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        setup.createAccount(
                station.id(),
                new AccountDraft(bare.id(), "Bar", AccountKind.CASH, null, null, null, false),
                RestrictionAudience.empty(),
                RestrictionAudience.empty(),
                SYSTEM_ACTOR);
        assertFalse(
                onboarding.checklist(station.id()).holder(),
                "an own account with a bare holder needs that holder completed, share or not");
        setup.setArchived(setup.accounts(station.id()).getFirst().account().id(), true, SYSTEM_ACTOR);

        var account = accountRepo.create("onboarding-shared@test.com", "Sina", "Shared");
        accounts.add(account.id());
        var keeper = stationMemberRepo.create(station.id(), account.id());
        restrictionService.setAudience(
                RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS,
                managed.id(),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(keeper.id()), RestrictionMode.AND));
        assertTrue(onboarding.checklist(station.id()).bookkeepers());
    }

    private static List<String> teamPermissions(int stationId) {
        return stationMemberRepo.findUserTypePermissions(stationId, StationUserType.TEAM).stream()
                .map(permission -> permission.permission().name())
                .toList();
    }
}

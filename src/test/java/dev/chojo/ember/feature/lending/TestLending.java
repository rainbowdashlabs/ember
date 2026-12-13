/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.BorrowedGearService;
import dev.chojo.ember.feature.inventory.service.InventorySearchService;
import dev.chojo.ember.feature.inventory.service.ItemCustodyService;
import dev.chojo.ember.feature.inventory.service.LineTargetService;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LendingDeposits;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import dev.chojo.ember.feature.lending.service.LoanRelay;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.station.repository.StationRepository;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The loan service and the federated lending on top of it, wired to each other the way the injector
 * wires them, for tests that build their services by hand.
 *
 * @param loans     the loans of a station
 * @param federated the lending between stations
 */
public record TestLending(LoanService loans, FederatedLendingService federated) {

    /** Builds both from the parts they need. */
    public static TestLending of(
            LendingRepository repository,
            FederationTransport transport,
            FederationService federation,
            StationRepository stations,
            InventoryRepository inventory,
            ClusterRepository clusters,
            ItemCustodyService custody,
            BorrowedGearService borrowedGear,
            InventoryShareService shares,
            InventoryArtRepository arts,
            LineTargetService lineTargets,
            EquipmentAvailabilityService availability,
            DomainEventBus eventBus,
            InventorySearchService search,
            MemberNameResolver names) {
        var relay = new AtomicReference<LoanRelay>();
        var loans = new LoanService(
                repository,
                stations,
                inventory,
                clusters,
                custody,
                borrowedGear,
                shares,
                arts,
                lineTargets,
                availability,
                eventBus,
                search,
                new StationMemberRepository(),
                names,
                relay::get,
                new LendingDeposits(
                        new LendingSettingsRepository(), new RentalSettingsRepository(), new LoanDepositRepository()));
        var federated = new FederatedLendingService(
                repository,
                transport,
                federation,
                stations,
                inventory,
                arts,
                shares,
                borrowedGear,
                eventBus,
                loans,
                new LendingPeriods(new LendingSettingsRepository()));
        relay.set(federated);
        return new TestLending(loans, federated);
    }

    /**
     * The deposits of loans as the station keeps them, for a service under test that fixes or prices them.
     *
     * @return the deposits
     */
    public static LendingDeposits deposits() {
        return new LendingDeposits(
                new LendingSettingsRepository(), new RentalSettingsRepository(), new LoanDepositRepository());
    }
}

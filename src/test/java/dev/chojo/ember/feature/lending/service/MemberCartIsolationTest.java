/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.LendingCatalogService;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/** A member's own list never reaches the lines of the station's list for its partners, whatever id is sent. */
class MemberCartIsolationTest extends RepositoryTestBase {
    private static final UUID PARTNER = UUID.fromString("00000000-0000-0000-0000-0000000000b1");

    private static LendingCartRepository lists;
    private static MemberCartService members;
    private static Station station;
    private static CartOwner own;

    @BeforeAll
    static void setup() {
        lists = new LendingCartRepository();
        var carts = new LendingCartService(
                lists,
                mock(LendingRepository.class),
                mock(LoanService.class),
                mock(FederatedLendingService.class),
                mock(LendingCatalogService.class),
                stationRepo,
                new FederationFanout(Runnable::run, Duration.ofSeconds(5)));
        members = new MemberCartService(carts, mock(OwnCatalogService.class), stationRepo);
        station = stationRepo.create("MemberCartIsolation");
        var account = accountRepo.create("member-cart-isolation@test.com", "Isa", "Lation");
        own = CartOwner.member(
                station.id(),
                stationMemberRepo.create(station.id(), account.id()).id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    @Test
    void aLineOfTheStationsPartnerListIsNotHereForAMember() {
        var partnerList = CartOwner.station(station.id());
        lists.addLine(partnerList, PARTNER, 7, 3, null, null, 2, "Funk", "FuG 8b", null);
        int partnerLine = lists.lines(partnerList).getFirst().id();

        assertEquals(
                FederationRefusal.LENDING_CART_LINE_NOT_HERE,
                assertThrows(RefusalResponse.class, () -> members.setQuantity(own, partnerLine, 1))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_CART_LINE_NOT_HERE,
                assertThrows(RefusalResponse.class, () -> members.remove(own, partnerLine))
                        .refusal());
        assertEquals(2, lists.lines(partnerList).getFirst().quantity());
    }
}

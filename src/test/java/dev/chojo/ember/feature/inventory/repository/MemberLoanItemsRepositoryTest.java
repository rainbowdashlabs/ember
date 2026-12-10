/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.MemberLoanEntry;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What a member has borrowed: the pieces out on their running loans, each with the loan's last day and
 * whether it has passed.
 */
class MemberLoanItemsRepositoryTest extends RepositoryTestBase {

    private static final LendingRepository LENDING = new LendingRepository();

    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("MemberLoanItems");
        account = accountRepo.create("member-loan-items@test.com", "Mia", "Muster");
        member = stationMemberRepo.create(station.id(), account.id());
        inventoryId = inventoryRepo
                .create(station.id(), "Zelte", InventoryType.INTERNAL, false)
                .id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    /** The day it is at the station, as the query reads it, so the overdue case cannot turn at midnight. */
    private static LocalDate stationDay() {
        return query("SELECT station_day(timezone) AS day FROM station WHERE id = :id;")
                .single(call().bind("id", station.id()))
                .map(row -> row.getObject("day", LocalDate.class))
                .first()
                .orElseThrow();
    }

    /** A piece out on a loan of the member that ends on the given day, with the loan in the given state. */
    private static int lent(String code, LocalDate until, LendingStatus status) {
        int itemId = inventoryRepo
                .createItem(inventoryId, code, "Zelt " + code, null, null)
                .id();
        var loan = LENDING.createBorrowerLoan(
                station.uid(),
                new LoanBorrower.Member(member.id(), "Mia Muster"),
                until.minusDays(2),
                until,
                null,
                "",
                null);
        var line = LENDING.addRequestItem(loan.id(), inventoryId, itemId, null, 1, null);
        LENDING.assignItem(line.id(), itemId);
        LENDING.updateRequestStatus(loan.id(), status);
        inventoryRepo.updateCustodyOnLoan(itemId, station.id(), loan.id());
        return itemId;
    }

    @Test
    void theMembersRunningLoansShowWithTheirLastDaySoonestFirst() {
        LocalDate today = stationDay();
        int later = lent("Z-2", today.plusDays(9), LendingStatus.LENT);
        int sooner = lent("Z-1", today.plusDays(3), LendingStatus.LENT);
        int past = lent("Z-3", today.minusDays(1), LendingStatus.LENT);
        lent("Z-4", today.plusDays(5), LendingStatus.RETURNED);

        var borrowed = inventoryRepo.findOnLoanToMember(member.id());

        assertEquals(
                List.of(past, sooner, later),
                borrowed.stream().map(entry -> entry.item().id()).toList());
        assertEquals(
                List.of(true, false, false),
                borrowed.stream().map(MemberLoanEntry::overdue).toList());
        assertEquals(today.plusDays(3), borrowed.get(1).until());
        assertEquals(List.of(), inventoryRepo.findOnLoanToMember(member.id() + 100_000), "nobody else borrowed them");
    }
}

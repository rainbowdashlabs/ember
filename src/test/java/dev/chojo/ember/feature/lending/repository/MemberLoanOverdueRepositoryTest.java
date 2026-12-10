/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which loans to members are announced as overdue: lent, past their last day on the station's day, and not
 * announced yet. Marking one as announced succeeds once.
 */
class MemberLoanOverdueRepositoryTest extends RepositoryTestBase {

    private static final LendingRepository LENDING = new LendingRepository();

    private static Station station;
    private static Account account;
    private static StationMember member;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("MemberLoanOverdue");
        account = accountRepo.create("member-loan-overdue@test.com", "Mia", "Muster");
        member = stationMemberRepo.create(station.id(), account.id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    /** The day it is at the station, as the query reads it. */
    private static LocalDate stationDay() {
        return query("SELECT station_day(timezone) AS day FROM station WHERE id = :id;")
                .single(call().bind("id", station.id()))
                .map(row -> row.getObject("day", LocalDate.class))
                .first()
                .orElseThrow();
    }

    private static int loan(LocalDate until, LendingStatus status) {
        var loan = LENDING.createBorrowerLoan(
                station.uid(),
                new LoanBorrower.Member(member.id(), "Mia Muster"),
                until.minusDays(2),
                until,
                null,
                "",
                null);
        LENDING.updateRequestStatus(loan.id(), status);
        return loan.id();
    }

    private static List<Integer> due() {
        return LENDING.findMemberLoansOverdueUnnotified().stream()
                .filter(loan -> loan.owningStationUid().equals(station.uid()))
                .map(LendingRequest::id)
                .toList();
    }

    @Test
    void aLentLoanPastItsLastDayIsAnnouncedOnce() {
        LocalDate today = stationDay();
        int overdue = loan(today.minusDays(1), LendingStatus.LENT);
        int lastDayToday = loan(today, LendingStatus.LENT);
        int returned = loan(today.minusDays(3), LendingStatus.RETURNED);

        var first = due();
        assertTrue(first.contains(overdue));
        assertFalse(first.contains(lastDayToday), "the last day itself is not overdue yet");
        assertFalse(first.contains(returned), "gear back is not overdue");

        assertTrue(LENDING.markOverdueNotified(overdue));
        assertFalse(LENDING.markOverdueNotified(overdue), "a second mark changes nothing");
        assertFalse(due().contains(overdue));
    }

    /** Gear that came back between reading the overdue loans and marking one is not announced. */
    @Test
    void aLoanReturnedBeforeItIsMarkedIsNotAnnounced() {
        int loan = loan(stationDay().minusDays(1), LendingStatus.LENT);
        assertTrue(due().contains(loan));

        LENDING.updateRequestStatus(loan, LendingStatus.RETURNED);

        assertFalse(LENDING.markOverdueNotified(loan));
    }
}

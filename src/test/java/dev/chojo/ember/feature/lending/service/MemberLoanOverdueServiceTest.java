/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.StationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The overdue notice for a member's loan: to the member's household with their own loan, to the lending managers
 * with the station's page of it, once, and only where the station here lends.
 */
class MemberLoanOverdueServiceTest {
    private static final int STATION = 3;
    private static final int MEMBER = 12;
    private static final int GUARDIAN = 14;
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final LocalDate END = LocalDate.of(2030, 6, 10);

    private LendingRepository repository;
    private StationRepository stations;
    private StationService stationService;
    private StationMemberRepository members;
    private Notifier notifier;
    private MemberLoanOverdueService service;

    private static LendingRequest loan(int id) {
        return new LendingRequest(
                id,
                null,
                OWN,
                LendingStatus.LENT,
                END.minusDays(2),
                END,
                MEMBER,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "Zeltlager",
                UUID.randomUUID(),
                BorrowerKind.MEMBER,
                MEMBER,
                null,
                "Mia",
                null);
    }

    @BeforeEach
    void setUp() {
        repository = mock(LendingRepository.class);
        stations = mock(StationRepository.class);
        stationService = mock(StationService.class);
        notifier = mock(Notifier.class);
        members = mock(StationMemberRepository.class);
        var guardian = mock(StationMember.class);
        when(guardian.id()).thenReturn(GUARDIAN);
        when(members.findManagers(MEMBER)).thenReturn(List.of(guardian));
        var station = mock(Station.class);
        when(station.id()).thenReturn(STATION);
        when(stations.findHereByUid(OWN)).thenReturn(Optional.of(station));
        when(stationService.isModuleEnabled(STATION, StationModule.INVENTORY_LENDING))
                .thenReturn(true);
        service = new MemberLoanOverdueService(repository, stations, stationService, members, notifier);
    }

    /**
     * The member and the guardians are led to the member's gear, a page every member reaches without any lending
     * right; the managers to the loan, leaving out whoever already has the notice as member or guardian.
     */
    @Test
    void theMemberTheGuardiansAndTheLendingManagersAreNotifiedOnce() {
        when(repository.findMemberLoansOverdueUnnotified()).thenReturn(List.of(loan(41)));
        when(repository.markOverdueNotified(41)).thenReturn(true);

        service.sweep();

        var params = new NotificationParams.LendingMemberLoanOverdue("Mia", END);
        verify(notifier)
                .notify(
                        StationAudience.member(MEMBER),
                        NotificationType.LENDING_MEMBER_LOAN_OVERDUE,
                        NotificationData.of(params, new NotificationData.NotificationLink("profile-inventory")),
                        Delivery.EVERY_TIME);
        verify(notifier)
                .notify(
                        StationAudience.guardiansOf(List.of(MEMBER)),
                        NotificationType.LENDING_MEMBER_LOAN_OVERDUE,
                        NotificationData.of(
                                params,
                                new NotificationData.NotificationLink(
                                        "profile-inventory", Map.of(), Map.of("member", MEMBER))),
                        Delivery.EVERY_TIME);
        verify(notifier)
                .notify(
                        StationAudience.holders(STATION, StationPermission.INVENTORY_LENDING_MANAGER)
                                .except(MEMBER)
                                .except(GUARDIAN),
                        NotificationType.LENDING_MEMBER_LOAN_OVERDUE,
                        NotificationData.of(params, NotificationLinks.lendingRequest(41)),
                        Delivery.EVERY_TIME);
    }

    @Test
    void aLoanSomebodyElseMarkedFirstIsNotNotifiedAgain() {
        when(repository.findMemberLoansOverdueUnnotified()).thenReturn(List.of(loan(41)));
        when(repository.markOverdueNotified(41)).thenReturn(false);

        service.sweep();

        verify(notifier, never()).notify(any(), any(), any(), any());
    }

    @Test
    void aStationThatDoesNotLendIsLeftAlone() {
        when(stationService.isModuleEnabled(STATION, StationModule.INVENTORY_LENDING))
                .thenReturn(false);
        when(repository.findMemberLoansOverdueUnnotified()).thenReturn(List.of(loan(41)));

        service.sweep();

        verify(repository, never()).markOverdueNotified(anyInt());
        verify(notifier, never()).notify(any(), any(), any(), any());
    }

    @Test
    void oneLoanFailingLeavesTheNextOneNotified() {
        when(repository.findMemberLoansOverdueUnnotified()).thenReturn(List.of(loan(41), loan(42)));
        when(repository.markOverdueNotified(41)).thenThrow(new IllegalStateException("gone"));
        when(repository.markOverdueNotified(42)).thenReturn(true);

        service.sweep();

        verify(repository).markOverdueNotified(42);
        verify(notifier)
                .notify(
                        any(),
                        any(),
                        argThat(data -> NotificationLinks.lendingRequest(42).equals(data.link())),
                        any());
    }
}

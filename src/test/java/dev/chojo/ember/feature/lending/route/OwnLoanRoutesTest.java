/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.entity.LoanMessage;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.lending.service.LendingRequestViewService;
import dev.chojo.ember.feature.lending.service.LendingRequestViewService.LendingRequestResponse;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanDraft;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanLine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A member's own loans and the station lending to a member as the browser reaches them: only with the right
 * permission, every call naming the member signed in, and a loan of somebody else answered as not here.
 */
class OwnLoanRoutesTest {
    private static final int STATION = 3;
    private static final int MEMBER = TestSessions.MEMBER_ID;
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final LendingRequest LOAN = new LendingRequest(
            7,
            null,
            OWN,
            LendingStatus.REQUESTED,
            LocalDate.of(2030, 5, 1),
            LocalDate.of(2030, 5, 3),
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
            400);

    private MemberLoanService loans;
    private LendingRequestViewService views;
    private RouteHarness harness;

    @BeforeEach
    void setUp() {
        loans = mock(MemberLoanService.class);
        when(loans.today(anyInt())).thenReturn(LocalDate.of(2030, 6, 1));
        views = mock(LendingRequestViewService.class);
        when(loans.ownLoans(anyInt(), anyInt())).thenReturn(List.of(LOAN));
        when(loans.ownLoan(STATION, MEMBER, 7)).thenReturn(LOAN);
        when(loans.ownLoan(STATION, MEMBER, 8))
                .thenThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS.raise());
        when(loans.lines(anyInt(), anyInt(), anyInt())).thenReturn(List.of());
        when(loans.withdraw(STATION, MEMBER, 7)).thenReturn(LOAN);
        when(loans.messages(anyInt(), anyInt(), anyInt())).thenReturn(List.of());
        when(loans.documents(anyInt(), anyInt(), anyInt())).thenReturn(List.of());
        when(loans.sendMessage(anyInt(), anyInt(), anyInt(), any()))
                .thenReturn(new LoanMessage(1, 7, SenderKind.MEMBER, null, MEMBER, "Hallo", false, Instant.EPOCH));
        when(loans.lendToMember(anyInt(), anyInt(), any())).thenReturn(LOAN);
        when(views.describe(any(LendingRequest.class), anyInt(), anyBoolean()))
                .thenReturn(new LendingRequestResponse(
                        LOAN, "", "Wache Nord", true, "1 Bank", false, List.of(), null, null));
        harness = RouteHarness.serving(new OwnLoanRoutes(loans), new MemberLoanRoutes(loans, views));
    }

    private int call(String method, String path, String body, StationPermission... permissions) {
        var session = harness.as(TestSessions.member(STATION, permissions));
        return harness.request(client -> switch (method) {
                    case "GET" -> client.get(PREFIX + path, session);
                    default -> client.post(PREFIX + path, body, session);
                })
                .code();
    }

    @Test
    void ownLoansNeedTheRightToBorrowFromTheStation() {
        for (String path : List.of(
                "/lending/own/loans",
                "/lending/own/loans/7",
                "/lending/own/loans/7/messages",
                "/lending/own/loans/7/documents")) {
            assertEquals(403, call("GET", path, null, StationPermission.INVENTORY_LENDING_REQUEST), path);
            assertEquals(200, call("GET", path, null, StationPermission.INVENTORY_LENDING_MEMBER), path);
        }
        assertEquals(403, call("POST", "/lending/own/loans/7/withdraw", "{}"));
        assertEquals(
                200, call("POST", "/lending/own/loans/7/withdraw", "{}", StationPermission.INVENTORY_LENDING_MEMBER));
        verify(loans).withdraw(STATION, MEMBER, 7);
    }

    /** A loan that asks a deposit carries it for its borrower, in the list and in the detail, with what came of it. */
    @Test
    void aLoanCarriesItsDepositForItsBorrower() {
        var deposit = new LoanDeposit(7, 5000, Instant.EPOCH, 3500, 1500, "Riss");
        when(loans.depositsOf(any())).thenReturn(Map.of(7, deposit));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_LENDING_MEMBER));

        var listed = json(harness.request(client -> client.get(PREFIX + "/lending/own/loans", reader)));
        assertEquals(5000, listed.get(0).path("deposit").path("cents").asInt());
        assertEquals(1500, listed.get(0).path("deposit").path("keptCents").asInt());
        assertEquals("Riss", listed.get(0).path("deposit").path("note").asText());
        assertTrue(listed.get(0).path("deposit").path("received").asBoolean());

        var detail = json(harness.request(client -> client.get(PREFIX + "/lending/own/loans/7", reader)));
        assertEquals(5000, detail.path("loan").path("deposit").path("cents").asInt());
    }

    /** Gear out past its last day reads as overdue on the station's day; a loan not out yet never does. */
    @Test
    void aLoanOutPastItsLastDayIsOverdue() {
        var lent = new LendingRequest(
                9,
                null,
                OWN,
                LendingStatus.LENT,
                LocalDate.of(2030, 5, 1),
                LocalDate.of(2030, 5, 3),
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
                400);
        when(loans.ownLoans(anyInt(), anyInt())).thenReturn(List.of(LOAN, lent));

        var listed = json(harness.request(client -> client.get(
                PREFIX + "/lending/own/loans",
                harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_LENDING_MEMBER)))));

        assertEquals(false, listed.get(0).path("overdue").asBoolean());
        assertEquals(true, listed.get(1).path("overdue").asBoolean());
    }

    @Test
    void aLoanOfSomebodyElseIsNotHere() {
        assertEquals(404, call("GET", "/lending/own/loans/8", null, StationPermission.INVENTORY_LENDING_MEMBER));
    }

    @Test
    void aMessageReachesTheLoanInTheMembersName() {
        assertEquals(
                201,
                call(
                        "POST",
                        "/lending/own/loans/7/messages",
                        "{\"message\":\"Hallo\"}",
                        StationPermission.INVENTORY_LENDING_MEMBER));
        verify(loans).sendMessage(STATION, MEMBER, 7, "Hallo");
    }

    @Test
    void onlyALendingManagerLendsToAMember() {
        String draft = """
                {"memberId":12,"dateFrom":"2030-05-01","dateTo":null,"occasion":"Ausflug",
                 "lines":[{"inventoryId":4,"artId":null,"itemId":null,"quantity":2}]}""";
        assertEquals(403, call("POST", "/lending/member-loans", draft, StationPermission.INVENTORY_LENDING_MEMBER));
        assertEquals(201, call("POST", "/lending/member-loans", draft, StationPermission.INVENTORY_LENDING_MANAGER));
        verify(loans)
                .lendToMember(
                        STATION,
                        MEMBER,
                        new MemberLoanDraft(
                                12,
                                LocalDate.of(2030, 5, 1),
                                null,
                                "Ausflug",
                                List.of(new MemberLoanLine(4, null, null, 2))));
    }
}

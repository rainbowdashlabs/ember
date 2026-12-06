/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.contract.Acting;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAccount;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceFile;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService.Forwarding;
import io.javalin.http.HandlerType;
import io.javalin.http.HttpStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A member's call on a shared account reaches the keeping station as the member makes it, and nothing the member
 * could claim about themselves goes along.
 */
class FederatedFinanceForwardingTest {
    private static final int STATION = 4;
    private static final UUID PARTNER_STATION = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final UUID ACCOUNT = UUID.fromString("00000000-0000-0000-0000-0000000000bb");
    private static final FederationPartner PARTNER = new FederationPartner(
            7,
            STATION,
            PARTNER_STATION,
            "code",
            "pub",
            "partnerPub",
            FederationPartner.FederationStatus.ACTIVE,
            null,
            Instant.EPOCH,
            Instant.EPOCH,
            null,
            "Partnerwache");

    private FinancePartnerService partners;
    private FederationTransport transport;
    private FederatedFinanceService finance;
    private StationSession session;

    @BeforeEach
    void setup() {
        partners = mock(FinancePartnerService.class);
        transport = mock(FederationTransport.class);
        finance = new FederatedFinanceService(partners, transport);
        session = StationSession.of(TestSessions.member(STATION));
    }

    /**
     * A reader's read asks only that they read the account and keeps the query it takes; the request carries {@code
     * books=true} only for a keeper, as this station knows them, never because the member sent it.
     */
    @Test
    void aReadCarriesWhetherTheReaderKeepsTheBooks() {
        reaches(AccountAccess.VIEWER);
        when(transport.get(eq(PARTNER), any(), eq(AccountSummary.class))).thenReturn(mock(AccountSummary.class));

        var forwarding =
                forward(HandlerType.GET, "summary", Map.of("year", List.of("2026"), "books", List.of("true")), null);

        assertEquals(
                HttpStatus.OK,
                assertInstanceOf(Forwarding.Answer.class, forwarding).status());
        String path = sentGet(AccountSummary.class).path();
        assertEquals("/remote/finance/accounts/" + ACCOUNT + "/summary?year=2026", path);
        verify(partners, never()).requireBookkeeper(any(), any(), any());
    }

    /** A keeper of the books reads receipts: the request carries {@code books=true}. */
    @Test
    void aKeeperIsNamedAsOne() {
        reaches(AccountAccess.BOOKKEEPER);
        when(transport.getList(eq(PARTNER), any(), any())).thenReturn(List.of());

        forward(HandlerType.GET, "invoices", Map.of(), null);

        var request = ArgumentCaptor.forClass(FederationRequest.class);
        verify(transport).getList(eq(PARTNER), request.capture(), any());
        assertTrue(request.getValue().path().endsWith("/invoices?books=true"));
    }

    /** A query parameter the call does not take stays behind, however its name is spelled. */
    @Test
    void aSmuggledParameterStaysBehind() {
        reaches(AccountAccess.VIEWER);
        when(transport.getList(eq(PARTNER), any(), any())).thenReturn(List.of());

        forward(HandlerType.GET, "invoices", Map.of("x&books", List.of("true"), "x&by", List.of("Mallory")), null);

        var request = ArgumentCaptor.forClass(FederationRequest.class);
        verify(transport).getList(eq(PARTNER), request.capture(), any());
        assertEquals(
                "/remote/finance/accounts/" + ACCOUNT + "/invoices",
                request.getValue().path());
    }

    /** A write needs the books kept and carries the person acting with what they sent. */
    @Test
    void aWriteCarriesWhoActs() {
        when(partners.requireBookkeeper(session, PARTNER_STATION, ACCOUNT))
                .thenReturn(reached(AccountAccess.BOOKKEEPER));
        var draft = new BookingDraft(LocalDate.of(2026, 3, 1), -250, 3, null, null, "Spender", "Spende");
        var booked = mock(FinanceBooking.class);
        when(transport.send(eq(PARTNER), any(), any(), eq(FinanceBooking.class)))
                .thenReturn(booked);

        var forwarding = forward(HandlerType.POST, "bookings", Map.of(), draft);

        var answer = assertInstanceOf(Forwarding.Answer.class, forwarding);
        assertEquals(HttpStatus.CREATED, answer.status());
        var body = ArgumentCaptor.forClass(Object.class);
        verify(transport).send(eq(PARTNER), any(), body.capture(), eq(FinanceBooking.class));
        var acting = assertInstanceOf(Acting.class, body.getValue());
        assertEquals(draft, acting.body());
        assertEquals(session.member().uid(), acting.actor().memberUid());
    }

    /** A reader is refused a call that needs the books kept before anything reaches the partner. */
    @Test
    void aReaderIsRefusedAKeepersCall() {
        when(partners.requireBookkeeper(session, PARTNER_STATION, ACCOUNT))
                .thenThrow(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise());

        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> forward(HandlerType.DELETE, "bookings/5", Map.of(), null));
        verifyNoInteractions(transport);
    }

    /** A file comes back as its bytes, and a year report learns whom to name from the session, not the query. */
    @Test
    void aYearReportIsAFileNamingTheMember() {
        reaches(AccountAccess.VIEWER);
        byte[] pdf = "%PDF".getBytes(StandardCharsets.US_ASCII);
        when(transport.get(eq(PARTNER), any(), eq(RemoteFinanceFile.class)))
                .thenReturn(new RemoteFinanceFile(
                        "bericht.pdf", "application/pdf", Base64.getEncoder().encodeToString(pdf)));

        var forwarding = forward(HandlerType.GET, "years/2026/report", Map.of("by", List.of("Jemand")), null);

        var file = assertInstanceOf(Forwarding.File.class, forwarding).file();
        assertArrayEquals(pdf, file.data());
        String path = sentGet(RemoteFinanceFile.class).path();
        assertFalse(path.contains("Jemand"));
        assertTrue(path.contains("by="));
    }

    /** An address that names no call, or an id that is no number, reaches nobody. */
    @Test
    void anAddressOutsideTheContractReachesNobody() {
        assertRefused(
                GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER, () -> forward(HandlerType.GET, "secrets", Map.of(), null));
        assertRefused(
                GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER,
                () -> forward(HandlerType.GET, "invoices/abc", Map.of(), null));
        assertRefused(
                GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER, () -> forward(HandlerType.PATCH, "summary", Map.of(), null));
        verifyNoInteractions(transport);
    }

    private Forwarding forward(HandlerType method, String call, Map<String, List<String>> query, Object body) {
        return finance.forward(session, PARTNER_STATION, ACCOUNT, method, call, query, type -> body);
    }

    private void reaches(AccountAccess access) {
        when(partners.require(session, PARTNER_STATION, ACCOUNT)).thenReturn(reached(access));
    }

    private static FinancePartnerService.Reached reached(AccountAccess access) {
        var account = new FinancePartnerAccount(
                1,
                STATION,
                PARTNER.id(),
                ACCOUNT,
                "Girokonto",
                FinanceShareLevel.MANAGER,
                Instant.EPOCH,
                null,
                null,
                "");
        return new FinancePartnerService.Reached(PARTNER, account, access);
    }

    private FederationRequest sentGet(Class<?> type) {
        var request = ArgumentCaptor.forClass(FederationRequest.class);
        verify(transport).get(eq(PARTNER), request.capture(), eq(type));
        return request.getValue();
    }

    private static void assertRefused(Object expected, Executable call) {
        assertEquals(expected, assertThrows(RefusalResponse.class, call).refusal());
    }
}

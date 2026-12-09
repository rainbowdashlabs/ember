/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.entity.StatementFileFormat;
import dev.chojo.ember.feature.finance.entity.StatementStatus;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceStatementGuards;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Statement routes check the account or the statement first and hand the upload and the decisions on. */
class FinanceStatementRoutesTest {
    private static final int STATION = 21;

    private final FinanceStatementService statements = mock(FinanceStatementService.class);
    private final FinanceStatementGuards guards = mock(FinanceStatementGuards.class);
    private final FinanceBookingGuards accounts = mock(FinanceBookingGuards.class);
    private final FinanceAccessService access = mock(FinanceAccessService.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FinanceStatementRoutes(statements, guards, accounts, access));

    /** An upload passes the file and the chosen layout on and answers created. */
    @Test
    void anUploadIsHandedOn() {
        var account = account();
        when(accounts.requireAccount(any(), eq(3))).thenReturn(account);
        when(statements.upload(any(), eq(account), any(), eq("SPARKASSE"), isNull(), eq(false)))
                .thenReturn(new FinanceStatementView(statement(), List.of(), List.of()));
        var session = harness.as(TestSessions.member(STATION));

        var created = harness.request(client -> client.request(
                PREFIX + "/finance/accounts/3/statements",
                session.andThen(TestUploads.multipart("auszug.csv", new byte[] {1}, Map.of("preset", "SPARKASSE")))));

        assertEquals(201, created.code());
    }

    /** A statement of the path that is not the caller's is not there, and decisions reach the service. */
    @Test
    void decisionsReachTheService() {
        var actor = new FinanceActor(
                STATION, 1, false, List.of(), List.of(), Set.of(), false, false, new ChangeActor.Member(1, "Member"));
        when(access.actorOf(any())).thenReturn(actor);
        var statement = statement();
        when(guards.requireStatement(any(StationSession.class), eq(5))).thenReturn(statement);
        when(guards.requireStatement(nullable(FinanceActor.class), eq(5))).thenReturn(statement);
        when(guards.requireStatement(any(StationSession.class), eq(6)))
                .thenThrow(FinanceRefusal.STATEMENT_NOT_HERE.raise());
        when(guards.requireStatement(nullable(FinanceActor.class), eq(6)))
                .thenThrow(FinanceRefusal.STATEMENT_NOT_HERE.raise());
        when(statements.confirm(any(), eq(statement), any()))
                .thenReturn(new FinanceStatementView(statement, List.of(), List.of()));
        var session = harness.as(TestSessions.member(STATION));

        var confirmed = harness.request(client -> client.post(
                PREFIX + "/finance/statements/5/confirm",
                body("{\"decisions\":[{\"lineId\":9,\"action\":\"IGNORE\"}]}"),
                session));
        var missing = harness.request(client -> client.get(PREFIX + "/finance/statements/6", session));
        var discarded = harness.request(client -> client.delete(PREFIX + "/finance/statements/5", null, session));

        assertEquals(200, confirmed.code());
        verify(guards).requireStatement(same(actor), eq(5));
        verify(statements)
                .confirm(
                        same(actor),
                        eq(statement),
                        argThat(decisions ->
                                decisions.size() == 1 && decisions.getFirst().action() == StatementAction.IGNORE));
        assertEquals(FinanceRefusal.STATEMENT_NOT_HERE, refusalOf(missing));
        assertEquals(204, discarded.code());
        verify(statements).discard(eq(statement), any());
    }

    /** The account's statements are those under review, or with done a page of the done ones, ten unless named. */
    @Test
    void doneStatementsAreListedByPage() {
        var account = account();
        when(accounts.requireAccount(any(), eq(3))).thenReturn(account);
        when(statements.open(account)).thenReturn(List.of());
        when(statements.done(eq(account), any(Integer.class), any(Integer.class)))
                .thenReturn(List.of(statement()));
        var session = harness.as(TestSessions.member(STATION));

        var open = harness.request(client -> client.get(PREFIX + "/finance/accounts/3/statements", session));
        var firstPage =
                harness.request(client -> client.get(PREFIX + "/finance/accounts/3/statements?done=true", session));
        var later = harness.request(
                client -> client.get(PREFIX + "/finance/accounts/3/statements?done=true&limit=5&offset=10", session));
        var wrong = harness.request(
                client -> client.get(PREFIX + "/finance/accounts/3/statements?done=true&limit=viele", session));

        assertEquals(200, open.code());
        verify(statements).open(account);
        assertEquals(200, firstPage.code());
        verify(statements).done(account, FinanceStatementService.DONE_PAGE, 0);
        assertEquals(200, later.code());
        verify(statements).done(account, 5, 10);
        assertEquals(GeneralRefusal.DOES_NOT_FIT, refusalOf(wrong));
    }

    /** Undoing the match of a line checks the statement as the actor's and hands the line on; another is not there. */
    @Test
    void anUnmatchReachesTheService() {
        var actor = new FinanceActor(
                STATION, 1, false, List.of(), List.of(), Set.of(), false, false, new ChangeActor.Member(1, "Member"));
        when(access.actorOf(any())).thenReturn(actor);
        var statement = statement();
        when(guards.requireStatement(nullable(FinanceActor.class), eq(5))).thenReturn(statement);
        when(guards.requireStatement(nullable(FinanceActor.class), eq(6)))
                .thenThrow(FinanceRefusal.STATEMENT_NOT_HERE.raise());
        when(statements.unmatch(any(), eq(statement), eq(9)))
                .thenReturn(new FinanceStatementView(statement, List.of(), List.of()));
        var session = harness.as(TestSessions.member(STATION));

        var unmatched = harness.request(
                client -> client.post(PREFIX + "/finance/statements/5/lines/9/unmatch", body("{}"), session));
        var missing = harness.request(
                client -> client.post(PREFIX + "/finance/statements/6/lines/9/unmatch", body("{}"), session));

        assertEquals(200, unmatched.code());
        verify(statements).unmatch(same(actor), eq(statement), eq(9));
        assertEquals(FinanceRefusal.STATEMENT_NOT_HERE, refusalOf(missing));
    }

    private static ReadableAccount account() {
        return new ReadableAccount(
                new FinanceAccount(
                        3, STATION, 1, "Giro", AccountKind.BANK, null, null, null, false, false, Instant.EPOCH),
                AccountAccess.BOOKKEEPER);
    }

    private static FinanceStatement statement() {
        return new FinanceStatement(
                5,
                STATION,
                3,
                "auszug.csv",
                StatementFileFormat.CSV,
                StatementStatus.OPEN,
                0,
                null,
                Instant.EPOCH,
                null);
    }
}

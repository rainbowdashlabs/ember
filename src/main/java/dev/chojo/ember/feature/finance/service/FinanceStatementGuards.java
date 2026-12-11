/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * Station checks for the statement routes: a statement of the path belongs to the caller's station and to an
 * account whose books the caller keeps. Anything else answers as not being there.
 */
@Singleton
public class FinanceStatementGuards {
    private final FinanceStatementRepository statements;
    private final FinanceAccessService access;

    @Inject
    public FinanceStatementGuards(FinanceStatementRepository statements, FinanceAccessService access) {
        this.statements = statements;
        this.access = access;
    }

    /**
     * The statement of the path, of an account whose books the caller keeps.
     *
     * @param session     the caller
     * @param statementId the statement
     * @return the statement
     */
    public FinanceStatement requireStatement(StationSession session, int statementId) {
        return requireStatement(session.stationId(), access.readable(session), statementId);
    }

    /**
     * The statement of the path, of an account whose books the actor keeps, for a route that hands the same actor on to
     * the service. The actor is a member of the caller's own station, as {@code FinanceAccessService.actorOf} builds
     * one, never a partner's.
     *
     * @param actor       who acts
     * @param statementId the statement
     * @return the statement
     */
    public FinanceStatement requireStatement(FinanceActor actor, int statementId) {
        return requireStatement(actor.stationId(), actor.accounts(), statementId);
    }

    private FinanceStatement requireStatement(int stationId, List<ReadableAccount> readable, int statementId) {
        var statement = statements
                .findById(statementId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.STATEMENT_NOT_HERE::raise);
        boolean keepsBooks = readable.stream()
                .anyMatch(account -> account.account().id() == statement.accountId()
                        && account.access().books());
        if (!keepsBooks) throw FinanceRefusal.STATEMENT_NOT_HERE.raise();
        return statement;
    }
}

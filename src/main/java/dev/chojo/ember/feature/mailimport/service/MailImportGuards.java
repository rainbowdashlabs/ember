/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.mailimport.entity.MailLogTarget;
import dev.chojo.ember.feature.mailimport.entity.MailRuleTarget;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/**
 * Who may set up a station's mail import, and whether the station has it at all.
 *
 * <p>Mailboxes, rules and the log serve two modules: a rule files into the documents or into the finance inbox.
 * So the setup is there while the station has either of them, and gone only when both are off.
 */
@Singleton
public class MailImportGuards {
    private final ModuleAvailability modules;
    private final FinanceAccessService financeAccess;

    @Inject
    public MailImportGuards(ModuleAvailability modules, FinanceAccessService financeAccess) {
        this.modules = modules;
        this.financeAccess = financeAccess;
    }

    /**
     * The entries of the import log the caller reads, by where they belong.
     *
     * <p>Entries of document rules are read by whoever reads documents while the station keeps them. Entries of
     * finance rules are read by whoever sorts the finance inbox while the station keeps its finances, so an
     * invoice does not show up for a document reader, nor a document for a bookkeeper. A message no rule took
     * belongs where its mailbox's rules file, and where they file into both, either reader gets it.
     *
     * @param session the caller
     * @return the targets whose entries they read, never empty
     */
    public Set<MailLogTarget> logTargets(StationSession session) {
        requireOffered(session.stationId());
        var disabled = modules.disabledAt(session.stationId());
        Set<MailLogTarget> targets = EnumSet.noneOf(MailLogTarget.class);
        if (!StationModule.DOCUMENTS.isOffIn(disabled) && session.hasPermission(StationPermission.DOCUMENT_READ)) {
            targets.add(MailLogTarget.DOCUMENTS);
            targets.add(MailLogTarget.UNSORTED);
        }
        if (!StationModule.FINANCE.isOffIn(disabled) && financeAccess.sortsInbox(session)) {
            targets.add(MailLogTarget.FINANCE_INBOX);
            targets.add(MailLogTarget.UNSORTED);
        }
        if (targets.isEmpty()) throw GeneralRefusal.ROUTE_PERMISSION_MISSING.raise();
        return targets;
    }

    /**
     * Refuses where the station has no module a rule could file into.
     *
     * @param stationId the station
     */
    public void requireOffered(int stationId) {
        var disabled = modules.disabledAt(stationId);
        if (Arrays.stream(MailRuleTarget.values())
                .allMatch(target -> target.module().isOffIn(disabled))) {
            throw GeneralRefusal.MODULE_SWITCHED_OFF.raise();
        }
    }

    /**
     * Refuses writing a rule that files into the documents without the right to manage the documents that name a
     * member, since such a rule decides which member an attachment lands on. A rule filing into the finance inbox
     * binds nobody and needs only the right to set up the station's mail.
     *
     * @param session the caller
     * @param targets where the rule files before and after the change
     */
    public void requireMayWrite(UserSession session, Collection<MailRuleTarget> targets) {
        if (targets.contains(MailRuleTarget.DOCUMENTS)
                && !session.hasPermission(StationPermission.DOCUMENT_EDIT_MEMBER)) {
            throw DocumentRefusal.DOCUMENT_NOT_YOURS_TO_FILE.raise();
        }
    }
}

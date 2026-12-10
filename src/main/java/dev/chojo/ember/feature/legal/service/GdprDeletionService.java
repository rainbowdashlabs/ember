/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.legal.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.account.entity.AccountAction;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.account.service.AccountReach;
import dev.chojo.ember.feature.account.service.AvatarService;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.service.FinanceChangeLog;
import dev.chojo.ember.feature.finance.service.ReimbursementClosing;
import dev.chojo.ember.feature.inventory.service.LeavingMemberGear;
import dev.chojo.ember.feature.lending.service.LoanBorrowers;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberLookupService;
import dev.chojo.ember.feature.messages.service.MessageErasure;
import dev.chojo.ember.feature.signing.service.SignatureImageService;
import dev.chojo.ember.tracking.DataTracking;
import dev.chojo.ember.tracking.DataTrackingLoader;
import dev.chojo.ember.tracking.IdentityType;
import dev.chojo.ember.tracking.engine.GenericGdprDeleter;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.UUID;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * GDPR-compliant deletion driven by {@code data_tracking.json}. Every TRACKED
 * {@code gdprDeletion} strategy is applied by {@link GenericGdprDeleter}; this service is just the
 * orchestrator that resolves the identity, runs the engine, and handles the few side effects that
 * sit outside the relational schema (avatar and signature picture files, account row finalization).
 *
 * <p>The hand-coded SQL queries from the previous implementation have been removed - the source
 * of truth for what gets deleted, anonymised, or retained is the tracking JSON.
 */
@Singleton
public class GdprDeletionService {

    private static final Logger log = getLogger(GdprDeletionService.class);

    private final AccountRepository accountRepository;
    private final StationMemberRepository stationMemberRepository;
    private final MemberLookupService memberLookupService;
    private final AvatarService avatarService;
    private final DocumentService documentService;
    private final SignatureImageService signatureImages;
    private final AccountReach accountReach;
    private final MessageErasure messageErasure;
    private final LeavingMemberGear leavingGear;
    private final ReimbursementClosing reimbursements;
    private final LoanBorrowers loanBorrowers;
    private final GenericGdprDeleter engine;
    private final FinanceChangeLog financeChanges;

    @Inject
    public GdprDeletionService(
            AccountRepository accountRepository,
            StationMemberRepository stationMemberRepository,
            MemberLookupService memberLookupService,
            AvatarService avatarService,
            DocumentService documentService,
            SignatureImageService signatureImages,
            AccountReach accountReach,
            MessageErasure messageErasure,
            LeavingMemberGear leavingGear,
            ReimbursementClosing reimbursements,
            FinanceChangeLog financeChanges,
            LoanBorrowers loanBorrowers) {
        this.accountRepository = accountRepository;
        this.stationMemberRepository = stationMemberRepository;
        this.memberLookupService = memberLookupService;
        this.avatarService = avatarService;
        this.documentService = documentService;
        this.signatureImages = signatureImages;
        this.accountReach = accountReach;
        this.messageErasure = messageErasure;
        this.leavingGear = leavingGear;
        this.reimbursements = reimbursements;
        this.loanBorrowers = loanBorrowers;
        DataTracking t;
        try {
            t = DataTrackingLoader.loadFromClasspath();
        } catch (IOException e) {
            log.warn("Could not load data_tracking.json - GDPR deletion engine will be a no-op", e);
            t = DataTrackingLoader.empty();
        }
        this.engine = new GenericGdprDeleter(t);
        this.financeChanges = financeChanges;
    }

    /**
     * Deletes the account of the person asking. Refused while the account still administers a
     * station, because the station would be left without an owner.
     *
     * @param accountId the account asking to be deleted
     */
    public void deleteOwnAccount(int accountId) {
        for (var member : stationMemberRepository.findAllByAccountId(accountId)) {
            boolean administers = stationMemberRepository.findPermissions(member.id()).stream()
                    .anyMatch(role -> role.permission() == StationPermission.STATION_ADMINISTRATOR);
            if (administers) throw MemberRefusal.ACCOUNT_STILL_ADMINISTERS_STATION.raise();
        }
        deleteAccount(accountId);
    }

    /**
     * Deletes an account: each membership is anonymised first, then account-level data is removed
     * via the engine using the {@code ACCOUNT_ID} identity. CASCADE FKs from {@code account.id}
     * (sessions, tokens, credentials, etc.) take care of dependent rows.
     */
    public void deleteAccount(int accountId) {
        log.info("GDPR: starting account deletion for account {}", accountId);
        var members = stationMemberRepository.findAllByAccountId(accountId);
        for (var member : members) {
            anonymizeMember(member.id());
        }
        deleteAccountData(accountId);
        log.info("GDPR: account {} processed (memberships handled: {})", accountId, members.size());
    }

    /**
     * Anonymises a station member by running the engine for both the integer-id identity
     * ({@code MEMBER_ID}) and the UUID identity ({@code MEMBER_UID}). The avatar file is removed
     * from disk as a non-DB side effect, and the account goes too when this was its only membership
     * and it holds no role in an association, since the association still needs it.
     *
     * <p>The member's documents are released first, by the rule {@link DocumentService#memberLeaves} holds
     * for a deleted member: what was not kept goes, and what was kept for the record keeps their name.
     * Without it every document naming only this member was left naming nobody, which makes it the
     * station's own paperwork. The name outlasts the erasure on purpose, since the record it is kept for
     * has to show whom it is about.
     *
     * <p>Their gear is put in order before anything is erased: open movements close and every piece
     * comes off their record (see {@link LeavingMemberGear}), and the loans they borrowed keep a placeholder
     * instead of their name (see {@link LoanBorrowers}). Refusing, as marking somebody former does,
     * would hold up an erasure the person is entitled to over gear the station can still sort out.
     *
     * <p>Their reimbursements that still run are withdrawn the way they would withdraw them, so the receipts go
     * with them (see {@link ReimbursementClosing#memberDeleted}); paid ones stay as booked records. The finance
     * change log forgets its entries on their bank details (see {@link FinanceChangeLog#memberDeleted}).
     */
    public void anonymizeMember(int memberId) {
        var member = stationMemberRepository.findById(memberId).orElse(null);
        Integer accountId = member != null ? member.accountId() : null;
        if (member != null && accountId != null) {
            accountReach.require(member.stationId(), accountId, AccountAction.MEMBER_DELETE);
        }
        documentService.memberLeaves(memberId, DocumentService.Leaving.DELETED);
        if (member != null) {
            leavingGear.release(memberId);
            reimbursements.memberDeleted(member.stationId(), memberId);
            financeChanges.memberDeleted(memberId);
        }
        loanBorrowers.memberDeleted(memberId);
        UUID memberUid = memberLookupService.resolveUid(memberId);

        var memberReport = engine.deleteByIdentity(IdentityType.MEMBER_ID, memberId);
        memberReport.log(log);

        if (memberUid != null) {
            var uidReport = engine.deleteByIdentity(IdentityType.MEMBER_UID, memberUid);
            uidReport.log(log);
        }

        if (member != null && accountId != null && isOrphaned(accountId, member.stationId())) {
            log.info("GDPR: account {} has no remaining members or association roles, deleting account", accountId);
            deleteAccountData(accountId);
        }
    }

    private boolean isOrphaned(int accountId, int stationId) {
        return stationMemberRepository.findAllByAccountId(accountId).isEmpty()
                && !accountRepository.findTies(accountId, stationId).association();
    }

    /**
     * Runs the engine for the account and removes its avatar and signature picture. The engine deletes the
     * account row itself; the explicit delete afterwards is a safeguard against a missing strategy entry
     * leaving it behind. The account leaves its conversations first, so one nobody is left in goes too.
     */
    private void deleteAccountData(int accountId) {
        UUID accountUid = accountRepository.resolveUid(accountId);
        messageErasure.forget(accountId);
        var report = engine.deleteByIdentity(IdentityType.ACCOUNT_ID, accountId);
        report.log(log);
        if (accountUid != null) {
            avatarService.delete(accountUid);
            signatureImages.deleteFiles(accountUid);
        }
        if (accountRepository.findById(accountId).isPresent()) {
            accountRepository.delete(accountId);
        }
    }
}

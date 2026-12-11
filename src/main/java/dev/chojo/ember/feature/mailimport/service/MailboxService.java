/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.MailImportRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.conf.file.elements.MailImport;
import dev.chojo.ember.feature.documents.service.ContentSniffer;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.InvoiceFileReader;
import dev.chojo.ember.feature.finance.service.InvoiceInbox;
import dev.chojo.ember.feature.mailimport.entity.MailImportEntry;
import dev.chojo.ember.feature.mailimport.entity.MailLogTarget;
import dev.chojo.ember.feature.mailimport.entity.MailMailbox;
import dev.chojo.ember.feature.mailimport.entity.MailRule;
import dev.chojo.ember.feature.mailimport.entity.MailRuleAction;
import dev.chojo.ember.feature.mailimport.entity.MailRuleFinance;
import dev.chojo.ember.feature.mailimport.entity.MailRuleTarget;
import dev.chojo.ember.feature.mailimport.entity.MailSecurity;
import dev.chojo.ember.feature.mailimport.repository.MailImportLogRepository;
import dev.chojo.ember.feature.mailimport.repository.MailMailboxRepository;
import dev.chojo.ember.feature.mailimport.repository.MailRuleRepository;
import dev.chojo.ember.feature.mailimport.route.MailImportRoutes.RuleRequest;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.storage.credential.CredentialCipher;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Setting up what a station reads and where it goes.
 *
 * <p>Everything a station may get wrong is refused here rather than discovered by a background thread an
 * hour later: a password with nowhere safe to go, an interval below the operator's floor, a sender pattern
 * that would trust the world, a rule that trusts nobody and would therefore file nothing.
 */
@Singleton
public class MailboxService {
    private static final Logger log = LoggerFactory.getLogger(MailboxService.class);
    private static final int MAX_NAME = 200;

    private final MailMailboxRepository mailboxRepository;
    private final MailRuleRepository ruleRepository;
    private final MailImportLogRepository logRepository;
    private final MailImportService importService;
    private final CredentialCipher cipher;
    private final MailHostPolicy hostPolicy;
    private final MailImport settings;
    private final InvoiceInbox invoiceInbox;
    private final FinanceAccessService financeAccess;
    private final ModuleAvailability modules;

    @Inject
    public MailboxService(
            MailMailboxRepository mailboxRepository,
            MailRuleRepository ruleRepository,
            MailImportLogRepository logRepository,
            MailImportService importService,
            CredentialCipher cipher,
            MailHostPolicy hostPolicy,
            MailImport settings,
            InvoiceInbox invoiceInbox,
            FinanceAccessService financeAccess,
            ModuleAvailability modules) {
        this.mailboxRepository = mailboxRepository;
        this.ruleRepository = ruleRepository;
        this.logRepository = logRepository;
        this.importService = importService;
        this.cipher = cipher;
        this.hostPolicy = hostPolicy;
        this.settings = settings;
        this.invoiceInbox = invoiceInbox;
        this.financeAccess = financeAccess;
        this.modules = modules;
    }

    /**
     * What a connection test came to.
     *
     * @param connected      whether the host answered at all
     * @param error          what went wrong, or null where nothing did
     * @param folders        the folders the account can see, so a misspelled one is obvious
     * @param folderExists   whether the folder the mailbox names is among them
     * @param writesAuthResult whether the server writes an authentication result, which is worth knowing
     *                         and worth nothing as a security guarantee
     */
    public record TestResult(
            boolean connected,
            @Nullable String error,
            List<String> folders,
            boolean folderExists,
            boolean writesAuthResult) {}

    /**
     * Whether a password can be kept at all.
     *
     * <p>Without an encryption key configured there is nowhere safe to put one, and storing it in the clear
     * is not an option this offers. The page asks first and shows this, rather than letting somebody type a
     * credential that would then be refused.
     */
    public boolean canStorePasswords() {
        return cipher.isConfigured();
    }

    public List<MailMailbox> findByStation(int stationId) {
        return mailboxRepository.findByStation(stationId);
    }

    public Optional<MailMailbox> find(int id) {
        return mailboxRepository.findById(id);
    }

    public MailMailbox require(int id) {
        return mailboxRepository.findById(id).orElseThrow(MailImportRefusal.MAILBOX_NOT_HERE_AFTER_SAVE::raise);
    }

    public MailMailbox create(
            int stationId,
            String name,
            String host,
            int port,
            MailSecurity security,
            String username,
            @Nullable String password,
            String folder,
            boolean verifyDkim,
            int intervalMinutes,
            Instant importFrom) {
        requireSomewhereToPutThePassword();
        if (password == null || password.isBlank()) throw MailImportRefusal.MAILBOX_PASSWORD_MISSING.raise();
        requireMailboxDetails(name, host, username);
        requireReachable(host, security);
        var mailbox = mailboxRepository.create(
                stationId,
                name.trim(),
                host.trim(),
                port,
                security,
                username.trim(),
                cipher.encrypt(password.getBytes(StandardCharsets.UTF_8)),
                folderOr(folder),
                verifyDkim,
                heldToTheFloor(intervalMinutes),
                importFrom != null ? importFrom : Instant.now());
        log.info("Station {} added mailbox {}", stationId, mailbox.id());
        return mailbox;
    }

    public boolean update(
            int id,
            String name,
            String host,
            int port,
            MailSecurity security,
            String username,
            String folder,
            boolean verifyDkim,
            boolean enabled,
            int intervalMinutes,
            Instant importFrom) {
        requireMailboxDetails(name, host, username);
        requireReachable(host, security);
        return mailboxRepository.update(
                id,
                name.trim(),
                host.trim(),
                port,
                security,
                username.trim(),
                folderOr(folder),
                verifyDkim,
                enabled,
                heldToTheFloor(intervalMinutes),
                importFrom != null ? importFrom : Instant.now());
    }

    public void updatePassword(int id, String password) {
        requireSomewhereToPutThePassword();
        if (password == null || password.isBlank()) throw MailImportRefusal.MAILBOX_PASSWORD_MISSING_ON_CHANGE.raise();
        mailboxRepository.updatePassword(id, cipher.encrypt(password.getBytes(StandardCharsets.UTF_8)));
    }

    public boolean delete(int id) {
        return mailboxRepository.delete(id);
    }

    public boolean resume(int id) {
        return mailboxRepository.resume(id);
    }

    /**
     * Connects, lists the folders, and sends nothing.
     *
     * <p>A failure is an answer rather than an error: whoever is setting this up wants to read what went
     * wrong on the page, not a stack trace in a log they cannot see.
     */
    public TestResult test(MailMailbox mailbox) {
        try (var reader = new MailboxReader(
                hostPolicy,
                mailbox.host(),
                mailbox.port(),
                mailbox.security(),
                mailbox.username(),
                new String(cipher.decrypt(mailbox.password()), StandardCharsets.UTF_8),
                settings.timeoutSeconds())) {
            var folders = reader.folders();
            return new TestResult(true, null, folders, folders.contains(mailbox.folder()), false);
        } catch (Exception e) {
            return new TestResult(
                    false,
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(),
                    List.of(),
                    false,
                    false);
        }
    }

    /** Runs one cycle now, which is what everybody does after writing their first rule. */
    public MailImportService.Cycle runNow(MailMailbox mailbox, Instant now) {
        if (!settings.enabled()) {
            throw MailImportRefusal.MAILBOX_RUN_SWITCHED_OFF.raise();
        }
        return importService.run(mailbox, now);
    }

    public List<MailRule> rulesOf(int mailboxId) {
        return ruleRepository.findByMailbox(mailboxId);
    }

    public Optional<MailRule> findRule(int id) {
        return ruleRepository.findById(id);
    }

    public MailRule requireRule(int id) {
        return ruleRepository.findById(id).orElseThrow(MailImportRefusal.MAILBOX_RULE_NOT_HERE_AFTER_SAVE::raise);
    }

    /**
     * Writes a new rule under a mailbox. A rule filing into the finance inbox keeps no tags, hides nothing and
     * reads no member from the subject, since those belong to documents.
     *
     * @param session the caller, at the mailbox's station
     * @param mailbox the mailbox
     * @param request the rule as it was entered
     * @return the rule as it was written
     */
    public MailRule createRule(StationSession session, MailMailbox mailbox, RuleRequest request) {
        validate(request);
        requireTargetOn(session.stationId(), targetOf(request));
        var finance = financeOf(session, request, null);
        boolean documents = finance == null;
        return Transactions.call(() -> {
            var rule = ruleRepository.create(
                    mailbox.id(),
                    request.name().trim(),
                    request.position(),
                    blankToNull(request.subjectFilter()),
                    blankToNull(request.attachmentNameFilter()),
                    request.acceptedTypes(),
                    Math.max(request.minSizeBytes(), 0),
                    request.includeInline(),
                    request.titleSource(),
                    documents && request.hidden(),
                    documents && request.keepOnArchive(),
                    documents && request.readSubjectForMember(),
                    request.action(),
                    request.action() == MailRuleAction.MOVE ? blankToNull(request.moveToFolder()) : null,
                    request.senderPatterns(),
                    documents ? request.tags() : List.of());
            ruleRepository.setFinance(rule.id(), finance);
            return requireRule(rule.id());
        });
    }

    /**
     * Rewrites a rule, its target included.
     *
     * @param session the caller, at the station the rule's mailbox belongs to
     * @param rule    the rule as it is stored
     * @param request the rule as it was entered
     * @return whether the rule was still there to rewrite
     */
    public boolean updateRule(StationSession session, MailRule rule, RuleRequest request) {
        validate(request);
        if (targetOf(request) != rule.target()) requireTargetOn(session.stationId(), targetOf(request));
        var finance = financeOf(session, request, rule.finance());
        boolean documents = finance == null;
        return Transactions.call(() -> {
            boolean changed = ruleRepository.update(
                    rule.id(),
                    request.name().trim(),
                    request.position(),
                    request.enabled(),
                    blankToNull(request.subjectFilter()),
                    blankToNull(request.attachmentNameFilter()),
                    request.acceptedTypes(),
                    Math.max(request.minSizeBytes(), 0),
                    request.includeInline(),
                    request.titleSource(),
                    documents && request.hidden(),
                    documents && request.keepOnArchive(),
                    documents && request.readSubjectForMember(),
                    request.action(),
                    request.action() == MailRuleAction.MOVE ? blankToNull(request.moveToFolder()) : null,
                    request.senderPatterns(),
                    documents ? request.tags() : List.of());
            return changed && ruleRepository.setFinance(rule.id(), finance);
        });
    }

    public boolean deleteRule(int id) {
        return ruleRepository.delete(id);
    }

    /**
     * A page of the station's import log, limited to the entries filed towards the given targets.
     *
     * @param targets the targets whose entries the reader reads, as {@link MailImportGuards#logTargets} decides
     */
    public List<MailImportEntry> log(int stationId, Set<MailLogTarget> targets, int limit, int offset) {
        return logRepository.findByStation(stationId, targets, limit, offset);
    }

    /**
     * How many entries of the station's import log were filed towards the given targets.
     *
     * @param targets the targets whose entries the reader reads
     */
    public int countLog(int stationId, Set<MailLogTarget> targets) {
        return logRepository.countByStation(stationId, targets);
    }

    /**
     * Refuses a rule that cannot do what it looks like it does.
     *
     * <p>The sender patterns are the boundary, so a pattern that is not one of the two forms is refused as
     * it is typed rather than stored to match nothing. A rule with no pattern is refused outright: it would
     * be legal, would fail closed, and would silently file nothing, which is the complaint this feature is
     * most likely to produce. XML is a kind of file only a rule filing into the finance inbox may take, for
     * e-invoices; a document rule offered it is refused.
     */
    private void validate(RuleRequest request) {
        requireText(
                request.name(),
                MailImportRefusal.MAILBOX_RULE_NAME_MISSING,
                MailImportRefusal.MAILBOX_RULE_NAME_TOO_LONG);
        if (request.senderPatterns() == null || request.senderPatterns().isEmpty()) {
            throw MailImportRefusal.MAILBOX_RULE_SENDERS_MISSING.raise();
        }
        for (String pattern : request.senderPatterns()) {
            if (!SenderPatterns.isValid(pattern)) {
                throw MailImportRefusal.MAILBOX_RULE_SENDER_NOT_A_PATTERN.raise(pattern);
            }
        }
        if (request.acceptedTypes() == null || request.acceptedTypes().isEmpty()) {
            throw MailImportRefusal.MAILBOX_RULE_FILE_KINDS_MISSING.raise();
        }
        boolean toFinance = request.target() == MailRuleTarget.FINANCE_INBOX;
        for (String type : request.acceptedTypes()) {
            boolean eInvoice = toFinance && InvoiceFileReader.E_INVOICE_TYPE.equals(type);
            if (!eInvoice && !ContentSniffer.SUPPORTED_TYPES.contains(type)) {
                throw MailImportRefusal.MAILBOX_RULE_FILE_KIND_UNKNOWN.raise(type);
            }
        }
        if (request.action() == MailRuleAction.MOVE && blankToNull(request.moveToFolder()) == null) {
            throw MailImportRefusal.MAILBOX_RULE_FOLDER_MISSING.raise();
        }
    }

    /**
     * Refuses a target whose module the station has switched off, so no rule is newly pointed somewhere it
     * cannot file. A rule keeping its target is not held to this: switching a module off does not make its rules
     * unchangeable.
     */
    private void requireTargetOn(int stationId, MailRuleTarget target) {
        if (target.module().isOffIn(modules.disabledAt(stationId))) {
            throw MailImportRefusal.MAILBOX_RULE_TARGET_SWITCHED_OFF.raise();
        }
    }

    private static MailRuleTarget targetOf(RuleRequest request) {
        return Objects.requireNonNullElse(request.target(), MailRuleTarget.DOCUMENTS);
    }

    /**
     * The finance defaults a rule is written with, or null for a rule filing into the documents.
     *
     * <p>The account and category have to belong to the rule's station, and the category has to take money going
     * the rule's way. An account newly chosen has to be one the caller keeps the books of, since only its
     * bookkeepers put an invoice on an account. One that is archived is refused when it is newly chosen; one the
     * rule already had stays, so a rule whose account was archived can still be changed in other ways, and its
     * invoices simply arrive without it.
     *
     * @param session the caller, at the station the rule's mailbox belongs to
     * @param request the rule as it was entered
     * @param current the defaults the rule has now, or null for a new rule or one filing into the documents
     */
    private @Nullable MailRuleFinance financeOf(
            StationSession session, RuleRequest request, @Nullable MailRuleFinance current) {
        if (request.target() != MailRuleTarget.FINANCE_INBOX) return null;
        int stationId = session.stationId();
        var direction = Objects.requireNonNullElse(request.financeDirection(), InvoiceDirection.INCOMING);
        Integer accountId = request.financeAccountId();
        if (accountId != null && (current == null || !accountId.equals(current.accountId()))) {
            var account = invoiceInbox
                    .account(stationId, accountId)
                    .orElseThrow(MailImportRefusal.MAILBOX_RULE_ACCOUNT_NOT_HERE::raise);
            financeAccess.requireBookkeeper(session, accountId);
            if (account.archived()) throw MailImportRefusal.MAILBOX_RULE_FINANCE_ARCHIVED.raise();
        }
        Integer categoryId = request.financeCategoryId();
        if (categoryId != null) {
            var category = invoiceInbox
                    .category(stationId, categoryId)
                    .orElseThrow(MailImportRefusal.MAILBOX_RULE_CATEGORY_NOT_HERE::raise);
            if (!direction.fits(category.direction())) {
                throw MailImportRefusal.MAILBOX_RULE_CATEGORY_DIRECTION.raise();
            }
            if (category.archived() && (current == null || !categoryId.equals(current.categoryId()))) {
                throw MailImportRefusal.MAILBOX_RULE_FINANCE_ARCHIVED.raise();
            }
        }
        return new MailRuleFinance(direction, accountId, categoryId);
    }

    /**
     * Refuses a host this instance may not connect to, and clear text anywhere but the local network.
     *
     * <p>Asked as the mailbox is written so that whoever is setting one up learns now, rather than
     * finding out from a connection test that the address they typed was never going to be tried.
     */
    private void requireReachable(String host, MailSecurity security) {
        var objection = hostPolicy.objection(host, security);
        if (objection.isPresent()) {
            log.info("Mailbox host refused: {}", objection.get());
            throw MailImportRefusal.MAILBOX_HOST_NOT_REACHABLE.raise();
        }
    }

    private void requireSomewhereToPutThePassword() {
        if (!cipher.isConfigured()) {
            throw MailImportRefusal.MAILBOX_PASSWORD_CANNOT_BE_KEPT.raise();
        }
    }

    private static void requireMailboxDetails(String name, String host, String username) {
        requireText(name, MailImportRefusal.MAILBOX_NAME_MISSING, MailImportRefusal.MAILBOX_NAME_TOO_LONG);
        requireText(host, MailImportRefusal.MAILBOX_HOST_MISSING, MailImportRefusal.MAILBOX_HOST_TOO_LONG);
        requireText(username, MailImportRefusal.MAILBOX_USER_MISSING, MailImportRefusal.MAILBOX_USER_TOO_LONG);
    }

    private static void requireText(String value, Refusal missing, Refusal tooLong) {
        if (value == null || value.isBlank()) throw missing.raise();
        if (value.length() > MAX_NAME) throw tooLong.raise();
    }

    private static String folderOr(String folder) {
        return folder == null || folder.isBlank() ? "INBOX" : folder.trim();
    }

    /** The station chooses how often, and never more often than the operator allows. */
    private int heldToTheFloor(int intervalMinutes) {
        return Math.max(intervalMinutes, settings.minimumIntervalMinutes());
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.conf.file.elements.MailImport;
import dev.chojo.ember.feature.finance.service.InvoiceFileReader;
import dev.chojo.ember.feature.mailimport.entity.MailImportOutcome;
import dev.chojo.ember.feature.mailimport.entity.MailLogTarget;
import dev.chojo.ember.feature.mailimport.entity.MailMailbox;
import dev.chojo.ember.feature.mailimport.entity.MailRule;
import dev.chojo.ember.feature.mailimport.entity.MailRuleAction;
import dev.chojo.ember.feature.mailimport.repository.MailImportLogRepository;
import dev.chojo.ember.feature.mailimport.repository.MailMailboxRepository;
import dev.chojo.ember.feature.mailimport.repository.MailRuleRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.storage.credential.CredentialCipher;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * One visit to one mailbox.
 *
 * <p>What a visit does, in order: read the envelopes that arrived since the mailbox starts from, skip the
 * messages already dealt with, find the rule that takes each one, file what its attachments turn out to
 * be, then do what the rule defines with the message. Every message that was read leaves a log entry,
 * including the ones nothing was taken from. One the mail server could not hand over leaves none: it is
 * skipped, and looked at again on the next visit if it is still there.
 */
@Singleton
public class MailImportService {
    private static final Logger log = LoggerFactory.getLogger(MailImportService.class);
    private static final String AUTH_FAILURE = "dmarc=fail";
    private static final String SPF_FAILURE = "spf=fail";
    private static final String XML_AS_TEXT = "text/xml";

    private final MailMailboxRepository mailboxRepository;
    private final MailRuleRepository ruleRepository;
    private final MailImportLogRepository logRepository;
    private final MailFilingService filingService;
    private final StorageQuotaService quotaService;
    private final CredentialCipher cipher;
    private final MailHostPolicy hostPolicy;
    private final DkimVerification dkim;
    private final MailImport settings;
    private final Notifier notifier;
    private final ModuleAvailability modules;

    @Inject
    public MailImportService(
            MailMailboxRepository mailboxRepository,
            MailRuleRepository ruleRepository,
            MailImportLogRepository logRepository,
            MailFilingService filingService,
            StorageQuotaService quotaService,
            CredentialCipher cipher,
            MailHostPolicy hostPolicy,
            DkimVerification dkim,
            MailImport settings,
            Notifier notifier,
            ModuleAvailability modules) {
        this.mailboxRepository = mailboxRepository;
        this.ruleRepository = ruleRepository;
        this.logRepository = logRepository;
        this.filingService = filingService;
        this.quotaService = quotaService;
        this.cipher = cipher;
        this.hostPolicy = hostPolicy;
        this.dkim = dkim;
        this.settings = settings;
        this.notifier = notifier;
        this.modules = modules;
    }

    /**
     * What one visit came to, which is what "run now" reports back to whoever pressed it.
     *
     * @param looked   how many messages were looked at
     * @param imported how many documents were filed
     * @param refused  how many attachments were refused, for any reason
     */
    public record Cycle(int looked, int imported, int refused) {}

    /**
     * Visits one mailbox.
     *
     * <p>Everything that can go wrong with somebody else's mail server goes wrong here, so the failure is
     * recorded on the mailbox and counted rather than thrown at the caller. A mailbox that fails enough
     * times in a row is taken out of the rotation. A single message the server cannot hand over is not
     * such a failure: it is skipped and the rest of the mailbox is read.
     *
     * <p>Only the rules whose module the station has take part in choosing, so a rule of a switched-off module
     * never shadows one that files. A mailbox where no enabled rule files is not read at all; the visit is
     * still recorded, so it is not tried again every minute. Mail that only a rule of a switched-off module
     * would take is written down once as taking nothing and is not marked as dealt with, so it is imported
     * once the module is on again.
     *
     * @param mailbox the mailbox to visit
     * @param now     the moment of the visit
     * @return what the visit came to
     */
    public Cycle run(MailMailbox mailbox, Instant now) {
        List<MailRule> rules = ruleRepository.findByMailbox(mailbox.id());
        if (rules.isEmpty()) {
            mailboxRepository.recordSuccess(mailbox.id(), now);
            return new Cycle(0, 0, 0);
        }
        Set<StationModule> disabled = modules.disabledAt(mailbox.stationId());
        if (rules.stream().noneMatch(rule -> rule.enabled() && RuleSelection.files(rule, disabled))) {
            mailboxRepository.recordSuccess(mailbox.id(), now);
            return new Cycle(0, 0, 0);
        }

        boolean needsWriting = rules.stream().anyMatch(rule -> rule.action() != MailRuleAction.NOTHING);
        long ceiling = quotaService.perFileLimitBytes(mailbox.stationId());
        int looked = 0;
        int imported = 0;
        int refused = 0;

        try (var reader = new MailboxReader(
                hostPolicy,
                mailbox.host(),
                mailbox.port(),
                mailbox.security(),
                mailbox.username(),
                passwordOf(mailbox),
                settings.timeoutSeconds())) {
            reader.open(mailbox.folder(), needsWriting);
            int budget = settings.maxAttachmentsPerCycle();
            for (Message message : reader.since(mailbox.importFrom(), budget)) {
                if (budget <= 0) break;
                var outcome = handleOrSkip(reader, mailbox, rules, disabled, message, ceiling);
                looked++;
                imported += outcome.imported();
                refused += outcome.refused();
                budget -= Math.max(outcome.imported() + outcome.refused(), 1);
            }
            mailboxRepository.recordSuccess(mailbox.id(), now);
            tellAboutUnbound(mailbox, imported, now);
        } catch (Exception e) {
            log.warn("Could not read mailbox {} of station {}", mailbox.id(), mailbox.stationId(), e);
            mailboxRepository.recordFailure(mailbox.id(), now, shortReason(e));
            if (MailImportSchedule.shouldSuspend(mailbox.failureCount() + 1)) {
                mailboxRepository.suspend(mailbox.id());
                log.warn("Mailbox {} suspended after repeated failure", mailbox.id());
                tellAboutSuspension(mailbox, shortReason(e));
            }
        }
        return new Cycle(looked, imported, refused);
    }

    /**
     * Lets whoever looks after the station's mail know that a mailbox has stopped being tried.
     *
     * <p>The error is on the mailbox either way, but nobody goes looking at a page for an import that
     * silently stopped a month ago, so this is pushed rather than waited for.
     */
    private void tellAboutSuspension(MailMailbox mailbox, String reason) {
        try {
            notifier.notify(
                    StationAudience.holders(mailbox.stationId(), StationPermission.STATION_MAIL),
                    NotificationType.MAILBOX_SUSPENDED,
                    NotificationData.of(
                            new NotificationParams.MailboxSuspended(mailbox.name(), reason),
                            new NotificationData.NotificationLink("station-mail-import", Map.of())),
                    Delivery.EVERY_TIME);
        } catch (Exception e) {
            log.warn("Could not say that mailbox {} was suspended", mailbox.id(), e);
        }
    }

    /**
     * Lets whoever may read documents know that paperwork is waiting to be sorted.
     *
     * <p>Filing under nobody is the ordinary outcome, so this is not a failure report. What nobody
     * notices is the store quietly filling up, and one line per cycle is what answers that.
     */
    private void tellAboutUnbound(MailMailbox mailbox, int imported, Instant now) {
        if (imported == 0) return;
        try {
            int unbound = logRepository.countUnboundSince(mailbox.stationId(), now.minus(Duration.ofDays(1)));
            if (unbound == 0) return;
            notifier.notify(
                    StationAudience.holders(mailbox.stationId(), StationPermission.DOCUMENT_READ),
                    NotificationType.MAIL_IMPORT_UNBOUND,
                    NotificationData.of(
                            new NotificationParams.MailImportUnbound(unbound), NotificationLinks.documentStore()),
                    Delivery.EVERY_TIME);
        } catch (Exception e) {
            log.warn("Could not say what arrived unbound for station {}", mailbox.stationId(), e);
        }
    }

    private record Handled(int imported, int refused) {}

    /**
     * Deals with one message, or skips it where the server cannot hand it over.
     *
     * <p>A message another client expunged mid-cycle, or one the server cannot read back, fails on its
     * own and shows nothing about the rest of the mailbox. Failing the cycle for it would fail every cycle
     * after it too, since the mailbox starts from the same moment each time, until the mailbox is
     * suspended over a single message. So it is skipped and counted against the budget like a message
     * that carried nothing. A lost connection still ends the cycle, since every message after it would
     * fail the same way.
     */
    private Handled handleOrSkip(
            MailboxReader reader,
            MailMailbox mailbox,
            List<MailRule> rules,
            Set<StationModule> disabled,
            Message message,
            long ceiling)
            throws Exception {
        try {
            return handle(reader, mailbox, rules, disabled, message, ceiling);
        } catch (MessagingException | IOException e) {
            if (MailboxReader.lostTheConnection(e)) throw e;
            log.warn(
                    "Skipping message {} of mailbox {}, the mail server could not hand it over: {}",
                    message.getMessageNumber(),
                    mailbox.id(),
                    shortReason(e));
            return new Handled(0, 0);
        }
    }

    /**
     * Deals with one message.
     *
     * <p>The identity is written down before the attachments are, because a connection that drops after
     * the import and before the flags are written is exactly the failure that would otherwise import
     * everything a second time.
     */
    private Handled handle(
            MailboxReader reader,
            MailMailbox mailbox,
            List<MailRule> rules,
            Set<StationModule> disabled,
            Message message,
            long ceiling)
            throws Exception {
        var envelope = reader.read(message, anyWantsInline(rules), everyAcceptedType(rules), ceiling);
        var identity =
                MessageIdentity.of(envelope.messageId(), envelope.sender(), envelope.subject(), envelope.receivedAt());

        if (logRepository.hasHandledMessage(mailbox.id(), identity.id())) {
            return new Handled(0, 0);
        }

        var names = envelope.attachments().stream()
                .map(MailboxReader.Attachment::fileName)
                .filter(java.util.Objects::nonNull)
                .toList();
        var chosen = RuleSelection.firstFiling(rules, disabled, envelope.sender(), envelope.subject(), names);

        if (chosen.isEmpty()) {
            var switchedOff = RuleSelection.firstMatch(rules, envelope.sender(), envelope.subject(), names);
            if (switchedOff.isPresent()) return waitForModule(mailbox, switchedOff.get(), envelope, identity.id());
            boolean trustedByAnybody =
                    rules.stream().anyMatch(rule -> SenderPatterns.accepts(rule.senderPatterns(), envelope.sender()));
            filingService.recordUnmatched(
                    mailbox,
                    MailLogTarget.unmatched(rules),
                    envelope,
                    identity.id(),
                    trustedByAnybody ? MailImportOutcome.NO_RULE_MATCHED : MailImportOutcome.SENDER_NOT_ALLOWED,
                    trustedByAnybody
                            ? "The sender is trusted but no rule's filters fit this message"
                            : "No rule of this mailbox trusts that address");
            logRepository.markMessageHandled(mailbox.id(), identity.id(), identity.derived());
            return new Handled(0, 1);
        }

        MailRule rule = chosen.get();
        if (failedItsOwnChecks(envelope.authResult())) {
            filingService.recordRefusal(
                    mailbox,
                    rule,
                    envelope,
                    identity.id(),
                    MailImportOutcome.AUTHENTICATION_FAILED,
                    "The receiving server said the sending domain failed its own published checks");
            logRepository.markMessageHandled(mailbox.id(), identity.id(), identity.derived());
            return new Handled(0, 1);
        }

        if (mailbox.verifyDkim()) {
            var objection = dkim.objection(reader.rawSource(message), envelope.sender());
            if (objection.isPresent()) {
                var refusal = objection.get();
                filingService.recordRefusal(
                        mailbox, rule, envelope, identity.id(), refusal.outcome(), refusal.reason());
                logRepository.markMessageHandled(mailbox.id(), identity.id(), identity.derived());
                return new Handled(0, 1);
            }
        }

        var wanted = envelope.attachments().stream()
                .filter(attachment -> rule.includeInline() || !attachment.inline())
                .filter(attachment -> nameFits(attachment.fileName(), rule.attachmentNameFilter()))
                .toList();

        if (wanted.isEmpty()) {
            filingService.recordRefusal(
                    mailbox,
                    rule,
                    envelope,
                    identity.id(),
                    MailImportOutcome.NO_ATTACHMENT,
                    "Nothing hung off this message that the rule could look at");
            logRepository.markMessageHandled(mailbox.id(), identity.id(), identity.derived());
            return new Handled(0, 1);
        }

        logRepository.markMessageHandled(mailbox.id(), identity.id(), identity.derived());
        int imported = 0;
        int refused = 0;
        for (var attachment : wanted) {
            var outcome = filingService.file(mailbox, rule, envelope, attachment, identity.id());
            if (outcome == MailImportOutcome.IMPORTED) {
                imported++;
            } else {
                refused++;
            }
        }
        applyAction(reader, rule, message);
        return new Handled(imported, refused);
    }

    /**
     * Leaves a message only a rule of a switched-off module would take for later: it is written down once, and
     * not marked as dealt with, so the visit after the module is switched on again imports it.
     */
    private Handled waitForModule(
            MailMailbox mailbox, MailRule rule, MailboxReader.Envelope envelope, String messageId) {
        if (logRepository.hasRecorded(mailbox.id(), messageId, MailImportOutcome.MODULE_OFF)) return new Handled(0, 0);
        filingService.recordRefusal(
                mailbox,
                rule,
                envelope,
                messageId,
                MailImportOutcome.MODULE_OFF,
                "The station has switched off %s, where this rule files; the message waits until it is on again"
                        .formatted(rule.target().module()));
        return new Handled(0, 1);
    }

    /**
     * What becomes of the message once its attachments are dealt with.
     *
     * <p>A message whose disposal fails is still a message that was imported, so this is written down and
     * not thrown: the alternative is a cycle that files a document and then reports the whole visit as a
     * failure because a folder could not be made. Doing nothing is a choice of its own, for a read-only
     * account that cannot be asked to change anything.
     */
    private void applyAction(MailboxReader reader, MailRule rule, Message message) {
        try {
            switch (rule.action()) {
                case MARK_SEEN -> reader.markSeen(message);
                case FLAG -> reader.flag(message);
                case MOVE -> {
                    String folder = rule.moveToFolder();
                    if (folder != null && !folder.isBlank()) {
                        reader.moveTo(message, folder);
                    }
                }
                case NOTHING -> {}
            }
        } catch (Exception e) {
            log.warn("Rule {} could not do what it says with a message it took", rule.id(), e);
        }
    }

    /**
     * Whether the receiving server reported the sending domain failed its own checks.
     *
     * <p>Only an explicit failure is refused, and a message carrying no verdict is let through. That is
     * not because the header could be forged: a sender's own header is prepended below the receiving
     * server's, and what is read here is the topmost one, which they cannot write. It is because plenty
     * of providers write no such header at all, so demanding a verdict would refuse ordinary mail on
     * those servers rather than catching anything.
     *
     * <p>What a mailbox can demand instead is a signature, checked here rather than read off a header,
     * which is what {@link DkimVerification} is for.
     */
    private static boolean failedItsOwnChecks(@Nullable String authResult) {
        if (authResult == null) return false;
        String lower = authResult.toLowerCase(Locale.ROOT);
        return lower.contains(AUTH_FAILURE) || lower.contains(SPF_FAILURE);
    }

    private static boolean nameFits(@Nullable String fileName, @Nullable String filter) {
        if (filter == null || filter.isBlank()) return true;
        if (fileName == null) return false;
        return fileName.toLowerCase(Locale.ROOT).contains(filter.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * The types any rule of this mailbox might want, used for the first cut before anything is fetched.
     *
     * <p>Wider than one rule on purpose: which rule takes the message is not known until its attachment
     * names are, and the sniff after the download is the authority anyway. A rule taking e-invoices as XML also
     * gets the parts declared as {@code text/xml}, which is how plenty of senders declare the same file.
     */
    private static List<String> everyAcceptedType(List<MailRule> rules) {
        var types = new ArrayList<String>();
        for (MailRule rule : rules) {
            for (String type : rule.acceptedTypes()) {
                if (!types.contains(type)) types.add(type);
            }
        }
        if (types.contains(InvoiceFileReader.E_INVOICE_TYPE) && !types.contains(XML_AS_TEXT)) types.add(XML_AS_TEXT);
        return types;
    }

    private static boolean anyWantsInline(List<MailRule> rules) {
        return rules.stream().anyMatch(MailRule::includeInline);
    }

    private String passwordOf(MailMailbox mailbox) {
        return new String(cipher.decrypt(mailbox.password()), StandardCharsets.UTF_8);
    }

    private static String shortReason(Exception e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) return e.getClass().getSimpleName();
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.service;

import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.ContentSniffer;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.InvoiceArrival;
import dev.chojo.ember.feature.finance.service.FinanceInboxArrivals;
import dev.chojo.ember.feature.finance.service.InvoiceFileReader;
import dev.chojo.ember.feature.finance.service.InvoiceInbox;
import dev.chojo.ember.feature.mailimport.entity.MailImportOutcome;
import dev.chojo.ember.feature.mailimport.entity.MailLogTarget;
import dev.chojo.ember.feature.mailimport.entity.MailMailbox;
import dev.chojo.ember.feature.mailimport.entity.MailRule;
import dev.chojo.ember.feature.mailimport.entity.MailRuleFinance;
import dev.chojo.ember.feature.mailimport.entity.MailTitleSource;
import dev.chojo.ember.feature.mailimport.repository.MailImportLogRepository;
import dev.chojo.ember.feature.mailimport.repository.MailOriginRepository;
import dev.chojo.ember.feature.mailimport.service.MailboxReader.Attachment;
import dev.chojo.ember.feature.mailimport.service.MailboxReader.Envelope;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Turning one attachment into a document, or into an invoice in the finance inbox for a rule filing there, or
 * showing why it did not become one.
 *
 * <p>Every path through here ends in a log entry, including the ones that file nothing. A rule that
 * quietly imports nothing is the likeliest complaint this feature will produce, and the log is the only
 * thing that can answer it, so an attachment that is refused is refused out loud.
 */
@Singleton
public class MailFilingService {
    private static final Logger log = LoggerFactory.getLogger(MailFilingService.class);

    private final DocumentService documentService;
    private final InvoiceInbox invoiceInbox;
    private final MailImportLogRepository logRepository;
    private final MailOriginRepository originRepository;
    private final DocumentIntake intake;
    private final MemberNaming memberNaming;
    private final FinanceInboxArrivals inboxArrivals;

    /**
     * How the members of a station are looked up for the subject guess.
     *
     * <p>An interface rather than a repository call so that the guessing can be tested without a station
     * having to exist, since what is worth testing about it is the ambiguity and not the query.
     */
    public interface MemberNaming {
        /**
         * The station's members as candidates for a name in a subject.
         *
         * @param stationId the station
         * @return every member who could be named
         */
        List<SubjectMemberMatch.Candidate> candidates(int stationId);
    }

    @Inject
    public MailFilingService(
            DocumentService documentService,
            InvoiceInbox invoiceInbox,
            MailImportLogRepository logRepository,
            MailOriginRepository originRepository,
            DocumentIntake intake,
            MemberNaming memberNaming,
            FinanceInboxArrivals inboxArrivals) {
        this.documentService = documentService;
        this.inboxArrivals = inboxArrivals;
        this.invoiceInbox = invoiceInbox;
        this.logRepository = logRepository;
        this.originRepository = originRepository;
        this.intake = intake;
        this.memberNaming = memberNaming;
    }

    /**
     * Files one attachment, or records why it was not filed.
     *
     * @param mailbox    the mailbox it arrived in
     * @param rule       the rule that took the message
     * @param envelope   the message it hung off
     * @param attachment the file itself
     * @param messageId  the identity the message was recorded under
     * @return what became of it
     */
    public MailImportOutcome file(
            MailMailbox mailbox, MailRule rule, Envelope envelope, Attachment attachment, String messageId) {
        var recorded = new Recorded(mailbox, rule, envelope, messageId);
        byte[] data = attachment.data();
        if (data == null) {
            return record(
                    recorded,
                    attachment,
                    null,
                    MailImportOutcome.TOO_LARGE,
                    "Refused before it was fetched, on the size or type the mail declared",
                    null);
        }

        String hash = MessageIdentity.hashOf(data);
        var upload = new DocumentIntake.Upload(Objects.requireNonNullElse(attachment.fileName(), ""), null, data);
        String sniffed;
        switch (intake.judge(mailbox.stationId(), StorageCategory.MEMBER_DOCUMENTS, upload)) {
            case DocumentIntake.Verdict.Refused refused -> {
                String kept = refused.reason() == DocumentIntake.Reason.NO_ROOM ? hash : null;
                return record(recorded, attachment, kept, outcomeOf(refused.reason()), refused.detail(), null);
            }
            case DocumentIntake.Verdict.Taken taken
            when !taken.recognised() && takesAsEInvoice(rule, attachment, data) ->
                sniffed = InvoiceFileReader.E_INVOICE_TYPE;
            case DocumentIntake.Verdict.Taken taken
            when !taken.recognised() -> {
                return record(
                        recorded,
                        attachment,
                        null,
                        MailImportOutcome.TYPE_NOT_ALLOWED,
                        "The bytes are not a kind of file this can recognise",
                        null);
            }
            case DocumentIntake.Verdict.Taken taken -> sniffed = taken.mimeType();
        }

        if (data.length < rule.minSizeBytes()) {
            return record(
                    recorded,
                    attachment,
                    null,
                    MailImportOutcome.TOO_SMALL,
                    "%d bytes, under the %d this rule counts as a document".formatted(data.length, rule.minSizeBytes()),
                    null);
        }
        if (!rule.acceptedTypes().contains(sniffed)) {
            return record(
                    recorded,
                    attachment,
                    null,
                    MailImportOutcome.TYPE_NOT_ALLOWED,
                    "%s, which this rule does not accept".formatted(sniffed),
                    null);
        }
        if (logRepository.hasImportedContent(mailbox.stationId(), rule.target(), hash)) {
            return record(
                    recorded,
                    attachment,
                    hash,
                    MailImportOutcome.DUPLICATE,
                    "These same bytes are already in this station's store",
                    null);
        }

        var finance = rule.finance();
        int documentId = finance == null
                ? fileAsDocument(mailbox, rule, envelope, attachment, sniffed, data)
                : fileAsInvoice(mailbox, rule, finance, envelope, attachment, sniffed, data);
        String sender = Objects.requireNonNull(envelope.sender(), "a rule only takes mail whose sender it trusts");
        originRepository.create(documentId, mailbox.id(), sender, envelope.subject(), envelope.receivedAt());
        log.info(
                "Filed an attachment from mail: station={} mailbox={} rule={} target={} document={}",
                mailbox.stationId(),
                mailbox.id(),
                rule.id(),
                rule.target(),
                documentId);
        return record(recorded, attachment, hash, MailImportOutcome.IMPORTED, null, documentId);
    }

    private int fileAsDocument(
            MailMailbox mailbox, MailRule rule, Envelope envelope, Attachment attachment, String sniffed, byte[] data) {
        return documentService
                .store(
                        mailbox.stationId(),
                        membersFor(rule, envelope, mailbox.stationId()),
                        titleFor(rule, envelope, attachment),
                        fileNameFor(attachment, sniffed),
                        sniffed,
                        data,
                        rule.hidden(),
                        rule.keepOnArchive(),
                        Uploader.nobody(),
                        rule.tags())
                .id();
    }

    /**
     * Puts the attachment into the finance inbox as an invoice and notifies whoever sorts the inbox. Tags, hiding and
     * members belong to documents and do not apply; the rule's account and category are put on it only while they are
     * usable.
     */
    private int fileAsInvoice(
            MailMailbox mailbox,
            MailRule rule,
            MailRuleFinance finance,
            Envelope envelope,
            Attachment attachment,
            String sniffed,
            byte[] data) {
        int documentId = invoiceInbox
                .receive(
                        mailbox.stationId(),
                        new InvoiceArrival(
                                titleFor(rule, envelope, attachment),
                                fileNameFor(attachment, sniffed),
                                sniffed,
                                data,
                                Uploader.nobody(),
                                finance.direction(),
                                finance.accountId(),
                                finance.categoryId()))
                .documentId();
        inboxArrivals.arrived(mailbox.stationId(), null);
        return documentId;
    }

    /**
     * Records that a message a rule took was looked at and nothing in it could be taken.
     *
     * @param rule    the rule that took it
     * @param outcome why nothing was taken
     */
    public void recordRefusal(
            MailMailbox mailbox,
            MailRule rule,
            Envelope envelope,
            String messageId,
            MailImportOutcome outcome,
            String reason) {
        recordMessage(mailbox, rule.id(), MailLogTarget.of(rule.target()), envelope, messageId, outcome, reason);
    }

    /**
     * Records that a message no rule took was looked at.
     *
     * @param target  where the entry belongs, after the mailbox's rules
     * @param outcome why no rule took it
     */
    public void recordUnmatched(
            MailMailbox mailbox,
            MailLogTarget target,
            Envelope envelope,
            String messageId,
            MailImportOutcome outcome,
            String reason) {
        recordMessage(mailbox, null, target, envelope, messageId, outcome, reason);
    }

    private void recordMessage(
            MailMailbox mailbox,
            @Nullable Integer ruleId,
            MailLogTarget target,
            Envelope envelope,
            String messageId,
            MailImportOutcome outcome,
            String reason) {
        logRepository.record(
                mailbox.id(),
                mailbox.stationId(),
                ruleId,
                target,
                messageId,
                envelope.sender(),
                envelope.subject(),
                null,
                null,
                outcome,
                reason,
                null);
    }

    /**
     * Whether an attachment the content check does not recognise is taken as an e-invoice: only by a rule filing
     * into the finance inbox that accepts XML, only when the bytes are an e-invoice, and never when its name or
     * declared type claims a kind of file the check would have recognised. Plain XML so never reaches the
     * document store.
     */
    private boolean takesAsEInvoice(MailRule rule, Attachment attachment, byte[] data) {
        return rule.finance() != null
                && rule.acceptedTypes().contains(InvoiceFileReader.E_INVOICE_TYPE)
                && !ContentSniffer.claimsAKnownKind(attachment.fileName(), attachment.declaredType())
                && invoiceInbox.isEInvoiceXml(data);
    }

    /** What the import log calls a file the intake would not take. */
    private static MailImportOutcome outcomeOf(DocumentIntake.Reason reason) {
        return switch (reason) {
            case TOO_LARGE -> MailImportOutcome.TOO_LARGE;
            case NOT_WHAT_IT_IS_CALLED -> MailImportOutcome.TYPE_NOT_ALLOWED;
            case NO_ROOM -> MailImportOutcome.QUOTA_EXCEEDED;
        };
    }

    /**
     * Which members the document is bound to.
     *
     * <p>Filing under nobody is the ordinary outcome rather than a failure, so an empty answer here is
     * the normal one: the mail comes from the office or the scanner and shows nothing about whom it
     * concerns. The subject is the only thing that can show otherwise, which is a guess about a line a
     * human typed and binds nobody where it is ambiguous. The candidates come from the mailbox's own
     * station, so a rule cannot reach a member of another one.
     */
    private List<Integer> membersFor(MailRule rule, Envelope envelope, int stationId) {
        if (!rule.readSubjectForMember()) return List.of();
        return SubjectMemberMatch.soleMatch(envelope.subject(), memberNaming.candidates(stationId))
                .map(candidate -> List.of(candidate.memberId()))
                .orElse(List.of());
    }

    private static String titleFor(MailRule rule, Envelope envelope, Attachment attachment) {
        String subject = envelope.subject();
        if (rule.titleSource() == MailTitleSource.SUBJECT && subject != null) {
            return subject;
        }
        String name = attachment.fileName();
        if (name == null || name.isBlank()) {
            return Objects.requireNonNullElse(subject, "Ohne Titel");
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /**
     * The name the file is kept under, which is the one it arrived with unless it arrived without one.
     *
     * <p>An embedded picture from a phone often has no name at all, and a document store where every
     * third file is called nothing is not usable, so one is made from what the bytes turned out to be.
     */
    private static String fileNameFor(Attachment attachment, String sniffed) {
        String name = attachment.fileName();
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        return "anhang" + extensionFor(sniffed);
    }

    private static String extensionFor(String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "application/pdf" -> ".pdf";
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            case InvoiceFileReader.E_INVOICE_TYPE -> ".xml";
            default -> "";
        };
    }

    /**
     * What every entry of one attachment's log line shares, so the identity the message was recorded
     * under cannot drift from the one the mailbox remembers having handled.
     */
    private record Recorded(MailMailbox mailbox, MailRule rule, Envelope envelope, String messageId) {}

    private MailImportOutcome record(
            Recorded recorded,
            Attachment attachment,
            @Nullable String hash,
            MailImportOutcome outcome,
            @Nullable String reason,
            @Nullable Integer documentId) {
        logRepository.record(
                recorded.mailbox().id(),
                recorded.mailbox().stationId(),
                recorded.rule().id(),
                MailLogTarget.of(recorded.rule().target()),
                recorded.messageId(),
                recorded.envelope().sender(),
                recorded.envelope().subject(),
                attachment.fileName(),
                hash,
                outcome,
                reason,
                documentId);
        return outcome;
    }
}

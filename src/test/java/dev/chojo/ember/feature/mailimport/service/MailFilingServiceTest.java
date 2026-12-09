/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.service;

import dev.chojo.ember.conf.file.elements.Storage;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.DocumentFilter;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.service.FinanceInboxArrivals;
import dev.chojo.ember.feature.finance.service.InvoiceFileReader;
import dev.chojo.ember.feature.finance.service.InvoiceInbox;
import dev.chojo.ember.feature.mailimport.entity.MailImportOutcome;
import dev.chojo.ember.feature.mailimport.entity.MailLogTarget;
import dev.chojo.ember.feature.mailimport.entity.MailMailbox;
import dev.chojo.ember.feature.mailimport.entity.MailRule;
import dev.chojo.ember.feature.mailimport.entity.MailRuleAction;
import dev.chojo.ember.feature.mailimport.entity.MailRuleFinance;
import dev.chojo.ember.feature.mailimport.entity.MailSecurity;
import dev.chojo.ember.feature.mailimport.entity.MailTitleSource;
import dev.chojo.ember.feature.mailimport.repository.MailImportLogRepository;
import dev.chojo.ember.feature.mailimport.repository.MailMailboxRepository;
import dev.chojo.ember.feature.mailimport.repository.MailOriginRepository;
import dev.chojo.ember.feature.mailimport.service.MailboxReader.Attachment;
import dev.chojo.ember.feature.mailimport.service.MailboxReader.Envelope;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.backend.local.LocalStorageBackend;
import dev.chojo.ember.feature.storage.credential.EncryptedBlob;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MailFilingServiceTest extends RepositoryTestBase {

    @TempDir
    static Path storageRoot;

    private static MailFilingService service;
    private static StorageQuotaService quotaService;
    private static MailOriginRepository originRepository;
    private static MailImportLogRepository logRepository;
    private static Station station;
    private static Account account;
    private static int memberId;
    private static MailMailbox mailbox;
    private static int ruleId;
    private static FinanceFixture finance;
    private static final FinanceInvoiceRepository invoiceRepository = new FinanceInvoiceRepository();
    private static final FinanceInboxArrivals arrivals = mock(FinanceInboxArrivals.class);

    private static final Instant ARRIVED = Instant.parse("2026-09-10T08:15:00Z");

    /** The whole store, hidden documents included. */
    private static final DocumentFilter EVERYTHING = new DocumentFilter(List.of(), null, true, false, false, false);

    @BeforeAll
    static void setup() {
        var backend = new LocalStorageBackend(storageRoot);
        var storage = new StorageService(new StorageBackendResolver(backend), backend);
        var documentService = newDocumentService(storage);
        quotaService = new StorageQuotaService(storageUsageRepo, new Storage(), new DomainEventBus(Set.of()));
        originRepository = new MailOriginRepository();
        logRepository = new MailImportLogRepository();
        station = stationRepo.create("Filing Station");
        account = accountRepo.create("filing@test.com", "Anna", "Weber");
        memberId = stationMemberRepo.create(station.id(), account.id()).id();
        finance = FinanceFixture.at(station);
        service = new MailFilingService(
                documentService,
                new InvoiceInbox(
                        invoiceRepository,
                        new FinanceAccountRepository(),
                        new FinanceCategoryRepository(),
                        documentService,
                        new InvoiceFileReader(),
                        new FinanceAddressBookRepository()),
                logRepository,
                originRepository,
                new DocumentIntake(quotaService),
                stationId -> List.of(new SubjectMemberMatch.Candidate(memberId, "Anna Weber")),
                arrivals);
        mailbox = new MailMailboxRepository()
                .create(
                        station.id(),
                        "Archiv",
                        "imap.musterstadt.de",
                        993,
                        MailSecurity.SSL,
                        "archive",
                        new EncryptedBlob(new byte[12], new byte[16]),
                        "INBOX",
                        false,
                        15,
                        Instant.parse("2026-09-01T00:00:00Z"));
        ruleId = new dev.chojo.ember.feature.mailimport.repository.MailRuleRepository()
                .create(
                        mailbox.id(),
                        "Bescheinigungen",
                        0,
                        null,
                        null,
                        List.of("application/pdf"),
                        0L,
                        false,
                        MailTitleSource.SUBJECT,
                        false,
                        false,
                        false,
                        MailRuleAction.MARK_SEEN,
                        null,
                        List.of("*@musterstadt.de"),
                        List.of("Attest"))
                .id();
    }

    /** Ignores a file that will not delete, because a leftover temporary file is not worth failing a test over. */
    @AfterAll
    static void cleanup() throws IOException {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
        if (storageRoot != null && Files.exists(storageRoot)) {
            try (var walk = Files.walk(storageRoot)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                    }
                });
            }
        }
    }

    private static byte[] pdf(String marker) {
        return ("%PDF-1.7\n" + marker).getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] png() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    }

    private static Envelope envelope(String subject, Attachment... attachments) {
        return new Envelope(
                "<msg@musterstadt.de>", "post@musterstadt.de", subject, ARRIVED, null, List.of(attachments));
    }

    private static Attachment attachment(String name, byte[] data) {
        return new Attachment(name, "application/pdf", data == null ? -1 : data.length, false, data);
    }

    private static MailRule rule(boolean readSubject, long minSize, List<String> types, MailTitleSource title) {
        return new MailRule(
                ruleId,
                mailbox.id(),
                "Bescheinigungen",
                0,
                true,
                null,
                null,
                types,
                minSize,
                false,
                title,
                false,
                false,
                readSubject,
                MailRuleAction.MARK_SEEN,
                null,
                List.of("*@musterstadt.de"),
                List.of("Attest"),
                null,
                ARRIVED);
    }

    /** A rule filing into the finance inbox, asking for what only documents have, to show none of it applies. */
    private static MailRule financeRule(MailRuleFinance finance) {
        return new MailRule(
                ruleId,
                mailbox.id(),
                "Rechnungen",
                0,
                true,
                null,
                null,
                List.of("application/pdf"),
                0L,
                false,
                MailTitleSource.SUBJECT,
                true,
                false,
                true,
                MailRuleAction.MARK_SEEN,
                null,
                List.of("*@musterstadt.de"),
                List.of("Attest"),
                finance,
                ARRIVED);
    }

    /** Files one attachment through a finance rule and returns the invoice it became. */
    private static FinanceInvoice fileInvoice(MailRuleFinance finance, String subject, String marker) {
        var outcome = service.file(
                mailbox,
                financeRule(finance),
                envelope(subject + " Anna Weber", attachment("rechnung.pdf", pdf(marker))),
                attachment("rechnung.pdf", pdf(marker)),
                "<" + marker + "@musterstadt.de>");
        assertEquals(MailImportOutcome.IMPORTED, outcome);
        var entry = logRepository.findByStation(station.id(), 1, 0).getFirst();
        int documentId = Objects.requireNonNull(entry.documentId());
        var invoice = invoiceRepository.findByStation(station.id()).stream()
                .map(InvoiceView::invoice)
                .filter(candidate -> candidate.documentId() == documentId)
                .findFirst()
                .orElseThrow();
        assertEquals(MailLogTarget.FINANCE_INBOX, entry.target());
        assertEquals(invoice.id(), entry.invoiceId());
        return invoice;
    }

    private static MailRule plainRule() {
        return rule(false, 0L, List.of("application/pdf"), MailTitleSource.SUBJECT);
    }

    /**
     * Filing under nobody is the ordinary outcome of this feature, not a failure: the mail comes from the
     * office and shows nothing about whom it concerns.
     */
    @Test
    @Order(1)
    void anAttachmentBecomesADocumentBoundToNobody() {
        var outcome = service.file(
                mailbox,
                plainRule(),
                envelope("Pruefbescheinigung Leiter", attachment("pruefung.pdf", pdf("one"))),
                attachment("pruefung.pdf", pdf("one")),
                "<msg@musterstadt.de>");

        assertEquals(MailImportOutcome.IMPORTED, outcome);
        var filed = memberDocumentRepo.findByStation(station.id(), EVERYTHING, "simple", 10, 0).stream()
                .filter(document -> "Pruefbescheinigung Leiter".equals(document.title()))
                .findFirst()
                .orElseThrow();
        assertEquals("application/pdf", filed.mimeType());
        assertTrue(memberDocumentRepo.hasNoMembers(filed.id()), "nobody in particular, which is normal");
        assertEquals(
                List.of("Attest"),
                memberDocumentRepo.findTags(filed.id()).stream()
                        .map(tag -> tag.name())
                        .toList());
    }

    /**
     * A document with no uploader would show an empty one and give no hint, so where it came from is
     * written onto the document itself and outlives the log.
     */
    @Test
    @Order(2)
    void aFiledDocumentSaysItArrivedByMail() {
        var filed = memberDocumentRepo.findByStation(station.id(), EVERYTHING, "simple", 10, 0).stream()
                .filter(document -> "Pruefbescheinigung Leiter".equals(document.title()))
                .findFirst()
                .orElseThrow();

        var origin = originRepository.findByDocument(filed.id()).orElseThrow();
        assertEquals("post@musterstadt.de", origin.sender());
        assertEquals("Pruefbescheinigung Leiter", origin.subject());
        assertEquals(mailbox.id(), origin.mailboxId());
        assertEquals(1, originRepository.findByDocuments(List.of(filed.id())).size());
        assertEquals(0, originRepository.findByDocuments(List.of()).size());
    }

    @Test
    @Order(3)
    void theSameBytesArrivingAgainAreADuplicate() {
        var outcome = service.file(
                mailbox,
                plainRule(),
                envelope("Weitergeleitet", attachment("pruefung.pdf", pdf("one"))),
                attachment("pruefung.pdf", pdf("one")),
                "<forwarded@musterstadt.de>");

        assertEquals(MailImportOutcome.DUPLICATE, outcome);
    }

    /** The cheapest guard there is against an executable arriving as a document. */
    @Test
    @Order(4)
    void aFileWhoseNameContradictsItsBytesIsRefused() {
        var outcome = service.file(
                mailbox,
                plainRule(),
                envelope("Rechnung", attachment("rechnung.pdf", png())),
                attachment("rechnung.pdf", png()),
                "<lying@musterstadt.de>");

        assertEquals(MailImportOutcome.TYPE_NOT_ALLOWED, outcome);
    }

    @Test
    @Order(5)
    void bytesOfAKindTheRuleDoesNotWantAreRefused() {
        var outcome = service.file(
                mailbox,
                plainRule(),
                envelope("Foto", attachment("foto.png", png())),
                attachment("foto.png", png()),
                "<photo@musterstadt.de>");

        assertEquals(MailImportOutcome.TYPE_NOT_ALLOWED, outcome);
    }

    @Test
    @Order(6)
    void bytesNothingCanBeMadeOfAreRefused() {
        byte[] nonsense = "just text".getBytes(StandardCharsets.UTF_8);
        var outcome = service.file(
                mailbox,
                plainRule(),
                envelope("Notiz", attachment("notiz.txt", nonsense)),
                attachment("notiz.txt", nonsense),
                "<text@musterstadt.de>");

        assertEquals(MailImportOutcome.TYPE_NOT_ALLOWED, outcome);
    }

    /** What keeps the store from filling with the crest in everybody's signature. */
    @Test
    @Order(7)
    void somethingTooSmallToBeADocumentIsRefused() {
        var outcome = service.file(
                mailbox,
                rule(false, 1_000_000L, List.of("application/pdf"), MailTitleSource.SUBJECT),
                envelope("Klein", attachment("klein.pdf", pdf("small"))),
                attachment("klein.pdf", pdf("small")),
                "<small@musterstadt.de>");

        assertEquals(MailImportOutcome.TOO_SMALL, outcome);
    }

    /** A part refused before it was fetched has no bytes to judge, and shows that rather than crashing. */
    @Test
    @Order(8)
    void somethingNeverFetchedIsRecordedAsTooLarge() {
        var outcome = service.file(
                mailbox,
                plainRule(),
                envelope("Video", attachment("video.mp4", null)),
                attachment("video.mp4", null),
                "<big@musterstadt.de>");

        assertEquals(MailImportOutcome.TOO_LARGE, outcome);
    }

    /**
     * Reading a name out of a line a human typed is a guess, so a rule has to ask for it. One that does
     * not files under nobody however plainly the subject names somebody.
     */
    @Test
    @Order(9)
    void aSubjectIsNotReadWhereTheRuleDidNotAskForIt() {
        var outcome = service.file(
                mailbox,
                plainRule(),
                envelope("Unterlagen Anna Weber", attachment("brief.pdf", pdf("notasked"))),
                attachment("brief.pdf", pdf("notasked")),
                "<notasked@musterstadt.de>");

        assertEquals(MailImportOutcome.IMPORTED, outcome);
        var filed = memberDocumentRepo.findByStation(station.id(), EVERYTHING, "simple", 20, 0).stream()
                .filter(document -> "Unterlagen Anna Weber".equals(document.title()))
                .findFirst()
                .orElseThrow();
        assertTrue(memberDocumentRepo.hasNoMembers(filed.id()));
    }

    @Test
    @Order(10)
    void aSubjectNamingOneMemberFilesUnderThemWhenTheRuleAsks() {
        var outcome = service.file(
                mailbox,
                rule(true, 0L, List.of("application/pdf"), MailTitleSource.SUBJECT),
                envelope("Attest Anna Weber", attachment("attest.pdf", pdf("subject"))),
                attachment("attest.pdf", pdf("subject")),
                "<subject@musterstadt.de>");

        assertEquals(MailImportOutcome.IMPORTED, outcome);
        var filed = memberDocumentRepo.findByStation(
                station.id(), new DocumentFilter(List.of(memberId), null, true, false, false, false), "simple", 20, 0);
        assertTrue(filed.stream().anyMatch(document -> "Attest Anna Weber".equals(document.title())));
    }

    @Test
    @Order(11)
    void aSubjectNamingNobodyStillFilesTheDocument() {
        var outcome = service.file(
                mailbox,
                rule(true, 0L, List.of("application/pdf"), MailTitleSource.SUBJECT),
                envelope("Rechnung 2026", attachment("rechnung2.pdf", pdf("nobody"))),
                attachment("rechnung2.pdf", pdf("nobody")),
                "<nobody@musterstadt.de>");

        assertEquals(MailImportOutcome.IMPORTED, outcome);
    }

    @Test
    @Order(12)
    void theTitleComesFromTheFileNameWhereTheRuleSaysSo() {
        service.file(
                mailbox,
                rule(false, 0L, List.of("application/pdf"), MailTitleSource.FILE_NAME),
                envelope("Betreff wird ignoriert", attachment("Geraetepruefung.pdf", pdf("byname"))),
                attachment("Geraetepruefung.pdf", pdf("byname")),
                "<byname@musterstadt.de>");

        var filed = memberDocumentRepo.findByStation(station.id(), EVERYTHING, "simple", 30, 0);
        assertTrue(filed.stream().anyMatch(document -> "Geraetepruefung".equals(document.title())));
    }

    /** An embedded picture from a phone often has no name, and a store of files called nothing is unusable. */
    @Test
    @Order(13)
    void anAttachmentWithNoNameIsStillGivenOne() {
        service.file(
                mailbox,
                rule(false, 0L, List.of("application/pdf"), MailTitleSource.FILE_NAME),
                envelope("Ohne Dateiname", new Attachment(null, "application/pdf", 20, true, pdf("noname"))),
                new Attachment(null, "application/pdf", 20, true, pdf("noname")),
                "<noname@musterstadt.de>");

        var filed = memberDocumentRepo.findByStation(station.id(), EVERYTHING, "simple", 40, 0);
        assertTrue(filed.stream().anyMatch(document -> "anhang.pdf".equals(document.fileName())));
    }

    /**
     * A finance rule files an invoice into the inbox: a document of the invoice kind bound to nobody, with the
     * rule's direction, account and category, put in by nobody and carrying none of the rule's tags.
     */
    @Test
    @Order(15)
    void aFinanceRuleFilesAnInvoiceIntoTheInbox() {
        int unbound = logRepository.countUnboundSince(station.id(), Instant.EPOCH);
        var invoice = fileInvoice(
                new MailRuleFinance(
                        InvoiceDirection.INCOMING,
                        finance.account().id(),
                        finance.expense().id()),
                "Rechnung Werkstatt",
                "invoice");

        assertEquals(InvoiceStatus.INBOX, invoice.status());
        verify(arrivals, atLeastOnce()).arrived(station.id(), null);
        assertEquals(InvoiceDirection.INCOMING, invoice.direction());
        assertEquals(finance.account().id(), invoice.accountId());
        assertEquals(finance.expense().id(), invoice.categoryId());
        assertNull(invoice.createdBy());
        var document = memberDocumentRepo.findById(invoice.documentId()).orElseThrow();
        assertTrue(document.invoice());
        assertFalse(document.hidden());
        assertTrue(memberDocumentRepo.hasNoMembers(document.id()), "the subject binds nobody to an invoice");
        assertTrue(memberDocumentRepo.findTags(document.id()).isEmpty());
        assertEquals(
                "post@musterstadt.de",
                originRepository.findByDocument(document.id()).orElseThrow().sender());
        assertEquals(
                unbound,
                logRepository.countUnboundSince(station.id(), Instant.EPOCH),
                "an invoice is not paperwork waiting to be bound to a member");
    }

    /** An account or category that is archived or gone by the time the mail arrives is left off the invoice. */
    @Test
    @Order(16)
    void aFinanceRuleFilesWithoutAnAccountOrCategoryNoLongerUsable() {
        var archived = FinanceFixture.at(station);
        archived.archive();
        var withArchived = fileInvoice(
                new MailRuleFinance(
                        InvoiceDirection.INCOMING,
                        archived.account().id(),
                        archived.expense().id()),
                "Rechnung archiviert",
                "archived");
        assertNull(withArchived.accountId());
        assertNull(withArchived.categoryId());

        var withGone = fileInvoice(new MailRuleFinance(InvoiceDirection.OUTGOING, -1, -1), "Rechnung weg", "gone");
        assertEquals(InvoiceDirection.OUTGOING, withGone.direction());
        assertNull(withGone.accountId());
        assertNull(withGone.categoryId());

        var wrongWay = fileInvoice(
                new MailRuleFinance(
                        InvoiceDirection.OUTGOING,
                        finance.account().id(),
                        finance.expense().id()),
                "Rechnung Gegenrichtung",
                "wrongway");
        assertEquals(finance.account().id(), wrongWay.accountId());
        assertNull(wrongWay.categoryId(), "a category taking money the other way is left off");
    }

    /**
     * What is a duplicate is decided within one target: bytes already kept as a document still become an invoice,
     * once.
     */
    @Test
    @Order(17)
    void aDuplicateIsADuplicateWithinItsTargetOnly() {
        var finance = new MailRuleFinance(InvoiceDirection.INCOMING, null, null);
        var first = service.file(
                mailbox,
                financeRule(finance),
                envelope("Pruefbescheinigung als Rechnung", attachment("pruefung.pdf", pdf("one"))),
                attachment("pruefung.pdf", pdf("one")),
                "<as-invoice@musterstadt.de>");
        var again = service.file(
                mailbox,
                financeRule(finance),
                envelope("Noch einmal", attachment("pruefung.pdf", pdf("one"))),
                attachment("pruefung.pdf", pdf("one")),
                "<as-invoice-again@musterstadt.de>");

        assertEquals(MailImportOutcome.IMPORTED, first, "kept as a document before, not yet as an invoice");
        assertEquals(MailImportOutcome.DUPLICATE, again);
    }

    @Test
    @Order(14)
    void aMessageNothingCouldBeTakenFromIsStillWrittenDown() {
        int before = logRepository.countByStation(station.id());

        service.recordUnmatched(
                mailbox,
                MailLogTarget.DOCUMENTS,
                envelope("Fremder Absender"),
                "<stranger@example.com>",
                MailImportOutcome.SENDER_NOT_ALLOWED,
                "No rule of this mailbox trusts that address");

        assertEquals(before + 1, logRepository.countByStation(station.id()));
        var newest = logRepository.findByStation(station.id(), 1, 0).getFirst();
        assertEquals(MailImportOutcome.SENDER_NOT_ALLOWED, newest.outcome());
        assertEquals("<stranger@example.com>", newest.messageId());
    }
}

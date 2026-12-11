/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.conf.file.elements.MailImport;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.mailimport.entity.MailImportEntry;
import dev.chojo.ember.feature.mailimport.entity.MailImportOutcome;
import dev.chojo.ember.feature.mailimport.entity.MailLogTarget;
import dev.chojo.ember.feature.mailimport.entity.MailMailbox;
import dev.chojo.ember.feature.mailimport.entity.MailRule;
import dev.chojo.ember.feature.mailimport.entity.MailRuleAction;
import dev.chojo.ember.feature.mailimport.entity.MailRuleFinance;
import dev.chojo.ember.feature.mailimport.entity.MailSecurity;
import dev.chojo.ember.feature.mailimport.entity.MailTitleSource;
import dev.chojo.ember.feature.mailimport.service.MailImportGuards;
import dev.chojo.ember.feature.mailimport.service.MailboxService;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.storage.credential.EncryptedBlob;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Mail import files into the document store or the finance inbox, so it is there while either is and gone once
 * both are off.
 */
class MailImportRoutesTest {
    private static final int STATION = 4;

    private final MailboxService mailboxes = mock(MailboxService.class);
    private final ModuleAvailability modules = mock(ModuleAvailability.class);
    private final FinanceAccessService financeAccess = mock(FinanceAccessService.class);
    private final RouteHarness harness = RouteHarness.serving(
            new MailImportRoutes(mailboxes, new MailImportGuards(modules, financeAccess), new MailImport()));

    private void modulesOff(StationModule... off) {
        harness.withModulesOff(off);
        when(modules.disabledAt(anyInt())).thenReturn(StationModule.withChildren(List.of(off)));
    }

    /** A station that keeps documents lists its mailboxes. */
    @Test
    void aStationKeepingDocumentsListsItsMailboxes() {
        modulesOff();
        when(mailboxes.findByStation(STATION)).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION, StationPermission.STATION_MAIL));

        var listed = json(harness.request(client -> client.get(PREFIX + "/station/mail-import/mailboxes", session)));

        assertEquals(0, listed.size());
    }

    /** A station keeping its finances but no documents still sets up mailboxes for the finance inbox. */
    @Test
    void aStationKeepingOnlyFinancesListsItsMailboxes() {
        modulesOff(StationModule.DOCUMENTS);
        when(mailboxes.findByStation(STATION)).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION, StationPermission.STATION_MAIL));

        var listed = json(harness.request(client -> client.get(PREFIX + "/station/mail-import/mailboxes", session)));

        assertEquals(0, listed.size());
    }

    /**
     * A station whose document store and finances are both off, by its own switch or its cluster's denial,
     * answers as if mail import were not there.
     */
    @Test
    void aStationWithoutDocumentsAndFinancesHasNoMailImport() {
        var session = harness.as(TestSessions.member(STATION, StationPermission.STATION_MAIL));
        modulesOff(StationModule.DOCUMENTS, StationModule.FINANCE);

        var refused = harness.request(client -> client.get(PREFIX + "/station/mail-import/mailboxes", session));

        assertEquals(GeneralRefusal.MODULE_SWITCHED_OFF, refusalOf(refused));
    }

    /**
     * A rule filing into the finance inbox binds nobody, so the mail permission is enough to write it; a rule
     * filing into the documents also takes the right to file member paperwork.
     */
    @Test
    void aFinanceRuleNeedsOnlyTheMailPermission() {
        var mailbox = mailbox();
        var rule = storedRule(new MailRuleFinance(InvoiceDirection.INCOMING, null, null));
        when(mailboxes.find(7)).thenReturn(Optional.of(mailbox));
        when(mailboxes.createRule(any(), eq(mailbox), any())).thenReturn(rule);
        var session = harness.as(TestSessions.member(STATION, StationPermission.STATION_MAIL));

        var finance = harness.request(client -> client.post(
                PREFIX + "/station/mail-import/mailboxes/7/rules", RouteHarness.body(rule("FINANCE_INBOX")), session));
        var documents = harness.request(client -> client.post(
                PREFIX + "/station/mail-import/mailboxes/7/rules", RouteHarness.body(rule("DOCUMENTS")), session));

        assertEquals(201, finance.code());
        assertEquals(DocumentRefusal.DOCUMENT_NOT_YOURS_TO_FILE, refusalOf(documents));
    }

    /**
     * Turning a rule from one target into the other touches a document rule either way, so a caller holding only
     * the mail permission is refused in both directions.
     */
    @Test
    void aMailOnlyCallerTurnsNoRuleIntoOrOutOfTheDocuments() {
        when(mailboxes.find(7)).thenReturn(Optional.of(mailbox()));
        var session = harness.as(TestSessions.member(STATION, StationPermission.STATION_MAIL));

        when(mailboxes.findRule(9))
                .thenReturn(Optional.of(storedRule(new MailRuleFinance(InvoiceDirection.INCOMING, null, null))));
        var intoDocuments = harness.request(client ->
                client.put(PREFIX + "/station/mail-import/rules/9", RouteHarness.body(rule("DOCUMENTS")), session));
        when(mailboxes.findRule(9)).thenReturn(Optional.of(storedRule(null)));
        var intoFinance = harness.request(client ->
                client.put(PREFIX + "/station/mail-import/rules/9", RouteHarness.body(rule("FINANCE_INBOX")), session));

        assertEquals(DocumentRefusal.DOCUMENT_NOT_YOURS_TO_FILE, refusalOf(intoDocuments));
        assertEquals(DocumentRefusal.DOCUMENT_NOT_YOURS_TO_FILE, refusalOf(intoFinance));
    }

    private static MailMailbox mailbox() {
        return new MailMailbox(
                7,
                STATION,
                "Rechnungen",
                "imap.musterstadt.de",
                993,
                MailSecurity.SSL,
                "rechnung",
                new EncryptedBlob(new byte[12], new byte[16]),
                "INBOX",
                false,
                true,
                15,
                Instant.EPOCH,
                null,
                null,
                0,
                false,
                Instant.EPOCH);
    }

    /** Rule 9 of mailbox 7, filing into the finance inbox with the defaults given, or into the documents. */
    private static MailRule storedRule(@Nullable MailRuleFinance finance) {
        return new MailRule(
                9,
                7,
                "Rechnungen",
                0,
                true,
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
                List.of("rechnung@lieferant.de"),
                List.of(),
                finance,
                Instant.EPOCH);
    }

    private static String rule(String target) {
        return """
                {"name": "Rechnungen", "position": 0, "enabled": true, "acceptedTypes": ["application/pdf"],
                 "minSizeBytes": 0, "includeInline": false, "titleSource": "SUBJECT", "hidden": false,
                 "keepOnArchive": false, "readSubjectForMember": false, "action": "MARK_SEEN",
                 "senderPatterns": ["rechnung@lieferant.de"], "tags": [], "target": "%s"}""".formatted(target);
    }

    private static MailImportEntry invoiceEntry() {
        return new MailImportEntry(
                1,
                7,
                STATION,
                9,
                "Rechnungen",
                "<rechnung@lieferant.de>",
                "rechnung@lieferant.de",
                "Rechnung 4711",
                "rechnung.pdf",
                "a".repeat(64),
                MailImportOutcome.IMPORTED,
                null,
                40,
                5,
                MailLogTarget.FINANCE_INBOX,
                false,
                Instant.EPOCH);
    }

    /** A document reader reads the entries of document rules only, never those of the finance inbox. */
    @Test
    void aDocumentReaderGetsNoInvoiceEntries() {
        when(mailboxes.log(eq(STATION), any(), anyInt(), anyInt())).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION, StationPermission.DOCUMENT_READ));

        var page = json(harness.request(client -> client.get(PREFIX + "/station/mail-import/log", session)));

        assertEquals(0, page.get("entries").size());
        verify(mailboxes).log(STATION, Set.of(MailLogTarget.DOCUMENTS, MailLogTarget.UNSORTED), 50, 0);
        verify(mailboxes).countLog(STATION, Set.of(MailLogTarget.DOCUMENTS, MailLogTarget.UNSORTED));
    }

    /**
     * Whoever sorts the finance inbox reads the entries of finance rules, also at a station keeping only its
     * finances, and an invoice entry leads to the invoice rather than to a document the documents refuse.
     */
    @Test
    void anInboxSorterReadsInvoiceEntriesWithOnlyTheFinancesOn() {
        modulesOff(StationModule.DOCUMENTS);
        when(financeAccess.sortsInbox(any())).thenReturn(true);
        var sorted = Set.of(MailLogTarget.FINANCE_INBOX, MailLogTarget.UNSORTED);
        when(mailboxes.log(STATION, sorted, 50, 0)).thenReturn(List.of(invoiceEntry()));
        when(mailboxes.countLog(STATION, sorted)).thenReturn(1);
        var session = harness.as(
                TestSessions.member(STATION, StationPermission.FINANCE_MANAGER, StationPermission.DOCUMENT_READ));

        var page = json(harness.request(client -> client.get(PREFIX + "/station/mail-import/log", session)));

        var entry = page.get("entries").get(0);
        assertEquals(1, page.get("total").asInt());
        assertEquals(5, entry.get("invoiceId").asInt());
        assertTrue(entry.get("documentId") == null || entry.get("documentId").isNull());
        assertEquals("FINANCE_INBOX", entry.get("target").asText());
    }

    /** A member who reads neither documents nor the finance inbox reads none of the log. */
    @Test
    void aMemberReadingNeitherIsRefusedTheLog() {
        var session = harness.as(TestSessions.member(STATION, StationPermission.STATION_MAIL));

        var refused = harness.request(client -> client.get(PREFIX + "/station/mail-import/log", session));

        assertEquals(GeneralRefusal.ROUTE_PERMISSION_MISSING, refusalOf(refused));
    }
}

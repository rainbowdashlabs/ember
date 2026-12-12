/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.service;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.MailImportRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.MailImport;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.InvoiceFileReader;
import dev.chojo.ember.feature.finance.service.InvoiceInbox;
import dev.chojo.ember.feature.mailimport.entity.MailLogTarget;
import dev.chojo.ember.feature.mailimport.entity.MailRuleAction;
import dev.chojo.ember.feature.mailimport.entity.MailRuleFinance;
import dev.chojo.ember.feature.mailimport.entity.MailRuleTarget;
import dev.chojo.ember.feature.mailimport.entity.MailSecurity;
import dev.chojo.ember.feature.mailimport.entity.MailTitleSource;
import dev.chojo.ember.feature.mailimport.repository.MailImportLogRepository;
import dev.chojo.ember.feature.mailimport.repository.MailMailboxRepository;
import dev.chojo.ember.feature.mailimport.repository.MailRuleRepository;
import dev.chojo.ember.feature.mailimport.route.MailImportRoutes.RuleRequest;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.storage.credential.CredentialCipher;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Setting a mailbox up, and everything that is refused as it is typed rather than discovered an hour
 * later by a thread nobody is watching.
 */
class MailboxServiceTest extends RepositoryTestBase {

    private static final String USER = "archive@musterstadt.de";
    private static final String PASSWORD = "not-a-real-password";
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    private static GreenMail greenMail;
    private static MailboxService service;
    private static MailboxService withoutAKey;
    private static MailboxService publicHostsOnly;
    private static Station station;
    private static FinanceFixture finance;
    private static Account account;
    private static Account otherAccount;
    private static StationMember member;
    private static StationMember other;

    @BeforeAll
    static void setup() {
        greenMail = new GreenMail(new ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_IMAP));
        greenMail.start();
        greenMail.setUser(USER, USER, PASSWORD);

        var mailboxRepository = new MailMailboxRepository();
        var ruleRepository = new MailRuleRepository();
        var logRepository = new MailImportLogRepository();
        var importService = mock(MailImportService.class);
        var invoiceInbox = new InvoiceInbox(
                new FinanceInvoiceRepository(),
                new FinanceAccountRepository(),
                new FinanceCategoryRepository(),
                newDocumentService(),
                new InvoiceFileReader(),
                new FinanceAddressBookRepository());
        var financeAccess = new FinanceAccessService(
                new FinanceAccountRepository(),
                new FinanceFundRepository(),
                restrictionService,
                new FinanceBudgetRepository());
        service = new MailboxService(
                mailboxRepository,
                ruleRepository,
                logRepository,
                importService,
                new CredentialCipher(KEY),
                MailHostPolicies.allowingTheLocalNetwork(),
                new MailImport(),
                invoiceInbox,
                financeAccess,
                new ModuleAvailability(stationRepo, clusterRepo));
        withoutAKey = new MailboxService(
                mailboxRepository,
                ruleRepository,
                logRepository,
                importService,
                new CredentialCipher(""),
                MailHostPolicies.allowingTheLocalNetwork(),
                new MailImport(),
                invoiceInbox,
                financeAccess,
                new ModuleAvailability(stationRepo, clusterRepo));
        publicHostsOnly = new MailboxService(
                mailboxRepository,
                ruleRepository,
                logRepository,
                importService,
                new CredentialCipher(KEY),
                MailHostPolicies.publicHostsOnly(),
                new MailImport(),
                invoiceInbox,
                financeAccess,
                new ModuleAvailability(stationRepo, clusterRepo));

        station = stationRepo.create("Mailbox Service Station");
        account = accountRepo.create("mailbox-service@test.com", "Box", "Tester");
        member = stationMemberRepo.create(station.id(), account.id());
        otherAccount = accountRepo.create("mailbox-service-other@test.com", "Otto", "Postfach");
        other = stationMemberRepo.create(station.id(), otherAccount.id());
        finance = FinanceFixture.at(station).keptBy(restrictionService, member.id());
    }

    @AfterAll
    static void cleanup() {
        if (greenMail != null) greenMail.stop();
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
        accountRepo.delete(otherAccount.id());
    }

    /** The member setting up the mail, who keeps the books of the fixture's account. */
    private static StationSession keeper() {
        return stationSession(member, StationPermission.STATION_MAIL);
    }

    private int mailboxId() {
        return service.create(
                        station.id(),
                        "Archiv",
                        "127.0.0.1",
                        greenMail.getImap().getPort(),
                        MailSecurity.NONE,
                        USER,
                        PASSWORD,
                        "INBOX",
                        false,
                        15,
                        Instant.now())
                .id();
    }

    /** A rule filing into the finance inbox, asking for tags and hiding that do not apply to invoices. */
    private static RuleRequest financeRequest(
            @Nullable InvoiceDirection direction, @Nullable Integer accountId, @Nullable Integer categoryId) {
        return new RuleRequest(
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
                true,
                true,
                MailRuleAction.MARK_SEEN,
                null,
                List.of("rechnung@lieferant.de"),
                List.of("Rechnung"),
                MailRuleTarget.FINANCE_INBOX,
                direction,
                accountId,
                categoryId);
    }

    private static RuleRequest ruleRequest(
            List<String> senders, List<String> types, MailRuleAction action, String folder) {
        return new RuleRequest(
                "Bescheinigungen",
                0,
                true,
                null,
                null,
                types,
                0L,
                false,
                MailTitleSource.SUBJECT,
                false,
                false,
                false,
                action,
                folder,
                senders,
                List.of(),
                null,
                null,
                null,
                null);
    }

    /**
     * Without an encryption key there is nowhere safe to put a password, and storing it in the clear is
     * not an option this offers.
     */
    @Test
    void withoutAnEncryptionKeyAMailboxCannotBeSavedAtAll() {
        assertFalse(withoutAKey.canStorePasswords());
        assertTrue(service.canStorePasswords());

        assertThrows(
                RefusalResponse.class,
                () -> withoutAKey.create(
                        station.id(),
                        "Archiv",
                        "imap.musterstadt.de",
                        993,
                        MailSecurity.SSL,
                        USER,
                        PASSWORD,
                        "INBOX",
                        false,
                        15,
                        Instant.now()));
    }

    @Test
    void aMailboxNeedsAHostAUserAndAPassword() {
        assertThrows(
                RefusalResponse.class,
                () -> service.create(
                        station.id(),
                        "Archiv",
                        "imap.x.de",
                        993,
                        MailSecurity.SSL,
                        USER,
                        null,
                        "INBOX",
                        false,
                        15,
                        Instant.now()));
        assertThrows(
                RefusalResponse.class,
                () -> service.create(
                        station.id(),
                        "  ",
                        "imap.x.de",
                        993,
                        MailSecurity.SSL,
                        USER,
                        PASSWORD,
                        "INBOX",
                        false,
                        15,
                        Instant.now()));
        assertThrows(
                RefusalResponse.class,
                () -> service.create(
                        station.id(),
                        "Archiv",
                        "",
                        993,
                        MailSecurity.SSL,
                        USER,
                        PASSWORD,
                        "INBOX",
                        false,
                        15,
                        Instant.now()));
        assertThrows(
                RefusalResponse.class,
                () -> service.create(
                        station.id(),
                        "Archiv",
                        "imap.x.de",
                        993,
                        MailSecurity.SSL,
                        " ",
                        PASSWORD,
                        "INBOX",
                        false,
                        15,
                        Instant.now()));
        assertThrows(
                RefusalResponse.class,
                () -> service.create(
                        station.id(),
                        "x".repeat(500),
                        "imap.x.de",
                        993,
                        MailSecurity.SSL,
                        USER,
                        PASSWORD,
                        "INBOX",
                        false,
                        15,
                        Instant.now()));
    }

    /**
     * Connecting a mailbox is a station setting, so without this a station manager could aim one at
     * loopback or an address inside the deployment and read off the connection test whether anything
     * answered there.
     */
    @Test
    void anAddressInsideTheDeploymentIsRefused() {
        assertThrows(
                RefusalResponse.class,
                () -> publicHostsOnly.create(
                        station.id(),
                        "Innen",
                        "127.0.0.1",
                        993,
                        MailSecurity.SSL,
                        USER,
                        PASSWORD,
                        "INBOX",
                        false,
                        15,
                        Instant.now()));
    }

    /** A password sent in the clear to a host on the internet is a password given away. */
    @Test
    void anUnencryptedMailboxIsOnlyOfferedOnYourOwnNetwork() {
        assertThrows(
                RefusalResponse.class,
                () -> service.create(
                        station.id(),
                        "Offen",
                        "8.8.8.8",
                        143,
                        MailSecurity.NONE,
                        USER,
                        PASSWORD,
                        "INBOX",
                        false,
                        15,
                        Instant.now()));

        var nextDoor = service.create(
                station.id(),
                "Nebenan",
                "127.0.0.1",
                greenMail.getImap().getPort(),
                MailSecurity.NONE,
                USER,
                PASSWORD,
                "INBOX",
                false,
                15,
                Instant.now());

        assertEquals(MailSecurity.NONE, nextDoor.security());
    }

    /** The floor belongs to the operator, so asking for one minute gets the floor and not one minute. */
    @Test
    void aStationCannotAskToBeVisitedMoreOftenThanTheOperatorAllows() {
        var eager = service.create(
                station.id(),
                "Ungeduldig",
                "imap.musterstadt.de",
                993,
                MailSecurity.SSL,
                USER,
                PASSWORD,
                "INBOX",
                false,
                1,
                Instant.now());

        assertEquals(15, eager.intervalMinutes());
        assertEquals(
                "INBOX",
                service.create(
                                station.id(),
                                "Leer",
                                "imap.x.de",
                                993,
                                MailSecurity.SSL,
                                USER,
                                PASSWORD,
                                "  ",
                                false,
                                15,
                                Instant.now())
                        .folder());
    }

    @Test
    void aMailboxThatIsNotThereIsNotFound() {
        assertTrue(service.find(-1).isEmpty());
        assertThrows(RefusalResponse.class, () -> service.require(-1));
        assertTrue(service.findRule(-1).isEmpty());
        assertThrows(RefusalResponse.class, () -> service.requireRule(-1));
    }

    /**
     * The refusal that matters most. A rule with no sender pattern would be legal, would fail closed, and
     * would silently file nothing, which is the complaint this feature is likeliest to produce.
     */
    @Test
    void aRuleThatTrustsNobodyIsRefusedAsItIsWritten() {
        var mailbox = service.require(mailboxId());

        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(List.of(), List.of("application/pdf"), MailRuleAction.NOTHING, null)));
        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(null, List.of("application/pdf"), MailRuleAction.NOTHING, null)));
    }

    @Test
    void aPatternThatIsNeitherFormIsRefused() {
        var mailbox = service.require(mailboxId());

        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(List.of("*"), List.of("application/pdf"), MailRuleAction.NOTHING, null)));
        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(List.of(".*"), List.of("application/pdf"), MailRuleAction.NOTHING, null)));
        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(
                                List.of("musterstadt.de"), List.of("application/pdf"), MailRuleAction.NOTHING, null)));
    }

    @Test
    void aRuleHasToSayWhichKindsOfFileItTakes() {
        var mailbox = service.require(mailboxId());

        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(List.of("*@musterstadt.de"), List.of(), MailRuleAction.NOTHING, null)));
        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(List.of("*@musterstadt.de"), null, MailRuleAction.NOTHING, null)));
        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(
                                List.of("*@musterstadt.de"),
                                List.of("application/x-msdownload"),
                                MailRuleAction.NOTHING,
                                null)));
    }

    @Test
    void movingAMessageNeedsSomewhereToMoveItTo() {
        var mailbox = service.require(mailboxId());

        assertThrows(
                RefusalResponse.class,
                () -> service.createRule(
                        keeper(),
                        mailbox,
                        ruleRequest(
                                List.of("*@musterstadt.de"), List.of("application/pdf"), MailRuleAction.MOVE, " ")));

        var moved = service.createRule(
                keeper(),
                mailbox,
                ruleRequest(List.of("*@musterstadt.de"), List.of("application/pdf"), MailRuleAction.MOVE, "Erledigt"));
        assertEquals("Erledigt", moved.moveToFolder());
    }

    @Test
    void aRuleCanBeWrittenChangedAndTakenAway() {
        var mailbox = service.require(mailboxId());
        var rule = service.createRule(
                keeper(),
                mailbox,
                ruleRequest(List.of("*@musterstadt.de"), List.of("application/pdf"), MailRuleAction.MARK_SEEN, null));

        assertEquals(1, service.rulesOf(mailbox.id()).size());
        assertTrue(service.updateRule(
                keeper(),
                rule,
                ruleRequest(List.of("post@musterstadt.de"), List.of("image/png"), MailRuleAction.FLAG, null)));
        assertEquals(List.of("image/png"), service.requireRule(rule.id()).acceptedTypes());
        assertTrue(service.deleteRule(rule.id()));
        assertTrue(service.rulesOf(mailbox.id()).isEmpty());
    }

    /**
     * A finance rule keeps its direction, account and category, and none of what only documents have: tags,
     * hiding and reading a member from the subject. Left without a direction it files incoming invoices.
     */
    @Test
    void aFinanceRuleKeepsItsDefaultsAndNothingOfTheDocuments() {
        var mailbox = service.require(mailboxId());
        var rule = service.createRule(
                keeper(),
                mailbox,
                financeRequest(
                        InvoiceDirection.INCOMING,
                        finance.account().id(),
                        finance.expense().id()));

        assertEquals(MailRuleTarget.FINANCE_INBOX, rule.target());
        assertEquals(
                new MailRuleFinance(
                        InvoiceDirection.INCOMING,
                        finance.account().id(),
                        finance.expense().id()),
                rule.finance());
        assertTrue(rule.tags().isEmpty());
        assertFalse(rule.hidden());
        assertFalse(rule.readSubjectForMember());

        assertTrue(service.updateRule(keeper(), rule, financeRequest(null, null, null)));
        assertEquals(
                new MailRuleFinance(InvoiceDirection.INCOMING, null, null),
                service.requireRule(rule.id()).finance());

        assertTrue(service.updateRule(
                keeper(),
                rule,
                ruleRequest(List.of("*@musterstadt.de"), List.of("application/pdf"), MailRuleAction.NOTHING, null)));
        var documents = service.requireRule(rule.id());
        assertEquals(MailRuleTarget.DOCUMENTS, documents.target());
        assertNull(documents.finance());
    }

    /**
     * The account and category of a finance rule belong to its station, and the category takes money going the
     * rule's way. An archived one is refused when it is newly chosen and kept when the rule already had it.
     */
    @Test
    void aFinanceRuleTakesOnlyTheStationsOwnFittingAccountAndCategory() {
        var mailbox = service.require(mailboxId());
        var other = FinanceFixture.at(stationRepo.create("Other Finance Station"));
        try {
            assertRefused(
                    MailImportRefusal.MAILBOX_RULE_ACCOUNT_NOT_HERE,
                    () -> service.createRule(
                            keeper(),
                            mailbox,
                            financeRequest(
                                    InvoiceDirection.INCOMING, other.account().id(), null)));
            assertRefused(
                    MailImportRefusal.MAILBOX_RULE_CATEGORY_NOT_HERE,
                    () -> service.createRule(
                            keeper(),
                            mailbox,
                            financeRequest(
                                    InvoiceDirection.INCOMING,
                                    null,
                                    other.expense().id())));
            assertRefused(
                    MailImportRefusal.MAILBOX_RULE_CATEGORY_DIRECTION,
                    () -> service.createRule(
                            keeper(),
                            mailbox,
                            financeRequest(
                                    InvoiceDirection.INCOMING,
                                    null,
                                    finance.income().id())));
            assertRefused(
                    MailImportRefusal.MAILBOX_RULE_CATEGORY_DIRECTION,
                    () -> service.createRule(
                            keeper(),
                            mailbox,
                            financeRequest(
                                    InvoiceDirection.OUTGOING,
                                    null,
                                    finance.expense().id())));
            assertEquals(
                    finance.income().id(),
                    service.createRule(
                                    keeper(),
                                    mailbox,
                                    financeRequest(
                                            InvoiceDirection.OUTGOING,
                                            null,
                                            finance.income().id()))
                            .finance()
                            .categoryId());

            var archived = FinanceFixture.at(station).keptBy(restrictionService, member.id());
            var kept = service.createRule(
                    keeper(),
                    mailbox,
                    financeRequest(
                            InvoiceDirection.INCOMING,
                            archived.account().id(),
                            archived.expense().id()));
            archived.archive();
            assertRefused(
                    MailImportRefusal.MAILBOX_RULE_FINANCE_ARCHIVED,
                    () -> service.createRule(
                            keeper(),
                            mailbox,
                            financeRequest(
                                    InvoiceDirection.INCOMING,
                                    archived.account().id(),
                                    null)));
            assertRefused(
                    MailImportRefusal.MAILBOX_RULE_FINANCE_ARCHIVED,
                    () -> service.createRule(
                            keeper(),
                            mailbox,
                            financeRequest(
                                    InvoiceDirection.INCOMING,
                                    null,
                                    archived.expense().id())));
            assertTrue(service.updateRule(
                    keeper(),
                    kept,
                    financeRequest(
                            InvoiceDirection.INCOMING,
                            archived.account().id(),
                            archived.expense().id())));
        } finally {
            stationRepo.delete(other.stationId());
        }
    }

    /** XML is a kind of file a finance rule takes for e-invoices, and one a document rule is never given. */
    @Test
    void onlyAFinanceRuleTakesXml() {
        var mailbox = service.require(mailboxId());
        var xml = List.of("application/pdf", InvoiceFileReader.E_INVOICE_TYPE);
        var finance = financeRequest(InvoiceDirection.INCOMING, null, null);
        var documents = ruleRequest(List.of("*@musterstadt.de"), xml, MailRuleAction.NOTHING, null);

        var taken = service.createRule(keeper(), mailbox, withTypes(finance, xml));

        assertEquals(xml, taken.acceptedTypes());
        assertRefused(
                MailImportRefusal.MAILBOX_RULE_FILE_KIND_UNKNOWN,
                () -> service.createRule(keeper(), mailbox, documents));
    }

    private static RuleRequest withTypes(RuleRequest request, List<String> types) {
        return new RuleRequest(
                request.name(),
                request.position(),
                request.enabled(),
                request.subjectFilter(),
                request.attachmentNameFilter(),
                types,
                request.minSizeBytes(),
                request.includeInline(),
                request.titleSource(),
                request.hidden(),
                request.keepOnArchive(),
                request.readSubjectForMember(),
                request.action(),
                request.moveToFolder(),
                request.senderPatterns(),
                request.tags(),
                request.target(),
                request.financeDirection(),
                request.financeAccountId(),
                request.financeCategoryId());
    }

    /**
     * A rule is not newly pointed at a module the station has switched off, while a rule already filing there
     * stays changeable.
     */
    @Test
    void aRuleIsNotNewlyPointedAtASwitchedOffModule() {
        var mailbox = service.require(mailboxId());
        var kept = service.createRule(keeper(), mailbox, financeRequest(InvoiceDirection.INCOMING, null, null));
        var documents = service.createRule(
                keeper(),
                mailbox,
                ruleRequest(List.of("*@musterstadt.de"), List.of("application/pdf"), MailRuleAction.NOTHING, null));
        stationRepo.setModuleDisabled(station.id(), StationModule.FINANCE, true);
        try {
            assertRefused(
                    MailImportRefusal.MAILBOX_RULE_TARGET_SWITCHED_OFF,
                    () -> service.createRule(keeper(), mailbox, financeRequest(InvoiceDirection.INCOMING, null, null)));
            assertRefused(
                    MailImportRefusal.MAILBOX_RULE_TARGET_SWITCHED_OFF,
                    () -> service.updateRule(
                            keeper(), documents, financeRequest(InvoiceDirection.INCOMING, null, null)));
            assertTrue(service.updateRule(keeper(), kept, financeRequest(InvoiceDirection.OUTGOING, null, null)));
        } finally {
            stationRepo.setModuleDisabled(station.id(), StationModule.FINANCE, false);
        }
    }

    /**
     * Only the bookkeepers of an account put invoices on it, so a rule newly setting an account takes a caller who
     * keeps its books. A rule keeping the account it already had is changed by anybody who sets up the mail.
     */
    @Test
    void aFinanceRuleNewlySetsOnlyAnAccountTheCallerKeepsTheBooksOf() {
        var mailbox = service.require(mailboxId());
        var stranger = stationSession(other, StationPermission.STATION_MAIL);

        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> service.createRule(
                        stranger,
                        mailbox,
                        financeRequest(
                                InvoiceDirection.INCOMING, finance.account().id(), null)));
        var rule = service.createRule(
                keeper(),
                mailbox,
                financeRequest(InvoiceDirection.INCOMING, finance.account().id(), null));

        assertTrue(service.updateRule(
                stranger,
                rule,
                financeRequest(InvoiceDirection.INCOMING, finance.account().id(), null)));
        assertTrue(service.updateRule(stranger, rule, financeRequest(InvoiceDirection.INCOMING, null, null)));
        assertNull(service.requireRule(rule.id()).finance().accountId());
    }

    /**
     * Reporting the folders is the point rather than a nicety: the commonest mistake in setting one of
     * these up is a folder spelled the way the person says it rather than the way the provider does.
     */
    @Test
    void aConnectionTestListsTheFoldersAndSendsNothing() {
        var result = service.test(service.require(mailboxId()));

        assertTrue(result.connected());
        assertTrue(result.folders().contains("INBOX"));
        assertTrue(result.folderExists());
        assertEquals(0, greenMail.getReceivedMessages().length, "a test sends nothing");
    }

    /** A failure is an answer to be read on the page, not a stack trace in a log nobody can see. */
    @Test
    void aConnectionTestThatFailsSaysWhyRatherThanThrowing() {
        var unreachable = service.create(
                station.id(),
                "Kaputt",
                "127.0.0.1",
                1,
                MailSecurity.NONE,
                USER,
                PASSWORD,
                "INBOX",
                false,
                15,
                Instant.now());

        var result = service.test(unreachable);

        assertFalse(result.connected());
        assertNotNull(result.error());
        assertTrue(result.folders().isEmpty());
        assertFalse(result.folderExists());
    }

    @Test
    void aMailboxCanBeChangedGivenANewPasswordAndTakenAway() {
        int id = mailboxId();

        assertTrue(service.update(
                id,
                "Anders",
                "imap.anders.de",
                143,
                MailSecurity.STARTTLS,
                "wer",
                "Andere",
                true,
                true,
                60,
                Instant.now()));
        var changed = service.require(id);
        assertEquals("Anders", changed.name());
        assertEquals(MailSecurity.STARTTLS, changed.security());
        assertEquals(60, changed.intervalMinutes());
        assertTrue(changed.verifyDkim(), "what the mailbox demands of a sender is changed with the rest");
        assertThrows(
                RefusalResponse.class,
                () -> service.update(
                        id, "Offen", "8.8.8.8", 143, MailSecurity.NONE, "wer", "INBOX", false, true, 60, Instant.now()),
                "the same host rules hold when a mailbox is changed as when it is written");

        service.updatePassword(id, "ein neues Kennwort");
        assertThrows(RefusalResponse.class, () -> service.updatePassword(id, " "));
        assertThrows(RefusalResponse.class, () -> withoutAKey.updatePassword(id, "egal"));

        assertTrue(service.resume(id));
        assertTrue(service.delete(id));
        assertFalse(service.delete(id));
    }

    @Test
    void theLogOfAStationIsCountedAndPaged() {
        var everything = Set.of(MailLogTarget.values());
        assertEquals(0, service.countLog(station.id(), everything));
        assertTrue(service.log(station.id(), everything, 10, 0).isEmpty());
    }

    @Test
    void aMailboxOfAStationIsListedForThatStation() {
        int id = mailboxId();

        assertTrue(service.findByStation(station.id()).stream().anyMatch(box -> box.id() == id));
    }
}

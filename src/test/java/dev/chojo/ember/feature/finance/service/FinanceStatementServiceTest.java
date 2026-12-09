/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimAction;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceCsvPreset;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FinanceStatementLine;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import dev.chojo.ember.feature.finance.entity.StatementFileFormat;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.feature.finance.entity.StatementStatus;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Reading statements, what their lines are suggested as, confirming them all together, and leaving lines out that
 * were read before.
 */
class FinanceStatementServiceTest extends RepositoryTestBase {
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final String SUPPLIER_IBAN = "DE02120300000000202051";
    private static final String OTHER_SUPPLIER_IBAN = "DE89370400440532013000";
    private static final String MAPPING =
            "{\"dateColumn\":\"Tag\",\"amountColumn\":\"Betrag\",\"purposeColumn\":\"Zweck\",\"nameColumn\":\"Name\","
                    + "\"ibanColumn\":\"IBAN\"}";

    private static FinanceStatementService statements;
    private static FinanceStatementGuards guards;
    private static FinanceInvoiceService invoices;
    private static FinanceInvoiceGuards invoiceGuards;
    private static FinanceBookingService bookingService;
    private static FinanceSetupService setup;
    private static final FinanceBookingRepository bookingRepo = new FinanceBookingRepository();
    private static final FinanceAddressBookRepository addressBook = new FinanceAddressBookRepository();
    private static final FinanceReimbursementRepository reimbursementRepo = new FinanceReimbursementRepository();
    private static final FinanceDuesRepository duesRepo = new FinanceDuesRepository();
    private static FinanceDuesService duesService;
    private static FinanceClaimPayments openItems;

    private static Station station;
    private static Station otherStation;
    private static Account strangerAccount;
    private static StationMember stranger;
    private static Account keeperAccount;
    private static Account viewerAccount;
    private static StationMember keeper;
    private static StationMember viewer;
    private static FinanceHolder holder;
    private static FinanceCategory gear;
    private static FinanceCategory dues;

    @BeforeAll
    static void setup() {
        var accounts = new FinanceAccountRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var invoiceRepo = new FinanceInvoiceRepository();
        var statementRepo = new FinanceStatementRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(addressBook, stationMemberRepo, memberNameResolver);
        var documents = newDocumentService();
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                documents,
                newDocumentIntake(),
                stationRepo,
                new InvoiceInbox(
                        invoiceRepo,
                        accounts,
                        categoryRepo,
                        documents,
                        new InvoiceFileReader(),
                        new FinanceAddressBookRepository()),
                reimbursementRepo,
                new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService),
                new DomainEventBus(Set.of()),
                financeChanges(),
                new FinanceBookingRepository());
        invoiceGuards = new FinanceInvoiceGuards(invoices, financeAccess());
        bookingService = new FinanceBookingService(
                bookingRepo,
                accounts,
                categoryRepo,
                invoiceRepo,
                duesRepo,
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        var payments = new FinanceInvoicePaymentService(
                invoiceRepo,
                bookingService,
                access,
                memberDocumentRepo,
                documents,
                new PaidStamp(),
                stationRepo,
                reimbursementRepo,
                new DomainEventBus(Set.of()),
                claimService(bookingService));
        duesService = new FinanceDuesService(
                duesRepo,
                invoiceRepo,
                access,
                accounts,
                new FinanceHolderRepository(),
                categoryRepo,
                bookingService,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                new DomainEventBus(Set.of()));
        openItems = claimPayments(invoices, payments, duesService, partnerClaims(bookingService));
        statements = new FinanceStatementService(
                statementRepo,
                bookingRepo,
                bookingService,
                new StatementSuggestions(statementRepo, addressBook, payees, categoryRepo),
                partnerClaims(bookingService),
                financeChanges(),
                new FinanceClaimRepository(),
                openItems);
        guards = new FinanceStatementGuards(statementRepo, access);
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                invoiceRepo,
                duesRepo,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Statement Station");
        keeperAccount = accountRepo.create("statement-keeper@test.com", "Sven", "Keeper");
        viewerAccount = accountRepo.create("statement-viewer@test.com", "Vio", "Viewer");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        otherStation = stationRepo.create("Other Statement Station");
        strangerAccount = accountRepo.create("statement-stranger@test.com", "Sam", "Stranger");
        stranger = stationMemberRepo.create(otherStation.id(), strangerAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        dues = categories.create(station.id(), new CategoryDraft(null, "Spenden", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        accountRepo.delete(strangerAccount.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(viewerAccount.id());
    }

    /**
     * An open invoice named in the purpose is suggested to be paid, a booking entered by hand on the same day over
     * the same amount to be matched, and a line with a known IBAN to be booked with that entry and the category of
     * its latest booking. Confirming does all of it at once and finishes the statement.
     */
    @Test
    void linesAreSuggestedAndConfirmed() {
        var account = newAccount("Giro suggestions");
        var supplier = addressBook.create(
                station.id(), new CounterpartyDraft("Ausstatter GmbH", SUPPLIER_IBAN, null, null, null, null));
        bookingService.create(
                session(),
                readable(account),
                new BookingDraft(day(2, 1), -1000, gear.id(), supplier.id(), null, null, ""));
        var handEntered = bookingService.create(
                session(),
                readable(account),
                new BookingDraft(day(3, 5), 2500, dues.id(), null, null, "Bar", "Spende"));
        var invoice = openInvoice(account, 119_000, "RE-4711");

        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                02.03.2026;-1190,00;Rechnung RE-4711;Ausstatter GmbH;
                05.03.2026;25,00;Spende;Bar;
                06.03.2026;-80,00;Helme;Ausstatter;%s
                07.03.2026;-3,00;Kaffee;;
                """.formatted(SUPPLIER_IBAN));

        assertEquals(StatementFileFormat.CSV, view.statement().format());
        var lines = view.lines();
        assertEquals(StatementAction.SETTLE, lines.get(0).suggestion().action());
        assertEquals(invoiceClaim(invoice), lines.get(0).suggestion().claimId());
        assertEquals(StatementAction.LINK, lines.get(1).suggestion().action());
        assertEquals(handEntered.id(), lines.get(1).suggestion().bookingId());
        assertEquals(handEntered.reference(1), lines.get(1).suggestion().bookingReference());
        assertEquals(StatementAction.BOOK, lines.get(2).suggestion().action());
        assertEquals(supplier.id(), lines.get(2).suggestion().counterpartyId());
        assertEquals(gear.id(), lines.get(2).suggestion().categoryId());
        assertNull(lines.get(3).suggestion().categoryId());

        var confirmed = statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(
                        pay(lines.get(0).line().id(), invoice),
                        link(lines.get(1).line().id(), handEntered.id()),
                        book(lines.get(2).line().id(), gear.id(), supplier.id()),
                        decision(lines.get(3).line().id(), StatementAction.IGNORE)));

        assertEquals(StatementStatus.DONE, confirmed.statement().status());
        assertEquals(
                List.of(
                        StatementOutcome.SETTLED,
                        StatementOutcome.LINKED,
                        StatementOutcome.BOOKED,
                        StatementOutcome.IGNORED),
                confirmed.lines().stream().map(line -> line.line().outcome()).toList());
        assertEquals(handEntered.id(), confirmed.lines().get(1).line().bookingId());
        assertEquals(
                InvoiceStatus.PAID,
                invoiceGuards.requireInvoice(session(), invoice).invoice().status());
        var booked = bookingRepo
                .findById(confirmed.lines().get(2).line().bookingId())
                .orElseThrow();
        assertEquals(-8000, booked.amountCents());
        assertEquals("Ausstatter GmbH", booked.counterpartyName());
    }

    /**
     * An approved reimbursement waits as its open receipt and is suggested for the line paying its member, found by
     * the member's name, and paid through the usual payment. The caller's own reimbursement is never suggested, and
     * paying it from a statement is refused, since another person pays it.
     */
    /**
     * On a split account a new booking for a line starts from the fund of the latest booking with the same payee, books
     * on the fund the decision names, and the line remembers that fund.
     */
    @Test
    void aLineOfASplitAccountGoesToAFund() {
        var account = newAccount("Giro funds");
        var funds = new FinanceFundRepository();
        funds.create(account.id(), holder.id(), "Förderverein", 0);
        var youthFund = funds.create(account.id(), holder.id(), "Jugend", 0);
        String iban = "DE02100100109307118603";
        var shop = addressBook.create(station.id(), new CounterpartyDraft("Zeltverleih", iban, null, null, null, null));
        bookingService.create(
                session(),
                readable(account),
                new BookingDraft(day(2, 1), -500, gear.id(), shop.id(), null, null, "", youthFund.id()));

        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                06.03.2026;-80,00;Zelte;Zeltverleih;%s
                """.formatted(iban));
        var line = view.lines().getFirst();
        var confirmed = statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(new FinanceStatementDecision(
                        line.line().id(),
                        StatementAction.BOOK,
                        gear.id(),
                        shop.id(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        line.suggestion().fundId())));

        assertEquals(youthFund.id(), line.suggestion().fundId());
        int bookingId =
                Objects.requireNonNull(confirmed.lines().getFirst().line().bookingId());
        assertEquals(
                youthFund.id(), bookingRepo.findById(bookingId).orElseThrow().fundId());
    }

    @Test
    void approvedReimbursementsAreSuggestedButNeverOnesOwn() {
        var account = newAccount("Giro reimbursements");
        var theirs = receipt(account, 2_380, viewer);
        var own = receipt(account, 4_590, keeper);

        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                04.05.2026;-23,80;Erstattung Handschuhe;Vio Viewer;
                05.05.2026;-45,90;Erstattung Getraenke;Sven Keeper;
                """);

        var lines = view.lines();
        assertEquals(StatementAction.SETTLE, lines.get(0).suggestion().action());
        assertEquals(invoiceClaim(theirs), lines.get(0).suggestion().claimId());
        assertEquals(StatementAction.BOOK, lines.get(1).suggestion().action());
        assertTrue(view.openClaims().stream().anyMatch(claim -> claim.claimId() == invoiceClaim(theirs)));
        assertTrue(view.openClaims().stream().noneMatch(claim -> claim.claimId() == invoiceClaim(own)));

        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> statements.confirm(
                        financeActor(session()),
                        view.statement(),
                        List.of(pay(lines.get(1).line().id(), own))));
        var confirmed = statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(pay(lines.get(0).line().id(), theirs)));
        assertEquals(StatementOutcome.SETTLED, confirmed.lines().get(0).line().outcome());
        assertEquals(
                InvoiceStatus.PAID,
                invoiceGuards.requireInvoice(session(), theirs).invoice().status());
    }

    /**
     * Open dues are suggested for the line over what is left of them that names the member, for one line only, and
     * a confirmed line pays them with its own amount, so a part payment leaves the rest open.
     */
    @Test
    void duesAreSuggestedAndPaidInPart() {
        var account = newAccount("Giro dues");
        var plan = duesService.create(
                session(),
                account.id(),
                new DuesPlanDraft(dues.id(), "Beitrag 2026", 2026, 6_000L, day(3, 31), List.of()),
                only(viewer));
        var entry = duesService.entries(session(), plan).getFirst();

        var first = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                02.04.2026;20,00;Beitrag 2026 Rate;Vio Viewer;
                """);
        assertEquals(StatementAction.BOOK, first.lines().getFirst().suggestion().action());
        statements.confirm(
                financeActor(session()),
                first.statement(),
                List.of(dues(first.lines().getFirst().line().id(), entry.id())));
        var paid = duesRepo.findEntry(station.id(), entry.id()).orElseThrow();
        assertEquals(2_000, paid.paidCents());
        assertEquals(DuesStatus.OPEN, paid.status());

        var second = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                03.05.2026;40,00;Rest Beitrag;Vio Viewer;
                04.05.2026;40,00;Rest Beitrag;Vio Viewer;
                """);
        var lines = second.lines();
        assertEquals(StatementAction.SETTLE, lines.get(0).suggestion().action());
        assertEquals(duesClaim(entry.id()), lines.get(0).suggestion().claimId());
        assertEquals(StatementAction.BOOK, lines.get(1).suggestion().action());

        var confirmed = statements.confirm(
                financeActor(session()),
                second.statement(),
                List.of(dues(lines.get(0).line().id(), entry.id())));
        assertEquals(StatementOutcome.SETTLED, confirmed.lines().get(0).line().outcome());
        assertEquals(
                DuesStatus.PAID,
                duesRepo.findEntry(station.id(), entry.id()).orElseThrow().status());
    }

    /**
     * A line carrying the reference of dues pays them on import whatever its name, also as a part payment and
     * written with spaces, and several lines pay one entry in parts; a line over more than is left after the lines
     * before it, or with a mistyped reference, waits for review. Undoing such a payment opens the line again.
     */
    @Test
    void aReferenceMatchesDuesWhateverTheName() {
        var account = newAccount("Giro reference");
        var plan = duesService.create(
                session(),
                account.id(),
                new DuesPlanDraft(dues.id(), "Zeltlager 2026", 2026, 4_000L, day(5, 31), List.of()),
                only(viewer));
        var entry = duesService.entries(session(), plan).getFirst();
        String reference = entry.reference();
        String spaced = reference.substring(0, 4) + " " + reference.substring(4);
        String typo = reference.substring(0, 6) + (reference.charAt(6) == 'A' ? 'B' : 'A');

        var read = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                02.04.2026;15,00;%s Lager Anzahlung;Erika Mustermann;
                03.04.2026;90,00;%s;Erika Mustermann;
                04.04.2026;15,00;%s;Erika Mustermann;
                05.04.2026;20,00;%s zweite Rate;Erika Mustermann;
                06.04.2026;10,00;%s dritte Rate;Erika Mustermann;
                """.formatted(spaced.toLowerCase(), reference, typo, reference, reference));
        var lines = read.lines();

        assertEquals(StatementOutcome.SETTLED, lines.get(0).line().outcome());
        assertTrue(lines.get(0).line().byReference());
        assertEquals(entry.id(), lines.get(0).duesEntryId());
        assertEquals(StatementAction.BOOK, lines.get(1).suggestion().action());
        assertEquals(StatementAction.BOOK, lines.get(2).suggestion().action());
        assertEquals(StatementOutcome.SETTLED, lines.get(3).line().outcome());
        assertEquals(StatementAction.BOOK, lines.get(4).suggestion().action());
        var paid = duesRepo.findEntry(station.id(), entry.id()).orElseThrow();
        assertEquals(3_500, paid.paidCents());
        assertEquals(DuesStatus.OPEN, paid.status());
        assertTrue(FinanceDuesService.purposeOf(entry).startsWith(reference + " Zeltlager 2026"));

        duesService.undoPayment(
                session(), paid, Objects.requireNonNull(lines.get(0).line().bookingId()));
        var again = statements.view(
                financeActor(session()),
                guards.requireStatement(session(), read.statement().id()));
        var reopened = again.lines().getFirst();
        assertTrue(reopened.line().open());
        assertFalse(reopened.line().byReference());
        assertTrue(reopened.suggestion().byReference());
        assertEquals(
                2_000,
                duesRepo.findEntry(station.id(), entry.id()).orElseThrow().paidCents());
    }

    /**
     * Each line carrying a reference is booked on its own, also for the people of a partner station keeping the
     * books: a line before the account's opening stays for review and does not hold back the later one.
     */
    @Test
    void aRefusedReferenceLineLeavesTheOthersBooked() {
        var account = newAccount("Giro reference partner");
        bookingService.setOpening(readable(account), day(4, 1), 0L, SYSTEM_ACTOR);
        var plan = duesService.create(
                session(),
                account.id(),
                new DuesPlanDraft(dues.id(), "Kurs 2026", 2026, 5_000L, day(5, 31), List.of()),
                only(viewer));
        var entry = duesService.entries(session(), plan).getFirst();
        String csv = """
                Tag;Betrag;Zweck;Name;IBAN
                20.03.2026;10,00;%s;Erika Mustermann;
                10.04.2026;20,00;%s;Erika Mustermann;
                """.formatted(entry.reference(), entry.reference());

        var file = new DocumentIntake.Upload("auszug.csv", null, csv.getBytes(StandardCharsets.UTF_8));
        var read = statements.upload(
                FinanceActor.ofPartner(
                        station.id(),
                        List.of(readable(account)),
                        List.of(),
                        List.of(),
                        new ChangeActor.Partner(UUID.randomUUID(), "Partner", "Erika Partner")),
                readable(account),
                () -> file,
                null,
                MAPPING,
                false);

        assertTrue(read.lines().get(0).line().open());
        assertEquals(StatementOutcome.SETTLED, read.lines().get(1).line().outcome());
        assertTrue(read.lines().get(1).line().byReference());
        assertEquals(
                2_000,
                duesRepo.findEntry(station.id(), entry.id()).orElseThrow().paidCents());
    }

    /** Paying more than is left of dues is refused, and the confirmation then books none of its lines. */
    @Test
    void overpaidDuesConfirmNothing() {
        var account = newAccount("Giro dues over");
        var plan = duesService.create(
                session(),
                account.id(),
                new DuesPlanDraft(dues.id(), "Beitrag 2027", 2027, 3_000L, day(3, 31), List.of()),
                only(viewer));
        var entry = duesService.entries(session(), plan).getFirst();
        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                05.04.2026;-5,00;Porto;;
                06.04.2026;50,00;Beitrag;Vio Viewer;
                """);

        assertRefused(
                FinanceRefusal.STATEMENT_CLAIM_MISMATCH,
                () -> statements.confirm(
                        financeActor(session()),
                        view.statement(),
                        List.of(
                                book(view.lines().get(0).line().id(), gear.id(), null),
                                dues(view.lines().get(1).line().id(), entry.id()))));
        assertTrue(bookingRepo.findByAccountAndYear(account.id(), 2026, null).isEmpty());
        assertEquals(
                0, duesRepo.findEntry(station.id(), entry.id()).orElseThrow().paidCents());
    }

    /** A line dated in a year before a closed one is refused, since a closed year locks every year before it. */
    @Test
    void aLineBeforeAClosedYearIsRefused() {
        var account = newAccount("Giro closed");
        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                30.12.2025;-7,00;Porto;;
                """);
        assertTrue(new FinanceYearRepository().close(account.id(), 2026, null, 0));

        assertRefused(
                FinanceRefusal.YEAR_CLOSED,
                () -> statements.confirm(
                        financeActor(session()),
                        view.statement(),
                        List.of(book(view.lines().getFirst().line().id(), gear.id(), null))));
        assertTrue(statements
                .view(financeActor(session()), view.statement())
                .lines()
                .getFirst()
                .line()
                .open());
    }

    /** A statement thrown away after one of its lines was confirmed is refused, since it records that line. */
    @Test
    void aPartlyConfirmedStatementIsNotThrownAway() {
        var account = newAccount("Giro partly");
        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                01.06.2026;-1,00;A;;
                02.06.2026;-2,00;B;;
                """);
        statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(decision(view.lines().getFirst().line().id(), StatementAction.IGNORE)));

        assertRefused(
                FinanceRefusal.STATEMENT_PARTLY_CONFIRMED,
                () -> statements.discard(
                        guards.requireStatement(session(), view.statement().id()), SYSTEM_ACTOR));
        assertEquals(1, statements.open(readable(account)).size());
    }

    /** Invoices and dues of another account are never suggested, and paying them from the statement is refused. */
    @Test
    void invoicesAndDuesOfAnotherAccountDoNotFit() {
        var account = newAccount("Giro mine");
        var other = newAccount("Giro other");
        int invoice = openInvoice(other, 4_200, "RE-9001");
        var plan = duesService.create(
                session(),
                other.id(),
                new DuesPlanDraft(dues.id(), "Beitrag Fremd", 2026, 1_500L, day(3, 31), List.of()),
                only(viewer));
        var entry = duesService.entries(session(), plan).getFirst();
        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                03.06.2026;-42,00;Rechnung RE-9001;Ausstatter GmbH;
                04.06.2026;15,00;Beitrag Fremd;Vio Viewer;
                05.06.2026;-15,00;Beitrag zurück;Vio Viewer;
                """);
        var lines = view.lines();

        assertEquals(StatementAction.BOOK, lines.get(0).suggestion().action());
        assertEquals(StatementAction.BOOK, lines.get(1).suggestion().action());
        assertRefused(
                FinanceRefusal.STATEMENT_CLAIM_MISMATCH,
                () -> statements.confirm(
                        financeActor(session()),
                        view.statement(),
                        List.of(pay(lines.get(0).line().id(), invoice))));
        assertRefused(
                FinanceRefusal.STATEMENT_CLAIM_MISMATCH,
                () -> statements.confirm(
                        financeActor(session()),
                        view.statement(),
                        List.of(dues(lines.get(1).line().id(), entry.id()))));

        var own = duesService.create(
                session(),
                account.id(),
                new DuesPlanDraft(dues.id(), "Beitrag Eigen", 2026, 1_500L, day(3, 31), List.of()),
                only(viewer));
        var ownEntry = duesService.entries(session(), own).getFirst();
        assertRefused(
                FinanceRefusal.STATEMENT_CLAIM_MISMATCH,
                () -> statements.confirm(
                        financeActor(session()),
                        view.statement(),
                        List.of(dues(lines.get(2).line().id(), ownEntry.id()))));
    }

    /** A line matches only a booking of its account that no other line stands for already. */
    @Test
    void aLineMatchesOnlyAFreeBookingOfItsAccount() {
        var account = newAccount("Giro links");
        var other = newAccount("Giro links other");
        var booking = bookingService.create(
                session(), readable(account), new BookingDraft(day(6, 6), -900, gear.id(), null, null, "Bar", "Porto"));
        var elsewhere = bookingService.create(
                session(), readable(other), new BookingDraft(day(6, 6), -900, gear.id(), null, null, "Bar", "Porto"));
        var first = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n06.06.2026;-9,00;Porto;;\n");
        statements.confirm(
                financeActor(session()),
                first.statement(),
                List.of(link(first.lines().getFirst().line().id(), booking.id())));
        var second = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n07.06.2026;-9,00;Porto;;\n");
        int line = second.lines().getFirst().line().id();

        assertRefused(
                FinanceRefusal.STATEMENT_BOOKING_MISMATCH,
                () -> statements.confirm(
                        financeActor(session()), second.statement(), List.of(link(line, booking.id()))));
        assertRefused(
                FinanceRefusal.STATEMENT_BOOKING_MISMATCH,
                () -> statements.confirm(
                        financeActor(session()), second.statement(), List.of(link(line, elsewhere.id()))));
    }

    /**
     * A decision for a line of another statement, or for a line confirmed in another statement already, is
     * refused, and so is confirming a statement that is done.
     */
    @Test
    void onlyOpenLinesOfAnOpenStatementAreConfirmed() {
        var account = newAccount("Giro lines");
        var first = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n08.06.2026;-3,00;A;;\n");
        var second = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n09.06.2026;-4,00;B;;\n");
        int firstLine = first.lines().getFirst().line().id();
        assertRefused(
                FinanceRefusal.STATEMENT_LINE_NOT_OPEN,
                () -> statements.confirm(
                        financeActor(session()),
                        second.statement(),
                        List.of(decision(firstLine, StatementAction.IGNORE))));

        var copy = new FinanceStatementRepository()
                .create(
                        station.id(),
                        account.id(),
                        "kopie.csv",
                        StatementFileFormat.CSV,
                        0,
                        keeper.id(),
                        List.of(new FinanceStatementRepository.FingerprintedEntry(
                                entryOf(first.lines().getFirst().line()),
                                first.lines().getFirst().line().fingerprint())));
        statements.confirm(
                financeActor(session()), first.statement(), List.of(decision(firstLine, StatementAction.IGNORE)));
        var copied = statements.view(financeActor(session()), copy);
        assertRefused(
                FinanceRefusal.STATEMENT_LINE_NOT_OPEN,
                () -> statements.confirm(
                        financeActor(session()),
                        copy,
                        List.of(decision(copied.lines().getFirst().line().id(), StatementAction.IGNORE))));

        var done = guards.requireStatement(session(), first.statement().id());
        assertEquals(StatementStatus.DONE, done.status());
        assertRefused(
                FinanceRefusal.STATEMENT_DONE,
                () -> statements.confirm(
                        financeActor(session()), done, List.of(decision(firstLine, StatementAction.IGNORE))));
    }

    /** A statement of another station is not there for its people, and an archived account takes no statement. */
    @Test
    void statementsStayWithTheirStationAndOpenAccounts() {
        var account = newAccount("Giro station");
        var view = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n10.06.2026;-5,00;A;;\n");
        assertRefused(
                FinanceRefusal.STATEMENT_NOT_HERE,
                () -> guards.requireStatement(
                        stationSession(stranger), view.statement().id()));

        var archived = setup.setArchived(account.id(), true, SYSTEM_ACTOR).account();
        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED,
                () -> statements.upload(
                        financeActor(session()),
                        readable(archived),
                        FinanceStatementService.requestFile(
                                TestUploads.of("a.csv", "text/csv", "Tag;Betrag\n".getBytes(StandardCharsets.UTF_8))),
                        null,
                        MAPPING,
                        false));
    }

    /** Asked to detect, a file is read by the bank layout that fits, not by the columns kept, which it then replaces. */
    @Test
    void detectingPassesTheKeptLayoutOver() {
        var account = newAccount("Giro detect");
        upload(account, "Tag;Betrag;Zweck;Name;IBAN\n11.06.2026;-1,00;A;;\n");
        String sparkasse = """
                "Auftragskonto";"Buchungstag";"Valutadatum";"Buchungstext";"Verwendungszweck";"Beguenstigter/Zahlungspflichtiger";"Kontonummer/IBAN";"BIC (SWIFT-Code)";"Betrag";"Waehrung";"Kundenreferenz (End-to-End)"
                "";"12.06.26";"12.06.26";"GUTSCHRIFT";"Spende";"Erika";"";"";"20,00";"EUR";""
                """;

        var view = statements.upload(
                financeActor(session()),
                readable(account),
                FinanceStatementService.requestFile(
                        TestUploads.of("auszug.csv", "text/csv", sparkasse.getBytes(StandardCharsets.UTF_8))),
                null,
                null,
                true);

        assertEquals(2_000, view.lines().getFirst().line().amountCents());
        var kept = statements.format(readable(account));
        assertEquals(FinanceCsvPreset.SPARKASSE, kept.preset());
        assertNull(kept.mapping());
    }

    /**
     * A line whose booking is removed waits for review again, and its statement with it; the category earlier
     * bookings suggest comes from the statement's account only.
     */
    @Test
    void aLineWhoseBookingIsRemovedIsOpenAgain() {
        var account = newAccount("Giro reopen");
        var other = newAccount("Giro reopen other");
        var supplier = addressBook.create(
                station.id(), new CounterpartyDraft("Reopen GmbH", OTHER_SUPPLIER_IBAN, null, null, null, null));
        bookingService.create(
                session(),
                readable(other),
                new BookingDraft(day(1, 5), -500, gear.id(), supplier.id(), null, null, ""));
        var view = upload(
                account,
                "Tag;Betrag;Zweck;Name;IBAN\n13.06.2026;-6,00;Helm;Reopen;%s\n".formatted(OTHER_SUPPLIER_IBAN));
        var line = view.lines().getFirst();
        assertEquals(supplier.id(), line.suggestion().counterpartyId());
        assertNull(line.suggestion().categoryId());

        var confirmed = statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(book(line.line().id(), gear.id(), supplier.id())));
        assertEquals(StatementStatus.DONE, confirmed.statement().status());
        var booking = bookingRepo
                .findById(confirmed.lines().getFirst().line().bookingId())
                .orElseThrow();
        bookingService.delete(session(), booking);

        var again = statements.view(
                financeActor(session()),
                guards.requireStatement(session(), view.statement().id()));
        assertEquals(StatementStatus.OPEN, again.statement().status());
        assertTrue(again.lines().getFirst().line().open());
        assertNull(again.lines().getFirst().line().bookingId());
    }

    /**
     * A booking a statement line is matched to keeps the line's amount and day, while its category and purpose stay
     * open to change; its line shows in the account's list. A transfer whose half is matched keeps them too.
     */
    @Test
    void aMatchedBookingKeepsAmountAndDay() {
        var account = newAccount("Giro matched");
        var other = newAccount("Giro matched other");
        var handEntered = bookingService.create(
                session(),
                readable(account),
                new BookingDraft(day(7, 1), -1200, gear.id(), null, null, "Laden", "Helme"));
        var transfer = bookingService.transfer(
                session(), new TransferDraft(account.id(), other.id(), day(7, 2), 3000, "Kasse"));
        var out = transfer.getFirst();
        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                01.07.2026;-12,00;Helme;Laden;
                02.07.2026;-30,00;Kasse;Kasse;
                """);
        statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(
                        link(view.lines().get(0).line().id(), handEntered.id()),
                        link(view.lines().get(1).line().id(), out.id())));

        assertRefused(
                FinanceRefusal.BOOKING_MATCHED_TO_STATEMENT,
                () -> bookingService.update(
                        session(),
                        handEntered,
                        new BookingDraft(day(7, 1), -1300, gear.id(), null, null, "Laden", "Helme")));
        assertRefused(
                FinanceRefusal.BOOKING_MATCHED_TO_STATEMENT,
                () -> bookingService.update(
                        session(),
                        handEntered,
                        new BookingDraft(day(7, 3), -1200, gear.id(), null, null, "Laden", "Helme")));
        var renamed = bookingService.update(
                session(),
                handEntered,
                new BookingDraft(day(7, 1), -1200, gear.id(), null, null, "Laden", "Helme und Lampen"));
        assertEquals("Helme und Lampen", renamed.purpose());
        assertRefused(
                FinanceRefusal.BOOKING_MATCHED_TO_STATEMENT,
                () -> bookingService.updateTransfer(
                        session(), out, new TransferDraft(account.id(), other.id(), day(7, 2), 4000, "Kasse")));
        bookingService.updateTransfer(
                session(), out, new TransferDraft(account.id(), other.id(), day(7, 2), 3000, "Kasse Juli"));

        var listed = bookingService.bookings(session(), readable(account), 2026).stream()
                .filter(line -> line.booking().id() == handEntered.id())
                .findFirst()
                .orElseThrow();
        assertEquals(view.statement().id(), listed.statementId());
        assertEquals(view.lines().get(0).line().id(), listed.statementLineId());
    }

    /**
     * Undoing a confirmed line puts it back into review and its statement with it: a payment is taken back and the
     * invoice is open again, a booking made from the line is removed, a matched booking stays, and a line left out
     * is taken back. Each is recorded; an open line has nothing to undo, and the lines stay known to later files.
     */
    @Test
    void everyMatchOfALineCanBeUndone() {
        var account = newAccount("Giro unmatch");
        var handEntered = bookingService.create(
                session(), readable(account), new BookingDraft(day(8, 4), 900, dues.id(), null, null, "Bar", "Spende"));
        var invoice = openInvoice(account, 5_000, "RE-8800");
        String csv = """
                Tag;Betrag;Zweck;Name;IBAN
                03.08.2026;-50,00;Rechnung RE-8800;Ausstatter GmbH;
                04.08.2026;9,00;Spende;Bar;
                05.08.2026;-4,00;Seile;Seilerei;
                06.08.2026;-1,00;Gebühr;;
                """;
        var view = upload(account, csv);
        var lines = view.lines();
        var confirmed = statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(
                        pay(lines.get(0).line().id(), invoice),
                        link(lines.get(1).line().id(), handEntered.id()),
                        book(lines.get(2).line().id(), gear.id(), null),
                        decision(lines.get(3).line().id(), StatementAction.IGNORE)));
        assertEquals(StatementStatus.DONE, confirmed.statement().status());
        int bookedId = Objects.requireNonNull(confirmed.lines().get(2).line().bookingId());
        var done = confirmed.statement();

        var afterPayment = statements.unmatch(
                financeActor(session()), done, lines.get(0).line().id());
        assertEquals(StatementStatus.OPEN, afterPayment.statement().status());
        assertTrue(afterPayment.lines().get(0).line().open());
        assertEquals(
                InvoiceStatus.OPEN,
                invoiceGuards.requireInvoice(session(), invoice).invoice().status());

        var afterLink = statements.unmatch(
                financeActor(session()), done, lines.get(1).line().id());
        assertTrue(afterLink.lines().get(1).line().open());
        assertTrue(bookingRepo.findById(handEntered.id()).isPresent());

        var afterBooking = statements.unmatch(
                financeActor(session()), done, lines.get(2).line().id());
        assertTrue(afterBooking.lines().get(2).line().open());
        assertTrue(bookingRepo.findById(bookedId).isEmpty());

        var afterIgnore = statements.unmatch(
                financeActor(session()), done, lines.get(3).line().id());
        assertTrue(afterIgnore.lines().get(3).line().open());
        assertTrue(new FinanceChangeRepository()
                        .ofSubject(
                                station.id(),
                                ChangeSubject.STATEMENT_LINE,
                                lines.get(3).line().id())
                        .stream()
                        .anyMatch(change -> change.action() == ChangeAction.UNMATCHED));
        var elsewhere = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n07.08.2026;-2,00;Fremd;;\n");
        assertRefused(
                FinanceRefusal.STATEMENT_NOT_HERE,
                () -> statements.unmatch(
                        financeActor(session()),
                        done,
                        elsewhere.lines().getFirst().line().id()));

        assertRefused(
                FinanceRefusal.STATEMENT_LINE_NOT_CONFIRMED,
                () -> statements.unmatch(
                        financeActor(session()), done, lines.get(3).line().id()));
        statements.confirm(
                financeActor(session()),
                afterIgnore.statement(),
                List.of(decision(lines.get(3).line().id(), StatementAction.IGNORE)));
        var reread = upload(account, csv);
        assertEquals(4, reread.statement().knownLines());
        assertTrue(reread.lines().isEmpty());
    }

    /** A line of a closed year keeps what it became, whether it was left out, booked, matched or paid an item. */
    @Test
    void aLineOfAClosedYearStaysMatched() {
        var account = newAccount("Giro unmatch closed");
        var handEntered = bookingService.create(
                session(),
                readable(account),
                new BookingDraft(LocalDate.of(2025, 12, 27), -400, gear.id(), null, null, "Markt", "Lampen"));
        var invoice = openInvoice(account, 600, "RE-2512");
        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                28.12.2025;-2,00;Porto;;
                29.12.2025;-3,00;Kleinkram;;
                27.12.2025;-4,00;Lampen;Markt;
                30.12.2025;-6,00;Rechnung RE-2512;Ausstatter GmbH;
                """);
        var lines = view.lines();
        var confirmed = statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(
                        decision(lines.get(0).line().id(), StatementAction.IGNORE),
                        book(lines.get(1).line().id(), gear.id(), null),
                        link(lines.get(2).line().id(), handEntered.id()),
                        pay(lines.get(3).line().id(), invoice)));
        assertTrue(new FinanceYearRepository().close(account.id(), 2025, null, -1500));

        for (var line : lines) {
            assertRefused(
                    FinanceRefusal.YEAR_CLOSED,
                    () -> statements.unmatch(
                            financeActor(session()),
                            confirmed.statement(),
                            line.line().id()));
        }
        var still = statements.view(financeActor(session()), confirmed.statement());
        assertTrue(still.lines().stream().noneMatch(line -> line.line().open()));
    }

    /**
     * Done statements are listed apart from those under review, the latest done first, a page at a time; the lines of
     * a done statement lead to their booking and to the dues plan they paid, and the booking shows its statement.
     */
    @Test
    void doneStatementsAreListedAndTheirLinesLead() {
        var account = newAccount("Giro done");
        var plan = duesService.create(
                session(),
                account.id(),
                new DuesPlanDraft(dues.id(), "Beitrag done", 2026, 1_500L, day(9, 30), List.of()),
                only(viewer));
        var entry = duesService.entries(session(), plan).getFirst();
        var first = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n01.09.2026;-1,00;Erste;;\n");
        var second = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n02.09.2026;-2,00;Zweite;;\n");
        var third = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                03.09.2026;-3,00;Dritte;;
                04.09.2026;15,00;Beitrag;Vio Viewer;
                """);
        var open = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n05.09.2026;-5,00;Offen;;\n");
        statements.confirm(
                financeActor(session()),
                first.statement(),
                List.of(decision(first.lines().getFirst().line().id(), StatementAction.IGNORE)));
        statements.confirm(
                financeActor(session()),
                second.statement(),
                List.of(decision(second.lines().getFirst().line().id(), StatementAction.IGNORE)));
        var confirmed = statements.confirm(
                financeActor(session()),
                third.statement(),
                List.of(
                        book(third.lines().get(0).line().id(), gear.id(), null),
                        dues(third.lines().get(1).line().id(), entry.id())));

        assertEquals(List.of(third.statement().id()), idsOf(statements.done(readable(account), 0, -5)));
        var pages = mock(FinanceStatementRepository.class);
        var clamped = new FinanceStatementService(
                pages,
                bookingRepo,
                bookingService,
                mock(StatementSuggestions.class),
                mock(FinancePartnerClaimService.class),
                financeChanges(),
                new FinanceClaimRepository(),
                mock(FinanceClaimPayments.class));
        clamped.done(readable(account), 500, 0);
        clamped.done(readable(account), 0, -5);
        verify(pages).findDone(account.id(), FinanceStatementService.MAX_PAGE, 0);
        verify(pages).findDone(account.id(), 1, 0);
        var latest = statements.done(readable(account), 2, 0);
        assertEquals(List.of(third.statement().id(), second.statement().id()), idsOf(latest));
        assertEquals(List.of(first.statement().id()), idsOf(statements.done(readable(account), 2, 2)));
        assertEquals(List.of(open.statement().id()), idsOf(statements.open(readable(account))));

        var booked = confirmed.lines().get(0);
        var paid = confirmed.lines().get(1);
        assertEquals(2026, booked.bookingYear());
        assertNull(booked.duesPlanId());
        assertEquals(plan.id(), paid.duesPlanId());
        var listed = bookingService.bookings(session(), readable(account), 2026).stream()
                .filter(line ->
                        Objects.equals(line.booking().id(), booked.line().bookingId()))
                .findFirst()
                .orElseThrow();
        assertEquals(third.statement().id(), listed.statementId());
        assertEquals(
                statements
                        .view(financeActor(session()), confirmed.statement())
                        .statement()
                        .completedAt(),
                listed.statementAt());
    }

    /**
     * The open items of an account offer paying and taking a payment back to whoever keeps its books, and nothing to a
     * reader of it.
     */
    @Test
    void openItemsOfferWhatTheReaderMayDo() {
        var account = newAccount("Giro open items");
        var plan = duesService.create(
                session(),
                account.id(),
                new DuesPlanDraft(dues.id(), "Beitrag offen", 2026, 3_000L, day(10, 31), List.of()),
                only(viewer));
        var entry = duesService.entries(session(), plan).getFirst();
        var booking = duesService.pay(session(), entry, day(10, 1), 1_000L, null);

        var kept =
                openItems.openViews(financeActor(session()), readable(account)).getFirst();
        assertEquals(List.of(ClaimAction.PAY), kept.actions());
        assertEquals(booking.id(), kept.payments().getFirst().bookingId());
        assertEquals(List.of(ClaimAction.UNDO), kept.payments().getFirst().actions());
        var read = openItems
                .openViews(financeActor(stationSession(viewer)), new ReadableAccount(account, AccountAccess.VIEWER))
                .getFirst();
        assertTrue(read.actions().isEmpty());
        assertTrue(read.payments().getFirst().actions().isEmpty());
    }

    /** Two equal payments of different people on one day stay apart when a later file overlaps the first. */
    @Test
    void equalPaymentsOfDifferentPeopleAreBothRead() {
        var account = newAccount("Giro people");
        var first = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n14.06.2026;30,00;Beitrag;Anna;\n");
        statements.confirm(
                financeActor(session()),
                first.statement(),
                List.of(decision(first.lines().getFirst().line().id(), StatementAction.IGNORE)));

        var second = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                14.06.2026;30,00;Beitrag;Anna;
                14.06.2026;30,00;Beitrag;Ben;
                """);

        assertEquals(1, second.statement().knownLines());
        assertEquals("Ben", second.lines().getFirst().line().counterpartyName());
    }

    /** A line paying an invoice issued for dues pays the dues it bills, which settles the invoice. */
    @Test
    void aDuesInvoiceIsPaidThroughItsDuesFromAStatement() {
        var account = newAccount("Giro dues invoice");
        var file = newDocumentService()
                .storeInvoice(station.id(), "RE", "re.pdf", "application/pdf", PDF, Uploader.member(keeper.id()));
        int plan = duesRepo.createPlan(
                station.id(), account.id(), dues.id(), "Beitrag", 2026, 2_500, day(3, 1), keeper.id());
        int entry = duesRepo.createEntry(plan, viewer.id(), "Vio Viewer", 2_500).orElseThrow();
        var invoices = new FinanceInvoiceRepository();
        int invoice = invoices.createBilling(
                        station.id(),
                        file.id(),
                        new FinanceClaimRepository()
                                .findByDuesEntry(entry)
                                .orElseThrow()
                                .id(),
                        keeper.id())
                .id();
        var issued = new FinanceDocumentRepository();
        int number = issued.nextNumber(holder.id(), FinanceDocumentKind.INVOICE, 2026);
        int document = issued.create(new FinanceDocumentRepository.Issued(
                station.id(),
                holder.id(),
                FinanceDocumentKind.INVOICE,
                2026,
                number,
                FinanceDocumentKind.INVOICE.reference(2026, number),
                file.id(),
                invoice,
                viewer.id(),
                null,
                "Vio Viewer",
                "",
                "",
                2_500,
                day(3, 1),
                "Beitrag",
                null,
                keeper.id()));
        var view = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n02.03.2026;25,00;RE-2026-9001;Vio Viewer;\n");

        var confirmed = statements.confirm(
                financeActor(session()),
                view.statement(),
                List.of(pay(view.lines().getFirst().line().id(), invoice)));

        assertEquals(
                StatementOutcome.SETTLED, confirmed.lines().getFirst().line().outcome());
        assertEquals(entry, confirmed.lines().getFirst().duesEntryId());
        assertEquals(
                InvoiceStatus.PAID,
                new FinanceInvoiceRepository().findById(invoice).orElseThrow().status());
    }

    /**
     * A line pays a claim up to what is left of it, so an invoice is paid in parts from statements; two lines of one
     * confirmation never pay the same claim, and a claim paid in full drops out of the claims offered.
     */
    @Test
    void linesPayClaimsInPartsButNeverOneClaimTwice() {
        var account = newAccount("Giro parts");
        int invoice = openInvoice(account, 10_000, "RE-2026-7001");
        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                02.03.2026;-40,00;RE-2026-7001 Teil 1;Ausstatter GmbH;
                03.03.2026;-60,00;RE-2026-7001 Teil 2;Ausstatter GmbH;
                """);
        int first = view.lines().get(0).line().id();
        int second = view.lines().get(1).line().id();
        assertTrue(view.openClaims().stream().anyMatch(claim -> claim.claimId() == invoiceClaim(invoice)));

        assertRefused(
                FinanceRefusal.STATEMENT_CLAIM_TWICE,
                () -> statements.confirm(
                        financeActor(session()), view.statement(), List.of(pay(first, invoice), pay(second, invoice))));

        var partly = statements.confirm(financeActor(session()), view.statement(), List.of(pay(first, invoice)));
        assertEquals(StatementOutcome.SETTLED, partly.lines().get(0).line().outcome());
        assertEquals(invoiceClaim(invoice), partly.lines().get(0).claimId());
        assertEquals(
                6_000L,
                partly.openClaims().stream()
                        .filter(claim -> claim.claimId() == invoiceClaim(invoice))
                        .findFirst()
                        .orElseThrow()
                        .openCents());

        var paid = statements.confirm(financeActor(session()), view.statement(), List.of(pay(second, invoice)));
        assertTrue(paid.openClaims().stream().noneMatch(claim -> claim.claimId() == invoiceClaim(invoice)));
        var later =
                upload(account, "Tag;Betrag;Zweck;Name;IBAN\n04.03.2026;-1,00;RE-2026-7001 Rest;Ausstatter GmbH;\n");
        assertRefused(
                FinanceRefusal.STATEMENT_CLAIM_MISMATCH,
                () -> statements.confirm(
                        financeActor(session()),
                        later.statement(),
                        List.of(pay(later.lines().getFirst().line().id(), invoice))));
        assertEquals(
                InvoiceStatus.PAID,
                new FinanceInvoiceRepository().findById(invoice).orElseThrow().status());
    }

    /** Lines read before are left out of a later file that overlaps it, and only the new ones wait. */
    @Test
    void overlappingFilesLeaveKnownLinesOut() {
        var account = newAccount("Giro overlap");
        var first = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                10.03.2026;-3,00;Kaffee;;
                10.03.2026;-3,00;Kaffee;;
                """);
        statements.confirm(
                financeActor(session()),
                first.statement(),
                first.lines().stream()
                        .map(line -> decision(line.line().id(), StatementAction.IGNORE))
                        .toList());

        var second = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                10.03.2026;-3,00;Kaffee;;
                10.03.2026;-3,00;Kaffee;;
                10.03.2026;-3,00;Kaffee;;
                11.03.2026;-4,00;Tee;;
                """);

        assertEquals(2, second.statement().knownLines());
        assertEquals(2, second.lines().size());
    }

    /** A confirmation that fails on one line confirms none, so nothing is half booked. */
    @Test
    void aConfirmationIsAllOrNothing() {
        var account = newAccount("Giro atomic");
        var view = upload(account, """
                Tag;Betrag;Zweck;Name;IBAN
                12.03.2026;-5,00;Porto;;
                13.03.2026;-6,00;Porto;;
                """);

        assertRefused(
                FinanceRefusal.STATEMENT_BOOKING_MISMATCH,
                () -> statements.confirm(
                        financeActor(session()),
                        view.statement(),
                        List.of(
                                book(view.lines().get(0).line().id(), gear.id(), null),
                                link(view.lines().get(1).line().id(), Integer.MAX_VALUE))));
        assertRefused(
                FinanceRefusal.STATEMENT_DECISION_INCOMPLETE,
                () -> statements.confirm(
                        financeActor(session()),
                        view.statement(),
                        List.of(decision(view.lines().get(0).line().id(), StatementAction.BOOK))));

        var after = statements.view(financeActor(session()), view.statement());
        assertTrue(after.lines().stream().allMatch(line -> line.line().open()));
        assertTrue(bookingRepo.findByAccountAndYear(account.id(), 2026, null).isEmpty());
    }

    /**
     * The columns given are kept for the account and read the next file; a statement is thrown away while nothing
     * of it is confirmed.
     */
    @Test
    void theColumnsAreKeptAndAnOpenStatementIsThrownAway() {
        var account = newAccount("Giro kept");
        upload(account, "Tag;Betrag;Zweck;Name;IBAN\n14.03.2026;-1,00;A;;\n");

        var format = statements.format(readable(account));
        assertEquals("Tag", format.mapping().dateColumn());
        var view = statements.upload(
                financeActor(session()),
                readable(account),
                FinanceStatementService.requestFile(TestUploads.of(
                        "auszug.csv",
                        "text/csv",
                        "Tag;Betrag;Zweck;Name;IBAN\n15.03.2026;-2,00;B;;\n".getBytes(StandardCharsets.UTF_8))),
                null,
                null,
                false);
        assertEquals(-200, view.lines().getFirst().line().amountCents());
        assertEquals(2, statements.open(readable(account)).size());

        statements.discard(view.statement(), SYSTEM_ACTOR);
        assertRefused(
                FinanceRefusal.STATEMENT_NOT_HERE,
                () -> guards.requireStatement(session(), view.statement().id()));
    }

    /** Only the bookkeepers of the account read statements for it. */
    @Test
    void onlyBookkeepersReadStatements() {
        var account = newAccount("Giro keepers");
        var view = upload(account, "Tag;Betrag;Zweck;Name;IBAN\n16.03.2026;-1,00;A;;\n");
        var viewerSession = stationSession(viewer);

        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> statements.upload(
                        financeActor(viewerSession),
                        new ReadableAccount(account, AccountAccess.VIEWER),
                        FinanceStatementService.requestFile(TestUploads.of("a.csv", "text/csv", new byte[] {1})),
                        null,
                        MAPPING,
                        false));
        assertRefused(
                FinanceRefusal.STATEMENT_NOT_HERE,
                () -> guards.requireStatement(viewerSession, view.statement().id()));
        var asViewer = new ReadableAccount(account, AccountAccess.VIEWER);
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> statements.open(asViewer));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> statements.done(asViewer, 10, 0));
        assertRefused(
                FinanceRefusal.STATEMENT_FILE_MISSING,
                () -> statements.upload(
                        financeActor(session()),
                        readable(account),
                        FinanceStatementService.requestFile(null),
                        null,
                        MAPPING,
                        false));
        assertRefused(
                FinanceRefusal.STATEMENT_MAPPING_INVALID,
                () -> statements.upload(
                        financeActor(session()),
                        readable(account),
                        FinanceStatementService.requestFile(TestUploads.of("a.csv", "text/csv", new byte[] {1})),
                        null,
                        "{",
                        false));
    }

    private static StatementEntry entryOf(FinanceStatementLine line) {
        return new StatementEntry(
                line.bookedOn(),
                line.amountCents(),
                line.purpose(),
                line.counterpartyName(),
                line.counterpartyIban(),
                line.bankReference());
    }

    private static FinanceStatementView upload(FinanceAccount account, String csv) {
        return statements.upload(
                financeActor(session()),
                readable(account),
                FinanceStatementService.requestFile(
                        TestUploads.of("auszug.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))),
                null,
                MAPPING,
                false);
    }

    private static int openInvoice(FinanceAccount account, long amount, String number) {
        var inbox = invoices.upload(
                financeActor(session()),
                null,
                null,
                invoices.requestFile(session().stationId(), TestUploads.of("rechnung.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.INCOMING);
        var filled = invoices.update(
                financeActor(session()),
                inbox,
                new InvoiceDraft(
                        InvoiceDirection.INCOMING,
                        account.id(),
                        gear.id(),
                        null,
                        null,
                        "Ausstatter GmbH",
                        number,
                        null,
                        null,
                        amount,
                        null,
                        null,
                        null));
        return invoices.approve(financeActor(session()), filled).invoice().id();
    }

    private static int receipt(FinanceAccount account, long amount, StationMember member) {
        var inbox = invoices.upload(
                financeActor(session()),
                null,
                null,
                invoices.requestFile(session().stationId(), TestUploads.of("beleg.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.INCOMING);
        var filled = invoices.update(
                financeActor(session()),
                inbox,
                new InvoiceDraft(
                        InvoiceDirection.INCOMING,
                        account.id(),
                        gear.id(),
                        null,
                        member.id(),
                        null,
                        "",
                        null,
                        null,
                        amount,
                        null,
                        null,
                        null));
        int id = invoices.approve(financeActor(session()), filled).invoice().id();
        reimbursementRepo.assign(
                reimbursementRepo.create(station.id(), member.id(), id, "Auslage", amount, null),
                account.id(),
                new FinanceFundRepository()
                        .findByAccount(account.id())
                        .getFirst()
                        .id());
        return id;
    }

    private static FinanceAccount newAccount(String name) {
        return setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), name, AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        only(viewer),
                        SYSTEM_ACTOR)
                .account();
    }

    private static ReadableAccount readable(FinanceAccount account) {
        return new ReadableAccount(account, dev.chojo.ember.feature.finance.entity.AccountAccess.BOOKKEEPER);
    }

    private static StationSession session() {
        return stationSession(keeper);
    }

    private static LocalDate day(int month, int day) {
        return LocalDate.of(2026, month, day);
    }

    private static FinanceStatementDecision decision(int lineId, StatementAction action) {
        return new FinanceStatementDecision(lineId, action, null, null, null, null, null, null, null);
    }

    private static FinanceStatementDecision book(int lineId, int categoryId, @Nullable Integer counterpartyId) {
        return new FinanceStatementDecision(
                lineId, StatementAction.BOOK, categoryId, counterpartyId, null, null, null, null, null);
    }

    private static FinanceStatementDecision link(int lineId, int bookingId) {
        return new FinanceStatementDecision(
                lineId, StatementAction.LINK, null, null, null, null, null, bookingId, null);
    }

    private static FinanceStatementDecision pay(int lineId, int invoiceId) {
        return FinanceStatementDecision.settle(lineId, invoiceClaim(invoiceId));
    }

    private static FinanceStatementDecision dues(int lineId, int entryId) {
        return FinanceStatementDecision.settle(lineId, duesClaim(entryId));
    }

    private static List<Integer> idsOf(List<FinanceStatement> found) {
        return found.stream().map(FinanceStatement::id).toList();
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}

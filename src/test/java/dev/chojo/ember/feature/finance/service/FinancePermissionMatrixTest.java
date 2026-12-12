/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.FederationTestTransport;
import dev.chojo.ember.feature.federation.contract.Acting;
import dev.chojo.ember.feature.federation.contract.FederationActor;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.transport.PathParams;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.finance.route.FinanceClaimRoutes.ClaimPaymentRequest;
import dev.chojo.ember.feature.finance.route.FinanceStatementRoutes.FinanceStatementConfirmRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteInvoiceUpload;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteStatementUpload;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import io.javalin.http.UploadedFile;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.ThrowingSupplier;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * Who may do what with a station's finances, role by role, against one account split into two funds. Every record
 * acted on belongs to the second fund, the one the people of a fund are named for. Each operation goes the way its
 * route goes: through the guard of its path first, then the service.
 *
 * <p>The local roles are a holder of the finance manager permission named in no audience, a bookkeeper and a viewer
 * of the whole account, a bookkeeper and a viewer of the second fund, a plain member, and a plain member owning the
 * budget frames. The partner roles are three partner stations: one the account is shared with as manager, one it is
 * shared with as viewer, and one the second fund alone is shared with as manager. A partner is asked the way the
 * serving station answers it.
 *
 * <p>An outcome is {@link #ALLOWED}, {@link #HIDDEN} for a list that leaves the record out, or the refusal raised.
 */
class FinancePermissionMatrixTest extends RepositoryTestBase {
    private static final String ALLOWED = "allowed";
    private static final String HIDDEN = "hidden";
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final LocalDate DAY =
            LocalDate.now().getDayOfYear() > 3 ? LocalDate.now().minusDays(2) : LocalDate.now();
    private static final String MAPPING =
            "{\"dateColumn\":\"Tag\",\"amountColumn\":\"Betrag\",\"purposeColumn\":\"Zweck\",\"nameColumn\":\"Name\","
                    + "\"ibanColumn\":\"IBAN\"}";
    private static final AtomicInteger LINES = new AtomicInteger();

    private static FederationRepository federationRepo;
    private static FederationService federationService;
    private static final FinanceShareRepository shareRepo = new FinanceShareRepository();
    private static FinanceShareService shares;
    private static FinanceInvoiceService invoices;
    private static FinanceInvoicePaymentService payments;
    private static FinanceBudgetService budgets;
    private static FinanceStatementService statements;
    private static FinanceReimbursementService reimbursements;
    private static FinanceDuesService dues;
    private static FinanceFederationServer server;
    private static FinanceInvoiceGuards invoiceGuards;
    private static FinanceBookingGuards accountGuards;
    private static FinanceStatementGuards statementGuards;
    private static FinanceReimbursementGuards reimbursementGuards;
    private static FinanceDuesGuards duesGuards;

    private static Station home;
    private static Station managingPartner;
    private static Station viewingPartner;
    private static Station fundPartner;
    private static final List<Account> people = new ArrayList<>();
    private static StationMember manager;
    private static StationMember wholeKeeper;
    private static StationMember wholeViewer;
    private static StationMember fundKeeper;
    private static StationMember fundViewer;
    private static StationMember member;
    private static StationMember owner;
    private static StationMember filer;
    private static StationMember payer;
    private static FinanceAccount account;
    private static FinanceFund second;
    private static FinanceHolder holder;
    private static FinanceCategory gear;
    private static FinanceCategory income;
    private static final Map<String, Station> partners = new LinkedHashMap<>();

    @BeforeAll
    static void setup() {
        federationRepo = new FederationRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        var transport = new FederationTestTransport(mock(FederationHttpClient.class), federationRepo, stationRepo);
        var accounts = new FinanceAccountRepository();
        var bookingRepo = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var invoiceRepo = new FinanceInvoiceRepository();
        var addressBook = new FinanceAddressBookRepository();
        var reimbursementRepo = new FinanceReimbursementRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var handlers = new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService);
        var payees = new PayeeNames(addressBook, stationMemberRepo, memberNameResolver);
        var documents = newDocumentService();
        var intake = newDocumentIntake();
        var eventBus = new DomainEventBus(Set.of());
        var inbox =
                new InvoiceInbox(invoiceRepo, accounts, categoryRepo, documents, new InvoiceFileReader(), addressBook);
        var bookingService = new FinanceBookingService(
                bookingRepo,
                accounts,
                categoryRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                documents,
                intake,
                stationRepo,
                inbox,
                reimbursementRepo,
                handlers,
                eventBus,
                financeChanges(),
                new FinanceBookingRepository());
        payments = new FinanceInvoicePaymentService(
                invoiceRepo,
                bookingService,
                access,
                memberDocumentRepo,
                documents,
                new PaidStamp(),
                stationRepo,
                reimbursementRepo,
                eventBus,
                claimService(bookingService));
        reimbursements = new FinanceReimbursementService(
                reimbursementRepo,
                invoiceRepo,
                payments,
                access,
                new FinanceAccountRepository(),
                new FinanceFundRepository(),
                categoryRepo,
                payees,
                new ReimbursementClosing(reimbursementRepo, invoiceRepo, memberDocumentRepo, documents),
                intake,
                inbox,
                handlers,
                eventBus,
                financeChanges(),
                mock(ForwardedReimbursements.class),
                mock(FinancePartnerService.class),
                financeBankReads(),
                mock(FinanceEventBudgetService.class));
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        budgets = new FinanceBudgetService(
                new FinanceBudgetRepository(),
                categoryRepo,
                accounts,
                bookingRepo,
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        var duesRepo = new FinanceDuesRepository();
        var collected = new FinanceCollectedService(
                duesRepo,
                new FinancePartnerRepository(),
                federationRepo,
                federationService,
                transport.transport(),
                eventBus,
                Runnable::run);
        dues = new FinanceDuesService(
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
                eventBus,
                new FinancePartnerRepository(),
                new FinanceDuesFeeRepository(),
                collected,
                financeChanges(),
                claimService(bookingService));
        var statementRepo = new FinanceStatementRepository();
        var expected = partnerClaims(bookingService, transport.transport());
        statements = new FinanceStatementService(
                statementRepo,
                bookingRepo,
                bookingService,
                new StatementSuggestions(statementRepo, addressBook, payees, categoryRepo),
                expected,
                financeChanges(),
                new FinanceClaimRepository(),
                claimPayments(invoices, payments, dues, expected));
        var years = new FinanceYearService(
                new FinanceYearRepository(),
                bookingRepo,
                accounts,
                bookingService,
                categoryRepo,
                access,
                stationRepo,
                memberNameResolver);
        var documentService = mock(FinanceDocumentService.class);
        var reports = new FinanceYearReportService(
                bookingService,
                years,
                bookingRepo,
                categoryRepo,
                new FinanceBudgetRepository(),
                new FinanceHolderRepository(),
                invoiceRepo,
                payments,
                reimbursementRepo,
                new FinanceDocumentRepository(),
                documentService,
                stationRepo,
                newStationLogoService(),
                new Api(),
                new FinanceChangeRepository());
        server = new FinanceFederationServer(
                shareRepo,
                federationService,
                stationRepo,
                categories,
                bookingService,
                bookingRepo,
                invoices,
                payments,
                budgets,
                addressBook,
                new FinanceAddressBookService(
                        addressBook, access, new PaymentCodeService(), financeChanges(), new DomainEventBus(Set.of())),
                newStationMemberService(null, null),
                dues,
                statements,
                statementRepo,
                years,
                reports,
                documentService,
                expected,
                claimPayments(invoices, payments, dues, expected),
                collected,
                new FinanceHolderRepository(),
                invoicePaymentCodes(),
                mock(ForwardedReimbursements.class),
                mock(FinanceInboxArrivals.class),
                new FinanceFundRepository());
        transport.serve(server);
        shares = new FinanceShareService(
                shareRepo, federationService, stationRepo, financeChanges(), () -> mock(ForwardedReimbursements.class));
        invoiceGuards = new FinanceInvoiceGuards(invoices, access);
        accountGuards = new FinanceBookingGuards(
                access, new FinanceBookingRepository(), new FinanceAccountRepository(), new FinanceFundRepository());
        statementGuards = new FinanceStatementGuards(statementRepo, access);
        reimbursementGuards = new FinanceReimbursementGuards(reimbursements, reimbursementRepo);
        duesGuards = new FinanceDuesGuards(dues, duesRepo);
        var setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());

        home = stationRepo.create("Wache Rechte");
        managingPartner = stationRepo.create("Partner verwaltet");
        viewingPartner = stationRepo.create("Partner liest");
        fundPartner = stationRepo.create("Partner Topf");
        partners.put("managing partner", managingPartner);
        partners.put("viewing partner", viewingPartner);
        partners.put("fund partner", fundPartner);
        manager = memberOf("verwalter");
        wholeKeeper = memberOf("kassenwart");
        wholeViewer = memberOf("pruefer");
        fundKeeper = memberOf("topfwart");
        fundViewer = memberOf("topfleser");
        member = memberOf("mitglied");
        owner = memberOf("verantwortlich");
        filer = memberOf("auslage");
        payer = memberOf("beitrag");

        holder = setup.createHolder(
                home.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        gear = categories.create(home.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        income = categories.create(home.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        account = setup.createAccount(
                        home.id(),
                        new AccountDraft(holder.id(), "Vereinskonto", AccountKind.CASH, null, null, null, false),
                        only(wholeKeeper),
                        new RestrictionAudience(
                                List.of(),
                                List.of(),
                                List.of(),
                                List.of(wholeViewer.id(), filer.id()),
                                RestrictionMode.OR),
                        SYSTEM_ACTOR)
                .account();
        second = new FinanceFundRepository().create(account.id(), holder.id(), "Jugend", 0);
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, second.id(), only(fundKeeper));
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_VIEWERS, second.id(), only(fundViewer));

        for (var partner : partners.values()) {
            var keyPair = federationService.generateKeyPair();
            federationService.acceptInvite(
                    home.id(), partner.id(), federationService.encodePublicKey(keyPair), null, null);
            federationRepo.upsertCapability(
                    partnerRow(partner).id(), CapabilityType.FINANCE_SHARE, Direction.EXPORT, true);
        }
        shares.share(account, partnerRow(managingPartner).id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        shares.share(account, partnerRow(viewingPartner).id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);
        shares.shareFund(home.id(), second, partnerRow(fundPartner).id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(home.id());
        partners.values().forEach(partner -> stationRepo.delete(partner.id()));
        people.forEach(person -> accountRepo.delete(person.id()));
    }

    /** An invoice on the fund is read by everybody reaching the account or the fund, and by a manager share. */
    @Test
    void anInvoiceIsReadThroughItsAccountOrItsFund() {
        assertLocal(
                session -> invoiceGuards.requireInvoice(
                        session, openInvoice().invoice().id()),
                FinanceRefusal.INVOICE_NOT_HERE,
                ALLOWED,
                ALLOWED,
                ALLOWED,
                ALLOWED,
                FinanceRefusal.INVOICE_NOT_HERE,
                FinanceRefusal.INVOICE_NOT_HERE);
        assertPartners(
                partner -> server.invoice(partner, invoiceParams(partner, openInvoice())), ALLOWED, ALLOWED, ALLOWED);
    }

    /** What is known about an invoice is changed by the keepers of its account or of its fund. */
    @Test
    void anInvoiceIsChangedByTheKeepersOfItsAccountOrFund() {
        assertLocal(
                session -> invoices.update(
                        financeActor(session),
                        invoiceGuards.requireInvoice(
                                session, inboxInvoice().invoice().id()),
                        draft(6_000)),
                FinanceRefusal.INVOICE_NOT_HERE,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                FinanceRefusal.INVOICE_NOT_HERE,
                FinanceRefusal.INVOICE_NOT_HERE);
        assertPartners(
                partner -> server.changeInvoice(
                        partner, invoiceParams(partner, inboxInvoice()), new Acting<>(actor(), draft(6_000))),
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                ALLOWED);
    }

    /** A checked invoice is approved by the keepers of its account or of its fund. */
    @Test
    void anInvoiceIsApprovedByTheKeepersOfItsAccountOrFund() {
        assertLocal(
                session -> invoices.approve(
                        financeActor(session),
                        invoiceGuards.requireInvoice(
                                session, inboxInvoice().invoice().id())),
                FinanceRefusal.INVOICE_NOT_HERE,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                FinanceRefusal.INVOICE_NOT_HERE,
                FinanceRefusal.INVOICE_NOT_HERE);
        assertPartners(
                partner -> server.approve(
                        partner, invoiceParams(partner, inboxInvoice()), new Acting<Void>(actor(), null)),
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                ALLOWED);
    }

    /** An open invoice is paid by the keepers of its account or of its fund. */
    @Test
    void anInvoiceIsPaidByTheKeepersOfItsAccountOrFund() {
        assertLocal(
                session -> payments.pay(
                        session,
                        invoiceGuards.requireInvoice(
                                session, openInvoice().invoice().id()),
                        DAY,
                        null,
                        null),
                FinanceRefusal.INVOICE_NOT_HERE,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                FinanceRefusal.INVOICE_NOT_HERE,
                FinanceRefusal.INVOICE_NOT_HERE);
        assertPartners(
                partner -> server.payClaim(
                        partner,
                        accountParams(
                                partner,
                                Map.of("claimId", openInvoice().invoice().claimId())),
                        new Acting<>(actor(), new ClaimPaymentRequest(DAY, null, null))),
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                ALLOWED);
    }

    /**
     * A file is put into the inbox by whoever sorts it: the finance manager and the keepers of a whole account. A
     * partner keeping the books puts it onto the shared account or fund.
     */
    @Test
    void aFileGoesIntoTheInboxForThoseSortingIt() {
        assertLocal(
                session -> invoices.upload(
                        financeActor(session),
                        null,
                        null,
                        invoices.requestFile(session.stationId(), file()),
                        null,
                        InvoiceDirection.INCOMING),
                ALLOWED,
                ALLOWED,
                FinanceRefusal.INVOICE_NOT_YOURS,
                FinanceRefusal.INVOICE_NOT_YOURS,
                FinanceRefusal.INVOICE_NOT_YOURS,
                FinanceRefusal.INVOICE_NOT_YOURS,
                FinanceRefusal.INVOICE_NOT_YOURS);
        assertPartners(
                partner -> server.upload(
                        partner,
                        accountParams(partner, Map.of()),
                        new Acting<>(
                                actor(),
                                new RemoteInvoiceUpload(
                                        "rechnung.pdf",
                                        "application/pdf",
                                        Base64.getEncoder().encodeToString(PDF),
                                        null,
                                        InvoiceDirection.INCOMING))),
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                ALLOWED);
    }

    /** A budget frame on the fund shows to everybody reaching its money, to its owner and to every partner. */
    @Test
    void aBudgetShowsToThoseReachingItsMoney() {
        assertLocal(
                session -> {
                    var frame = frame();
                    return shows(budgets.budgets(financeActor(session), frame.year()), frame);
                },
                ALLOWED,
                ALLOWED,
                ALLOWED,
                ALLOWED,
                ALLOWED,
                HIDDEN,
                ALLOWED);
        assertPartners(
                partner -> {
                    var frame = frame();
                    return shows(server.budgetViews(partner), frame);
                },
                ALLOWED,
                ALLOWED,
                ALLOWED);
    }

    /** A budget without a frame above it is set up by the finance manager alone. */
    @Test
    void aBudgetIsSetUpByTheManager() {
        assertLocal(
                session -> budgets.create(financeActor(session), budgetDraft(null, 2_000)),
                ALLOWED,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS);
        assertPartners(
                partner ->
                        server.createPart(partner, budgetParams(null), new Acting<>(actor(), budgetDraft(null, 2_000))),
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS);
    }

    /** A budget frame is changed by the finance manager alone; owning it allows splitting it, not changing it. */
    @Test
    void aBudgetIsChangedByTheManager() {
        assertLocal(
                session -> {
                    var frame = frame();
                    return budgets.update(financeActor(session), frame, budgetDraft(null, 12_000));
                },
                ALLOWED,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_HERE,
                FinanceRefusal.BUDGET_NOT_YOURS);
        assertPartners(
                partner -> {
                    var frame = frame();
                    return server.changePart(
                            partner, budgetParams(frame), new Acting<>(actor(), budgetDraft(null, 12_000)));
                },
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS);
    }

    /** A budget frame is removed by the finance manager alone. */
    @Test
    void aBudgetIsRemovedByTheManager() {
        assertLocal(
                session -> {
                    var frame = frame();
                    budgets.delete(financeActor(session), frame);
                    return null;
                },
                ALLOWED,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_HERE,
                FinanceRefusal.BUDGET_NOT_YOURS);
        assertPartners(
                partner -> {
                    var frame = frame();
                    return server.removePart(partner, budgetParams(frame), new Acting<Void>(actor(), null));
                },
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS);
    }

    /** A part is split off a frame by its owner and by the manager; a partner it is given to owns it there. */
    @Test
    void aPartIsSplitOffByTheOwnerOfItsFrame() {
        assertLocal(
                session -> {
                    var draft = budgetDraft(frame(), 1_000);
                    return budgets.create(financeActor(session), draft);
                },
                ALLOWED,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_PARENT_NOT_HERE,
                ALLOWED);
        assertPartners(
                partner -> server.createPart(
                        partner, budgetParams(null), new Acting<>(actor(), budgetDraft(givenFrame(partner), 1_000))),
                ALLOWED,
                ALLOWED,
                ALLOWED);
    }

    /** A part is changed by the owner of its frame and by the manager. */
    @Test
    void aPartIsChangedByTheOwnerOfItsFrame() {
        assertLocal(
                session -> {
                    var frame = frame();
                    return budgets.update(financeActor(session), part(frame), budgetDraft(frame, 1_500));
                },
                ALLOWED,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_HERE,
                ALLOWED);
        assertPartners(
                partner -> {
                    var frame = givenFrame(partner);
                    return server.changePart(
                            partner, budgetParams(part(frame)), new Acting<>(actor(), budgetDraft(frame, 1_500)));
                },
                ALLOWED,
                ALLOWED,
                ALLOWED);
    }

    /** A part is removed by the owner of its frame and by the manager. */
    @Test
    void aPartIsRemovedByTheOwnerOfItsFrame() {
        assertLocal(
                session -> {
                    var part = part(frame());
                    budgets.delete(financeActor(session), part);
                    return null;
                },
                ALLOWED,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_YOURS,
                FinanceRefusal.BUDGET_NOT_HERE,
                ALLOWED);
        assertPartners(
                partner -> server.removePart(
                        partner, budgetParams(part(givenFrame(partner))), new Acting<Void>(actor(), null)),
                ALLOWED,
                ALLOWED,
                ALLOWED);
    }

    /** A statement is read by the keepers of the whole account only. */
    @Test
    void aStatementIsReadByTheKeepersOfTheWholeAccount() {
        assertLocal(
                session ->
                        statements.view(financeActor(session), statementGuards.requireStatement(session, statement())),
                FinanceRefusal.STATEMENT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE);
        assertPartners(
                partner -> server.statement(partner, accountParams(partner, Map.of("statementId", statement()))),
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                FinanceRefusal.SHARED_FUND_ONLY);
    }

    /** A statement file is read in by the keepers of the whole account only. */
    @Test
    void aStatementIsUploadedByTheKeepersOfTheWholeAccount() {
        assertLocal(
                session -> statements.upload(
                        financeActor(session),
                        accountGuards.requireAccount(session, account.id()),
                        FinanceStatementService.requestFile(TestUploads.of("auszug.csv", "text/csv", csv())),
                        null,
                        MAPPING,
                        false),
                FinanceRefusal.ACCOUNT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                FinanceRefusal.ACCOUNT_NOT_HERE,
                FinanceRefusal.ACCOUNT_NOT_HERE,
                FinanceRefusal.ACCOUNT_NOT_HERE,
                FinanceRefusal.ACCOUNT_NOT_HERE);
        assertPartners(
                partner -> server.readStatement(
                        partner,
                        accountParams(partner, Map.of()),
                        new Acting<>(
                                actor(),
                                new RemoteStatementUpload(
                                        "auszug.csv",
                                        Base64.getEncoder().encodeToString(csv()),
                                        null,
                                        MAPPING,
                                        false))),
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                FinanceRefusal.SHARED_FUND_ONLY);
    }

    /** The lines of a statement are confirmed by the keepers of the whole account only. */
    @Test
    void aStatementIsConfirmedByTheKeepersOfTheWholeAccount() {
        assertLocal(
                session -> {
                    int statementId = statement();
                    return statements.confirm(
                            financeActor(session),
                            statementGuards.requireStatement(session, statementId),
                            ignoreFirst(statementId));
                },
                FinanceRefusal.STATEMENT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE);
        assertPartners(
                partner -> {
                    int statementId = statement();
                    return server.confirmStatement(
                            partner,
                            accountParams(partner, Map.of("statementId", statementId)),
                            new Acting<>(actor(), new FinanceStatementConfirmRequest(ignoreFirst(statementId))));
                },
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                FinanceRefusal.SHARED_FUND_ONLY);
    }

    /** The match of a confirmed statement line is undone by the keepers of the whole account only. */
    @Test
    void aStatementLineIsUnmatchedByTheKeepersOfTheWholeAccount() {
        assertLocal(
                session -> {
                    int statementId = ignoredStatement();
                    return statements.unmatch(
                            financeActor(session),
                            statementGuards.requireStatement(session, statementId),
                            ignoreFirst(statementId).getFirst().lineId());
                },
                FinanceRefusal.STATEMENT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE,
                FinanceRefusal.STATEMENT_NOT_HERE);
        assertPartners(
                partner -> {
                    int statementId = ignoredStatement();
                    return server.unmatchStatementLine(
                            partner,
                            accountParams(
                                    partner,
                                    Map.of(
                                            "statementId",
                                            statementId,
                                            "lineId",
                                            ignoreFirst(statementId).getFirst().lineId())),
                            new Acting<>(actor(), null));
                },
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                FinanceRefusal.SHARED_FUND_ONLY);
    }

    /**
     * A filed reimbursement is assigned by whoever sorts reimbursements: the finance managers and the keepers of a
     * whole account. A fund's own keeper does not sort.
     */
    @Test
    void aReimbursementIsAssignedByTheSorters() {
        assertLocal(
                session -> reimbursements.assign(
                        session,
                        reimbursementGuards.requireReimbursement(session, filed().id()),
                        account.id(),
                        second.id(),
                        null),
                ALLOWED,
                ALLOWED,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE);
    }

    /**
     * A reimbursement assigned to the fund is approved by the keepers of the fund or of the whole account, never by the
     * member filing it; a manager sorts it but does not handle it, since the fund has its own keeper.
     */
    @Test
    void aReimbursementIsApprovedByTheKeepersOfItsFundOrAccount() {
        assertLocal(
                session -> reimbursements.approve(
                        session,
                        reimbursementGuards.requireReimbursement(
                                session, reimbursement().id()),
                        null,
                        gear.id(),
                        4_590),
                FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU,
                ALLOWED,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE);
        assertEquals(FinanceRefusal.REIMBURSEMENT_OWN, outcome(() -> {
            var session = stationSession(filer);
            return reimbursements.approve(
                    session,
                    reimbursementGuards.requireReimbursement(
                            session, reimbursement().id()),
                    null,
                    gear.id(),
                    4_590);
        }));
    }

    /** A reimbursement assigned to the fund is rejected by the keepers of the fund or of the whole account. */
    @Test
    void aReimbursementIsRejectedByTheKeepersOfItsFundOrAccount() {
        assertLocal(
                session -> {
                    reimbursements.reject(
                            session,
                            reimbursementGuards.requireReimbursement(
                                    session, reimbursement().id()),
                            "Kein Beleg");
                    return null;
                },
                FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU,
                ALLOWED,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE);
    }

    /** An approved reimbursement is paid by the keepers of its account or of its fund. */
    @Test
    void aReimbursementIsPaidByTheKeepersOfItsFundOrAccount() {
        assertLocal(
                session -> reimbursements.pay(
                        session,
                        reimbursementGuards.requireReimbursement(
                                session, approvedReimbursement().id()),
                        DAY,
                        null,
                        null),
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                FinanceRefusal.REIMBURSEMENT_NOT_HERE);
    }

    /** A dues plan on the fund is set up by the keepers of the account or of the fund. */
    @Test
    void aDuesPlanIsSetUpByTheKeepersOfItsAccountOrFund() {
        assertLocal(
                session -> dues.create(session, account.id(), planDraft(), only(payer)),
                FinanceRefusal.ACCOUNT_NOT_HERE,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                FinanceRefusal.ACCOUNT_NOT_HERE,
                FinanceRefusal.ACCOUNT_NOT_HERE);
    }

    /** Dues on the fund are paid in by the keepers of its account or of its fund. */
    @Test
    void duesArePaidInByTheKeepersOfTheirAccountOrFund() {
        assertLocal(
                session -> dues.pay(session, duesGuards.requireEntry(session, entry().id()), DAY, null, null),
                FinanceRefusal.DUES_ENTRY_NOT_HERE,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                ALLOWED,
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                FinanceRefusal.DUES_ENTRY_NOT_HERE,
                FinanceRefusal.DUES_ENTRY_NOT_HERE);
        assertPartners(
                partner -> {
                    var entry = entry();
                    return server.payClaim(
                            partner,
                            accountParams(partner, Map.of("claimId", duesClaim(entry.id()))),
                            new Acting<>(actor(), new ClaimPaymentRequest(DAY, null, null)));
                },
                ALLOWED,
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                ALLOWED);
    }

    private static void assertLocal(Function<StationSession, ?> operation, Object... expected) {
        var roles = new LinkedHashMap<String, StationSession>();
        roles.put("manager", stationSession(manager, StationPermission.FINANCE_MANAGER));
        roles.put("account keeper", stationSession(wholeKeeper));
        roles.put("account viewer", stationSession(wholeViewer));
        roles.put("fund keeper", stationSession(fundKeeper));
        roles.put("fund viewer", stationSession(fundViewer));
        roles.put("member", stationSession(member));
        roles.put("budget owner", stationSession(owner));
        assertMatrix(roles, operation, expected);
    }

    private static void assertPartners(Function<ServingPartner, ?> operation, Object... expected) {
        var roles = new LinkedHashMap<String, ServingPartner>();
        partners.forEach((name, station) -> roles.put(name, new ServingPartner(partnerRow(station), station.uid())));
        assertMatrix(roles, operation, expected);
    }

    private static <R> void assertMatrix(Map<String, R> roles, Function<R, ?> operation, Object... expected) {
        var wanted = new LinkedHashMap<String, Object>();
        var actual = new LinkedHashMap<String, Object>();
        int index = 0;
        for (var role : roles.entrySet()) {
            wanted.put(role.getKey(), expected[index++]);
            actual.put(role.getKey(), outcome(() -> operation.apply(role.getValue())));
        }
        assertEquals(wanted, actual);
    }

    private static Object outcome(ThrowingSupplier<?> operation) {
        try {
            var answer = operation.get();
            return answer instanceof String shown ? shown : ALLOWED;
        } catch (RefusalResponse refused) {
            return refused.refusal();
        } catch (Throwable failure) {
            throw new AssertionError(failure);
        }
    }

    private static String shows(List<BudgetView> views, FinanceBudget budget) {
        return views.stream().anyMatch(view -> view.budget().id() == budget.id()) ? ALLOWED : HIDDEN;
    }

    private static StationSession keeper() {
        return stationSession(wholeKeeper);
    }

    private static StationSession managing() {
        return stationSession(manager, StationPermission.FINANCE_MANAGER);
    }

    private static InvoiceView inboxInvoice() {
        var keeper = keeper();
        var inbox = invoices.upload(
                financeActor(keeper),
                null,
                null,
                invoices.requestFile(keeper.stationId(), file()),
                null,
                InvoiceDirection.INCOMING);
        return invoices.update(financeActor(keeper), inbox, draft(5_000));
    }

    private static InvoiceView openInvoice() {
        return invoices.approve(financeActor(keeper()), inboxInvoice());
    }

    private static InvoiceDraft draft(long cents) {
        return new InvoiceDraft(
                InvoiceDirection.INCOMING,
                account.id(),
                gear.id(),
                null,
                null,
                "Händler",
                "R-" + LINES.incrementAndGet(),
                null,
                null,
                cents,
                null,
                null,
                null,
                second.id());
    }

    private static UploadedFile file() {
        return TestUploads.of("rechnung.pdf", "application/pdf", PDF);
    }

    private static FinanceBudget frame() {
        return budgets.create(
                financeActor(managing()),
                new BudgetDraft(
                        gear.id(), account.id(), null, "Rahmen", DAY.getYear(), 10_000, 0, only(owner), second.id()));
    }

    private static FinanceBudget givenFrame(ServingPartner partner) {
        var frame = frame();
        shares.give(frame, List.of(partner.row().id()), SYSTEM_ACTOR);
        return frame;
    }

    private static FinanceBudget part(FinanceBudget frame) {
        return budgets.create(financeActor(managing()), budgetDraft(frame, 1_000));
    }

    private static BudgetDraft budgetDraft(FinanceBudget parent, long cents) {
        return new BudgetDraft(
                gear.id(),
                account.id(),
                parent == null ? null : parent.id(),
                parent == null ? "Rahmen" : "Teil",
                DAY.getYear(),
                cents,
                0,
                null,
                second.id());
    }

    private static int statement() {
        var keeper = keeper();
        return statements
                .upload(
                        financeActor(keeper),
                        accountGuards.requireAccount(keeper, account.id()),
                        FinanceStatementService.requestFile(TestUploads.of("auszug.csv", "text/csv", csv())),
                        null,
                        MAPPING,
                        false)
                .statement()
                .id();
    }

    /** A statement whose only line its keeper left out, confirmed and so done. */
    private static int ignoredStatement() {
        int statementId = statement();
        var keeper = keeper();
        statements.confirm(
                financeActor(keeper), statementGuards.requireStatement(keeper, statementId), ignoreFirst(statementId));
        return statementId;
    }

    private static byte[] csv() {
        String day = DAY.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        return ("Tag;Betrag;Zweck;Name;IBAN\n%s;-12,34;Posten %d;Laden;\n".formatted(day, LINES.incrementAndGet()))
                .getBytes(StandardCharsets.UTF_8);
    }

    private static List<FinanceStatementDecision> ignoreFirst(int statementId) {
        FinanceStatementView view =
                statements.view(financeActor(keeper()), statementGuards.requireStatement(keeper(), statementId));
        int lineId = view.lines().getFirst().line().id();
        return List.of(new FinanceStatementDecision(
                lineId, StatementAction.IGNORE, null, null, null, null, null, null, null, null));
    }

    private static FinanceReimbursement filed() {
        return reimbursements.submit(
                stationSession(filer), TestUploads.of("beleg.pdf", "application/pdf", PDF), "Stiefel", 4_590, null);
    }

    /** A reimbursement assigned to the account's second fund, which a fund keeper keeps on their own. */
    private static FinanceReimbursement reimbursement() {
        return reimbursements.assign(keeper(), filed(), account.id(), second.id(), null);
    }

    private static FinanceReimbursement approvedReimbursement() {
        return reimbursements.approve(keeper(), reimbursement(), null, gear.id(), 4_590);
    }

    private static DuesPlanDraft planDraft() {
        return new DuesPlanDraft(
                income.id(),
                "Beitrag " + LINES.incrementAndGet(),
                DAY.getYear(),
                1_000L,
                DAY,
                List.of(),
                false,
                second.id());
    }

    private static FinanceDuesEntry entry() {
        var plan = dues.create(keeper(), account.id(), planDraft(), only(payer));
        return dues.entriesOf(plan).getFirst();
    }

    private static PathParams invoiceParams(ServingPartner partner, InvoiceView view) {
        return accountParams(partner, Map.of("invoiceId", view.invoice().id()));
    }

    private static PathParams accountParams(ServingPartner partner, Map<String, Integer> more) {
        var path = new HashMap<String, String>();
        more.forEach((name, value) -> path.put(name, String.valueOf(value)));
        path.put("accountUid", uidFor(partner).toString());
        return new PathParams(path, Map.of());
    }

    private static PathParams budgetParams(FinanceBudget budget) {
        return new PathParams(budget == null ? Map.of() : Map.of("budgetId", String.valueOf(budget.id())), Map.of());
    }

    private static UUID uidFor(ServingPartner partner) {
        return shareRepo.sharedWith(partner.row().id()).getFirst().uid();
    }

    private static FederationActor actor() {
        return new FederationActor(UUID.randomUUID(), "Partner Person");
    }

    private static dev.chojo.ember.feature.federation.entity.FederationPartner partnerRow(Station partner) {
        return federationService.findPartners(home.id()).stream()
                .filter(row -> row.partnerStationId().equals(partner.uid()))
                .findFirst()
                .orElseThrow();
    }

    private static StationMember memberOf(String name) {
        var person = accountRepo.create("matrix-" + name + "@test.com", name, "Rechte");
        people.add(person);
        return stationMemberRepo.create(home.id(), person.id());
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.auth.PasswordHasher;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.federation.FederationTestTransport;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.FederationService;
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
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceFeatureLinkRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceOnboardingRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceAddressBookService;
import dev.chojo.ember.feature.finance.service.FinanceBookingService;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceCategoryService;
import dev.chojo.ember.feature.finance.service.FinanceClaimService;
import dev.chojo.ember.feature.finance.service.FinanceCollectedService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService;
import dev.chojo.ember.feature.finance.service.FinanceDuesFeeService;
import dev.chojo.ember.feature.finance.service.FinanceDuesPeriodService;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceFederationServer;
import dev.chojo.ember.feature.finance.service.FinanceFundService;
import dev.chojo.ember.feature.finance.service.FinanceInboxArrivals;
import dev.chojo.ember.feature.finance.service.FinanceInvoicePaymentService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.finance.service.FinanceOwnDonationService;
import dev.chojo.ember.feature.finance.service.FinancePartnerService;
import dev.chojo.ember.feature.finance.service.FinanceReceiptTemplates;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementService;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.finance.service.FinanceShareService;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.finance.service.FinanceYearReportService;
import dev.chojo.ember.feature.finance.service.FinanceYearService;
import dev.chojo.ember.feature.finance.service.ForwardedReimbursements;
import dev.chojo.ember.feature.finance.service.InvoiceFileReader;
import dev.chojo.ember.feature.finance.service.InvoiceInbox;
import dev.chojo.ember.feature.finance.service.PaidStamp;
import dev.chojo.ember.feature.finance.service.PayeeNames;
import dev.chojo.ember.feature.finance.service.PaymentCodeService;
import dev.chojo.ember.feature.finance.service.ReimbursementClosing;
import dev.chojo.ember.feature.finance.service.ReimbursementHandlers;
import dev.chojo.ember.feature.finance.service.StatementSuggestions;
import dev.chojo.ember.feature.generator.service.GeneratorTestBase;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.mail.service.MailTemplateRenderer;
import dev.chojo.ember.feature.members.repository.MemberGroupSetRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.StationFieldSetRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;

import java.time.Clock;
import java.util.Set;

import static org.mockito.Mockito.mock;

/** Tests of a demo seeder that runs on the demo stations with their members, seeded as the demo does. */
abstract class DemoTestBase extends RepositoryTestBase {
    /**
     * Seeds the demo stations and their members, as every per station seeder finds them.
     *
     * @return the run, holding the stations
     */
    protected static DemoRunContext seedDemoStations() {
        var run = new DemoRunContext(new PasswordHasher().hash(DemoSeeder.PASSWORD));
        new DemoStationSeeder(accountRepo, stationRepo, new FinanceOnboardingRepository()).seed(run);
        new DemoMemberSeeder(
                        accountRepo,
                        stationMemberRepo,
                        memberLookupService,
                        memberGroupRepo,
                        new MemberGroupSetRepository(),
                        profileFieldRepo,
                        profileFieldChangeRepo,
                        userTagRepo,
                        stationRepo,
                        new StationFieldSetRepository(),
                        memberRuleRepo)
                .seed(run);
        return run;
    }

    /**
     * The finance services as the demo's finance seeders reach them, with nothing mailed and partners answered
     * on this instance.
     *
     * @param seeder        the treasury seeder
     * @param partnerSeeder the seeder sharing the first station's giro account with its partner
     * @param access        who reads and keeps which account
     * @param statements    the bank statements
     * @param shares        what a station shares with its partners
     * @param ownDonations  what members donated and the receipts they draw themselves
     * @param wiring        the document generator, which reads back the text of an issued document
     * @param invoices      the invoices
     * @param dues          the dues plans and their entries
     * @param documents     the documents a holder issues
     * @param payments      the payments on invoices
     * @param claims        what is owed on invoices and dues
     */
    protected record FinanceDemo(
            DemoFinanceSeeder seeder,
            DemoFinancePartnerSeeder partnerSeeder,
            FinanceAccessService access,
            FinanceStatementService statements,
            FinanceShareService shares,
            FinanceOwnDonationService ownDonations,
            GeneratorTestBase.Wiring wiring,
            FinanceInvoiceService invoices,
            FinanceDuesService dues,
            FinanceDocumentService documents,
            FinanceInvoicePaymentService payments,
            FinanceClaimService claims) {}

    /**
     * The finance demo on a federation of its own, for a test that seeds no partner.
     *
     * @param wiringStation a station to wire the document generator for; it serves every station
     * @param clock         the clock the demo counts its days on
     * @param mail          the mail, which nothing may use
     * @return the services
     */
    protected static FinanceDemo financeDemo(Station wiringStation, Clock clock, EmailService mail) {
        var federationRepo = new FederationRepository();
        return financeDemo(
                wiringStation,
                clock,
                mail,
                TestFederationServices.of(federationRepo, stationRepo),
                new FederationTestTransport(mock(FederationHttpClient.class), federationRepo, stationRepo));
    }

    /**
     * The finance demo over the given federation, whose partners on this instance are answered by the finance
     * server it serves.
     *
     * @param wiringStation a station to wire the document generator for; it serves every station
     * @param clock         the clock the demo counts its days on
     * @param mail          the mail, which nothing may use
     * @param federation    the federation the stations are partners in
     * @param transport     how partners reach one another
     * @return the services
     */
    protected static FinanceDemo financeDemo(
            Station wiringStation,
            Clock clock,
            EmailService mail,
            FederationService federation,
            FederationTestTransport transport) {
        var wiring = GeneratorTestBase.wire(wiringStation);
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var duesRepo = new FinanceDuesRepository();
        var holders = new FinanceHolderRepository();
        var invoiceRepo = new FinanceInvoiceRepository();
        var addressBook = new FinanceAddressBookRepository();
        var reimbursementRepo = new FinanceReimbursementRepository();
        var statementRepo = new FinanceStatementRepository();
        var shareRepo = new FinanceShareRepository();
        var bus = new DomainEventBus(Set.of());
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(addressBook, stationMemberRepo, memberNameResolver);
        var bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                invoiceRepo,
                duesRepo,
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        var collected = new FinanceCollectedService(
                duesRepo,
                new FinancePartnerRepository(),
                new FederationRepository(),
                federation,
                transport.transport(),
                new DomainEventBus(Set.of()),
                Runnable::run);
        var duesService = new FinanceDuesService(
                duesRepo,
                invoiceRepo,
                access,
                accounts,
                holders,
                categoryRepo,
                bookingService,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                bus,
                new FinancePartnerRepository(),
                new FinanceDuesFeeRepository(),
                collected,
                financeChanges(),
                claimService(bookingService));
        var payments = new FinanceInvoicePaymentService(
                invoiceRepo,
                bookingService,
                access,
                memberDocumentRepo,
                wiring.documents(),
                new PaidStamp(),
                stationRepo,
                reimbursementRepo,
                bus,
                claimService(bookingService));
        var inbox = new InvoiceInbox(
                invoiceRepo, accounts, categoryRepo, wiring.documents(), new InvoiceFileReader(), addressBook);
        var handlers = new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService);
        var invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                wiring.documents(),
                newDocumentIntake(),
                stationRepo,
                inbox,
                reimbursementRepo,
                handlers,
                bus,
                financeChanges(),
                new FinanceBookingRepository());
        var documents = new FinanceDocumentService(
                new FinanceDocumentRepository(),
                access,
                accounts,
                bookings,
                holders,
                categoryRepo,
                invoiceRepo,
                duesRepo,
                addressBook,
                payees,
                stationMemberRepo,
                accountRepo,
                wiring.templates(),
                wiring.generator(),
                wiring.documents(),
                memberDocumentRepo,
                mail,
                mock(MailTemplateRenderer.class),
                stationRepo,
                claimService(bookingService),
                new GuardianPolicy(stationMemberRepo),
                new FinanceInvoiceFeatureLinkRepository());
        var setup = new FinanceSetupService(
                holders,
                accounts,
                bookings,
                restrictionService,
                new FinanceReceiptTemplates(wiring.templates()),
                financeChanges());
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookings,
                invoiceRepo,
                duesRepo,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        var budgets = new FinanceBudgetService(
                new FinanceBudgetRepository(),
                categoryRepo,
                accounts,
                bookings,
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        var addressBookService = new FinanceAddressBookService(
                addressBook, access, new PaymentCodeService(), financeChanges(), new DomainEventBus(Set.of()));
        var years = new FinanceYearService(
                new FinanceYearRepository(),
                bookings,
                accounts,
                bookingService,
                categoryRepo,
                access,
                stationRepo,
                memberNameResolver);
        var expected = partnerClaims(bookingService, transport.transport());
        var statements = new FinanceStatementService(
                statementRepo,
                bookings,
                bookingService,
                new StatementSuggestions(statementRepo, addressBook, payees, categoryRepo),
                expected,
                financeChanges(),
                new FinanceClaimRepository(),
                claimPayments(invoices, payments, duesService, expected));
        var reports = new FinanceYearReportService(
                bookingService,
                years,
                bookings,
                categoryRepo,
                new FinanceBudgetRepository(),
                holders,
                invoiceRepo,
                payments,
                reimbursementRepo,
                new FinanceDocumentRepository(),
                documents,
                stationRepo,
                newStationLogoService(),
                new Api(),
                new FinanceChangeRepository());
        transport.serve(new FinanceFederationServer(
                shareRepo,
                federation,
                stationRepo,
                categories,
                bookingService,
                bookings,
                invoices,
                payments,
                budgets,
                addressBook,
                addressBookService,
                newStationMemberService(null, null),
                duesService,
                statements,
                statementRepo,
                years,
                reports,
                documents,
                expected,
                claimPayments(invoices, payments, duesService, expected),
                collected,
                holders,
                invoicePaymentCodes(),
                mock(ForwardedReimbursements.class),
                mock(FinanceInboxArrivals.class),
                new FinanceFundRepository()));
        var shares = new FinanceShareService(
                shareRepo, federation, stationRepo, financeChanges(), () -> mock(ForwardedReimbursements.class));
        var partners = new FinancePartnerService(
                new FinancePartnerRepository(),
                federation,
                new FederationFanout(new TaskScheduler()),
                transport.transport(),
                restrictionService,
                stationRepo);
        var demoSessions = new DemoSessions(accountRepo, stationMemberRepo, memberPermissionResolver);
        var demoClock = new DemoClock(clock);
        var seeder = new DemoFinanceSeeder(
                setup,
                categories,
                budgets,
                addressBookService,
                access,
                bookingService,
                years,
                invoices,
                payments,
                new FinanceReimbursementService(
                        reimbursementRepo,
                        invoiceRepo,
                        payments,
                        access,
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        categoryRepo,
                        payees,
                        new ReimbursementClosing(
                                reimbursementRepo, invoiceRepo, memberDocumentRepo, wiring.documents()),
                        newDocumentIntake(),
                        inbox,
                        handlers,
                        bus,
                        financeChanges(),
                        mock(ForwardedReimbursements.class),
                        mock(FinancePartnerService.class),
                        financeBankReads(),
                        mock(FinanceEventBudgetService.class)),
                duesService,
                new FinanceDuesFeeService(
                        new FinanceDuesFeeRepository(), duesRepo, duesService, restrictionService, stationRepo),
                new FinanceDuesPeriodService(
                        new FinanceDuesFeeRepository(),
                        duesRepo,
                        duesService,
                        restrictionService,
                        stationMemberRepo,
                        stationRepo),
                documents,
                statements,
                wiring.templates(),
                new FinanceFundService(
                        new FinanceFundRepository(),
                        accounts,
                        holders,
                        bookings,
                        access,
                        restrictionService,
                        financeChanges()),
                demoSessions,
                demoClock);
        var partnerSeeder = new DemoFinancePartnerSeeder(
                setup,
                shares,
                partners,
                federation,
                stationRepo,
                accountRepo,
                stationMemberRepo,
                new FinanceFundService(
                        new FinanceFundRepository(),
                        accounts,
                        holders,
                        bookings,
                        access,
                        restrictionService,
                        financeChanges()),
                categories,
                duesService,
                collected,
                demoSessions,
                demoClock,
                access,
                statements,
                new FinanceClaimRepository());
        var ownDonations = new FinanceOwnDonationService(
                new FinanceDocumentRepository(),
                holders,
                categoryRepo,
                new ProfileFieldRepository(),
                new GuardianPolicy(stationMemberRepo),
                payees,
                documents);
        return new FinanceDemo(
                seeder,
                partnerSeeder,
                access,
                statements,
                shares,
                ownDonations,
                wiring,
                invoices,
                duesService,
                documents,
                payments,
                claimService(bookingService));
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDonationShare;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceStatementLine;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReceiptKind;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceOwnDonationService;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.generator.service.GeneratorTestBase;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.members.entity.Permission;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * The treasury of both demo stations, seeded through the real finance services: the association with its
 * exemption notice, two accounts with their keeper and their cash auditor, last year closed at the balance its
 * bookings show, invoices, reimbursements and dues at every step, issued documents, a budget frame with its parts,
 * and a statement waiting for review. The IBANs are valid, no mail goes out, and seeding twice leaves one
 * treasury.
 */
class DemoFinanceSeederTest extends DemoTestBase {
    private static final FinanceAccountRepository accounts = new FinanceAccountRepository();
    private static final FinanceInvoiceRepository invoiceRepo = new FinanceInvoiceRepository();
    private static final EmailService mail = mock(EmailService.class);

    private static DemoRunContext run;
    private static DemoFinanceSeeder seeder;
    private static FinanceAccessService access;
    private static FinanceStatementService statementService;
    private static FinanceOwnDonationService ownDonations;
    private static GeneratorTestBase.Wiring wiring;

    @BeforeAll
    static void seedTheTreasury() {
        run = seedDemoStations();
        var demo = financeDemo(run.primaryStation().station(), Clock.systemUTC(), mail);
        seeder = demo.seeder();
        access = demo.access();
        statementService = demo.statements();
        ownDonations = demo.ownDonations();
        wiring = demo.wiring();
        seeder.seed(run);
    }

    /**
     * Hans Berger, a guardian, finds last year's own donations confirmed and his children's membership fees of that
     * year still open, and draws one receipt for all of the children's fees at once; then he draws the receipt for
     * his own donation of this year, both with his address at hand.
     */
    @Test
    void aGuardianDrawsHisOwnReceipt() {
        for (var station : run.stations()) {
            var berger = station.members().eltern().getFirst();
            var session = new DemoSessions(accountRepo, stationMemberRepo, memberPermissionResolver)
                    .of(station.station(), berger.id());
            var own = ownDonations.donations(session);
            assertEquals(List.of("Straße", "Ort"), own.addressFields());
            assertTrue(own.missingAddressFields().isEmpty());
            var years = own.years();
            var past = years.stream()
                    .filter(year -> year.year() == lastYear())
                    .findFirst()
                    .orElseThrow();
            var ownShare = past.shares().getFirst();
            assertEquals(berger.id(), ownShare.memberId());
            assertEquals(0, ownShare.unconfirmedCents());
            assertEquals(1, past.receipts().size());
            var children =
                    past.shares().stream().filter(FinanceDonationShare::ward).toList();
            assertTrue(children.size() > 1, "his children paid membership fees last year");
            assertTrue(past.canIssue());
            var forChildren = ownDonations.issue(session, past.holderId(), past.year());
            assertEquals(
                    children.stream()
                            .mapToLong(FinanceDonationShare::unconfirmedCents)
                            .sum(),
                    forChildren.amountCents());
            var current = years.stream()
                    .filter(year -> year.year() == lastYear() + 1)
                    .findFirst()
                    .orElseThrow();
            assertTrue(current.canIssue());
            var receipt = ownDonations.issue(session, current.holderId(), current.year());
            assertEquals(current.unconfirmedCents(), receipt.amountCents());
        }
    }

    /**
     * Each station's association may issue receipts, and its giro account and cash box are kept by the treasurer
     * and read by the cash auditor; last year is closed on both at the balance its bookings show.
     */
    @Test
    void eachStationKeepsItsBooks() {
        for (var station : run.stations()) {
            var holders = new FinanceHolderRepository().findByStation(station.stationId());
            assertEquals(1, holders.size());
            assertTrue(holders.getFirst().mayIssueDonationReceipts());
            var stationAccounts = accounts.findByStation(station.stationId());
            assertEquals(2, stationAccounts.size());
            var team = station.members().betreuer();
            for (var account : stationAccounts) {
                assertEquals(
                        AccountAccess.BOOKKEEPER,
                        access.accessOf(
                                account,
                                team.get(DemoFinanceSeeder.TREASURER_PLACE).id()));
                assertEquals(
                        AccountAccess.VIEWER,
                        access.accessOf(
                                account,
                                team.get(DemoFinanceSeeder.AUDITOR_PLACE).id()));
                var closing = new FinanceYearRepository()
                        .findClosing(account.id(), lastYear())
                        .orElseThrow();
                assertTrue(closing.countedCents() != null, "the year was closed with a counted balance");
            }
            var categories = new FinanceCategoryRepository().findByStation(station.stationId());
            assertTrue(categories.stream().anyMatch(category -> category.donation()));
            assertTrue(
                    categories.stream()
                            .anyMatch(category ->
                                    category.donation() && category.receiptKind() == ReceiptKind.MEMBERSHIP_FEE),
                    "the dues are confirmed as membership fees");
            var budgets = new FinanceBudgetRepository().findByStation(station.stationId());
            assertEquals(10, budgets.size());
            assertEquals(
                    budgets.stream()
                            .filter(budget -> budget.year() == lastYear())
                            .count(),
                    budgets.stream()
                            .filter(budget -> budget.year() == lastYear() + 1)
                            .count());
            assertTrue(budgets.stream().anyMatch(budget -> budget.spendingCents() > 0 && budget.incomeCents() > 0));
        }
    }

    /** The members and the team may file reimbursements and read the budget plan; the guardians may do neither. */
    @Test
    void theGuardiansStayOutOfTheSelfService() {
        var selfService = Set.of(StationPermission.FINANCE_REIMBURSE, StationPermission.FINANCE_BUDGET_READ);
        for (var station : run.stations()) {
            for (var userType : List.of(StationUserType.MEMBER, StationUserType.TEAM)) {
                assertTrue(permissionsOf(stationMemberRepo.findUserTypePermissions(station.stationId(), userType))
                        .containsAll(selfService));
            }
            assertTrue(
                    permissionsOf(stationMemberRepo.findUserTypePermissions(
                                    station.stationId(), StationUserType.GUARDIAN))
                            .stream()
                            .noneMatch(selfService::contains));
        }
    }

    private static Set<StationPermission> permissionsOf(List<Permission> permissions) {
        return permissions.stream().map(Permission::permission).collect(Collectors.toSet());
    }

    /** Every IBAN the demo writes is a valid one, of the published examples banks use. */
    @Test
    void everyIbanIsValid() {
        for (var station : run.stations()) {
            var giro = accounts.findByStation(station.stationId()).stream()
                    .filter(account -> account.iban() != null)
                    .findFirst()
                    .orElseThrow();
            assertTrue(Iban.parse(giro.iban()).isPresent(), giro.iban());
            for (var entry : new FinanceAddressBookRepository().findByStation(station.stationId())) {
                if (entry.iban() != null) assertTrue(Iban.parse(entry.iban()).isPresent(), entry.iban());
            }
        }
    }

    /**
     * Invoices stand in the inbox, one of them read from an e-invoice, waiting to be paid and paid with a stamped
     * copy; reimbursements are submitted, assigned, approved and paid, the paid one from the youth fund by its warden,
     * somebody other than who filed it.
     */
    @Test
    void invoicesAndReimbursementsStandAtEveryStep() {
        for (var station : run.stations()) {
            var views = invoiceRepo.findByStation(station.stationId());
            assertTrue(views.stream().anyMatch(view -> view.invoice().status() == InvoiceStatus.INBOX));
            assertTrue(views.stream().anyMatch(view -> view.reading() != null));
            assertTrue(views.stream().anyMatch(view -> view.invoice().status() == InvoiceStatus.OPEN));
            assertTrue(views.stream()
                    .anyMatch(view -> view.invoice().status() == InvoiceStatus.PAID
                            && view.invoice().paidCopy()));
            var reimbursements = new FinanceReimbursementRepository().findByStation(station.stationId());
            for (var status : List.of(
                    ReimbursementStatus.SUBMITTED,
                    ReimbursementStatus.ASSIGNED,
                    ReimbursementStatus.APPROVED,
                    ReimbursementStatus.PAID)) {
                assertTrue(reimbursements.stream().anyMatch(found -> found.status() == status), status.name());
            }
            int filer = station.members()
                    .betreuer()
                    .get(DemoFinanceSeeder.FILER_PLACE)
                    .id();
            var paid = reimbursements.stream()
                    .filter(found -> found.status() == ReimbursementStatus.PAID)
                    .findFirst()
                    .orElseThrow();
            var payment = new FinanceBookingRepository()
                    .findById(
                            invoiceRepo.findById(paid.invoiceId()).orElseThrow().bookingId())
                    .orElseThrow();
            assertFalse(Integer.valueOf(filer).equals(payment.createdBy()));
            int warden = station.members()
                    .betreuer()
                    .get(DemoDocumentTemplateSeeder.WARDEN_PLACE)
                    .id();
            assertEquals(Integer.valueOf(warden), payment.createdBy(), "the youth warden pays from the youth fund");
            assertEquals(payment.fundId(), paid.fundId());
            var youthInvoice = views.stream()
                    .filter(view -> view.invoice().direction() == InvoiceDirection.OUTGOING
                            && view.invoice().paidCents() > 0
                            && view.invoice().paidCents() < view.invoice().amountCents())
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("the youth warden's invoice is paid in part"));
            assertEquals(11_000, youthInvoice.invoice().amountCents());
            assertEquals(5_500, youthInvoice.invoice().paidCents());
        }
    }

    /**
     * The membership fee is a standing fee with last year's period paid in full and this year's paid in full and in
     * part, one entry waived and one billed; the association issued a receipt stating its exemption,
     * a collective receipt and the dues invoice; and the statement waits for review with its fee matched.
     */
    @Test
    void duesDocumentsAndTheStatement() {
        for (var station : run.stations()) {
            var stationAccounts = accounts.findByStation(station.stationId());
            var duesRepo = new FinanceDuesRepository();
            var fee =
                    new FinanceDuesFeeRepository().findFees(station.stationId()).getFirst();
            var periods = duesRepo.findPeriods(station.stationId(), List.of(fee.id()));
            assertEquals(
                    List.of(lastYear() + 1, lastYear()),
                    periods.stream().map(FinanceDuesPlan::year).toList());
            assertTrue(duesRepo.findEntries(periods.getLast().id()).stream()
                    .allMatch(entry -> entry.status() == DuesStatus.PAID));
            assertTrue(
                    duesRepo
                            .findPlans(
                                    station.stationId(),
                                    stationAccounts.stream()
                                            .map(FinanceAccount::id)
                                            .toList())
                            .stream()
                            .noneMatch(
                                    plan -> plan.feeId() == null && plan.name().startsWith("Jahresbeitrag")),
                    "membership dues come from the standing fee, not from yearly plans");
            var plan = periods.getFirst();
            var entries = duesRepo.findEntries(plan.id());
            assertTrue(entries.stream().anyMatch(entry -> entry.status() == DuesStatus.PAID));
            assertTrue(entries.stream().anyMatch(entry -> entry.status() == DuesStatus.OPEN && entry.paidCents() > 0));
            assertTrue(entries.stream().anyMatch(entry -> entry.status() == DuesStatus.WAIVED));
            assertTrue(entries.stream().anyMatch(entry -> entry.documentId() != null));

            var issued = new FinanceDocumentRepository().findByStation(station.stationId());
            var kinds = issued.stream().map(document -> document.kind()).toList();
            assertTrue(kinds.containsAll(List.of(
                    FinanceDocumentKind.INVOICE,
                    FinanceDocumentKind.DONATION_RECEIPT,
                    FinanceDocumentKind.COLLECTIVE_RECEIPT)));
            var receipt = issued.stream()
                    .filter(document -> document.kind() == FinanceDocumentKind.DONATION_RECEIPT)
                    .findFirst()
                    .orElseThrow();
            String printed = wiring.textOf(receipt.documentId()).replaceAll("\\s+", " ");
            assertTrue(printed.contains("von der Körperschaftsteuer"), printed);
            assertTrue(printed.contains("des Finanzamtes Musterstadt,"), printed);

            var giro = stationAccounts.stream()
                    .filter(account -> account.iban() != null)
                    .findFirst()
                    .orElseThrow();
            var statements = new FinanceStatementRepository();
            var statement = statements.findOpen(giro.id()).getFirst();
            var lines = statements.lines(statement.id());
            assertEquals(
                    2, lines.stream().filter(line -> line.outcome() == null).count());
            assertEquals(
                    2, lines.stream().filter(line -> line.outcome() != null).count());
            assertTrue(
                    lines.stream().anyMatch(FinanceStatementLine::byReference), "the dues line is booked by reference");
            var treasurer = new DemoSessions(accountRepo, stationMemberRepo, memberPermissionResolver)
                    .of(
                            station.station(),
                            station.members()
                                    .betreuer()
                                    .get(DemoFinanceSeeder.TREASURER_PLACE)
                                    .id());
            assertTrue(
                    statementService.view(financeActor(treasurer), statement).lines().stream()
                            .anyMatch(line -> line.suggestion() != null
                                    && line.suggestion().action() == StatementAction.SETTLE),
                    "a line of the statement pays the open invoice");
            assertTrue(
                    statementService.view(financeActor(treasurer), statement).lines().stream()
                            .anyMatch(line -> line.line().outcome() == StatementOutcome.SETTLED
                                    && line.line().byReference()
                                    && line.duesEntryId() != null),
                    "the line of the dues still owed was booked on import by its reference");
        }
        verify(mail, never()).sendFinanceDocument(anyInt(), anyString(), any(), any(), any(), any(), any(), any());
    }

    /**
     * The change log of the giro account holds what the treasurer did, under her name: bookings made, one booking's
     * purpose made clearer and a booking made twice removed again, which leaves a gap in the numbering.
     */
    @Test
    void theChangeLogKeepsTheTreasurersCorrections() {
        var changes = new FinanceChangeRepository();
        for (var station : run.stations()) {
            var giro = accounts.findByStation(station.stationId()).stream()
                    .filter(account -> account.iban() != null)
                    .findFirst()
                    .orElseThrow();
            var bookings = changes.ofAccount(giro.id(), List.of(), 1_000).stream()
                    .filter(change -> change.subject() == ChangeSubject.BOOKING)
                    .toList();
            for (var action : List.of(ChangeAction.CREATED, ChangeAction.CHANGED, ChangeAction.DELETED)) {
                assertTrue(
                        bookings.stream()
                                .anyMatch(change ->
                                        change.action() == action && change.actorKind() == ChangeActorKind.MEMBER),
                        action.name());
            }
            assertTrue(
                    List.of(lastYear(), lastYear() + 1).stream()
                            .anyMatch(year -> !changes.deletedBookings(giro.id(), null, year)
                                    .isEmpty()),
                    "the booking made twice leaves a gap");
        }
    }

    /** A station whose association is there keeps its treasury as it is. */
    @Test
    void seedingTwiceLeavesOneTreasury() {
        seeder.seed(run);

        for (var station : run.stations()) {
            assertEquals(
                    1,
                    new FinanceHolderRepository()
                            .findByStation(station.stationId())
                            .size());
            assertEquals(2, accounts.findByStation(station.stationId()).size());
        }
    }

    private static LocalDate today() {
        return new DemoClock(Clock.systemUTC())
                .of(run.primaryStation().station())
                .today();
    }

    private static int lastYear() {
        return today().getYear() - 1;
    }
}

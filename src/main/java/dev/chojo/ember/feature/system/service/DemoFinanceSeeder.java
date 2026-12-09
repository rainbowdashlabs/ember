/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.content.route.BlockRowRequest;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.DuesFeeDraft;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentRecipient;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.ReceiptKind;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceAddressBookService;
import dev.chojo.ember.feature.finance.service.FinanceBookingService;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceCategoryService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceCollectiveReceiptIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceDuesInvoiceIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceInvoiceIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceReceiptIssue;
import dev.chojo.ember.feature.finance.service.FinanceDuesFeeService;
import dev.chojo.ember.feature.finance.service.FinanceDuesPeriodService;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.finance.service.FinanceFundService;
import dev.chojo.ember.feature.finance.service.FinanceInvoicePaymentService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementService;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.finance.service.FinanceYearService;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateKind;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentTemplateRequest;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.TypstCompiler;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.PAGE;
import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.cell;
import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.letterhead;
import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.positions;
import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.rows;
import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.text;

/**
 * The treasury of the youth fire brigade's support association at each demo station, kept for a year and a
 * half: from the opening balances on the first day of last year to today.
 *
 * <p>The association holds a giro account and a cash box. Lisa Weber keeps the books of both and Thomas Müller reads
 * both as cash auditor. The station's administrator sets up the finances but holds no role on an account, so the setup
 * shows them the accounts without their money. The association has its exemption notice on record, so it issues
 * donation receipts, which confirm its dues as membership fees. The finance settings read a member's address from the
 * profile fields street and place, and Hans Berger, a guardian, gave a donation this year that no receipt confirms yet,
 * so he draws his own receipt. The budget plan is open to the members who may read it. Last year is closed on both
 * accounts with the balance the bookings show. The current year holds what a treasurer has on the desk: an invoice
 * waiting in the inbox and one read from an e-invoice, an approved one not yet paid and a paid one with its stamped
 * copy, four reimbursements of Michael Wagner at each step, one paid by the youth warden from the youth fund, the
 * year's dues of the young members at their groups' rates with a part payment, a waived entry and an invoice, a
 * donation receipt and a collective receipt, a budget frame with its parts, and a bank statement whose lines still wait
 * for review.
 *
 * <p>Everything goes through the services a person's request reaches, in the session of whoever would do it
 * ({@link DemoSessions}), so numbering, locks and the second person on a reimbursement hold as they do for
 * anybody. No finance document is mailed and nothing outside the instance is asked. The IBANs are the published example
 * IBANs banks use in their documentation, none of them a real account. A station whose association is there
 * already keeps it as it is, so seeding twice leaves one.
 */
@Singleton
public class DemoFinanceSeeder implements DemoPerStationSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoFinanceSeeder.class);

    /** What the association is called, by which a second run recognises a station already seeded. */
    static final String HOLDER = "Förderverein der Jugendfeuerwehr";

    private static final String ADDRESS = "Musterstraße 1\n12345 Musterstadt";
    private static final List<String> STATION_IBANS = List.of("DE89370400440532013000", "DE02500105170137075030");
    private static final String SUPPLIER_IBAN = "DE88100900001234567892";
    private static final String DONOR_IBAN = "DE12500105170648489890";
    private static final String SCHLAUCHWERK_IBAN = "DE02100500000054540402";
    private static final String WAGNER_IBAN = "DE02300209000106531065";
    private static final String BERGER_IBAN = "DE75512108001245126199";
    private static final DateTimeFormatter GERMAN_DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    /** The heading line of the bank files the demo reads, matching {@link #STATEMENT_COLUMNS}. */
    static final String STATEMENT_HEADER = "Buchungstag;Betrag;Verwendungszweck;Name;IBAN\n";

    static final String STATEMENT_COLUMNS =
            "{\"dateColumn\":\"Buchungstag\",\"amountColumn\":\"Betrag\",\"purposeColumn\":\"Verwendungszweck\","
                    + "\"nameColumn\":\"Name\",\"ibanColumn\":\"IBAN\"}";

    /** Where the cash auditor stands among the station's team, as the member band seeds it. */
    static final int AUDITOR_PLACE = 2;

    /** The fund of the youth fire brigade on the giro account, which its warden keeps the books of. */
    static final String YOUTH_CASH_FUND = "Jugendkasse";

    /** Where the neighbouring brigade the youth fire brigade lends its tents to is billed. */
    private static final String NEIGHBOUR_ADDRESS = "Wehrstraße 3\n12346 Nachbarort";

    /** The neighbouring brigade the youth fire brigade lends its tents to. */
    private static final String NEIGHBOUR = "Freiwillige Feuerwehr Nachbarort";

    /** Where the treasurer stands among the station's team. */
    static final int TREASURER_PLACE = 3;

    /** Where the member who files reimbursements stands among the station's team. */
    static final int FILER_PLACE = 4;

    /** How many of the young members paid their dues in full; they are the first entries of the plan. */
    static final int PAID_IN_FULL_COUNT = 3;

    /** The entry paid in part, the one after those paid in full. */
    static final int PAID_IN_PART_PLACE = PAID_IN_FULL_COUNT;

    /** The entry whose dues were let go. */
    static final int WAIVED_PLACE = PAID_IN_PART_PLACE + 1;

    /** The entry billed with an invoice. */
    static final int BILLED_PLACE = WAIVED_PLACE + 1;

    /** The entry still owed in full, whose payment the bank statement carries. */
    static final int OWING_PLACE = BILLED_PLACE + 1;

    /** What every child pays a year, in cents. */
    private static final long DUES_PER_CHILD_CENTS = 3000;

    private static final String BERGER_ADDRESS = "Lindenweg 4\n12345 Musterstadt";
    private static final String PARENT_ADDRESS = "Gartenstraße 9\n12345 Musterstadt";

    private static final String INVOICE_TEXT = """
            {{finance.recipientName}}\\
            {{finance.recipientAddress}}

            **Rechnung {{finance.number}}** vom {{finance.date}}

            {{finance.purpose}}""";

    private static final String INVOICE_CLOSING = """
            Zahlbar bis zum {{finance.dueDate}} auf das Konto {{finance.iban}} bei der {{finance.bankName}}.

            {{finance.vatNote}}

            {{finance.holderName}}""";

    private static final String RECEIPT_TEXT = """
            **Bestätigung über Zuwendungen {{finance.number}}**

            im Sinne des § 10b des Einkommensteuergesetzes an eine der in § 5 Abs. 1 Nr. 9 des \
            Körperschaftsteuergesetzes bezeichneten Körperschaften

            Name und Anschrift des Zuwendenden: {{finance.recipientName}}, {{finance.recipientAddress}}

            Art der Zuwendung: {{finance.receiptKind}}

            Betrag der Zuwendung: {{finance.amount}} ({{finance.amountInWords}}), Tag der Zuwendung: \
            {{finance.donationDate}}

            Wir sind wegen {{finance.exemptPurposes}} nach dem Freistellungsbescheid des {{finance.taxOffice}}, \
            Steuernummer {{finance.taxNumber}}, vom {{finance.exemptionNoticeDate}} von der Körperschaftsteuer befreit.

            Musterstadt, {{finance.date}}\\
            {{finance.signatory}}""";

    private final FinanceSetupService setup;
    private final FinanceCategoryService categories;
    private final FinanceBudgetService budgets;
    private final FinanceAddressBookService addressBook;
    private final FinanceAccessService access;
    private final FinanceBookingService bookings;
    private final FinanceYearService years;
    private final FinanceInvoiceService invoices;
    private final FinanceInvoicePaymentService payments;
    private final FinanceReimbursementService reimbursements;
    private final FinanceDuesService dues;
    private final FinanceDuesFeeService standingFees;
    private final FinanceDuesPeriodService periods;
    private final FinanceDocumentService documents;
    private final FinanceStatementService statements;
    private final DocumentTemplateService templates;
    private final FinanceFundService funds;
    private final DemoSessions sessions;
    private final DemoClock clock;

    @Inject
    public DemoFinanceSeeder(
            FinanceSetupService setup,
            FinanceCategoryService categories,
            FinanceBudgetService budgets,
            FinanceAddressBookService addressBook,
            FinanceAccessService access,
            FinanceBookingService bookings,
            FinanceYearService years,
            FinanceInvoiceService invoices,
            FinanceInvoicePaymentService payments,
            FinanceReimbursementService reimbursements,
            FinanceDuesService dues,
            FinanceDuesFeeService standingFees,
            FinanceDuesPeriodService periods,
            FinanceDocumentService documents,
            FinanceStatementService statements,
            DocumentTemplateService templates,
            FinanceFundService funds,
            DemoSessions sessions,
            DemoClock clock) {
        this.setup = setup;
        this.categories = categories;
        this.budgets = budgets;
        this.addressBook = addressBook;
        this.access = access;
        this.bookings = bookings;
        this.years = years;
        this.invoices = invoices;
        this.payments = payments;
        this.reimbursements = reimbursements;
        this.dues = dues;
        this.standingFees = standingFees;
        this.periods = periods;
        this.documents = documents;
        this.statements = statements;
        this.templates = templates;
        this.funds = funds;
        this.sessions = sessions;
        this.clock = clock;
    }

    @Override
    public int order() {
        return MODULES;
    }

    @Override
    public void seedStation(DemoRunContext run, DemoStationContext station) {
        int stationId = station.stationId();
        boolean present = setup.holders(stationId).stream().anyMatch(holder -> HOLDER.equals(holder.name()));
        if (present) return;
        int place = Math.max(0, run.stations().indexOf(station));
        new Treasury(station, STATION_IBANS.get(place % STATION_IBANS.size())).seed();
        log.info("Demo: Created the finances of station {}", stationId);
    }

    /** The seeding of one station's treasury, holding what one step hands the next. */
    private final class Treasury {
        private final DemoStationContext station;
        private final String iban;
        private final LocalDate today;
        private final int year;
        private final int lastYear;
        private final StationMember admin;
        private final StationMember treasurer;
        private final StationMember auditor;
        private final StationMember filer;
        private final StationMember warden;
        private final StationMember donor;
        private final StationSession manager;
        private final StationSession keeper;

        private FinanceHolder holder;
        private FinanceAccount giro;
        private FinanceAccount cash;
        private FinanceCategory fees;
        private FinanceCategory donations;
        private FinanceCategory events;
        private FinanceCategory youthWork;
        private FinanceCategory camp;
        private FinanceCategory training;
        private FinanceCategory gear;
        private FinanceCategory bankFees;
        private Counterparty outfitter;
        private Counterparty carDealer;
        private Counterparty bank;
        private FinanceDuesEntry billed;
        private FinanceDuesEntry owing;
        private FinanceDuesFee membershipFee;

        Treasury(DemoStationContext station, String iban) {
            this.station = station;
            this.iban = iban;
            this.today = clock.of(station.station()).today();
            this.year = today.getYear();
            this.lastYear = year - 1;
            var team = station.members().betreuer();
            this.admin = station.adminMember();
            this.warden = team.get(DemoDocumentTemplateSeeder.WARDEN_PLACE);
            this.auditor = team.get(AUDITOR_PLACE);
            this.treasurer = team.get(TREASURER_PLACE);
            this.filer = team.get(FILER_PLACE);
            this.donor = station.members().eltern().getFirst();
            this.manager = sessions.of(station.station(), admin.id());
            this.keeper = sessions.of(station.station(), treasurer.id());
        }

        void seed() {
            setUp();
            addressBook();
            budgets();
            lastYear();
            currentYear();
            invoices();
            dues();
            documents();
            var youth = youthInvoice();
            reimbursements(youth);
            statement();
        }

        /**
         * The association, its two accounts with their keepers and readers, the categories it books on, and the
         * profile fields the address on receipts members draw themselves is read from.
         */
        private void setUp() {
            int stationId = station.stationId();
            holder = setup.createHolder(
                    stationId,
                    new HolderDraft(
                            HOLDER,
                            ADDRESS,
                            "12/345/67890",
                            "Finanzamt Musterstadt",
                            ExemptionKind.EXEMPTION_NOTICE,
                            today.minusYears(1).withDayOfMonth(1),
                            year - 4,
                            year - 2,
                            "Förderung der Jugendhilfe und des Feuerschutzes",
                            "Lisa Weber, Kassenwartin",
                            "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet."),
                    ChangeActor.of(keeper));
            var readers = members(auditor);
            giro = setup.createAccount(
                            stationId,
                            new AccountDraft(
                                    holder.id(),
                                    "Girokonto",
                                    AccountKind.BANK,
                                    iban,
                                    null,
                                    "Sparkasse Musterstadt",
                                    false),
                            members(treasurer),
                            readers,
                            ChangeActor.of(keeper))
                    .account();
            cash = setup.createAccount(
                            stationId,
                            new AccountDraft(holder.id(), "Barkasse", AccountKind.CASH, null, null, null, false),
                            members(treasurer),
                            readers,
                            ChangeActor.of(keeper))
                    .account();
            categories.saveSettings(
                    stationId,
                    1,
                    BudgetVisibility.MEMBERS,
                    station.members().addressFields().stream()
                            .map(ProfileField::id)
                            .toList());
            fees = categories.create(
                    station.stationId(),
                    new CategoryDraft(
                            null, "Mitgliedsbeiträge", CategoryDirection.INCOME, true, ReceiptKind.MEMBERSHIP_FEE));
            donations = category("Spenden", CategoryDirection.INCOME, null, true);
            events = category("Veranstaltungen", CategoryDirection.BOTH, null, false);
            youthWork = category("Jugendarbeit", CategoryDirection.BOTH, null, false);
            camp = category("Zeltlager", CategoryDirection.BOTH, youthWork.id(), false);
            training = category("Ausbildung", CategoryDirection.EXPENSE, youthWork.id(), false);
            gear = category("Ausrüstung", CategoryDirection.EXPENSE, null, false);
            bankFees = category("Kontoführung", CategoryDirection.EXPENSE, null, false);
        }

        /** The suppliers and donors the treasurer pays and thanks, and the bank details of two members. */
        private void addressBook() {
            outfitter = addressBook.create(
                    keeper,
                    new CounterpartyDraft(
                            "Feuerwehrbedarf Müller GmbH",
                            SUPPLIER_IBAN,
                            null,
                            "Industriestraße 7\n12345 Musterstadt",
                            "rechnung@feuerwehrbedarf-mueller.example",
                            "Kundennummer 40817"));
            carDealer = addressBook.create(
                    keeper,
                    new CounterpartyDraft(
                            "Autohaus Lange",
                            DONOR_IBAN,
                            null,
                            "Am Ring 3\n12345 Musterstadt",
                            null,
                            "Spendet jedes Jahr"));
            bank = addressBook.create(keeper, new CounterpartyDraft("Sparkasse Musterstadt", null, null, "", null, ""));
            addressBook.create(
                    keeper,
                    new CounterpartyDraft(
                            "Schlauchwerk Nord GmbH",
                            SCHLAUCHWERK_IBAN,
                            null,
                            "Hafenweg 12\n20457 Hamburg",
                            "buchhaltung@schlauchwerk.example",
                            "Schickt E-Rechnungen"));
            addressBook.saveMemberBank(keeper, filer.id(), "Michael Wagner", WAGNER_IBAN, null);
            addressBook.saveMemberBank(keeper, donor.id(), "Hans Berger", BERGER_IBAN, null);
        }

        /**
         * Last year's plan, copied into this year: a frame for the youth work on the giro account, split into the
         * summer camp, which the youth warden owns and whose participants pay part of it back, and a first aid
         * course; and the income expected from dues and donations. This year's dues follow what every child pays.
         */
        private void budgets() {
            var frame = budgets.create(
                    access.actorOf(manager),
                    new BudgetDraft(youthWork.id(), giro.id(), null, null, lastYear, 240000, 80000, null));
            budgets.create(
                    access.actorOf(manager),
                    new BudgetDraft(camp.id(), giro.id(), frame.id(), null, lastYear, 120000, 80000, members(warden)));
            budgets.create(
                    access.actorOf(manager),
                    new BudgetDraft(
                            training.id(), giro.id(), frame.id(), "Erste-Hilfe-Kurs", lastYear, 30000, 0, null));
            budgets.create(
                    access.actorOf(manager),
                    new BudgetDraft(fees.id(), giro.id(), null, "Jahresbeiträge", lastYear, 0, 148000, null));
            budgets.create(
                    access.actorOf(manager),
                    new BudgetDraft(donations.id(), null, null, null, lastYear, 0, 50000, null));
            var copied = budgets.copyPreviousYear(manager, year);
            var children = station.members().anfaenger().size()
                    + station.members().fortgeschritten().size();
            copied.stream()
                    .filter(budget -> budget.categoryId() == fees.id())
                    .forEach(budget -> budgets.update(
                            access.actorOf(manager),
                            budget,
                            new BudgetDraft(
                                    fees.id(),
                                    giro.id(),
                                    null,
                                    budget.name(),
                                    year,
                                    0,
                                    DUES_PER_CHILD_CENTS * children,
                                    null)));
        }

        /**
         * Last year from its opening balances to its close: the membership fee's period paid in full, a summer
         * festival, the camp, gear, donations, cash taken to the cash box and the bank's fees every month.
         */
        private void lastYear() {
            var first = LocalDate.of(lastYear, 1, 1);
            bookings.setOpening(readable(giro), first, 325000L, ChangeActor.of(keeper));
            bookings.setOpening(readable(cash), first, 18000L, ChangeActor.of(keeper));
            for (int month = 1; month <= 12; month++) {
                book(giro, LocalDate.of(lastYear, month, 28), -790, bankFees, bank, null, "Kontoführung");
            }
            membershipFee();
            var lastPeriod = periods.openYear(membershipFee, lastYear, false).orElseThrow();
            for (var entry : dues.entries(keeper, lastPeriod)) {
                dues.pay(keeper, entry, LocalDate.of(lastYear, 3, 15), null, null);
            }
            book(giro, LocalDate.of(lastYear, 4, 9), -59990, gear, outfitter, null, "Rechnung " + lastYear + "-031");
            book(giro, LocalDate.of(lastYear, 5, 12), 5000, donations, null, donor, "Spende Zeltlager");
            book(giro, LocalDate.of(lastYear, 6, 3), -24000, training, null, null, "Erste-Hilfe-Kurs DRK");
            bookings.transfer(
                    keeper,
                    new TransferDraft(giro.id(), cash.id(), LocalDate.of(lastYear, 6, 20), 20000, "Wechselgeld"));
            book(cash, LocalDate.of(lastYear, 6, 29), 62000, events, null, null, "Einnahmen Sommerfest");
            book(cash, LocalDate.of(lastYear, 6, 29), -31000, events, null, null, "Getränke Sommerfest");
            book(giro, LocalDate.of(lastYear, 7, 21), -115000, camp, null, null, "Zeltplatz Waldsee");
            book(giro, LocalDate.of(lastYear, 10, 2), 50000, donations, carDealer, null, "Spende Jugendarbeit");
            book(giro, LocalDate.of(lastYear, 11, 18), 7500, donations, null, donor, "Spende Weihnachtsfeier");
            close(giro);
            close(cash);
        }

        /**
         * The current year so far: the bank's fee of every month, the running month's on today at the latest, so
         * there is always one to match a statement line to; the car dealer's donation, one of Hans Berger's that no
         * receipt confirms yet, so he draws one himself, new gear and change for the cash box.
         */
        private void currentYear() {
            for (int month = 1; month <= today.getMonthValue(); month++) {
                var day = LocalDate.of(year, month, 28);
                book(giro, day.isAfter(today) ? today : day, -790, bankFees, bank, null, "Kontoführung");
            }
            book(giro, on(1, 6), 25000, donations, carDealer, null, "Spende Ausbildung");
            book(giro, on(1, 3), 3000, donations, null, donor, "Spende Jugendfeuerwehr");
            var gloves = book(giro, on(1, 4), -18990, gear, outfitter, null, "Handschuhe und Helmlampen");
            bookings.transfer(keeper, new TransferDraft(giro.id(), cash.id(), on(1, 3), 15000, "Wechselgeld"));
            corrections(gloves);
        }

        /**
         * Corrections the change log keeps: the purpose of a booking made clearer after its day, and a booking made
         * twice by mistake and removed again, which leaves a gap in the numbering.
         */
        private void corrections(FinanceBooking gloves) {
            bookings.update(
                    keeper,
                    gloves,
                    new BookingDraft(
                            gloves.bookedOn(),
                            gloves.amountCents(),
                            gloves.categoryId(),
                            gloves.counterpartyId(),
                            gloves.memberId(),
                            null,
                            "Handschuhe und Helmlampen für die Atemschutzgeräteträger",
                            gloves.fundId()));
            var twice = book(giro, on(1, 4), -18990, gear, outfitter, null, "Handschuhe und Helmlampen");
            bookings.delete(keeper, twice);
        }

        /**
         * One invoice in each state: in the inbox as it arrived, one read from an e-invoice, one approved and
         * waiting to be paid, and one paid, which keeps a stamped copy.
         */
        private void invoices() {
            inbox(pdf("getraenke.pdf", "Rechnung Getränkehandel"), null);
            inbox(DemoUpload.of("xrechnung-4711.xml", "application/xml", eInvoice()), "Schläuche Schlauchwerk");
            var open = inbox(pdf("rechnung-117.pdf", "Rechnung 117 Feuerwehrbedarf"), null);
            approve(open, outfitter, year + "-117", on(1, 2), 34900, "Ersatz-Strahlrohre");
            var paid = inbox(pdf("rechnung-089.pdf", "Rechnung 089 Feuerwehrbedarf"), null);
            var approved = approve(paid, outfitter, year + "-089", on(1, 5), 12450, "Warnwesten");
            payments.pay(keeper, approved, on(1, 3), null, null);
        }

        /**
         * Michael Wagner's reimbursements, one at each step. He files them with the station; the treasurer, who
         * keeps the books of whole accounts, sorts them. One still waits to be sorted, one waits on the cash box for
         * her approval, one she approved there, and one she assigned to the youth fund, whose warden approved and
         * paid it. Nobody acts on their own reimbursement.
         *
         * @param youth the youth fire brigade's fund on the giro account
         */
        private void reimbursements(FinanceFund youth) {
            var filing = sessions.of(station.station(), filer.id());
            reimbursements.submit(filing, pdf("beleg-baumarkt.pdf", "Beleg Baumarkt"), "Material Zeltbau", 2390);
            var waiting = reimbursements.submit(
                    filing, pdf("beleg-elektro.pdf", "Beleg Elektromarkt"), "Batterien Funkgeräte", 1290);
            reimbursements.assign(keeper, waiting, cash.id(), null, null);
            var approved = reimbursements.submit(
                    filing, pdf("beleg-druckerei.pdf", "Beleg Druckerei"), "Flyer Tag der offenen Tür", 4800);
            var onCash = reimbursements.assign(keeper, approved, cash.id(), null, null);
            reimbursements.approve(keeper, onCash, null, youthWork.id(), 4800);
            var paid = reimbursements.submit(
                    filing, pdf("beleg-apotheke.pdf", "Beleg Apotheke"), "Verbandsmaterial", 1675);
            var onYouth = reimbursements.assign(keeper, paid, giro.id(), youth.id(), null);
            var wardenSession = sessions.of(station.station(), warden.id());
            var ready = reimbursements.approve(wardenSession, onYouth, null, training.id(), 1675);
            reimbursements.pay(wardenSession, ready, on(1, 2), null, null);
        }

        /**
         * The standing membership fee of the young members, the same for every child and open to paying more,
         * requested in the middle of January and due at the end of the first quarter. It started last year, whose
         * period is opened without telling anybody, a request to pay long answered, and paid with that year's books.
         */
        private void membershipFee() {
            var members = station.members();
            membershipFee = standingFees.create(
                    keeper,
                    FinanceDuesService.DuesTarget.own(giro.id()),
                    null,
                    new DuesFeeDraft(
                            fees.id(),
                            "Mitgliedsbeitrag",
                            DUES_PER_CHILD_CENTS,
                            1,
                            15,
                            3,
                            31,
                            List.of(),
                            new RestrictionAudience(
                                    List.of(),
                                    List.of(
                                            members.groupAnfaenger().id(),
                                            members.groupFortgeschritten().id()),
                                    List.of(),
                                    List.of(),
                                    RestrictionMode.OR),
                            DuesJoinRule.DUE_DATE_CUTS_OFF,
                            true,
                            null));
        }

        /**
         * This year's period of the membership fee, whose payers are told what they owe as the yearly plan's were: most
         * paid in full, one in part, one waived, and one billed with an invoice.
         */
        private void dues() {
            var plan = periods.openYear(membershipFee, year, true).orElseThrow();
            var entries = dues.entries(keeper, plan);
            for (int index = 0; index < PAID_IN_FULL_COUNT; index++) {
                dues.pay(keeper, entries.get(index), on(1, 2), null, null);
            }
            var inPart = entries.get(PAID_IN_PART_PLACE);
            dues.pay(keeper, inPart, on(1, 2), inPart.leftCents() / 2, "Erste Rate");
            dues.waive(keeper, entries.get(WAIVED_PLACE), "Geschwisterkind, Beitrag erlassen");
            billed = entries.get(BILLED_PLACE);
            owing = entries.get(OWING_PLACE);
        }

        /**
         * The templates for invoices and donation receipts, set up by the administrator, who sets up the finances,
         * beside the starter template for collective receipts the station got with the association's notice; then a
         * receipt for this year's donation of the car dealer, a collective receipt for Hans Berger's donations of
         * last year, and the invoice for the billed dues.
         */
        private void documents() {
            var owner = new Owner.Station(station.stationId());
            int author =
                    Objects.requireNonNull(admin.accountId(), "the station administrator is seeded with an account");
            templates.create(owner, invoiceTemplate(), author, true);
            templates.create(
                    owner,
                    template("Zuwendungsbestätigung", TemplateFinanceKind.DONATION_RECEIPT, RECEIPT_TEXT),
                    author,
                    true);
            var gift = bookings.bookings(keeper, readable(giro), year).stream()
                    .map(line -> line.booking())
                    .filter(booking -> Integer.valueOf(carDealer.id()).equals(booking.counterpartyId()))
                    .filter(booking -> booking.amountCents() > 0)
                    .findFirst()
                    .orElseThrow();
            documents.issueDonationReceipt(keeper, gift, new FinanceReceiptIssue(null, null));
            documents.issueCollectiveReceipt(
                    keeper,
                    new FinanceCollectiveReceiptIssue(holder.id(), donor.id(), null, lastYear, BERGER_ADDRESS, null));
            documents.issueDuesInvoice(keeper, billed, new FinanceDuesInvoiceIssue(today, null, PARENT_ADDRESS, null));
        }

        /**
         * The youth fire brigade's fund on the giro account, kept by the youth warden alone, who issues an invoice with
         * positions for lending the tents to a neighbouring brigade; half of it is paid so far.
         *
         * @return the fund
         */
        private FinanceFund youthInvoice() {
            var youth = funds.create(
                            giro,
                            new FundDraft(YOUTH_CASH_FUND, holder.id(), 0L),
                            members(warden),
                            RestrictionAudience.empty(),
                            ChangeActor.of(keeper))
                    .fund();
            var wardenSession = sessions.of(station.station(), warden.id());
            var issued = documents.issueInvoice(
                    wardenSession,
                    new FinanceInvoiceIssue(
                            giro.id(),
                            events.id(),
                            new FinanceDocumentRecipient(null, null, NEIGHBOUR, NEIGHBOUR_ADDRESS, null),
                            List.of(
                                    new InvoicePositionDraft(
                                            "Zeltverleih Wochenende", BigDecimal.valueOf(2), "Zelt", 4500, 0),
                                    new InvoicePositionDraft("Reinigung", BigDecimal.ONE, null, 2000, 0)),
                            "Zeltverleih an die Nachbarwehr",
                            today,
                            today.plusWeeks(2),
                            youth.id()));
            var view = invoices.findReadable(access.actorOf(wardenSession), Objects.requireNonNull(issued.invoiceId()))
                    .orElseThrow();
            payments.pay(wardenSession, view, today, 5500L, "Anzahlung Zeltverleih");
            return youth;
        }

        /**
         * A bank statement read for the giro account: the dues of the member still owing them in full, booked on
         * import by the reference in their purpose, the bank's fee of the latest month matched to its booking, and
         * two lines still waiting for review: the outfitter's open invoice and a donation.
         */
        private void statement() {
            var csv = new StringBuilder(STATEMENT_HEADER);
            csv.append(row(
                    on(1, 1), "-349,00", "Rechnung " + year + "-117", "Feuerwehrbedarf Müller GmbH", SUPPLIER_IBAN));
            csv.append(row(
                    on(1, 1), euros(owing.leftCents()), FinanceDuesService.purposeOf(owing), owing.memberName(), null));
            csv.append(row(on(1, 1), "100,00", "Spende Sommerfest", "Bäckerei Korn", null));
            var fee = bookings.bookings(keeper, readable(giro), year).stream()
                    .map(line -> line.booking())
                    .filter(booking -> Integer.valueOf(bankFees.id()).equals(booking.categoryId()))
                    .reduce((earlier, later) -> later);
            var latestFee = fee.orElseThrow(() -> new IllegalStateException("every month of the year has its fee"));
            csv.append(row(latestFee.bookedOn(), "-7,90", "Kontoführung", "Sparkasse Musterstadt", null));
            var view = statements.upload(
                    access.actorOf(keeper),
                    readable(giro),
                    FinanceStatementService.requestFile(DemoUpload.of(
                            "umsaetze-" + year + ".csv",
                            "text/csv",
                            csv.toString().getBytes(StandardCharsets.UTF_8))),
                    null,
                    STATEMENT_COLUMNS,
                    false);
            var feeLine = view.lines().getLast().line();
            statements.confirm(
                    access.actorOf(keeper),
                    view.statement(),
                    List.of(new FinanceStatementDecision(
                            feeLine.id(), StatementAction.LINK, null, null, null, null, null, latestFee.id(), null)));
        }

        private InvoiceView inbox(UploadedFile file, @Nullable String title) {
            return invoices.upload(
                    access.actorOf(keeper),
                    null,
                    null,
                    invoices.requestFile(station.stationId(), file),
                    title,
                    InvoiceDirection.INCOMING);
        }

        private InvoiceView approve(
                InvoiceView view, Counterparty from, String number, LocalDate invoiceDate, long cents, String note) {
            var filled = invoices.update(
                    access.actorOf(keeper),
                    view,
                    new InvoiceDraft(
                            InvoiceDirection.INCOMING,
                            giro.id(),
                            gear.id(),
                            from.id(),
                            null,
                            from.name(),
                            number,
                            invoiceDate,
                            invoiceDate.plusDays(14),
                            cents,
                            null,
                            null,
                            note));
            return invoices.approve(access.actorOf(keeper), filled);
        }

        private FinanceCategory category(
                String name, CategoryDirection direction, @Nullable Integer parentId, boolean donation) {
            return categories.create(station.stationId(), new CategoryDraft(parentId, name, direction, donation));
        }

        private FinanceBooking book(
                FinanceAccount account,
                LocalDate day,
                long cents,
                FinanceCategory category,
                @Nullable Counterparty party,
                @Nullable StationMember member,
                String purpose) {
            return bookings.create(
                    keeper,
                    readable(account),
                    new BookingDraft(
                            day,
                            cents,
                            category.id(),
                            party == null ? null : party.id(),
                            member == null ? null : member.id(),
                            party == null && member == null ? purpose : null,
                            purpose));
        }

        /** Closes last year on an account with the balance its bookings show, as the auditors counted it. */
        private void close(FinanceAccount account) {
            var readable = readable(account);
            long counted = bookings.summary(readable, lastYear).closingCents();
            years.close(keeper, readable, lastYear, counted);
        }

        private ReadableAccount readable(FinanceAccount account) {
            return access.requireReadable(keeper, account.id());
        }

        /**
         * A day of the current year between its first day and today, the given share of the way through.
         *
         * @param share  the numerator of the share
         * @param parts  its denominator
         * @return the day
         */
        private LocalDate on(int share, int parts) {
            var first = LocalDate.of(year, 1, 1);
            long elapsed = ChronoUnit.DAYS.between(first, today);
            return first.plusDays(elapsed * share / parts);
        }

        private RestrictionAudience members(StationMember... people) {
            return new RestrictionAudience(
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(people).stream().map(StationMember::id).toList(),
                    RestrictionMode.OR);
        }

        private String row(LocalDate day, String amount, String purpose, String name, @Nullable String partyIban) {
            return statementRow(day, amount, purpose, name, partyIban);
        }

        /** An XRechnung of the hose maker in the UBL syntax, as it arrives by mail. */
        private byte[] eInvoice() {
            var issued = on(2, 3);
            return """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
                        xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
                        xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
                      <cbc:CustomizationID>urn:cen.eu:en16931:2017#compliant#urn:xeinkauf.de:kosit:xrechnung_3.0</cbc:CustomizationID>
                      <cbc:ID>4711</cbc:ID>
                      <cbc:IssueDate>%s</cbc:IssueDate>
                      <cbc:DueDate>%s</cbc:DueDate>
                      <cbc:DocumentCurrencyCode>EUR</cbc:DocumentCurrencyCode>
                      <cac:AccountingSupplierParty><cac:Party>
                        <cac:PartyName><cbc:Name>Schlauchwerk Nord</cbc:Name></cac:PartyName>
                        <cac:PartyLegalEntity><cbc:RegistrationName>Schlauchwerk Nord GmbH</cbc:RegistrationName></cac:PartyLegalEntity>
                      </cac:Party></cac:AccountingSupplierParty>
                      <cac:AccountingCustomerParty><cac:Party>
                        <cac:PartyLegalEntity><cbc:RegistrationName>%s</cbc:RegistrationName></cac:PartyLegalEntity>
                      </cac:Party></cac:AccountingCustomerParty>
                      <cac:PaymentMeans>
                        <cbc:PaymentMeansCode>58</cbc:PaymentMeansCode>
                        <cac:PayeeFinancialAccount><cbc:ID>%s</cbc:ID></cac:PayeeFinancialAccount>
                      </cac:PaymentMeans>
                      <cac:TaxTotal>
                        <cbc:TaxAmount currencyID="EUR">47.88</cbc:TaxAmount>
                        <cac:TaxSubtotal>
                          <cbc:TaxableAmount currencyID="EUR">252.00</cbc:TaxableAmount>
                          <cbc:TaxAmount currencyID="EUR">47.88</cbc:TaxAmount>
                          <cac:TaxCategory><cbc:ID>S</cbc:ID><cbc:Percent>19</cbc:Percent></cac:TaxCategory>
                        </cac:TaxSubtotal>
                      </cac:TaxTotal>
                      <cac:LegalMonetaryTotal>
                        <cbc:TaxExclusiveAmount currencyID="EUR">252.00</cbc:TaxExclusiveAmount>
                        <cbc:TaxInclusiveAmount currencyID="EUR">299.88</cbc:TaxInclusiveAmount>
                        <cbc:PayableAmount currencyID="EUR">299.88</cbc:PayableAmount>
                      </cac:LegalMonetaryTotal>
                    </Invoice>
                    """.formatted(issued, issued.plusDays(14), HOLDER, SCHLAUCHWERK_IBAN)
                    .getBytes(StandardCharsets.UTF_8);
        }

        /** A one page receipt or invoice as a shop hands it out, drawn on the spot. */
        private static UploadedFile pdf(String fileName, String title) {
            try {
                byte[] data = TypstCompiler.compile("""
                        #set page(paper: "a5")
                        #set text(font: "Liberation Sans", size: 11pt, lang: "de")
                        #text(size: 16pt, weight: "bold")[%s]
                        #v(1em)
                        Vielen Dank für Ihren Einkauf.
                        """.formatted(title));
                return DemoUpload.of(fileName, "application/pdf", data);
            } catch (IOException e) {
                throw new UncheckedIOException("The demo could not draw " + fileName, e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("The demo was stopped while drawing " + fileName, e);
            }
        }
    }

    /** A letter template drawing a kind of finance document, as the editor of the finance manager sends it. */
    /** The demo's invoice: the recipient and the number, the table of positions, and where to pay. */
    private static DocumentTemplateRequest invoiceTemplate() {
        return template(
                "Rechnung",
                TemplateFinanceKind.INVOICE,
                rows(List.of(
                        List.of(cell(100, text(INVOICE_TEXT))),
                        List.of(cell(100, positions())),
                        List.of(cell(100, text(INVOICE_CLOSING))))));
    }

    private static DocumentTemplateRequest template(String name, TemplateFinanceKind kind, String body) {
        return template(name, kind, rows(List.of(List.of(cell(100, text(body))))));
    }

    private static DocumentTemplateRequest template(String name, TemplateFinanceKind kind, List<BlockRowRequest> body) {
        return new DocumentTemplateRequest(
                DocumentTemplateKind.LETTER,
                name,
                null,
                null,
                null,
                false,
                null,
                false,
                false,
                false,
                null,
                null,
                DocumentLanguage.DE,
                null,
                null,
                letterhead(),
                List.of(),
                body,
                PAGE,
                null,
                null,
                null,
                null,
                kind);
    }

    /**
     * An amount as the bank's file writes it, in euros with a decimal comma.
     *
     * @param cents the amount
     * @return the amount as written
     */
    static String euros(long cents) {
        String sign = cents < 0 ? "-" : "";
        return String.format(Locale.GERMANY, "%s%d,%02d", sign, Math.abs(cents) / 100, Math.abs(cents % 100));
    }

    /**
     * One line of a bank file the demo reads.
     *
     * @param day       the day the money moved
     * @param amount    the amount as written
     * @param purpose   the purpose
     * @param name      who paid or was paid
     * @param partyIban their IBAN, or null
     * @return the line with its line break
     */
    static String statementRow(LocalDate day, String amount, String purpose, String name, @Nullable String partyIban) {
        return String.join(";", GERMAN_DAY.format(day), amount, purpose, name, partyIban == null ? "" : partyIban)
                + "\n";
    }
}

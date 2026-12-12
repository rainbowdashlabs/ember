/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.content.entity.CellConfig;
import dev.chojo.ember.feature.content.entity.CellConfig.RentalCatalogDisplay;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.content.service.ContentBlockService;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceInvoicePaymentService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.inventory.entity.Glyph;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LoanInvoice;
import dev.chojo.ember.feature.lending.entity.PendingRental;
import dev.chojo.ember.feature.lending.entity.RentalField;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanInvoiceRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.lending.service.AgreementSignatures;
import dev.chojo.ember.feature.lending.service.AgreementSignatures.Signing;
import dev.chojo.ember.feature.lending.service.AgreementSignatures.Way;
import dev.chojo.ember.feature.lending.service.GuestLoanService;
import dev.chojo.ember.feature.lending.service.GuestLoanService.GuestLine;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LendingCartService.NewCartLine;
import dev.chojo.ember.feature.lending.service.LendingGuestSweeper;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService.InvoicingChange;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import dev.chojo.ember.feature.lending.service.LendingTermsService;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
import dev.chojo.ember.feature.lending.service.LoanChargeService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.lending.service.MemberCartService;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanDraft;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanLine;
import dev.chojo.ember.feature.lending.service.PublicRentalService;
import dev.chojo.ember.feature.lending.service.RentalAgreements;
import dev.chojo.ember.feature.lending.service.RentalAgreements.AgreementSettingsChange;
import dev.chojo.ember.feature.lending.service.RentalSettingsService;
import dev.chojo.ember.feature.lending.service.RentalSettingsService.FieldChange;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.page.entity.PageVisibility;
import dev.chojo.ember.feature.page.service.PageService;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.Sha256;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.cell;
import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.rows;
import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.signature;
import static dev.chojo.ember.feature.system.service.DemoLetterBlocks.text;

/**
 * The station's own beer tables and benches, rented to the public and lent to its members, with everything a lending
 * manager finds on a busy summer: member loans asked for, agreed, out, overdue and back, guests waiting for their
 * confirmation and guests with a billing address at every step, charges taken from the prices, invoices issued, sent,
 * paid and cancelled, and rental agreements signed by link and on site. A public page "Bierbänke mieten" shows the
 * rental catalog.
 *
 * <p>Everything goes through the services a person's request reaches, in the session of whoever would do it, with
 * one exception: demo stations have no mail provider, and the services refuse to open the public rental and to take a
 * guest's request without one. The open rental setting and the guests' requests are therefore written through the
 * lending repositories, the way the services write them, skipping only the mail check and the mails; the requests are
 * then confirmed through the public rental as a guest's link confirms them. The invoice that counts as sent is logged
 * as mailed in the same way, without a mail. A station whose shelf is there already keeps it as it is, so seeding
 * twice leaves one.
 */
@Singleton
public class DemoRentalSeeder implements DemoPerStationSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoRentalSeeder.class);

    /** What the shelf is called, by which a second run recognises a station already seeded. */
    static final String SHELF = "Bierzeltgarnituren";

    /** What a bench costs the public per week, in cents. */
    static final int BENCH_WEEK_CENTS = 500;

    private static final int TABLE_WEEK_CENTS = 800;
    private static final int MEMBER_BENCH_WEEK_CENTS = 200;
    private static final int MEMBER_TABLE_WEEK_CENTS = 300;
    private static final String PRICE_NOTE = "Abholung und Rückgabe am Gerätehaus, bitte sauber zurückgeben";
    private static final String TERMS_TEXT = """
            Die Garnituren werden am Gerätehaus abgeholt und dort sauber und vollständig zurückgegeben. \
            Schäden meldet ihr bitte sofort. Bezahlt wird nach Rechnung innerhalb von zwei Wochen.""";
    private static final String AGREEMENT_TEXT = """
            **Mietvertrag über Bierzeltgarnituren**

            Zwischen {{loan.lender}} und {{loan.borrowerName}}\\
            {{loan.billingAddress}}

            Zeitraum: {{loan.period}}\\
            Anlass: {{loan.occasion}}

            Gemietet wird:

            {{loan.lines}}

            Die Garnituren werden am Gerätehaus abgeholt und sauber und vollständig zurückgegeben. Schäden werden sofort \
            gemeldet und nach Aufwand berechnet.""";
    private static final String PAGE_TEXT = """
            # Bierbänke mieten

            Für euer Sommerfest, die Gartenparty oder das Vereinsjubiläum vermieten wir unsere Bierzeltgarnituren. \
            Eine Bierbank kostet 5 € pro Woche, ein Biertisch 8 € pro Woche. Wählt die Tage im Kalender, legt die \
            Garnituren auf die Liste und schickt uns eure Anfrage.""";

    private final InventoryRepository inventories;
    private final DemoShelves shelves;
    private final PublicRentalService publicRental;
    private final InventoryShareService shares;
    private final LendingTermsService terms;
    private final LendingPeriods periods;
    private final RentalSettingsRepository rentalSettings;
    private final RentalSettingsService rental;
    private final MemberCartService memberCarts;
    private final MemberLoanService memberLoans;
    private final LoanService loans;
    private final LendingRepository loanRepository;
    private final LendingGuestRepository guests;
    private final GuestLoanService guestLoans;
    private final LoanChargeService charges;
    private final LendingInvoicingService invoicing;
    private final LoanInvoiceService loanInvoices;
    private final LoanInvoiceRepository loanInvoiceRecords;
    private final RentalAgreements agreements;
    private final AgreementSignatures signatures;
    private final DocumentTemplateService templates;
    private final FinanceAccountRepository accounts;
    private final FinanceCategoryRepository categories;
    private final FinanceDocumentRepository documents;
    private final FinanceAccessService access;
    private final FinanceInvoiceService financeInvoices;
    private final FinanceInvoicePaymentService payments;
    private final PageService pages;
    private final DemoSessions sessions;
    private final DemoClock clock;

    @Inject
    public DemoRentalSeeder(
            InventoryRepository inventories,
            InventoryArtRepository arts,
            InventoryPictureService pictures,
            InventoryShareService shares,
            LendingTermsService terms,
            LendingPeriods periods,
            RentalSettingsRepository rentalSettings,
            RentalSettingsService rental,
            MemberCartService memberCarts,
            MemberLoanService memberLoans,
            LoanService loans,
            LendingRepository loanRepository,
            LendingGuestRepository guests,
            GuestLoanService guestLoans,
            PublicRentalService publicRental,
            LoanChargeService charges,
            LendingInvoicingService invoicing,
            LoanInvoiceService loanInvoices,
            LoanInvoiceRepository loanInvoiceRecords,
            RentalAgreements agreements,
            AgreementSignatures signatures,
            DocumentTemplateService templates,
            FinanceAccountRepository accounts,
            FinanceCategoryRepository categories,
            FinanceDocumentRepository documents,
            FinanceAccessService access,
            FinanceInvoiceService financeInvoices,
            FinanceInvoicePaymentService payments,
            PageService pages,
            DemoSessions sessions,
            DemoClock clock) {
        this.inventories = inventories;
        this.shelves = new DemoShelves(inventories, arts, pictures);
        this.publicRental = publicRental;
        this.shares = shares;
        this.terms = terms;
        this.periods = periods;
        this.rentalSettings = rentalSettings;
        this.rental = rental;
        this.memberCarts = memberCarts;
        this.memberLoans = memberLoans;
        this.loans = loans;
        this.loanRepository = loanRepository;
        this.guests = guests;
        this.guestLoans = guestLoans;
        this.charges = charges;
        this.invoicing = invoicing;
        this.loanInvoices = loanInvoices;
        this.loanInvoiceRecords = loanInvoiceRecords;
        this.agreements = agreements;
        this.signatures = signatures;
        this.templates = templates;
        this.accounts = accounts;
        this.categories = categories;
        this.documents = documents;
        this.access = access;
        this.financeInvoices = financeInvoices;
        this.payments = payments;
        this.pages = pages;
        this.sessions = sessions;
        this.clock = clock;
    }

    /** Runs after the finance band, since the loans are invoiced on the association's giro account. */
    @Override
    public int order() {
        return FEDERATED_MODULES;
    }

    @Override
    public void seedStation(DemoRunContext run, DemoStationContext station) {
        boolean present = inventories.findByStation(station.stationId()).stream()
                .anyMatch(inventory -> SHELF.equals(inventory.name()));
        if (present) return;
        new Rental(station).seed();
        log.info("Demo: Created the beer bench rental of station {}", station.stationId());
    }

    /** The seeding of one station's rental, holding what one step hands the next. */
    private final class Rental {
        private final DemoStationContext station;
        private final int stationId;
        private final LocalDate today;
        private final StationMember admin;
        private final StationMember treasurer;
        private final StationSession manager;
        private final StationSession keeper;

        private Inventory shelf;
        private InventoryArt bench;
        private InventoryArt table;
        private RentalField guestQuestion;

        Rental(DemoStationContext station) {
            this.station = station;
            this.stationId = station.stationId();
            this.today = clock.of(station.station()).today();
            this.admin = station.adminMember();
            this.treasurer = station.members().betreuer().get(DemoFinanceSeeder.TREASURER_PLACE);
            this.manager = sessions.of(station.station(), admin.id());
            this.keeper = sessions.of(station.station(), treasurer.id());
        }

        void seed() {
            shelf();
            offer();
            openRental();
            paperwork();
            page();
            memberLoans();
            guestRentals();
        }

        /** The shelf of twenty benches and ten tables, each kind with its drawn picture. */
        private void shelf() {
            shelf = shelves.shelf(
                    stationId,
                    SHELF,
                    "Unsere eigenen Garnituren für Feste: Tische und Bänke aus Holz, **wetterfest** und klappbar.",
                    Glyph.of("chair", "#a16207"),
                    List.of(
                            new DemoShelves.Kind(
                                    DemoShelves.BEER_TABLE,
                                    "Klappbar, 220 cm",
                                    "Klapptisch aus Holz, **220 cm** lang, für sechs Personen.",
                                    DemoShelves.ids("BT-%02d", 1, 10)),
                            new DemoShelves.Kind(
                                    DemoShelves.BEER_BENCH,
                                    "Klappbar, 220 cm",
                                    "Klappbank aus Holz, **220 cm** lang, für drei Personen.",
                                    DemoShelves.ids("BB-%02d", 1, 20))),
                    List.of());
            table = shelves.tables(shelf);
            bench = shelves.benches(shelf);
            shelves.beerPictures(stationId, shelf, null);
        }

        /** The shelf offered to the members and the public, each with a price per week. */
        private void offer() {
            for (var audience : List.of(LendingAudience.MEMBERS, LendingAudience.PUBLIC)) {
                shares.setInventoryShare(
                        stationId, audience, shelf.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of(), null);
            }
            price(LendingAudience.PUBLIC, bench, BENCH_WEEK_CENTS);
            price(LendingAudience.PUBLIC, table, TABLE_WEEK_CENTS);
            price(LendingAudience.MEMBERS, bench, MEMBER_BENCH_WEEK_CENTS);
            price(LendingAudience.MEMBERS, table, MEMBER_TABLE_WEEK_CENTS);
        }

        private void price(LendingAudience audience, InventoryArt art, int weekCents) {
            terms.set(
                    stationId,
                    audience,
                    ShareLevel.ART,
                    art.id(),
                    new TermsChange(null, null, weekCents, null, PRICE_NOTE, null, null, null));
        }

        /**
         * The public rental, open with its terms and one question for guests. The setting is written through the
         * repository, since the service refuses to open a rental that cannot mail its guests.
         */
        private void openRental() {
            rentalSettings.save(new RentalSettings(
                    stationId,
                    true,
                    TERMS_TEXT,
                    null,
                    2,
                    periods.stationDays(stationId),
                    12,
                    30,
                    List.of(),
                    List.of(),
                    null));
            guestQuestion = rental.addField(
                    stationId,
                    new FieldChange("Wie viele Gäste erwartet ihr?", FieldType.NUMBER, null, "etwa 80", false));
        }

        /**
         * The invoices of loans go to the association's giro account, booked as income of its events, and guests
         * sign a rental agreement drawn from the station's template with a line for the borrower.
         */
        private void paperwork() {
            FinanceAccount giro = accounts.findByStation(stationId).stream()
                    .filter(account -> DemoFinanceSeeder.GIRO.equals(account.name()))
                    .findFirst()
                    .orElseThrow();
            FinanceCategory events = categories.findByStation(stationId).stream()
                    .filter(category -> "Veranstaltungen".equals(category.name()))
                    .findFirst()
                    .orElseThrow();
            invoicing.set(keeper, new InvoicingChange(giro.id(), null, events.id()));
            int author =
                    Objects.requireNonNull(admin.accountId(), "the station administrator is seeded with an account");
            var template = templates.create(
                    new Owner.Station(stationId),
                    DemoFinanceSeeder.template(
                            "Mietvertrag",
                            TemplateFinanceKind.RENTAL_AGREEMENT,
                            rows(List.of(
                                    List.of(cell(100, text(AGREEMENT_TEXT))),
                                    List.of(cell(
                                            50, signature(SignatureRole.BORROWER, "Mieterin oder Mieter", null)))))),
                    author,
                    true);
            agreements.set(manager, new AgreementSettingsChange(template.id(), false));
        }

        /** A public page with the rental catalog, so the public website shows where to borrow the benches. */
        private void page() {
            var page = pages.create(stationId, "Bierbänke mieten", null, admin.id());
            pages.savePage(
                    page.id(),
                    "Bierbänke mieten",
                    "bierbaenke-mieten",
                    null,
                    "Bierzeltgarnituren der Jugendfeuerwehr mieten",
                    null,
                    List.of(
                            new ContentBlockService.RowData(
                                    0,
                                    List.of(new ContentBlockService.CellData(
                                            0, 100, CellContentType.MARKDOWN, PAGE_TEXT, CellConfig.EMPTY))),
                            new ContentBlockService.RowData(
                                    1,
                                    List.of(new ContentBlockService.CellData(
                                            0,
                                            100,
                                            CellContentType.RENTAL_CATALOG,
                                            "",
                                            new CellConfig.RentalCatalogConfig(
                                                    null, List.of(shelf.id()), RentalCatalogDisplay.CATALOG))))));
            pages.setVisibility(page.id(), PageVisibility.PUBLIC);
        }

        /**
         * Loans to parents of the youth: one a member asked for on their own list and one the station agreed to,
         * one out now, one overdue and one back.
         */
        private void memberLoans() {
            var parents = station.members().eltern();
            var asking = parents.get(0);
            var owner = CartOwner.member(stationId, asking.id());
            memberCarts.setDetails(owner, today.plusDays(10), today.plusDays(12), "Geburtstagsfeier im Garten", "");
            memberCarts.add(owner, cartLine(bench, 4));
            memberCarts.add(owner, cartLine(table, 2));
            memberLoans.checkout(owner, asking.displayName());

            memberLoan(parents.get(1), today.plusDays(3), today.plusDays(5), "Grillabend der Nachbarschaft", 6, 2);
            var out = memberLoan(parents.get(2), today.minusDays(2), today.plusDays(2), "Sommerfest", 4, 2);
            loans.markLent(out.id(), stationId);
            var overdue = memberLoan(parents.get(3), today.minusDays(9), today.minusDays(6), "Hochzeit", 2, 1);
            loans.markLent(overdue.id(), stationId);
            var back = memberLoan(parents.get(4), today.minusDays(20), today.minusDays(18), "Konfirmation", 8, 4);
            loans.markLent(back.id(), stationId);
            loans.markReturned(back.id(), stationId);
        }

        private NewCartLine cartLine(InventoryArt art, int quantity) {
            return new NewCartLine(
                    station.station().uid(), shelf.id(), art.id(), null, quantity, SHELF, art.name(), null, null);
        }

        private LendingRequest memberLoan(
                StationMember borrower, LocalDate from, LocalDate to, String occasion, int benches, int tables) {
            return memberLoans.lendToMember(
                    stationId,
                    admin.id(),
                    new MemberLoanDraft(
                            borrower.id(),
                            from,
                            to,
                            occasion,
                            List.of(
                                    new MemberLoanLine(shelf.id(), bench.id(), null, benches),
                                    new MemberLoanLine(shelf.id(), table.id(), null, tables))));
        }

        /**
         * Guests at every step, each asking on the public page: one who has not confirmed the mailed link yet, one
         * waiting for an answer, one agreed with the agreement signed by link and the invoice issued, one out with the
         * agreement signed on site and the invoice sent, one back and paid, and one back whose first invoice was
         * cancelled and issued again.
         */
        private void guestRentals() {
            asked(
                    new Guest(
                            "Erika Mustermann", "erika.mustermann@example.org", "Rosenweg 2\n12345 Musterstadt", "40"),
                    today.plusDays(15),
                    today.plusDays(17),
                    "Gartenparty",
                    6,
                    3);
            confirmed(
                    new Guest("Familie Becker", "familie.becker@example.org", "Lindenweg 4\n12345 Musterstadt", "60"),
                    today.plusDays(20),
                    today.plusDays(21),
                    "Straßenfest",
                    8,
                    4);

            var club = new Guest(
                    "Sportverein Musterstadt",
                    "vorstand@sv-musterstadt.example.org",
                    "Sportplatzweg 1\n12345 Musterstadt",
                    "120");
            var signedByLink = confirmed(club, today.plusDays(6), today.plusDays(8), "Vereinsjubiläum", 10, 4);
            approve(signedByLink);
            sign(signedByLink, "Peter Krause", new Way.ByLink(club.mail(), null));
            loanInvoices.issue(keeper, current(signedByLink));

            var kindergarten = new Guest(
                    "Kita Sonnenschein", "leitung@kita-sonnenschein.example.org", "Am Park 7\n12345 Musterstadt", "50");
            var outNow = confirmed(kindergarten, today.minusDays(1), today.plusDays(1), "Sommerfest der Kita", 6, 2);
            approve(outNow);
            sign(outNow, "Sabine Winter", new Way.Witnessed(admin.id(), null));
            loans.markLent(outNow.id(), stationId);
            loanInvoices.issue(keeper, current(outNow));
            logSent(outNow, kindergarten.mail());

            var paid = confirmed(
                    new Guest(
                            "Gartenfreunde Musterstadt",
                            "kasse@gartenfreunde.example.org",
                            "Kleingartenanlage 12\n12345 Musterstadt",
                            "100"),
                    today.minusDays(30),
                    today.minusDays(24),
                    "Erntedankfest",
                    12,
                    6);
            handOutAndTakeBack(paid, "Monika Lang");
            loanInvoices.issue(keeper, current(paid));
            payments.pay(keeper, invoiceOf(paid), null, null, null);

            var reissued = confirmed(
                    new Guest(
                            "Musikverein Harmonie",
                            "info@harmonie.example.org",
                            "Bahnhofstraße 9\n12345 Musterstadt",
                            "60"),
                    today.minusDays(45),
                    today.minusDays(43),
                    "Platzkonzert",
                    6,
                    3);
            handOutAndTakeBack(reissued, "Jürgen Brandt");
            loanInvoices.issue(keeper, current(reissued));
            financeInvoices.setCancelled(access.actorOf(keeper), invoiceOf(reissued), true);
            charges.setBillingAddress(
                    stationId, reissued.id(), "Musikverein Harmonie e. V.\nBahnhofstraße 9\n12345 Musterstadt");
            loanInvoices.issue(keeper, current(reissued));
        }

        /**
         * A guest's request from the public page with their billing address, consent and answer, waiting for the
         * confirmation of the mailed link. Written through the repository as the public request writes it, without the
         * mail check and the mail.
         *
         * @return the token of the link the guest would have been mailed
         */
        private String asked(Guest guest, LocalDate from, LocalDate to, String occasion, int benches, int tables) {
            var priced = guestLoans.priced(
                    stationId,
                    List.of(
                            new GuestLine(shelf.id(), bench.id(), null, benches),
                            new GuestLine(shelf.id(), table.id(), null, tables)),
                    from,
                    to);
            String token = GuestLoanService.newToken();
            guests.createPending(
                    new PendingRental(
                            0,
                            stationId,
                            guest.name(),
                            guest.mail(),
                            null,
                            rental.checkedAnswers(stationId, Map.of(guestQuestion.id(), guest.expected())),
                            Json.MAPPER.writeValueAsString(priced.lines()),
                            from,
                            to,
                            occasion,
                            priced.estimateCents(),
                            Instant.now(),
                            Sha256.hex(TERMS_TEXT),
                            null,
                            null,
                            Instant.now(),
                            guest.name() + "\n" + guest.address()),
                    Sha256.hex(token),
                    PublicRentalService.MAX_WAITING_PER_MAIL,
                    LendingGuestSweeper.UNCONFIRMED_HOURS);
            return token;
        }

        /** A guest's request confirmed through the link, a requested loan the station is told of. */
        private LendingRequest confirmed(
                Guest guest, LocalDate from, LocalDate to, String occasion, int benches, int tables) {
            return publicRental.confirm(asked(guest, from, to, occasion, benches, tables));
        }

        /** The loan as it stands now, after the steps taken on it. */
        private LendingRequest current(LendingRequest loan) {
            return loanRepository.findRequestById(loan.id()).orElseThrow();
        }

        /** Agrees to a guest loan, which takes its charges from the prices and draws its rental agreement. */
        private void approve(LendingRequest loan) {
            loans.approveRequest(loan.id(), stationId);
        }

        private void sign(LendingRequest loan, String signer, Way way) {
            int documentId =
                    signatures.stateOf(loan.id()).orElseThrow().agreement().documentId();
            signatures.record(
                    stationId, loan.id(), new Signing(documentId, signer, DemoSignatureStroke.of(signer), true, way));
        }

        private void handOutAndTakeBack(LendingRequest loan, String signer) {
            approve(loan);
            sign(loan, signer, new Way.Witnessed(admin.id(), null));
            loans.markLent(loan.id(), stationId);
            loans.markReturned(loan.id(), stationId);
        }

        /** The current invoice of a loan as the finances read it for the treasurer. */
        private InvoiceView invoiceOf(LendingRequest loan) {
            LoanInvoice latest = loanInvoiceRecords.findByRequest(loan.id()).getFirst();
            return financeInvoices
                    .findReadable(access.actorOf(keeper), Objects.requireNonNull(latest.invoiceId()))
                    .orElseThrow();
        }

        /** Logs the current invoice of a loan as mailed to the guest, as sending it does, without a mail. */
        private void logSent(LendingRequest loan, String address) {
            LoanInvoice latest = loanInvoiceRecords.findByRequest(loan.id()).getFirst();
            documents.addMail(Objects.requireNonNull(latest.financeDocumentId()), address, treasurer.id());
        }
    }

    /**
     * A guest asking on the public page.
     *
     * @param name     who asks, a person or a club
     * @param mail     where the link is mailed
     * @param address  the street and the place of the billing address, under the name
     * @param expected how many people they expect, the answer to the station's question
     */
    private record Guest(String name, String mail, String address, String expected) {}
}

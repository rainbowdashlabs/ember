/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.DocumentKind;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceSearchHit;
import dev.chojo.ember.feature.finance.entity.FinanceSearchKind;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceSearchRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The finances' part of the quick search: invoices by number and payment reference, dues and a partner's dues by
 * payment reference, bookings by number with or without their year, and donation receipts by number, each only as far
 * as the reader reaches.
 */
class FinanceSearchServiceTest extends RepositoryTestBase {
    private static final List<Account> people = new ArrayList<>();
    private static final FinanceDocumentService documents = mock(FinanceDocumentService.class);

    private static FinanceSearchService search;
    private static Station station;
    private static StationMember keeper;
    private static StationMember outsider;
    private static StationMember viewer;
    private static StationMember warden;
    private static FinanceAccount kept;
    private static FinanceAccount elsewhere;
    private static FinanceCategory category;
    private static int youthFund;
    private static int receiptInvoice;
    private static String duesReference;
    private static @Nullable Station shifted;

    @BeforeAll
    static void setup() {
        search = new FinanceSearchService(new FinanceSearchRepository(), financeAccess(), invoiceService(), documents);
        station = stationRepo.create("Finance Search Station");
        keeper = person(station, "keeper", "Kira");
        outsider = person(station, "outsider", "Olaf");
        viewer = person(station, "viewer", "Vera");
        warden = person(station, "warden", "Willi");
        var otherKeeper = person(station, "other", "Otto");
        var setup = setupService();
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        kept = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Girokonto", AccountKind.BANK, null, null, null, false),
                        audience(keeper),
                        audience(viewer),
                        SYSTEM_ACTOR)
                .account();
        elsewhere = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, null, null, null, false),
                        audience(otherKeeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        category = new FinanceCategoryRepository()
                .create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        youthFund = fundService()
                .create(
                        kept,
                        new FundDraft("Jugend", holder.id(), null),
                        audience(warden),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .fund()
                .id();

        issued(station, kept, InvoiceDirection.OUTGOING, "RE-4711", "PR-99");
        issued(station, elsewhere, InvoiceDirection.OUTGOING, "RE-4712", null);
        receiptInvoice = issued(station, kept, InvoiceDirection.INCOMING, "BELEG-5", null);
        var reimbursements = new FinanceReimbursementRepository();
        int reimbursement = reimbursements.create(station.id(), outsider.id(), receiptInvoice, "Stiefel", 1200, null);
        reimbursements.assign(reimbursement, kept.id(), firstFundOf(kept));

        var dues = new FinanceDuesRepository();
        int plan = dues.createPlan(
                station.id(), kept.id(), category.id(), "Mitgliedsbeitrag", 2026, 3000, LocalDate.of(2026, 6, 1), null);
        dues.createEntry(plan, outsider.id(), "Olaf Test", 3000);
        duesReference = dues.findEntries(plan).getFirst().reference();

        var partner = new FederationRepository().createPartner(station.id(), UUID.randomUUID(), null, null, null);
        int fund = firstFundOf(kept);
        new FinanceClaimRepository()
                .upsertCopy(new FinanceClaimRepository.Copy(
                        station.id(),
                        partner.id(),
                        70,
                        7,
                        kept.id(),
                        fund,
                        category.id(),
                        2500,
                        "Partner",
                        "Zeltlager",
                        "ZL-77",
                        ""));

        book(station, kept, firstFundOf(kept), 2026, 7, "", "Kaffee");
        book(station, kept, firstFundOf(kept), 2026, 8, "Kiosk", "Brötchen");
        book(station, elsewhere, firstFundOf(elsewhere), 2026, 7, "", "Kerzen");
        book(station, kept, youthFund, 2026, 9, "", "Zeltlager");
        for (int year = 2027; year <= 2036; year++) {
            book(station, elsewhere, firstFundOf(elsewhere), year, 5, "", "Fremd");
        }
        book(station, kept, firstFundOf(kept), 2026, 5, "", "Eigen");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        if (shifted != null) stationRepo.delete(shifted.id());
        people.forEach(person -> accountRepo.delete(person.id()));
    }

    /** An invoice is found by its number and by the payment reference of its claim, on accounts the reader reads. */
    @Test
    void invoicesAreFoundByNumberAndPaymentReference() {
        var byNumber = search.search(session(keeper), "4711");
        assertEquals(List.of("RE-4711"), referencesOf(byNumber, FinanceSearchKind.INVOICE));
        assertEquals("Lieferant", byNumber.getFirst().label());
        assertEquals(List.of("PR-99"), referencesOf(search.search(session(keeper), "pr-9"), FinanceSearchKind.INVOICE));
        assertTrue(
                referencesOf(search.search(session(keeper), "RE-47"), FinanceSearchKind.INVOICE)
                        .equals(List.of("RE-4711")),
                "the invoice on an account the reader does not read stays out");
    }

    /** Dues open the plan, a partner's dues kept here the account they are paid into. */
    @Test
    void duesAreFoundByPaymentReference() {
        var dues = search.search(session(keeper), duesReference);
        var hit = dues.stream()
                .filter(found -> found.kind() == FinanceSearchKind.DUES)
                .findFirst()
                .orElseThrow();
        assertEquals("Olaf Test · Mitgliedsbeitrag", hit.label());

        var partner = search.search(session(keeper), "zl-77");
        assertEquals(1, partner.size());
        assertEquals(FinanceSearchKind.PARTNER_DUES, partner.getFirst().kind());
        assertEquals(kept.id(), partner.getFirst().id());
    }

    /**
     * A booking is found by its number as printed, with or without its year, its payee or else its purpose naming it;
     * a booking on an account the reader does not read stays out.
     */
    @Test
    void bookingsAreFoundByTheirNumber() {
        var printed = search.search(session(keeper), "2026-0007");
        assertEquals(1, printed.size());
        assertEquals(FinanceSearchKind.BOOKING, printed.getFirst().kind());
        assertEquals("2026-0007", printed.getFirst().reference());
        assertEquals("Kaffee", printed.getFirst().label());
        assertEquals(2026, printed.getFirst().year());
        assertEquals(kept.id(), printed.getFirst().accountId());

        assertEquals(
                List.of("Kiosk"),
                search.search(session(keeper), "08").stream()
                        .filter(found -> found.kind() == FinanceSearchKind.BOOKING)
                        .map(FinanceSearchHit::label)
                        .toList());
        assertTrue(search.search(session(keeper), "2025-0007").isEmpty(), "another year has none");
    }

    /** Donation receipts come from the issued documents the reader reads, found by their number. */
    @Test
    void receiptsAreFoundByTheirNumber() {
        var receipt = mock(FinanceDocument.class);
        when(receipt.id()).thenReturn(5);
        when(receipt.reference()).thenReturn("SP-2026-0003");
        when(receipt.recipientName()).thenReturn("Olaf Test");
        when(documents.documents(any(StationSession.class))).thenReturn(List.of(receipt));

        var found = search.search(session(keeper), "sp-2026");
        assertEquals(1, found.size());
        assertEquals(
                new FinanceSearchHit(FinanceSearchKind.RECEIPT, 5, "SP-2026-0003", "Olaf Test", null, null, null),
                found.getFirst());
    }

    /**
     * Somebody who reads no account finds nothing, nor does a text of one character or one longer than a hundred, and
     * wildcards are taken as they are typed.
     */
    @Test
    void nothingIsFoundBeyondTheReadersReach() {
        assertTrue(search.search(session(outsider), "RE-4711").isEmpty());
        assertTrue(search.search(session(keeper), "R").isEmpty());
        assertTrue(search.search(session(keeper), null).isEmpty());
        assertTrue(search.search(session(keeper), "R".repeat(101)).isEmpty());
        assertTrue(search.search(session(keeper), "%_").isEmpty());
    }

    /**
     * The receipt of a reimbursement follows the invoice list: whoever handles it finds it, a plain viewer of its
     * account does not.
     */
    @Test
    void aReimbursementReceiptIsFoundOnlyByWhoeverHandlesIt() {
        assertEquals(
                List.of("BELEG-5"), referencesOf(search.search(session(keeper), "beleg"), FinanceSearchKind.INVOICE));
        assertTrue(search.search(session(viewer), "beleg").isEmpty());
        assertEquals(
                List.of("RE-4711"), referencesOf(search.search(session(viewer), "RE-47"), FinanceSearchKind.INVOICE));
    }

    /**
     * A reader of one fund only finds that fund's bookings and opens the account at it; a keeper of the whole account
     * opens it without a fund.
     */
    @Test
    void aFundReaderOpensTheAccountAtTheirFund() {
        var forWarden = search.search(session(warden), "2026-0009");
        assertEquals(1, forWarden.size());
        assertEquals(youthFund, forWarden.getFirst().fundId());
        assertTrue(search.search(session(warden), "2026-0007").isEmpty(), "the rest of the account stays out");

        var forKeeper = search.search(session(keeper), "2026-0009");
        assertEquals(1, forKeeper.size());
        assertNull(forKeeper.getFirst().fundId());
    }

    /** Bookings the reader does not reach never crowd out the ones they do. */
    @Test
    void unreadBookingsCrowdNothingOut() {
        var found = search.search(session(keeper), "0005");
        assertEquals(
                List.of("Eigen"), found.stream().map(FinanceSearchHit::label).toList());
    }

    /**
     * On a station whose financial year starts after January a booking is found by the number as printed and by the
     * form of its file name.
     */
    @Test
    void aShiftedYearIsFoundInBothForms() {
        shifted = stationRepo.create("Finance Search Shifted");
        var treasurer = person(shifted, "shifted", "Sina");
        new FinanceCategoryRepository()
                .saveSettings(shifted.id(), new FinanceSettings(7, BudgetVisibility.ACCOUNT_READERS));
        var setup = setupService();
        var holder = setup.createHolder(
                shifted.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var account = setup.createAccount(
                        shifted.id(),
                        new AccountDraft(holder.id(), "Girokonto", AccountKind.BANK, null, null, null, false),
                        audience(treasurer),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var shiftedCategory = new FinanceCategoryRepository()
                .create(shifted.id(), new CategoryDraft(null, "Spenden", CategoryDirection.INCOME));
        bookOn(shifted, account, shiftedCategory, 2026, 3, "Spende");

        for (String typed : List.of("2026/27-0003", "2026-27-0003")) {
            var found = search.search(session(treasurer), typed);
            assertEquals(1, found.size(), typed);
            assertEquals("2026/27-0003", found.getFirst().reference());
        }
    }

    private static List<String> referencesOf(List<FinanceSearchHit> hits, FinanceSearchKind kind) {
        return hits.stream()
                .filter(hit -> hit.kind() == kind)
                .map(FinanceSearchHit::reference)
                .toList();
    }

    /** An invoice checked onto an account, with a payment reference on its claim where one is given. */
    private static int issued(
            Station at, FinanceAccount account, InvoiceDirection direction, String number, @Nullable String reference) {
        var invoices = new FinanceInvoiceRepository();
        var document = memberDocumentRepo.create(
                at.id(),
                number,
                number + ".pdf",
                "application/pdf",
                1,
                false,
                true,
                Uploader.member(keeper.id()),
                List.of(),
                DocumentKind.INVOICE);
        var invoice = invoices.create(at.id(), document.id(), direction, keeper.id(), account.id(), category.id());
        invoices.update(
                invoice.id(),
                InvoiceStatus.INBOX,
                new InvoiceDraft(
                        direction,
                        account.id(),
                        category.id(),
                        null,
                        null,
                        "Lieferant",
                        number,
                        null,
                        null,
                        1200L,
                        null,
                        null,
                        null,
                        null),
                "Lieferant");
        invoices.approve(invoice.id());
        query("UPDATE finance_claim SET reference = :reference WHERE invoice_id = :id;")
                .single(call().bind("reference", reference).bind("id", invoice.id()))
                .update();
        return invoice.id();
    }

    private static void book(
            Station at, FinanceAccount account, int fund, int year, int number, String payee, String purpose) {
        bookOn(at, account, category, fund, year, number, payee, purpose);
    }

    private static void bookOn(
            Station at, FinanceAccount account, FinanceCategory of, int year, int number, String purpose) {
        bookOn(at, account, of, firstFundOf(account), year, number, "", purpose);
    }

    private static void bookOn(
            Station at,
            FinanceAccount account,
            FinanceCategory of,
            int fund,
            int year,
            int number,
            String payee,
            String purpose) {
        new FinanceBookingRepository()
                .create(new FinanceBooking(
                        0,
                        at.id(),
                        account.id(),
                        fund,
                        year,
                        number,
                        LocalDate.of(year, 8, 1),
                        500,
                        of.id(),
                        null,
                        null,
                        payee,
                        purpose,
                        null,
                        null,
                        Instant.now(),
                        Instant.now()));
    }

    private static int firstFundOf(FinanceAccount account) {
        return new FinanceFundRepository()
                .findByAccount(account.id())
                .getFirst()
                .id();
    }

    private static FinanceSetupService setupService() {
        return new FinanceSetupService(
                new FinanceHolderRepository(),
                new FinanceAccountRepository(),
                new FinanceBookingRepository(),
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
    }

    private static FinanceFundService fundService() {
        return new FinanceFundService(
                new FinanceFundRepository(),
                new FinanceAccountRepository(),
                new FinanceHolderRepository(),
                new FinanceBookingRepository(),
                financeAccess(),
                restrictionService,
                financeChanges());
    }

    private static FinanceInvoiceService invoiceService() {
        var invoiceRepo = new FinanceInvoiceRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var documentService = newDocumentService();
        return new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                financeAccess(),
                new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver),
                memberDocumentRepo,
                documentService,
                newDocumentIntake(),
                stationRepo,
                new InvoiceInbox(
                        invoiceRepo,
                        new FinanceAccountRepository(),
                        categoryRepo,
                        documentService,
                        new InvoiceFileReader(),
                        new FinanceAddressBookRepository()),
                new FinanceReimbursementRepository(),
                new ReimbursementHandlers(
                        new FinanceAccountRepository(), new FinanceFundRepository(), restrictionService),
                new DomainEventBus(Set.of()),
                financeChanges(),
                new FinanceBookingRepository());
    }

    private static StationMember person(Station at, String key, String firstName) {
        var person = accountRepo.create("finance-search-" + key + "@test.com", firstName, "Test");
        people.add(person);
        return stationMemberRepo.create(at.id(), person.id());
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience audience(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}

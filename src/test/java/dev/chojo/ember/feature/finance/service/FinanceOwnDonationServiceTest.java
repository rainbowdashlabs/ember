/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDonationYear;
import dev.chojo.ember.feature.finance.entity.FinanceDonorDonations;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceReceiptBlocker;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.GeneratorTestBase;
import dev.chojo.ember.feature.generator.service.TemplateRequestBuilder;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.mail.service.MailTemplateRenderer;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.StringNode;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.row;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Members draw collective donation receipts for their own donations and for those of the children they look after,
 * on the holder's receipt template, with the address their profile holds; the starter template comes with the first
 * holder that may issue receipts and serves every further one.
 */
class FinanceOwnDonationServiceTest extends GeneratorTestBase {
    private static final LocalDate TODAY = LocalDate.now();
    private static final int YEAR = TODAY.getYear();
    private static Wiring wiring;
    private static FinanceOwnDonationService own;
    private static FinanceOwnDonationGuards guards;
    private static FinanceSetupService setup;
    private static FinanceCategoryService categories;
    private static FinanceBookingService bookings;
    private static FinanceHolderRepository holders;

    private static StationMember keeper;
    private static StationMember parent;
    private static StationMember child;
    private static StationMember stranger;
    private static StationMember strangersChild;
    private static FinanceHolder association;
    private static FinanceAccount giro;
    private static FinanceCategory donations;
    private static FinanceCategory camp;
    private static int street;
    private static int place;

    @BeforeAll
    static void setup() {
        wiring = wire(stationRepo.create("Own Donation Station"));
        int stationId = wiring.station().id();
        var accounts = new FinanceAccountRepository();
        var bookingRepo = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var duesRepo = new FinanceDuesRepository();
        var invoiceRepo = new FinanceInvoiceRepository();
        var addressBook = new FinanceAddressBookRepository();
        holders = new FinanceHolderRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(addressBook, stationMemberRepo, memberNameResolver);
        bookings = new FinanceBookingService(
                bookingRepo,
                accounts,
                categoryRepo,
                invoiceRepo,
                duesRepo,
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        var documents = new FinanceDocumentService(
                new FinanceDocumentRepository(),
                access,
                accounts,
                bookingRepo,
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
                mock(EmailService.class),
                mock(MailTemplateRenderer.class),
                stationRepo);
        setup = new FinanceSetupService(
                holders,
                accounts,
                bookingRepo,
                restrictionService,
                new FinanceReceiptTemplates(wiring.templates(), holders));
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                invoiceRepo,
                duesRepo,
                stationRepo,
                new ProfileFieldRepository());
        var guardianPolicy = new GuardianPolicy(stationMemberRepo);
        own = new FinanceOwnDonationService(
                new FinanceDocumentRepository(),
                holders,
                categoryRepo,
                profileFieldRepo,
                guardianPolicy,
                payees,
                documents);
        guards = new FinanceOwnDonationGuards(new FinanceDocumentRepository(), guardianPolicy);

        keeper = member(stationId, "own-keeper@test.com", "Karla", "Keeper");
        parent = member(stationId, "own-parent@test.com", "Paula", "Parent");
        child = member(stationId, "own-child@test.com", "Kim", "Kind");
        stranger = member(stationId, "own-stranger@test.com", "Sven", "Stranger");
        strangersChild = member(stationId, "own-strangers-child@test.com", "Sina", "Stranger");
        stationMemberRepo.addManager(parent.id(), child.id());
        stationMemberRepo.addManager(stranger.id(), strangersChild.id());

        association = setup.createHolder(stationId, exempt("Förderverein"));
        giro = setup.createAccount(
                        stationId,
                        new AccountDraft(
                                association.id(),
                                "Girokonto",
                                AccountKind.BANK,
                                "DE89370400440532013000",
                                null,
                                null,
                                false),
                        only(keeper),
                        RestrictionAudience.empty())
                .account();
        donations = categories.create(stationId, new CategoryDraft(null, "Spenden", CategoryDirection.INCOME, true));
        camp = categories.create(stationId, new CategoryDraft(null, "Zeltlager", CategoryDirection.INCOME));
        street = profileFieldRepo
                .create(stationId, "Straße", FieldType.TEXT, ProfileFieldConfig.empty(), false, false, null)
                .id();
        place = profileFieldRepo
                .create(stationId, "Ort", FieldType.TEXT, ProfileFieldConfig.empty(), false, false, null)
                .id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(wiring.station().id());
    }

    @BeforeEach
    void addressFieldsNamed() {
        categories.saveSettings(wiring.station().id(), 1, null, List.of(street, place));
    }

    /**
     * The first holder that may issue receipts gets the starter template, a further one points to the same
     * template, and a holder without an exemption notice gets none until it has one.
     */
    @Test
    void theStarterTemplateIsCreatedOnceAndReused() {
        int stationId = wiring.station().id();
        var starter = association.receiptTemplateId();
        assertNotNull(starter);
        var template = wiring.templates().find(starter).orElseThrow();
        assertEquals(FinanceReceiptTemplates.STARTER_NAME, template.name());
        assertEquals(TemplateFinanceKind.COLLECTIVE_RECEIPT, template.financeKind());

        var second = setup.createHolder(stationId, exempt("Jugendfeuerwehr"));
        var plain =
                setup.createHolder(stationId, new HolderDraft("Kasse", null, null, null, null, null, null, null, null));
        var exemptLater = setup.updateHolder(plain.id(), exempt("Kasse"));

        assertEquals(starter, second.receiptTemplateId());
        assertNull(plain.receiptTemplateId());
        assertEquals(starter, exemptLater.receiptTemplateId());
        long starters = wiring.templates().inUse(wiring.owner()).stream()
                .filter(found -> FinanceReceiptTemplates.STARTER_NAME.equals(found.name()))
                .count();
        assertEquals(1, starters);
    }

    /** A receipt template is one of the station's own collective receipt templates. */
    @Test
    void theReceiptTemplateIsAnOwnCollectiveReceiptTemplate() {
        int stationId = wiring.station().id();
        int invoiceTemplate = template(wiring, "Rechnung", TemplateFinanceKind.INVOICE);
        var elsewhere = wire(stationRepo.create("Own Donation Elsewhere"));
        int foreign = template(elsewhere, "Fremd", TemplateFinanceKind.COLLECTIVE_RECEIPT);
        int chosen = template(wiring, "Eigene Sammelbestätigung", TemplateFinanceKind.COLLECTIVE_RECEIPT);
        try {
            assertRefused(
                    FinanceRefusal.FINANCE_TEMPLATE_WRONG_KIND,
                    () -> setup.createHolder(stationId, withTemplate("Falsch", invoiceTemplate)));
            assertRefused(
                    DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE,
                    () -> setup.createHolder(stationId, withTemplate("Fremd", foreign)));
            var holder = setup.createHolder(stationId, withTemplate("Gewählt", chosen));
            assertEquals(chosen, holder.receiptTemplateId());
        } finally {
            stationRepo.delete(elsewhere.station().id());
        }
    }

    /**
     * The settings take the station's own profile fields for the address in their order; another station's field is
     * refused, and leaving the fields out keeps them.
     */
    @Test
    void theAddressFieldsAreTheStationsOwn() {
        int stationId = wiring.station().id();
        var elsewhere = stationRepo.create("Own Donation Fields Elsewhere");
        try {
            int foreign = profileFieldRepo
                    .create(elsewhere.id(), "Fremd", FieldType.TEXT, ProfileFieldConfig.empty(), false, false, null)
                    .id();
            assertRefused(
                    FinanceRefusal.ADDRESS_FIELD_NOT_HERE,
                    () -> categories.saveSettings(stationId, 1, null, List.of(street, foreign)));

            var saved = categories.saveSettings(stationId, 1, null, List.of(place, street, place));
            var kept = categories.saveSettings(stationId, 1, null);

            assertEquals(List.of(place, street), saved.addressFieldIds());
            assertEquals(List.of(place, street), kept.addressFieldIds());
            assertEquals(List.of(place, street), categories.settings(stationId).addressFieldIds());
        } finally {
            stationRepo.delete(elsewhere.id());
        }
    }

    /**
     * A member sees their own donations and those of their child, never another member's; the receipt joins the
     * answered address fields line by line, skips an empty one, and confirms what came in during the running year so
     * far, and a later donation takes a further receipt.
     */
    @Test
    void aMemberDrawsTheirOwnReceiptForTheRunningYear() {
        var donor = member(wiring.station().id(), "own-donor@test.com", "Doris", "Donor");
        answer(donor, street, "Lindenweg 4");
        answer(donor, place, "12345 Musterstadt");
        book(donor, 5000, donations);
        book(donor, 2500, donations);
        book(stranger, 9900, donations);

        var listed = only(own.donations(session(donor)).donors());
        var year = listed.years().getFirst();
        assertEquals(1, listed.years().size());
        assertEquals(YEAR, year.year());
        assertEquals(7500, year.totalCents());
        assertEquals(7500, year.unconfirmedCents());
        assertTrue(year.canIssue());

        var receipt = own.issue(session(donor), association.id(), YEAR, null);

        assertEquals(FinanceDocumentKind.COLLECTIVE_RECEIPT, receipt.kind());
        assertEquals(7500, receipt.amountCents());
        var document = guards.requireOwnReceipt(session(donor), receipt.id());
        assertEquals(donor.id(), document.memberId());
        assertEquals("Lindenweg 4\n12345 Musterstadt", document.recipientAddress());
        assertTrue(wiring.textOf(document.documentId()).contains("Lindenweg 4"));
        var after = only(own.donations(session(donor)).donors()).years().getFirst();
        assertEquals(0, after.unconfirmedCents());
        assertFalse(after.canIssue());
        assertEquals(FinanceReceiptBlocker.NOTHING_TO_CONFIRM, after.blocker());
        assertEquals(
                List.of(receipt.id()),
                after.receipts().stream().map(found -> found.id()).toList());
        assertRefused(
                FinanceRefusal.NO_DONATIONS_TO_CONFIRM, () -> own.issue(session(donor), association.id(), YEAR, null));

        book(donor, 1000, donations);
        profileFieldRepo.deleteValue(donor.id(), street);
        var further = own.issue(session(donor), association.id(), YEAR, null);

        assertEquals(1000, further.amountCents());
        assertEquals(
                "12345 Musterstadt",
                guards.requireOwnReceipt(session(donor), further.id()).recipientAddress());
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> guards.requireOwnReceipt(session(stranger), further.id()));
    }

    /**
     * A guardian sees their child's donations next to their own and draws the child's receipt with themselves as
     * donor with their own address; another member's child is refused, and so is another adult.
     */
    @Test
    void aGuardianDrawsTheReceiptOfTheirChild() {
        answer(parent, street, "Gartenstraße 9");
        answer(parent, place, "12345 Musterstadt");
        book(child, 3000, donations);
        book(strangersChild, 4000, donations);

        var donors = own.donations(session(parent)).donors();
        assertEquals(
                List.of(parent.id(), child.id()),
                donors.stream().map(FinanceDonorDonations::memberId).toList());
        var ofChild = donors.get(1);
        assertTrue(ofChild.ward());
        assertEquals(3000, ofChild.years().getFirst().unconfirmedCents());

        assertRefused(
                FinanceRefusal.DONOR_NOT_OWN,
                () -> own.issue(session(parent), association.id(), YEAR, strangersChild.id()));
        assertRefused(
                FinanceRefusal.DONOR_NOT_OWN, () -> own.issue(session(parent), association.id(), YEAR, stranger.id()));
        var receipt = own.issue(session(parent), association.id(), YEAR, child.id());

        var document = guards.requireOwnReceipt(session(parent), receipt.id());
        assertEquals(parent.id(), document.memberId());
        assertEquals("Gartenstraße 9\n12345 Musterstadt", document.recipientAddress());
        var childYear = own.donations(session(parent)).donors().get(1).years().getFirst();
        assertEquals(
                List.of(receipt.id()),
                childYear.receipts().stream().map(found -> found.id()).toList());
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> guards.requireOwnReceipt(session(stranger), receipt.id()));
    }

    /**
     * Without address fields in the settings, or with every one of them empty, no receipt is drawn, and the listing
     * shows why; the refusal for an empty address carries the fields to fill.
     */
    @Test
    void aReceiptNeedsAnAddress() {
        int stationId = wiring.station().id();
        var donor = member(stationId, "own-no-address@test.com", "Nora", "Nowhere");
        book(donor, 2000, donations);

        var empty = own.donations(session(donor));
        assertEquals(List.of("Straße", "Ort"), empty.addressFields());
        assertEquals(List.of("Straße", "Ort"), empty.missingAddressFields());
        assertEquals(
                FinanceReceiptBlocker.ADDRESS_MISSING, yearOf(empty.donors()).blocker());
        var refused = assertRefused(
                FinanceRefusal.DONOR_ADDRESS_MISSING, () -> own.issue(session(donor), association.id(), YEAR, null));
        assertEquals(RefusalDetail.text("Straße, Ort"), refused.detail());

        categories.saveSettings(stationId, 1, null, List.of());

        var unset = own.donations(session(donor));
        assertEquals(List.of(), unset.addressFields());
        assertEquals(
                FinanceReceiptBlocker.ADDRESS_FIELDS_NOT_SET,
                yearOf(unset.donors()).blocker());
        assertRefused(
                FinanceRefusal.ADDRESS_FIELDS_NOT_SET, () -> own.issue(session(donor), association.id(), YEAR, null));
    }

    /** A holder without a receipt template takes no receipt drawn by a member, and the listing shows why. */
    @Test
    void aReceiptNeedsTheHoldersTemplate() {
        int stationId = wiring.station().id();
        var bare = holders.create(stationId, exempt("Ohne Vorlage"));
        var account = setup.createAccount(
                        stationId,
                        new AccountDraft(bare.id(), "Kasse ohne Vorlage", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty())
                .account();
        var donor = member(stationId, "own-no-template@test.com", "Tom", "Template");
        answer(donor, street, "Bahnhofstraße 1");
        bookOn(account, donor, 1500, donations);

        var listed = only(own.donations(session(donor)).donors()).years().getFirst();

        assertEquals(bare.id(), listed.holderId());
        assertEquals(FinanceReceiptBlocker.TEMPLATE_MISSING, listed.blocker());
        assertRefused(FinanceRefusal.RECEIPT_TEMPLATE_MISSING, () -> own.issue(session(donor), bare.id(), YEAR, null));
    }

    /** Money in a category that takes no donation receipts, such as a camp fee, never shows as a donation. */
    @Test
    void aCampFeeIsNoDonation() {
        var donor = member(wiring.station().id(), "own-camper@test.com", "Carl", "Camper");
        answer(donor, street, "Zeltplatz 1");
        book(donor, 12000, camp);

        assertEquals(List.of(), only(own.donations(session(donor)).donors()).years());
        assertRefused(
                FinanceRefusal.NO_DONATIONS_TO_CONFIRM, () -> own.issue(session(donor), association.id(), YEAR, null));
    }

    /** Saving a holder without a receipt template keeps the one it has instead of going back to the starter. */
    @Test
    void savingAHolderKeepsItsChosenTemplate() {
        int stationId = wiring.station().id();
        int chosen = template(wiring, "Behaltene Sammelbestätigung", TemplateFinanceKind.COLLECTIVE_RECEIPT);
        var holder = setup.createHolder(stationId, withTemplate("Mit Vorlage", chosen));

        var saved = setup.updateHolder(holder.id(), exempt("Mit Vorlage"));

        assertEquals(chosen, saved.receiptTemplateId());
    }

    /**
     * An archived receipt template is refused when it is set on a holder, and a holder whose template was archived
     * later takes no receipt drawn by a member, which the listing shows up front.
     */
    @Test
    void anArchivedTemplateTakesNoReceipt() {
        int stationId = wiring.station().id();
        int chosen = template(wiring, "Später archiviert", TemplateFinanceKind.COLLECTIVE_RECEIPT);
        var holder = setup.createHolder(stationId, withTemplate("Archiviert", chosen));
        var account = accountOf(holder, "Kasse Archiviert");
        var donor = member(stationId, "own-archived@test.com", "Anna", "Archiv");
        answer(donor, street, "Archivweg 1");
        bookOn(account, donor, 1200, donations);
        wiring.templates().setArchived(wiring.owner(), chosen, true, accountIdOf(keeper), true);

        assertEquals(
                FinanceReceiptBlocker.TEMPLATE_MISSING,
                yearOf(own.donations(session(donor)).donors()).blocker());
        assertRefused(
                FinanceRefusal.RECEIPT_TEMPLATE_MISSING, () -> own.issue(session(donor), holder.id(), YEAR, null));
        assertRefused(
                DocumentRefusal.DOCUMENT_TEMPLATE_ARCHIVED,
                () -> setup.createHolder(stationId, withTemplate("Archiviert gewählt", chosen)));
    }

    /**
     * A holder that leaves empty what its receipt template prints, such as who signs, takes no receipt drawn by a
     * member: the listing shows it, and issuing is refused with the missing values before anything is filed.
     */
    @Test
    void anIncompleteHolderTakesNoReceipt() {
        int stationId = wiring.station().id();
        var complete = exempt("Ohne Unterschrift");
        var holder = setup.createHolder(
                stationId,
                new HolderDraft(
                        complete.name(),
                        complete.address(),
                        complete.taxNumber(),
                        complete.taxOffice(),
                        complete.exemptionNoticeDate(),
                        complete.exemptPurposes(),
                        null,
                        null,
                        null));
        var account = accountOf(holder, "Kasse ohne Unterschrift");
        var donor = member(stationId, "own-incomplete@test.com", "Ina", "Incomplete");
        answer(donor, street, "Lückenweg 1");
        bookOn(account, donor, 1300, donations);

        assertEquals(
                FinanceReceiptBlocker.VALUES_MISSING,
                yearOf(own.donations(session(donor)).donors()).blocker());
        var refused = assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_INCOMPLETE, () -> own.issue(session(donor), holder.id(), YEAR, null));
        assertNotNull(refused.detail());
    }

    /**
     * A holder that no longer issues donation receipts keeps the years it issued receipts for in the listing, so
     * they stay at hand, but takes no further receipt.
     */
    @Test
    void receiptsOfAHolderThatStoppedStayListed() {
        int stationId = wiring.station().id();
        var holder = setup.createHolder(stationId, exempt("Ehemals befreit"));
        var account = accountOf(holder, "Kasse ehemals befreit");
        var donor = member(stationId, "own-former@test.com", "Fritz", "Former");
        answer(donor, street, "Altweg 2");
        bookOn(account, donor, 1400, donations);
        var receipt = own.issue(session(donor), holder.id(), YEAR, null);
        bookOn(account, donor, 600, donations);
        holders.update(holder.id(), new HolderDraft("Ehemals befreit", null, null, null, null, null, null, null, null));

        var year = yearOf(own.donations(session(donor)).donors());

        assertEquals(holder.id(), year.holderId());
        assertEquals(
                List.of(receipt.id()),
                year.receipts().stream().map(found -> found.id()).toList());
        assertFalse(year.canIssue());
        assertEquals(FinanceReceiptBlocker.RECEIPTS_NOT_ALLOWED, year.blocker());
        assertEquals(
                receipt.id(),
                guards.requireOwnReceipt(session(donor), receipt.id()).id());
    }

    /** An address is read from text fields only; a date or a number field is refused. */
    @Test
    void addressFieldsAreTextFields() {
        int stationId = wiring.station().id();
        int date = profileFieldRepo
                .create(stationId, "Eintritt", FieldType.DATE, ProfileFieldConfig.empty(), false, false, null)
                .id();
        int number = profileFieldRepo
                .create(stationId, "Hausnummer", FieldType.NUMBER, ProfileFieldConfig.empty(), false, false, null)
                .id();

        assertRefused(
                FinanceRefusal.ADDRESS_FIELD_NOT_HERE,
                () -> categories.saveSettings(stationId, 1, null, List.of(street, date)));
        assertRefused(
                FinanceRefusal.ADDRESS_FIELD_NOT_HERE,
                () -> categories.saveSettings(stationId, 1, null, List.of(number, place)));
        assertEquals(
                List.of(place, street),
                categories
                        .saveSettings(stationId, 1, null, List.of(place, street))
                        .addressFieldIds());
    }

    private static FinanceAccount accountOf(FinanceHolder holder, String name) {
        return setup.createAccount(
                        wiring.station().id(),
                        new AccountDraft(holder.id(), name, AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty())
                .account();
    }

    private static int accountIdOf(StationMember member) {
        return Objects.requireNonNull(member.accountId(), "the member is seeded with an account");
    }

    private static FinanceDonorDonations only(List<FinanceDonorDonations> donors) {
        assertEquals(1, donors.size());
        return donors.getFirst();
    }

    private static FinanceDonationYear yearOf(List<FinanceDonorDonations> donors) {
        return only(donors).years().getFirst();
    }

    private static HolderDraft exempt(String name) {
        return new HolderDraft(
                name,
                "Wachstraße 1\n12345 Musterstadt",
                "12/345/67890",
                "Finanzamt Musterstadt",
                LocalDate.of(2025, 5, 1),
                "die Förderung des Feuerschutzes",
                "Karla Keeper",
                null,
                null);
    }

    private static HolderDraft withTemplate(String name, int templateId) {
        var exempt = exempt(name);
        return new HolderDraft(
                exempt.name(),
                exempt.address(),
                exempt.taxNumber(),
                exempt.taxOffice(),
                exempt.exemptionNoticeDate(),
                exempt.exemptPurposes(),
                exempt.signatory(),
                null,
                templateId);
    }

    private static int template(Wiring at, String name, TemplateFinanceKind kind) {
        var request = TemplateRequestBuilder.letter(name)
                .body(List.of(row(text("{{finance.number}} {{finance.amount}}"))))
                .financeKind(kind)
                .build();
        return at.templates().create(at.owner(), request, 1, true).id();
    }

    private static StationMember member(int stationId, String email, String first, String last) {
        return stationMemberRepo.create(
                stationId, accountRepo.create(email, first, last).id());
    }

    private static void answer(StationMember member, int fieldId, String value) {
        profileFieldRepo.setValue(member.id(), fieldId, StringNode.valueOf(value));
    }

    private static void book(StationMember donor, long cents, FinanceCategory category) {
        bookOn(giro, donor, cents, category);
    }

    private static void bookOn(FinanceAccount account, StationMember donor, long cents, FinanceCategory category) {
        var readable = financeAccess().requireReadable(session(keeper), account.id());
        bookings.create(
                session(keeper),
                readable,
                new BookingDraft(TODAY, cents, category.id(), null, donor.id(), null, "Spende"));
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}

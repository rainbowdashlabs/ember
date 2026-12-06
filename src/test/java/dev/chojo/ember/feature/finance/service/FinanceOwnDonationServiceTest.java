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
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDonationShare;
import dev.chojo.ember.feature.finance.entity.FinanceDonationYear;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDonations;
import dev.chojo.ember.feature.finance.entity.FinanceOwnReceipt;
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
import dev.chojo.ember.feature.station.entity.StationFormat;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.StringNode;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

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
        var plain = setup.createHolder(
                stationId, new HolderDraft("Kasse", null, null, null, null, null, null, null, null, null, null, null));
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

        var listed = own.donations(session(donor));
        var year = listed.years().getFirst();
        assertEquals(1, listed.years().size());
        assertEquals(
                List.of(donor.id()),
                year.shares().stream().map(FinanceDonationShare::memberId).toList());
        assertFalse(year.shares().getFirst().ward());
        assertEquals(YEAR, year.year());
        assertEquals(7500, year.totalCents());
        assertEquals(7500, year.unconfirmedCents());
        assertTrue(year.canIssue());

        var receipt = own.issue(session(donor), association.id(), YEAR);

        assertEquals(FinanceDocumentKind.COLLECTIVE_RECEIPT, receipt.kind());
        assertEquals(7500, receipt.amountCents());
        var document = guards.requireOwnReceipt(session(donor), receipt.id());
        assertEquals(donor.id(), document.memberId());
        assertEquals("Lindenweg 4\n12345 Musterstadt", document.recipientAddress());
        String printed = wiring.textOf(document.documentId());
        assertTrue(printed.contains("Lindenweg 4"));
        assertTrue(
                printed.replaceAll("\\s+", " ").contains("für den letzten Veranlagungszeitraum 2021 bis 2023 nach"),
                printed);
        var after = own.donations(session(donor)).years().getFirst();
        assertFalse(wiring.textOf(document.documentId()).contains("für Doris"));
        assertEquals(0, after.unconfirmedCents());
        assertFalse(after.canIssue());
        assertEquals(FinanceReceiptBlocker.NOTHING_TO_CONFIRM, after.blocker());
        assertEquals(
                List.of(receipt.id()),
                after.receipts().stream().map(found -> found.id()).toList());
        assertRefused(FinanceRefusal.NO_DONATIONS_TO_CONFIRM, () -> own.issue(session(donor), association.id(), YEAR));

        book(donor, 1000, donations);
        profileFieldRepo.deleteValue(donor.id(), street);
        var further = own.issue(session(donor), association.id(), YEAR);

        assertEquals(1000, further.amountCents());
        assertEquals(
                "12345 Musterstadt",
                guards.requireOwnReceipt(session(donor), further.id()).recipientAddress());
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> guards.requireOwnReceipt(session(stranger), further.id()));
    }

    /**
     * A guardian with two children draws one receipt for their own donations and those of both children, with the
     * children's names in the attachment; a child no longer in their care and a stranger's child stay out, nothing is
     * left afterwards, a later donation of a child goes on a further receipt, and the receipts stay on the card once
     * the children have left the guardian's care.
     */
    @Test
    void aGuardianDrawsOneReceiptForTheirOwnAndTheirChildren() {
        int stationId = wiring.station().id();
        var first = member(stationId, "own-first-child@test.com", "Finn", "Erster");
        var second = member(stationId, "own-second-child@test.com", "Mia", "Zweite");
        var formerWard = member(stationId, "own-former-ward@test.com", "Ole", "Ehemals");
        stationMemberRepo.addManager(parent.id(), first.id());
        stationMemberRepo.addManager(parent.id(), second.id());
        stationMemberRepo.addManager(parent.id(), formerWard.id());
        stationMemberRepo.removeManager(parent.id(), formerWard.id());
        answer(parent, street, "Gartenstraße 9");
        answer(parent, place, "12345 Musterstadt");
        book(parent, 1000, donations);
        book(first, 2000, donations);
        book(second, 3000, donations);
        book(formerWard, 4000, donations);
        book(strangersChild, 4500, donations);

        var year = yearOf(own.donations(session(parent)));
        var givers = year.shares().stream().map(FinanceDonationShare::memberId).toList();
        assertTrue(givers.containsAll(List.of(parent.id(), first.id(), second.id())));
        assertEquals(parent.id(), givers.getFirst());
        assertFalse(givers.contains(formerWard.id()));
        assertFalse(givers.contains(strangersChild.id()));
        assertTrue(year.shares().stream()
                .filter(share -> share.memberId() != parent.id())
                .allMatch(FinanceDonationShare::ward));
        assertEquals(
                year.totalCents(),
                year.shares().stream()
                        .mapToLong(FinanceDonationShare::totalCents)
                        .sum());
        assertTrue(year.canIssue());

        long unconfirmed = year.unconfirmedCents();
        var receipt = own.issue(session(parent), association.id(), YEAR);

        assertEquals(unconfirmed, receipt.amountCents());
        var document = guards.requireOwnReceipt(session(parent), receipt.id());
        assertEquals(parent.id(), document.memberId());
        assertEquals("Gartenstraße 9\n12345 Musterstadt", document.recipientAddress());
        String text = wiring.textOf(document.documentId());
        assertTrue(text.contains("für Finn Erster"), text);
        assertTrue(text.contains("für Mia Zweite"), text);
        assertFalse(text.contains("für Paula Parent"), text);
        assertFalse(text.contains("Ole Ehemals"), text);
        var confirmed = new FinanceDocumentRepository().bookingsOf(receipt.id());
        assertEquals(confirmedFor(List.of(parent, first, second)), Set.copyOf(confirmed));
        var after = yearOf(own.donations(session(parent)));
        assertEquals(0, after.unconfirmedCents());
        assertEquals(FinanceReceiptBlocker.NOTHING_TO_CONFIRM, after.blocker());
        assertTrue(after.receipts().stream().anyMatch(found -> found.id() == receipt.id()));
        assertRefused(FinanceRefusal.NO_DONATIONS_TO_CONFIRM, () -> own.issue(session(parent), association.id(), YEAR));

        book(first, 500, donations);
        var further = own.issue(session(parent), association.id(), YEAR);

        assertEquals(500, further.amountCents());
        assertTrue(wiring.textOf(
                        guards.requireOwnReceipt(session(parent), further.id()).documentId())
                .contains("für Finn Erster"));
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> guards.requireOwnReceipt(session(stranger), receipt.id()));

        stationMemberRepo.removeManager(parent.id(), first.id());
        stationMemberRepo.removeManager(parent.id(), second.id());

        var kept = yearOf(own.donations(session(parent))).receipts().stream()
                .map(found -> found.id())
                .toList();
        assertTrue(kept.containsAll(List.of(receipt.id(), further.id())), "receipts stay once the children left care");
    }

    /**
     * A child with two guardians is confirmed once: the first guardian's receipt takes the child's donation along
     * with their own, the second guardian then sees the child's part as confirmed and confirms only their own, no
     * booking is on two receipts, and neither guardian downloads the other's receipt.
     */
    @Test
    void twoGuardiansNeverConfirmAChildTwice() {
        int stationId = wiring.station().id();
        var mother = member(stationId, "own-mother@test.com", "Anna", "Mutter");
        var father = member(stationId, "own-father@test.com", "Bernd", "Vater");
        var kid = member(stationId, "own-kid@test.com", "Lea", "Kind");
        stationMemberRepo.addManager(mother.id(), kid.id());
        stationMemberRepo.addManager(father.id(), kid.id());
        answer(mother, street, "Mutterweg 1");
        answer(father, street, "Vaterweg 2");
        book(mother, 1100, donations);
        book(father, 1200, donations);
        book(kid, 1300, donations);

        var ofMother = own.issue(session(mother), association.id(), YEAR);

        assertEquals(2400, ofMother.amountCents());
        var fatherYear = yearOf(own.donations(session(father)));
        var kidShare = fatherYear.shares().stream()
                .filter(share -> share.memberId() == kid.id())
                .findFirst()
                .orElseThrow();
        assertEquals(1300, kidShare.totalCents());
        assertEquals(0, kidShare.unconfirmedCents());
        assertEquals(1200, fatherYear.unconfirmedCents());
        assertTrue(fatherYear.receipts().isEmpty());
        var ofFather = own.issue(session(father), association.id(), YEAR);
        assertEquals(1200, ofFather.amountCents());
        var stored = new FinanceDocumentRepository();
        var mothers = Set.copyOf(stored.bookingsOf(ofMother.id()));
        var fathers = Set.copyOf(stored.bookingsOf(ofFather.id()));
        assertTrue(mothers.stream().noneMatch(fathers::contains));
        assertEquals(confirmedFor(List.of(mother, father, kid)), union(mothers, fathers));
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> guards.requireOwnReceipt(session(father), ofMother.id()));
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> guards.requireOwnReceipt(session(mother), ofFather.id()));
    }

    /**
     * Two guardians drawing at the same moment still confirm the child's donation once: the lock on the holder's
     * accounts lets one go first, and the other confirms what is left.
     */
    @Test
    void twoGuardiansDrawingAtOnceConfirmEachDonationOnce() throws Exception {
        int stationId = wiring.station().id();
        var one = member(stationId, "own-parallel-one@test.com", "Uwe", "Eins");
        var other = member(stationId, "own-parallel-two@test.com", "Zoe", "Zwei");
        var kid = member(stationId, "own-parallel-kid@test.com", "Tim", "Parallel");
        stationMemberRepo.addManager(one.id(), kid.id());
        stationMemberRepo.addManager(other.id(), kid.id());
        answer(one, street, "Einsweg 1");
        answer(other, street, "Zweiweg 2");
        book(one, 700, donations);
        book(other, 800, donations);
        book(kid, 900, donations);

        var first = CompletableFuture.supplyAsync(() -> own.issue(session(one), association.id(), YEAR));
        var second = CompletableFuture.supplyAsync(() -> own.issue(session(other), association.id(), YEAR));
        var receipts = List.of(first.get(), second.get());

        var stored = new FinanceDocumentRepository();
        var confirmed = receipts.stream()
                .flatMap(receipt -> stored.bookingsOf(receipt.id()).stream())
                .toList();
        assertEquals(confirmed.size(), Set.copyOf(confirmed).size(), "no booking is on two receipts");
        assertEquals(confirmedFor(List.of(one, other, kid)), Set.copyOf(confirmed));
        assertEquals(
                2400,
                receipts.stream().mapToLong(FinanceOwnReceipt::amountCents).sum());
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
        assertEquals(FinanceReceiptBlocker.ADDRESS_MISSING, yearOf(empty).blocker());
        var refused = assertRefused(
                FinanceRefusal.DONOR_ADDRESS_MISSING, () -> own.issue(session(donor), association.id(), YEAR));
        assertEquals(RefusalDetail.text("Straße, Ort"), refused.detail());

        categories.saveSettings(stationId, 1, null, List.of());

        var unset = own.donations(session(donor));
        assertEquals(List.of(), unset.addressFields());
        assertEquals(FinanceReceiptBlocker.ADDRESS_FIELDS_NOT_SET, yearOf(unset).blocker());
        assertRefused(FinanceRefusal.ADDRESS_FIELDS_NOT_SET, () -> own.issue(session(donor), association.id(), YEAR));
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

        var listed = own.donations(session(donor)).years().getFirst();

        assertEquals(bare.id(), listed.holderId());
        assertEquals(FinanceReceiptBlocker.TEMPLATE_MISSING, listed.blocker());
        assertRefused(FinanceRefusal.RECEIPT_TEMPLATE_MISSING, () -> own.issue(session(donor), bare.id(), YEAR));
    }

    /** Money in a category that takes no donation receipts, such as a camp fee, never shows as a donation. */
    @Test
    void aCampFeeIsNoDonation() {
        var donor = member(wiring.station().id(), "own-camper@test.com", "Carl", "Camper");
        answer(donor, street, "Zeltplatz 1");
        book(donor, 12000, camp);

        assertEquals(List.of(), own.donations(session(donor)).years());
        assertRefused(FinanceRefusal.NO_DONATIONS_TO_CONFIRM, () -> own.issue(session(donor), association.id(), YEAR));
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
                yearOf(own.donations(session(donor))).blocker());
        assertRefused(FinanceRefusal.RECEIPT_TEMPLATE_MISSING, () -> own.issue(session(donor), holder.id(), YEAR));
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
                        ExemptionKind.EXEMPTION_NOTICE,
                        complete.exemptionNoticeDate(),
                        complete.exemptionPeriodFrom(),
                        complete.exemptionPeriodTo(),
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
                yearOf(own.donations(session(donor))).blocker());
        var refused = assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_INCOMPLETE, () -> own.issue(session(donor), holder.id(), YEAR));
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
        var receipt = own.issue(session(donor), holder.id(), YEAR);
        bookOn(account, donor, 600, donations);
        holders.update(
                holder.id(),
                new HolderDraft("Ehemals befreit", null, null, null, null, null, null, null, null, null, null, null));

        var year = yearOf(own.donations(session(donor)));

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

    /**
     * A holder whose exemption notice is a day more than five years old today takes no receipt drawn by a member, and
     * the listing shows why; a notice dated exactly five years ago still carries one.
     */
    @Test
    void anExemptionNoticeOlderThanFiveYearsTakesNoReceipt() {
        int stationId = wiring.station().id();
        var today = StationFormat.today(wiring.station());
        var expired = exempt("Abgelaufen");
        var holder = setup.createHolder(
                stationId, withNotice(expired, today.minusYears(5).minusDays(1)));
        var account = accountOf(holder, "Kasse abgelaufen");
        var donor = member(stationId, "own-expired@test.com", "Elke", "Expired");
        answer(donor, street, "Altweg 9");
        bookOn(account, donor, 1600, donations);

        assertEquals(
                FinanceReceiptBlocker.EXEMPTION_EXPIRED,
                yearOf(own.donations(session(donor))).blocker());
        assertRefused(FinanceRefusal.EXEMPTION_NOTICE_EXPIRED, () -> own.issue(session(donor), holder.id(), YEAR));

        setup.updateHolder(holder.id(), withNotice(expired, today.minusYears(5)));

        assertTrue(yearOf(own.donations(session(donor))).canIssue());
        assertEquals(1600, own.issue(session(donor), holder.id(), YEAR).amountCents());
    }

    /**
     * The starter template prints the assessment period of the exemption notice, so a holder without one takes no
     * receipt: the listing shows values missing, and issuing is refused with the period among them.
     */
    @Test
    void aMissingAssessmentPeriodTakesNoReceipt() {
        int stationId = wiring.station().id();
        var full = exempt("Ohne Zeitraum");
        var holder = setup.createHolder(
                stationId,
                new HolderDraft(
                        full.name(),
                        full.address(),
                        full.taxNumber(),
                        full.taxOffice(),
                        ExemptionKind.EXEMPTION_NOTICE,
                        full.exemptionNoticeDate(),
                        null,
                        null,
                        full.exemptPurposes(),
                        full.signatory(),
                        null,
                        null));
        var account = accountOf(holder, "Kasse ohne Zeitraum");
        var donor = member(stationId, "own-no-period@test.com", "Pia", "Period");
        answer(donor, street, "Zeitweg 3");
        bookOn(account, donor, 1700, donations);

        assertEquals(
                FinanceReceiptBlocker.VALUES_MISSING,
                yearOf(own.donations(session(donor))).blocker());
        var refused = assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_INCOMPLETE, () -> own.issue(session(donor), holder.id(), YEAR));
        assertTrue(String.valueOf(refused.detail()).contains("Steuerbegünstigung"), String.valueOf(refused.detail()));
    }

    /**
     * The starter template prints the official sentence for the kind of notice: the annex to a corporation tax
     * assessment with its period, and a finding under § 60a AO with the purposes of the statutes.
     */
    @Test
    void eachKindOfNoticePrintsItsSentence() {
        int stationId = wiring.station().id();
        var annex = setup.createHolder(stationId, withKind(exempt("Mit Anlage"), ExemptionKind.TAX_ASSESSMENT_ANNEX));
        var finding = setup.createHolder(stationId, finding("Mit Feststellung", LocalDate.of(2025, 5, 1)));
        var donor = member(stationId, "own-kinds@test.com", "Kai", "Kinds");
        answer(donor, street, "Artweg 5");
        bookOn(accountOf(annex, "Kasse Anlage"), donor, 1800, donations);
        bookOn(accountOf(finding, "Kasse Feststellung"), donor, 1900, donations);

        String ofAnnex = printed(own.issue(session(donor), annex.id(), YEAR).id(), donor);
        String ofFinding = printed(own.issue(session(donor), finding.id(), YEAR).id(), donor);

        assertTrue(
                ofAnnex.contains(
                        "nach der Anlage zum Körperschaftsteuerbescheid des Finanzamtes Finanzamt Musterstadt"),
                ofAnnex);
        assertTrue(ofAnnex.contains("für den letzten Veranlagungszeitraum 2021 bis 2023 nach"), ofAnnex);
        assertTrue(
                ofFinding.contains("mit Bescheid vom 01.05.2025 nach § 60a AO gesondert festgestellt. Wir fördern nach "
                        + "unserer Satzung die Förderung des Feuerschutzes."),
                ofFinding);
        assertFalse(ofFinding.contains("Veranlagungszeitraum"), ofFinding);
    }

    /**
     * A finding under § 60a AO carries a receipt a member draws for three years: a day past three years the listing
     * shows the notice as too old and issuing is refused, exactly three years old it still carries one.
     */
    @Test
    void aFindingCarriesOwnReceiptsForThreeYears() {
        int stationId = wiring.station().id();
        var today = StationFormat.today(wiring.station());
        var holder = setup.createHolder(
                stationId, finding("Feststellung alt", today.minusYears(3).minusDays(1)));
        var donor = member(stationId, "own-finding@test.com", "Fiona", "Finding");
        answer(donor, street, "Gründungsweg 1");
        bookOn(accountOf(holder, "Kasse Feststellung alt"), donor, 2100, donations);

        assertEquals(
                FinanceReceiptBlocker.EXEMPTION_EXPIRED,
                yearOf(own.donations(session(donor))).blocker());
        assertRefused(FinanceRefusal.EXEMPTION_NOTICE_EXPIRED, () -> own.issue(session(donor), holder.id(), YEAR));

        setup.updateHolder(holder.id(), finding("Feststellung alt", today.minusYears(3)));

        assertTrue(yearOf(own.donations(session(donor))).canIssue());
        assertEquals(2100, own.issue(session(donor), holder.id(), YEAR).amountCents());
    }

    private static String printed(int receiptId, StationMember donor) {
        var document = guards.requireOwnReceipt(session(donor), receiptId);
        return wiring.textOf(document.documentId()).replaceAll("\\s+", " ");
    }

    private static HolderDraft finding(String name, LocalDate notice) {
        var draft = exempt(name);
        return new HolderDraft(
                draft.name(),
                draft.address(),
                draft.taxNumber(),
                draft.taxOffice(),
                ExemptionKind.SEPARATE_FINDING_60A,
                notice,
                null,
                null,
                draft.exemptPurposes(),
                draft.signatory(),
                null,
                null);
    }

    private static HolderDraft withKind(HolderDraft draft, ExemptionKind kind) {
        return new HolderDraft(
                draft.name(),
                draft.address(),
                draft.taxNumber(),
                draft.taxOffice(),
                kind,
                draft.exemptionNoticeDate(),
                draft.exemptionPeriodFrom(),
                draft.exemptionPeriodTo(),
                draft.exemptPurposes(),
                draft.signatory(),
                draft.vatNote(),
                draft.receiptTemplateId());
    }

    private static HolderDraft withNotice(HolderDraft draft, LocalDate notice) {
        return new HolderDraft(
                draft.name(),
                draft.address(),
                draft.taxNumber(),
                draft.taxOffice(),
                ExemptionKind.EXEMPTION_NOTICE,
                notice,
                draft.exemptionPeriodFrom(),
                draft.exemptionPeriodTo(),
                draft.exemptPurposes(),
                draft.signatory(),
                draft.vatNote(),
                draft.receiptTemplateId());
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

    private static FinanceDonationYear yearOf(FinanceOwnDonations donations) {
        assertEquals(1, donations.years().size());
        return donations.years().getFirst();
    }

    private static HolderDraft exempt(String name) {
        return new HolderDraft(
                name,
                "Wachstraße 1\n12345 Musterstadt",
                "12/345/67890",
                "Finanzamt Musterstadt",
                ExemptionKind.EXEMPTION_NOTICE,
                LocalDate.of(2025, 5, 1),
                2021,
                2023,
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
                ExemptionKind.EXEMPTION_NOTICE,
                exempt.exemptionNoticeDate(),
                exempt.exemptionPeriodFrom(),
                exempt.exemptionPeriodTo(),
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

    private static Set<Integer> confirmedFor(List<StationMember> givers) {
        var ids = givers.stream().map(StationMember::id).collect(Collectors.toSet());
        return new FinanceBookingRepository()
                .findByAccountAndYear(giro.id(), YEAR, null).stream()
                        .map(line -> line.booking())
                        .filter(booking -> booking.memberId() != null && ids.contains(booking.memberId()))
                        .filter(booking -> booking.categoryId() != null && booking.categoryId() == donations.id())
                        .map(booking -> booking.id())
                        .collect(Collectors.toSet());
    }

    private static Set<Integer> union(Set<Integer> first, Set<Integer> second) {
        var all = new HashSet<>(first);
        all.addAll(second);
        return all;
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

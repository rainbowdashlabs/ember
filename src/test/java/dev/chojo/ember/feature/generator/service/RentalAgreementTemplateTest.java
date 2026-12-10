/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.generator.entity.MemberView;
import dev.chojo.ember.feature.generator.entity.Placeholder;
import dev.chojo.ember.feature.generator.entity.PlaceholderCategory;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.entity.TemplateSort;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.owner.Owner;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.letter;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.row;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.signature;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Templates of rental agreements: a station's own, never offered for members, the only templates besides invoices
 * that print the values of a loan, and set up by whoever edits templates, as many as the station wants.
 */
class RentalAgreementTemplateTest extends GeneratorTestBase {
    private static Wiring wiring;
    private static StationMember editor;
    private static Owner.Association association;

    @BeforeAll
    static void setup() {
        wiring = wire("Mietvertrag Wache");
        editor = wiring.member("rental-template@test.com", "Nora", "Fülling");
        association = new Owner.Association(
                clusterService.create("Mietvertrag Verband", null).id());
    }

    /** A station's catalogue holds the values of a loan under their own category; an association's holds none. */
    @Test
    void theValuesOfALoanAreAStationsOnly() {
        var ofStation = wiring.templates().catalogue(wiring.owner()).placeholders();
        var borrower = ofStation.stream()
                .filter(placeholder -> placeholder.key().equals("loan.borrowerName"))
                .findFirst()
                .orElseThrow();
        assertEquals(PlaceholderCategory.LOAN, borrower.category());
        assertEquals(List.of("Ausleihe", "Name der ausleihenden Person"), borrower.path());
        assertTrue(keys(ofStation)
                .containsAll(List.of(
                        "loan.billingAddress",
                        "loan.phone",
                        "loan.dateFrom",
                        "loan.dateTo",
                        "loan.period",
                        "loan.occasion",
                        "loan.lines",
                        "loan.pieces",
                        "loan.lender")));

        var ofAssociation = wiring.templates().catalogue(association).placeholders();
        assertTrue(ofAssociation.stream().noneMatch(placeholder -> placeholder.category() == PlaceholderCategory.LOAN));
    }

    /** Only a rental agreement and an invoice print the values of a loan, in their text or in a shared edge. */
    @Test
    void onlyARentalAgreementOrAnInvoicePrintsALoan() {
        var owner = wiring.owner();
        var memberDocument =
                letter("Bescheinigung Ausleihe", "{{loan.borrowerName}}").build();
        refused(FederationRefusal.LENDING_LOAN_VALUES_OUTSIDE, () -> wiring.templates()
                .create(owner, memberDocument, editor.id()));
        var receipt = letter("Spende Ausleihe", "{{loan.borrowerName}}")
                .financeKind(TemplateFinanceKind.DONATION_RECEIPT)
                .build();
        refused(FederationRefusal.LENDING_LOAN_VALUES_OUTSIDE, () -> wiring.templates()
                .create(owner, receipt, editor.id(), true));

        var agreement = wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Text", "{{loan.borrowerName}} {{loan.period}} {{loan.lines}}")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id());
        assertEquals(TemplateFinanceKind.RENTAL_AGREEMENT, agreement.financeKind());
        var invoice = wiring.templates()
                .create(
                        owner,
                        letter("Rechnung Ausleihe", "{{finance.number}} {{loan.period}}")
                                .financeKind(TemplateFinanceKind.INVOICE)
                                .build(),
                        editor.id(),
                        true);
        assertEquals(TemplateFinanceKind.INVOICE, invoice.financeKind());
        wiring.templates().setArchived(owner, invoice.id(), true, editor.id(), true);
    }

    /**
     * A rental agreement is about no member: a station's own template, never for self service or appointments, and
     * without the finance values. It is named after its borrower where it sets no file name of its own.
     */
    @Test
    void aRentalAgreementIsAStationsAndAboutNoMember() {
        var owner = wiring.owner();
        refused(FederationRefusal.LENDING_AGREEMENT_TEMPLATE_FOR_MEMBERS, () -> wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Selbst", "x")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .selfService(true)
                                .build(),
                        editor.id()));
        refused(FederationRefusal.LENDING_AGREEMENT_TEMPLATE_FOR_MEMBERS, () -> wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Termin", "x")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .forAppointments(true)
                                .build(),
                        editor.id()));
        refused(FederationRefusal.LENDING_AGREEMENT_TEMPLATE_OF_ASSOCIATION, () -> wiring.templates()
                .create(
                        association,
                        letter("Mietvertrag Verband", "x")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        Objects.requireNonNull(editor.accountId())));
        refused(FinanceRefusal.FINANCE_VALUES_OUTSIDE, () -> wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Betrag", "{{finance.amount}}")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id()));

        var named = wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Name", "x")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id());
        assertEquals("Mietvertrag Name {{loan.borrowerName}} {{today}}", named.fileNamePattern());
    }

    /**
     * Whoever edits templates sets up rental agreements, as many as they like, and makes a member's template one; a
     * finance template stays out of their reach, and so does turning a rental agreement into one.
     */
    @Test
    void anEditorSetsUpAnyNumberOfRentalAgreementsButNoFinanceKind() {
        var owner = wiring.owner();
        var first = wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Eins", "x")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id());
        var second = wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Zwei", "x")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id());
        assertFalse(first.id() == second.id());

        var member =
                wiring.templates().create(owner, letter("Wird Mietvertrag", "x").build(), editor.id());
        var turned = wiring.templates()
                .update(
                        owner,
                        member.id(),
                        letter("Wird Mietvertrag", "x")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id());
        assertEquals(TemplateFinanceKind.RENTAL_AGREEMENT, turned.financeKind());

        refused(FinanceRefusal.FINANCE_TEMPLATE_KIND_NOT_YOURS, () -> wiring.templates()
                .update(
                        owner,
                        first.id(),
                        letter("Mietvertrag Eins", "x")
                                .financeKind(TemplateFinanceKind.INVOICE)
                                .build(),
                        editor.id()));
    }

    /** A rental agreement is meant for no member, so neither a manager's list nor a member's fit offers it. */
    @Test
    void aRentalAgreementIsOfferedForNoMember() {
        var owner = wiring.owner();
        var lena = wiring.member("rental-lena@test.com", "Lena", "Muster");
        var agreement = wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Liste", "x")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id());
        var everything = new TemplateQuery(null, null, null, TemplateSort.NAME, 0, TemplateQuery.MAX_SIZE);

        var listed = wiring.generation().usable(owner, everything, null).items().stream()
                .map(DocumentTemplateService.DocumentTemplateSummary::id)
                .toList();
        assertFalse(listed.contains(agreement.id()));
        var template = wiring.templates().requireInUse(wiring.station().id(), agreement.id());
        assertFalse(wiring.templates().fitFor(wiring.station().id(), lena.id()).meantFor(template, lena.id()));
    }

    /**
     * The borrower signs a rental agreement beside the issuer and nowhere else: a member's template asks no borrower,
     * and a rental agreement asks no member or guardian.
     */
    @Test
    void theBorrowerSignsRentalAgreementsOnly() {
        var owner = wiring.owner();
        refused(FederationRefusal.LENDING_AGREEMENT_SIGNERS, () -> wiring.templates()
                .create(
                        owner,
                        letter("Bescheinigung Mieter")
                                .body(List.of(row(signature(SignatureRole.BORROWER, "Mieter"))))
                                .build(),
                        editor.id()));
        refused(FederationRefusal.LENDING_AGREEMENT_SIGNERS, () -> wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Mitglied")
                                .body(List.of(row(signature(SignatureRole.PARTICIPANT, "Mitglied"))))
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id()));

        var agreement = wiring.templates()
                .create(
                        owner,
                        letter("Mietvertrag Unterschrift")
                                .body(List.of(
                                        row(signature(SignatureRole.BORROWER, "Mieter")),
                                        row(signature(SignatureRole.ISSUER, "Organisation"))))
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        editor.id());
        var template = wiring.templates().requireInUse(wiring.station().id(), agreement.id());
        assertTrue(wiring.generator().sourceOf(template).asksBorrowerToSign());
        assertFalse(wiring.generator().sourceOf(template).asksMemberSideToSign(MemberView.EVERYBODY));
    }

    private static List<String> keys(List<Placeholder> placeholders) {
        return placeholders.stream().map(Placeholder::key).toList();
    }
}

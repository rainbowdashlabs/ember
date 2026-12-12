/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.MovableClock;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.generator.entity.DataSubject;
import dev.chojo.ember.feature.generator.entity.DateFormat;
import dev.chojo.ember.feature.generator.entity.DatePreset;
import dev.chojo.ember.feature.generator.entity.DocumentIssuer;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.ExemptionStatement;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.feature.generator.entity.GenerationContext;
import dev.chojo.ember.feature.generator.entity.LoanFacts;
import dev.chojo.ember.feature.generator.entity.PlaceholderContributor;
import dev.chojo.ember.feature.generator.entity.SubjectRole;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.PronounSet;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.BooleanNode;
import tools.jackson.databind.node.StringNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every key of the catalogue filled in for one member: official names, guardians in the order the
 * member page sets, profile answers as exports print them, pronouns from the member's answer to the
 * gender field in the template's language, and what is missing.
 */
class PlaceholderResolverTest extends RepositoryTestBase {
    private static final Instant NOW = Instant.parse("2026-10-02T10:00:00Z");

    private static PlaceholderResolver resolver;
    private static Station station;
    private static StationMember lena;
    private static StationMember max;
    private static StationMember anna;
    private static StationMember bernd;
    private static StationMember manager;
    private static int birthField;
    private static int phoneField;
    private static int consentField;

    @BeforeAll
    static void setup() {
        resolver = newPlaceholderResolver(new MovableClock(NOW));
        station = stationRepo.create("Resolver Wache");
        stationRepo.updateLocation(station.id(), "Dönhoffstr. 31", "10318", "Berlin", "DE", null, null);
        stationRepo.updateNicknamesEnabled(station.id(), true);

        lena = member("lena.resolver@test.com", "Magdalena", "Schmidt");
        stationMemberRepo.setNickname(lena.id(), "Lena", lena.id());
        stationMemberRepo.setJoinDate(lena.id(), LocalDate.of(2024, 10, 1));
        max = member("max.resolver@test.com", "Max", "Weiß");
        anna = member("anna.resolver@test.com", "Anna", "Schmidt");
        bernd = member("bernd.resolver@test.com", "Bernd", "Schmidt");
        manager = member("nora.resolver@test.com", "Nora", "Fülling");
        stationMemberRepo.addManager(bernd.id(), lena.id());
        stationMemberRepo.addManager(anna.id(), lena.id());

        birthField = field("Geburtsdatum", FieldType.BIRTH_DATE, null, null);
        int genderField = field(
                "Geschlecht",
                FieldType.GENDER,
                List.of("männlich", "weiblich", "divers"),
                Map.of(
                        "männlich",
                        Map.of(
                                "de",
                                new PronounSet("er", "ihn", "ihm", "sein", "Herr"),
                                "en",
                                new PronounSet("he", "him", null, "his", "Mr")),
                        "weiblich",
                        Map.of("de", new PronounSet("sie", "sie", "ihr", "ihr", "Frau"))));
        phoneField = field("Telefon", FieldType.TEXT, null, null);
        consentField = field("Fotos erlaubt", FieldType.BOOLEAN, null, null);
        profileFieldRepo.setValue(lena.id(), birthField, StringNode.valueOf("2012-05-17"));
        profileFieldRepo.setValue(lena.id(), genderField, StringNode.valueOf("weiblich"));
        profileFieldRepo.setValue(lena.id(), consentField, BooleanNode.TRUE);
        profileFieldRepo.setValue(anna.id(), phoneField, StringNode.valueOf("030 1234"));
        profileFieldRepo.setValue(anna.id(), genderField, StringNode.valueOf("divers"));
        profileFieldRepo.setValue(max.id(), genderField, StringNode.valueOf("männlich"));
    }

    /**
     * A receipt states what it confirms as the official form names it: a membership fee, a gift of money, or both
     * where a collective receipt holds both; the list of donations names the kind on each line.
     */
    @Test
    void aReceiptNamesTheKindOfWhatItConfirms() {
        var fee = new FinanceFacts.Donation(LocalDate.of(2026, 3, 1), 3000, true);
        var gift = new FinanceFacts.Donation(LocalDate.of(2026, 5, 2), 5000, false);

        assertEquals(
                "Mitgliedsbeitrag", receipt(DocumentLanguage.DE, List.of(fee)).get("finance.receiptKind"));
        var both = receipt(DocumentLanguage.DE, List.of(fee, gift));
        assertEquals("Geldzuwendung/Mitgliedsbeitrag", both.get("finance.receiptKind"));
        assertTrue(both.get("finance.donations").contains("Mitgliedsbeitrag"));
        assertTrue(both.get("finance.donations").contains("Geldzuwendung"));
        assertEquals(
                "Monetary donation", receipt(DocumentLanguage.EN, List.of(gift)).get("finance.receiptKind"));
        assertEquals(
                "Monetary donation/Membership fee",
                receipt(DocumentLanguage.EN, List.of(fee, gift)).get("finance.receiptKind"));
    }

    /**
     * The list of donations adds whom a line was given for only where it is not the receipt's donor, such as a child
     * of the guardian who is the donor; a list without such lines keeps its shape.
     */
    @Test
    void aDonationGivenForAChildShowsTheChild() {
        var own = new FinanceFacts.Donation(LocalDate.of(2026, 3, 1), 5000, false);
        var forChild = new FinanceFacts.Donation(LocalDate.of(2026, 4, 1), 3000, true, "Kim Kind");

        var lines = receipt(DocumentLanguage.DE, List.of(own, forChild))
                .get("finance.donations")
                .split("\n");
        var plain = receipt(DocumentLanguage.DE, List.of(own)).get("finance.donations");

        assertEquals(2, lines.length);
        assertFalse(lines[0].contains("für"), lines[0]);
        assertTrue(lines[1].endsWith("  für Kim Kind"), lines[1]);
        assertTrue(lines[1].startsWith("01.04.2026  Mitgliedsbeitrag  "), lines[1]);
        assertEquals(lines[0], plain);
        assertTrue(receipt(DocumentLanguage.EN, List.of(forChild))
                .get("finance.donations")
                .endsWith("  for Kim Kind"));
    }

    /**
     * An invoice prints its net total, its VAT per rate above zero with the net amount it is due on, its gross total,
     * which is also its amount, and its positions as plain text, one line each with the quantity in the template's
     * language. An invoice without VAT prints its VAT as an empty value rather than a missing one.
     */
    @Test
    void anInvoicePrintsItsPositionsAndTotals() {
        var invoice = new FinanceFacts.Invoice(
                List.of(
                        new FinanceFacts.Position("Saalmiete", new BigDecimal("2.5"), "Tag", 4000, 19, 10000),
                        new FinanceFacts.Position("Getränke", BigDecimal.ONE, null, 1070, 7, 1070),
                        new FinanceFacts.Position("Spende", BigDecimal.ONE, null, 500, 0, 500)),
                List.of(
                        new FinanceFacts.Vat(0, 500, 0),
                        new FinanceFacts.Vat(7, 1070, 75),
                        new FinanceFacts.Vat(19, 10000, 1900)),
                11570,
                1975,
                13545);

        var german = invoice(DocumentLanguage.DE, invoice);
        assertEquals("115,70 €", german.get("finance.netAmount"));
        assertEquals("135,45 €", german.get("finance.grossAmount"));
        assertEquals("135,45 €", german.get("finance.amount"));
        assertEquals("7 % USt. auf 10,70 €: 0,75 €\n19 % USt. auf 100,00 €: 19,00 €", german.get("finance.vatAmounts"));
        var lines = german.get("finance.positions").split("\n");
        assertEquals(3, lines.length);
        assertEquals("1. Saalmiete  2,5 Tag × 40,00 €  19 %  100,00 €", lines[0]);
        assertEquals("2. Getränke  1 × 10,70 €  7 %  10,70 €", lines[1]);
        assertTrue(
                invoice(DocumentLanguage.EN, invoice).get("finance.positions").contains("2.5 Tag"));

        var untaxed = new FinanceFacts.Invoice(
                List.of(new FinanceFacts.Position("Beitrag", BigDecimal.ONE, null, 6000, 0, 6000)),
                List.of(new FinanceFacts.Vat(0, 6000, 0)),
                6000,
                0,
                6000);
        var untaxedValues = invoice(DocumentLanguage.DE, untaxed);
        assertEquals("", untaxedValues.get("finance.vatAmounts"));
        assertEquals("60,00 €", untaxedValues.get("finance.grossAmount"));
    }

    /**
     * The assessment period prints as its first and last year joined in the template's language, as one year where it
     * starts and ends in the same, and as missing where the holder has none.
     */
    @Test
    void theAssessmentPeriodPrintsItsYears() {
        assertEquals("2022 bis 2024", period(DocumentLanguage.DE, 2022, 2024));
        assertEquals("2022 to 2024", period(DocumentLanguage.EN, 2022, 2024));
        assertEquals("2024", period(DocumentLanguage.DE, 2024, 2024));
        assertNull(period(DocumentLanguage.DE, null, null));
    }

    /**
     * The statement of the tax privilege prints the official form's sentence for the kind of notice: the exemption
     * notice and the annex to the corporation tax assessment with the period, a finding under § 60a AO without one.
     * Without a period, the first two are missing; the finding is not.
     */
    @Test
    void theStatementFollowsTheKindOfNotice() {
        assertEquals(
                "Wir sind wegen die Förderung des Feuerschutzes nach dem Freistellungsbescheid des Finanzamtes "
                        + "Musterstadt, StNr. 12/345, vom 01.03.2025 für den letzten Veranlagungszeitraum "
                        + "2021 bis 2023 nach § 5 Abs. 1 Nr. 9 des Körperschaftsteuergesetzes von der "
                        + "Körperschaftsteuer und nach § 3 Nr. 6 des Gewerbesteuergesetzes von der Gewerbesteuer "
                        + "befreit.",
                statement(DocumentLanguage.DE, ExemptionStatement.EXEMPTION_NOTICE, 2021, 2023));
        assertEquals(
                "Wir sind wegen die Förderung des Feuerschutzes nach der Anlage zum Körperschaftsteuerbescheid des "
                        + "Finanzamtes Musterstadt, StNr. 12/345, vom 01.03.2025 für den letzten "
                        + "Veranlagungszeitraum 2023 nach § 5 Abs. 1 Nr. 9 des Körperschaftsteuergesetzes von der "
                        + "Körperschaftsteuer und nach § 3 Nr. 6 des Gewerbesteuergesetzes von der Gewerbesteuer "
                        + "befreit.",
                statement(DocumentLanguage.DE, ExemptionStatement.TAX_ASSESSMENT_ANNEX, 2023, 2023));
        assertEquals(
                "Die Einhaltung der satzungsmäßigen Voraussetzungen nach den §§ 51, 59, 60 und 61 AO wurde vom "
                        + "Finanzamt Musterstadt, StNr. 12/345, mit Bescheid vom 01.03.2025 nach § 60a AO "
                        + "gesondert festgestellt. Wir fördern nach unserer Satzung die Förderung des Feuerschutzes.",
                statement(DocumentLanguage.DE, ExemptionStatement.SEPARATE_FINDING, null, null));
        assertTrue(statement(DocumentLanguage.EN, ExemptionStatement.EXEMPTION_NOTICE, 2021, 2023)
                .contains("for the last assessment period 2021 to 2023"));
        assertNull(statement(DocumentLanguage.DE, ExemptionStatement.EXEMPTION_NOTICE, null, null));
        assertNull(statement(DocumentLanguage.DE, null, 2021, 2023));
    }

    private static @Nullable String statement(
            DocumentLanguage language,
            @Nullable ExemptionStatement kind,
            @Nullable Integer from,
            @Nullable Integer to) {
        var facts = new FinanceFacts(
                "SP-2026-0001",
                LocalDate.of(2026, 10, 2),
                null,
                100,
                "",
                "Max Muster",
                "",
                2026,
                List.of(),
                new FinanceFacts.Issuer(
                        "Verein",
                        "Musterstadt",
                        "12/345",
                        "Musterstadt",
                        kind,
                        LocalDate.of(2025, 3, 1),
                        from,
                        to,
                        "die Förderung des Feuerschutzes",
                        null,
                        null),
                null,
                null,
                null);
        return resolver.forFinance(
                        station.id(),
                        Set.of("finance.exemptionStatement"),
                        language,
                        GenerationContext.forFinance(manager.id(), DocumentIssuer.NONE, facts))
                .values()
                .get("finance.exemptionStatement");
    }

    private static @Nullable String period(DocumentLanguage language, @Nullable Integer from, @Nullable Integer to) {
        var facts = new FinanceFacts(
                "SP-2026-0001",
                LocalDate.of(2026, 10, 2),
                null,
                100,
                "",
                "Max Muster",
                "",
                2026,
                List.of(),
                new FinanceFacts.Issuer("Verein", "Musterstadt", null, null, null, null, from, to, null, null, null),
                null,
                null,
                null);
        return resolver.forFinance(
                        station.id(),
                        Set.of("finance.exemptionPeriod"),
                        language,
                        GenerationContext.forFinance(manager.id(), DocumentIssuer.NONE, facts))
                .values()
                .get("finance.exemptionPeriod");
    }

    /**
     * A rental agreement prints the loan: the borrower, the days one by one and as a period in the template's
     * language, the lines and the pieces one per line, and the lending organisation as a block of its name and address.
     */
    @Test
    void aRentalAgreementPrintsTheLoan() {
        var facts = new LoanFacts(
                "Kegelclub Musterstadt",
                "Hauptstr. 1, 12345 Musterstadt",
                "0171 1234",
                LocalDate.of(2026, 10, 3),
                LocalDate.of(2026, 10, 5),
                "Sommerfest",
                List.of(new LoanFacts.Line("Bierbank", 4), new LoanFacts.Line("Zelt", 1)),
                List.of(new LoanFacts.Piece("Zelt groß", "Z-01"), new LoanFacts.Piece("Bierbank", null)));
        var keys = new LinkedHashSet<>(List.of(
                "loan.borrowerName",
                "loan.billingAddress",
                "loan.phone",
                "loan.dateFrom",
                "loan.dateTo|long",
                "loan.period",
                "loan.occasion",
                "loan.lines",
                "loan.pieces",
                "loan.lender",
                "station.name",
                "issuer.fullName"));

        var resolved = resolver.forLoan(
                station.id(),
                keys,
                DocumentLanguage.DE,
                GenerationContext.forLoan(manager.id(), DocumentIssuer.ofTemplate(manager.id(), "Gerätewart"), facts));

        var values = resolved.values();
        assertEquals("Kegelclub Musterstadt", values.get("loan.borrowerName"));
        assertEquals("Hauptstr. 1, 12345 Musterstadt", values.get("loan.billingAddress"));
        assertEquals("0171 1234", values.get("loan.phone"));
        assertEquals("03.10.2026", values.get("loan.dateFrom"));
        assertEquals("5. Oktober 2026", values.get("loan.dateTo|long"));
        assertEquals("03.10.2026 bis 05.10.2026", values.get("loan.period"));
        assertEquals("Sommerfest", values.get("loan.occasion"));
        assertEquals("4 × Bierbank\n1 × Zelt", values.get("loan.lines"));
        assertEquals("Zelt groß (Z-01)\nBierbank", values.get("loan.pieces"));
        assertEquals("Resolver Wache\nDönhoffstr. 31\n10318 Berlin", values.get("loan.lender"));
        assertEquals("Resolver Wache", values.get("station.name"));
        assertEquals("Nora Fülling", values.get("issuer.fullName"));
        assertTrue(resolved.missing().isEmpty());
        assertTrue(resolved.subjects().isEmpty());
    }

    /**
     * What a borrower left out prints empty where it may: no phone number, no occasion, no piece set aside yet. A
     * billing address the loan does not have is missing, and so is any value of a member.
     */
    @Test
    void aLoanPrintsWhatItLeftOutEmptyButMissesTheBillingAddressAndTheMember() {
        var facts = new LoanFacts(
                "Erika Gast",
                null,
                null,
                LocalDate.of(2026, 10, 3),
                LocalDate.of(2026, 10, 3),
                "",
                List.of(new LoanFacts.Line("Bierbank", 2)),
                List.of());
        var resolved = resolver.forLoan(
                station.id(),
                Set.of(
                        "loan.phone",
                        "loan.occasion",
                        "loan.pieces",
                        "loan.period",
                        "loan.billingAddress",
                        "member.fullName",
                        "finance.number"),
                DocumentLanguage.EN,
                GenerationContext.forLoan(null, DocumentIssuer.NONE, facts));

        assertEquals("", resolved.values().get("loan.phone"));
        assertEquals("", resolved.values().get("loan.occasion"));
        assertEquals("", resolved.values().get("loan.pieces"));
        assertEquals("03.10.2026", resolved.values().get("loan.period"));
        assertEquals(
                Set.of("loan.billingAddress", "member.fullName", "finance.number"), Set.copyOf(resolved.missing()));
    }

    /**
     * An invoice issued for a loan prints the loan's values beside its own, from its context or from the feature that
     * issues it; any other invoice, drawn from the same template, prints them empty rather than missing them.
     */
    @Test
    void anInvoicePrintsTheLoanOnlyWhereItIsIssuedForOne() {
        var facts = new FinanceFacts(
                "RE-2026-0002",
                LocalDate.of(2026, 10, 2),
                LocalDate.of(2026, 10, 16),
                1000,
                "Miete",
                "Kegelclub",
                "",
                null,
                List.of(),
                new FinanceFacts.Issuer("Verein", "Musterstadt", null, null, null, null, null, null, null, null, null),
                null,
                null,
                null);
        var loan = new LoanFacts(
                "Kegelclub",
                null,
                null,
                LocalDate.of(2026, 10, 3),
                LocalDate.of(2026, 10, 4),
                "",
                List.of(new LoanFacts.Line("Zelt", 1)),
                List.of());
        var keys = Set.of("finance.number", "loan.period", "loan.lines");
        var context = GenerationContext.forFinance(manager.id(), DocumentIssuer.NONE, facts);

        var plain = resolver.forFinance(station.id(), keys, DocumentLanguage.DE, context);
        var forLoan = resolver.forFinance(station.id(), keys, DocumentLanguage.DE, context.withLoan(loan));

        assertEquals("", plain.values().get("loan.period"));
        assertEquals("", plain.values().get("loan.lines"));
        assertTrue(plain.missing().isEmpty());
        PlaceholderContributor contributed =
                (key, language) -> key.equals("loan.lines") ? Optional.of("3 × Bierbank") : Optional.empty();
        var added = resolver.forFinance(station.id(), keys, DocumentLanguage.DE, context, contributed);
        assertEquals("3 × Bierbank", added.values().get("loan.lines"));
        assertEquals("", added.values().get("loan.period"));
        assertTrue(added.missing().isEmpty());
        assertEquals("RE-2026-0002", forLoan.values().get("finance.number"));
        assertEquals("03.10.2026 bis 04.10.2026", forLoan.values().get("loan.period"));
        assertEquals("1 × Zelt", forLoan.values().get("loan.lines"));
    }

    /** A member's document has no loan, so the values of one are missing there. */
    @Test
    void aMemberDocumentMissesTheLoan() {
        var resolved = resolver.resolve(
                station.id(),
                max.id(),
                Set.of("loan.borrowerName", "member.fullName"),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.NONE));

        assertEquals("Max Weiß", resolved.values().get("member.fullName"));
        assertEquals(List.of("loan.borrowerName"), resolved.missing());
    }

    private static Map<String, String> invoice(DocumentLanguage language, FinanceFacts.Invoice invoice) {
        var facts = new FinanceFacts(
                "RE-2026-0001",
                LocalDate.of(2026, 10, 2),
                LocalDate.of(2026, 10, 16),
                invoice.grossCents(),
                "Saalmiete",
                "Kegelclub",
                "",
                null,
                List.of(),
                new FinanceFacts.Issuer("Verein", "Musterstadt", null, null, null, null, null, null, null, null, null),
                null,
                null,
                invoice);
        return resolver.forFinance(
                        station.id(),
                        Set.of(
                                "finance.netAmount",
                                "finance.vatAmounts",
                                "finance.grossAmount",
                                "finance.amount",
                                "finance.positions"),
                        language,
                        GenerationContext.forFinance(manager.id(), DocumentIssuer.NONE, facts))
                .values();
    }

    /**
     * A feature issuing a finance document adds values for the keys the document leaves without one; a key the
     * document fills keeps its own value, and a key nobody knows stays missing.
     */
    @Test
    void aFinanceDocumentTakesTheValuesItsIssuingFeatureAdds() {
        var facts = new FinanceFacts(
                "RE-2026-0002",
                LocalDate.of(2026, 10, 2),
                null,
                100,
                "Saalmiete",
                "Kegelclub",
                "",
                null,
                List.of(),
                new FinanceFacts.Issuer("Verein", "Musterstadt", null, null, null, null, null, null, null, null, null),
                null,
                null,
                null);
        PlaceholderContributor added = (key, language) -> switch (key) {
            case "member.fullName" -> Optional.of(" Gustav Gast ");
            case "finance.number" -> Optional.of("überschrieben");
            default -> Optional.empty();
        };
        var resolved = resolver.forFinance(
                station.id(),
                Set.of("member.fullName", "finance.number", "member.birthDate"),
                DocumentLanguage.DE,
                GenerationContext.forFinance(manager.id(), DocumentIssuer.NONE, facts),
                added);

        assertEquals("Gustav Gast", resolved.values().get("member.fullName"));
        assertEquals("RE-2026-0002", resolved.values().get("finance.number"));
        assertEquals(List.of("member.birthDate"), resolved.missing());
    }

    private static Map<String, String> receipt(DocumentLanguage language, List<FinanceFacts.Donation> donations) {
        var facts = new FinanceFacts(
                "ZB-2026-0001",
                LocalDate.of(2026, 10, 2),
                null,
                donations.stream().mapToLong(FinanceFacts.Donation::amountCents).sum(),
                "Spende",
                "Max Muster",
                "",
                2026,
                donations,
                new FinanceFacts.Issuer("Verein", "Musterstadt", null, null, null, null, null, null, null, null, null),
                null,
                null,
                null);
        return resolver.forFinance(
                        station.id(),
                        Set.of("finance.receiptKind", "finance.donations"),
                        language,
                        GenerationContext.forFinance(manager.id(), DocumentIssuer.NONE, facts))
                .values();
    }

    private static StationMember member(String email, String first, String last) {
        var account = accountRepo.create(email, first, last);
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static int field(
            String name,
            FieldType type,
            @Nullable List<String> options,
            @Nullable Map<String, Map<String, PronounSet>> pronouns) {
        var config = new ProfileFieldConfig(
                null, false, false, options, null, false, null, null, null, null, null, null, null, null, null, null,
                pronouns);
        return profileFieldRepo
                .create(station.id(), name, type, config, false, false, null)
                .id();
    }

    private static Map<String, String> values(StationMember member, DocumentLanguage language, String... keys) {
        return resolver.resolve(
                        station.id(),
                        member.id(),
                        new LinkedHashSet<>(List.of(keys)),
                        language,
                        GenerationContext.by(manager.id(), DocumentIssuer.NONE))
                .values();
    }

    private static Map<String, String> values(StationMember member, String... keys) {
        return values(member, DocumentLanguage.DE, keys);
    }

    @Test
    void namesAreOfficialAndOnlyTheCalledNameReadsTheNickname() {
        var values = values(lena, "member.firstName", "member.lastName", "member.fullName", "member.calledName");

        assertEquals("Magdalena", values.get("member.firstName"));
        assertEquals("Schmidt", values.get("member.lastName"));
        assertEquals("Magdalena Schmidt", values.get("member.fullName"));
        assertEquals("Lena Schmidt", values.get("member.calledName"));
    }

    @Test
    void datesAgeAndMembershipReadAsAPersonWouldWriteThem() {
        var values = values(
                lena,
                "member.birthDate",
                "member.age",
                "member.joinDate",
                "member.userType",
                "today",
                "generatedBy.fullName");

        assertEquals("17.05.2012", values.get("member.birthDate"));
        assertEquals("14", values.get("member.age"));
        assertEquals("01.10.2024", values.get("member.joinDate"));
        assertEquals("Mitglied", values.get("member.userType"));
        assertEquals("02.10.2026", values.get("today"));
        assertEquals("Nora Fülling", values.get("generatedBy.fullName"));
    }

    /**
     * The mail address is the one of the member's account; a member without an account, or whose account
     * only stands in for an address, has none and the value is missing.
     */
    @Test
    void theMailAddressIsTheAccountsWhereMailReachesIt() {
        var withoutAccount = stationMemberRepo.createWithoutAccount(station.id(), "Ohne Konto");
        var standIn = member("kind.resolver@schmidt.local", "Kind", "Schmidt");

        assertEquals("lena.resolver@test.com", values(lena, "member.email").get("member.email"));
        for (var member : List.of(withoutAccount, standIn)) {
            var resolved = resolver.resolve(
                    station.id(),
                    member.id(),
                    Set.of("member.email"),
                    DocumentLanguage.DE,
                    GenerationContext.by(manager.id(), DocumentIssuer.NONE));
            assertEquals(List.of("member.email"), resolved.missing(), member.displayName());
        }
        var batch = resolver.batch(List.of(lena.id(), max.id()));
        assertEquals(
                "max.resolver@test.com",
                batch.resolve(
                                station.id(),
                                max.id(),
                                Set.of("member.email"),
                                DocumentLanguage.DE,
                                GenerationContext.by(manager.id(), DocumentIssuer.NONE))
                        .values()
                        .get("member.email"));
    }

    /** A ready-made format prints the date in the template's language. */
    @Test
    void aFormatPrintsInTheTemplatesLanguage() {
        var german = values(lena, "today|long", "member.joinDate|monthYear");
        var english = values(lena, DocumentLanguage.EN, "today|long", "member.joinDate|monthYear");

        assertEquals("2. Oktober 2026", german.get("today|long"));
        assertEquals("Oktober 2024", german.get("member.joinDate|monthYear"));
        assertEquals("October 2, 2026", english.get("today|long"));
        assertEquals("October 2024", english.get("member.joinDate|monthYear"));
    }

    @Test
    void everyReadyMadeFormatPrintsInTheTemplatesLanguage() {
        var keys = Arrays.stream(DatePreset.values())
                .filter(preset -> !DateFormat.of(preset).readsClock())
                .map(preset -> "today|" + preset.written())
                .toArray(String[]::new);

        assertEquals(
                List.of(
                        "02.10.2026",
                        "2. Oktober 2026",
                        "2. Okt. 2026",
                        "Oktober 2026",
                        "2026",
                        "Freitag, 2. Oktober 2026"),
                List.copyOf(values(lena, keys).values()));
        assertEquals(
                List.of(
                        "02.10.2026",
                        "October 2, 2026",
                        "Oct 2, 2026",
                        "October 2026",
                        "2026",
                        "Friday, October 2, 2026"),
                List.copyOf(values(lena, DocumentLanguage.EN, keys).values()));
    }

    @Test
    void anOwnFormatPrintsItsTokensWithWordsInTheTemplatesLanguage() {
        String key = "member.birthDate|TTT, T.M.JJ / TT.MM.JJJJ - MMM MMMM";

        assertEquals("Do., 17.5.12 / 17.05.2012 - Mai Mai", values(lena, key).get(key));
        assertEquals(
                "Thu, 17.5.12 / 17.05.2012 - May May",
                values(lena, DocumentLanguage.EN, key).get(key));
    }

    @Test
    void anAnswerOfADateTypeTakesAFormatAndOtherValuesDoNot() {
        String birth = "profile." + birthField + "|long";
        String name = "member.firstName|long";

        var resolved = resolver.resolve(
                station.id(),
                lena.id(),
                new LinkedHashSet<>(List.of(birth, name, "member.birthDate|hh:mm")),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.NONE));

        assertEquals("17. Mai 2012", resolved.values().get(birth));
        assertEquals(List.of(name, "member.birthDate|hh:mm"), resolved.missing());
    }

    @Test
    void theTimesOfAnAppointmentTakeTheFormatsWithATimeOfDay() {
        var event = new GenerationContext.EventFacts(
                "Berlin Marathon",
                Instant.parse("2026-09-27T07:00:00Z"),
                Instant.parse("2026-09-27T14:00:00Z"),
                null,
                null);

        var values = resolver.resolve(
                        station.id(),
                        lena.id(),
                        new LinkedHashSet<>(List.of("event.start|time", "event.end|weekday", "event.end|T.M. h:mm")),
                        DocumentLanguage.DE,
                        new GenerationContext(manager.id(), event, DocumentIssuer.NONE))
                .values();

        assertEquals("09:00", values.get("event.start|time"));
        assertEquals("Sonntag, 27. September 2026", values.get("event.end|weekday"));
        assertEquals("27.9. 16:00", values.get("event.end|T.M. h:mm"));
    }

    @Test
    void profileAnswersAreWrittenAsExportsWriteThem() {
        var values = values(lena, "profile." + consentField, "guardian2.profile." + phoneField);

        assertEquals("Ja", values.get("profile." + consentField));
        assertEquals("030 1234", values.get("guardian2.profile." + phoneField));
    }

    @Test
    void theStationIsTheStationThatFilesTheDocument() {
        var values = values(lena, "station.name", "station.address", "station.postalCode", "station.city");

        assertEquals(
                Map.of(
                        "station.name", "Resolver Wache",
                        "station.address", "Dönhoffstr. 31",
                        "station.postalCode", "10318",
                        "station.city", "Berlin"),
                values);
    }

    /** The guardian linked first is first, until the order is changed on the member page. */
    @Test
    void guardiansFollowTheirOrder() {
        var values = values(lena, "guardian1.fullName", "guardian2.firstName", "guardian2.lastName");

        assertEquals("Bernd Schmidt", values.get("guardian1.fullName"));
        assertEquals("Anna", values.get("guardian2.firstName"));
        assertEquals("Schmidt", values.get("guardian2.lastName"));
    }

    @Test
    void pronounsFollowTheGenderAnswerWithTheirEndingAndFallBackToTheName() {
        var her = values(lena, "pronoun.subject", "pronoun.dative", "pronoun.subject.start", "pronoun.possessive.e");
        var him = values(max, "pronoun.object", "pronoun.possessive.en", "pronoun.possessive.start");
        var named = values(anna, "pronoun.subject", "pronoun.possessive.en");
        var noAnswer = values(bernd, "pronoun.possessive");

        assertEquals(
                Map.of(
                        "pronoun.subject", "sie",
                        "pronoun.dative", "ihr",
                        "pronoun.subject.start", "Sie",
                        "pronoun.possessive.e", "ihre"),
                her);
        assertEquals(
                Map.of("pronoun.object", "ihn", "pronoun.possessive.en", "seinen", "pronoun.possessive.start", "Sein"),
                him);
        assertEquals(Map.of("pronoun.subject", "Anna", "pronoun.possessive.en", "Annas"), named);
        assertEquals("Bernds", noAnswer.get("pronoun.possessive"));
    }

    @Test
    void theTemplatesLanguagePicksThePronounsAndALanguageWithoutThemUsesTheName() {
        var him = values(max, DocumentLanguage.EN, "pronoun.subject.start", "pronoun.dative", "pronoun.possessive");
        var her = values(lena, DocumentLanguage.EN, "pronoun.subject", "pronoun.possessive");

        assertEquals(Map.of("pronoun.subject.start", "He", "pronoun.dative", "him", "pronoun.possessive", "his"), him);
        assertEquals(Map.of("pronoun.subject", "Magdalena", "pronoun.possessive", "Magdalena's"), her);
    }

    @Test
    void whatIsNotKnownIsReportedMissingInTemplateOrder() {
        var resolved = resolver.resolve(
                station.id(),
                max.id(),
                new LinkedHashSet<>(
                        List.of("member.firstName", "member.birthDate", "guardian1.fullName", "event.name")),
                DocumentLanguage.DE,
                GenerationContext.NOBODY);

        assertEquals(List.of("member.birthDate", "guardian1.fullName", "event.name"), resolved.missing());
        assertFalse(resolved.complete());
        assertFalse(resolved.values().containsKey("generatedBy.fullName"));
    }

    @Test
    void anAppointmentFillsItsKeysWhereADocumentIsGeneratedForOne() {
        var event = new GenerationContext.EventFacts(
                "Berlin Marathon",
                Instant.parse("2026-09-27T07:00:00Z"),
                Instant.parse("2026-09-27T14:00:00Z"),
                null,
                null);

        var resolved = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of("event.name", "event.start", "event.location"),
                DocumentLanguage.DE,
                new GenerationContext(manager.id(), event, DocumentIssuer.NONE));

        assertEquals("Berlin Marathon", resolved.values().get("event.name"));
        assertEquals("27.09.2026 09:00", resolved.values().get("event.start"));
        assertEquals(List.of("event.location"), resolved.missing());
    }

    @Test
    void anAppointmentNamesItsVenueAndItsMeetingPointApart() {
        var event = new GenerationContext.EventFacts(
                "Sommerfest",
                Instant.parse("2026-07-04T10:00:00Z"),
                Instant.parse("2026-07-04T18:00:00Z"),
                "Festwiese",
                "Gerätehaus");

        var resolved = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of("event.location", "event.meetingPoint"),
                DocumentLanguage.DE,
                new GenerationContext(manager.id(), event, DocumentIssuer.NONE));

        assertEquals("Festwiese", resolved.values().get("event.location"));
        assertEquals("Gerätehaus", resolved.values().get("event.meetingPoint"));
    }

    @Test
    void theIssuerIsNamedOfficiallyWithTheirFunction() {
        var issuer = member("warden.resolver@test.com", "Erika", "Wehr");
        stationMemberRepo.setNickname(issuer.id(), "Eri", issuer.id());

        var resolved = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of("issuer.fullName", "issuer.function"),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.ofTemplate(issuer.id(), "Jugendwartin")));

        assertEquals("Erika Wehr", resolved.values().get("issuer.fullName"));
        assertEquals("Jugendwartin", resolved.values().get("issuer.function"));
        assertTrue(resolved.complete());
    }

    /** Nobody named, a member who left and a member of another station all leave the issuer missing. */
    @Test
    void anIssuerWhoIsNoCurrentMemberIsMissing() {
        var left = member("left.resolver@test.com", "Gerd", "Gegangen");
        stationMemberRepo.setFormer(left.id(), true);
        var elsewhere = stationMemberRepo.create(
                stationRepo.create("Andere Resolver Wache").id(),
                accountRepo
                        .create("elsewhere.resolver@test.com", "Fred", "Fremd")
                        .id());
        var keys = Set.of("issuer.fullName", "issuer.function");

        for (var issuer : List.of(
                DocumentIssuer.NONE,
                DocumentIssuer.ofTemplate(left.id(), null),
                DocumentIssuer.picked(elsewhere.id(), null))) {
            var resolved = resolver.resolve(
                    station.id(), lena.id(), keys, DocumentLanguage.DE, GenerationContext.by(manager.id(), issuer));
            assertTrue(resolved.missing().contains("issuer.fullName"), issuer.toString());
            assertTrue(resolved.missing().contains("issuer.function"), issuer.toString());
        }
    }

    /**
     * Every person a document names has the same values: the member, both guardians, the issuer and whoever creates
     * the document, each from their own data.
     */
    @Test
    void everyPersonHasTheSameValues() {
        var resolved = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of(
                        "member.gender",
                        "member.birthDate",
                        "guardian1.fullName",
                        "guardian2.gender",
                        "guardian2.userType",
                        "issuer.firstName",
                        "issuer.gender",
                        "issuer.email",
                        "generatedBy.fullName",
                        "generatedBy.email"),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.ofTemplate(max.id(), "Kassenwart")));

        var values = resolved.values();
        assertEquals("weiblich", values.get("member.gender"));
        assertEquals("17.05.2012", values.get("member.birthDate"));
        assertEquals("Bernd Schmidt", values.get("guardian1.fullName"));
        assertEquals("divers", values.get("guardian2.gender"));
        assertNotNull(values.get("guardian2.userType"));
        assertEquals("Max", values.get("issuer.firstName"));
        assertEquals("männlich", values.get("issuer.gender"));
        assertEquals("max.resolver@test.com", values.get("issuer.email"));
        assertEquals("Nora Fülling", values.get("generatedBy.fullName"));
        assertEquals("nora.resolver@test.com", values.get("generatedBy.email"));
        assertTrue(resolved.complete(), resolved.missing().toString());
    }

    /**
     * Every person has pronouns and a salutation from their own gender answer; an answer without a salutation, or
     * no answer, leaves it empty without counting as missing, while the other pronouns fall back to the first
     * name. A key without a person is the member's.
     */
    @Test
    void everyPersonHasPronounsAndASalutation() {
        var resolved = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of(
                        "member.pronoun.salutation",
                        "pronoun.subject",
                        "issuer.pronoun.subject.start",
                        "issuer.pronoun.salutation",
                        "guardian2.pronoun.subject",
                        "guardian2.pronoun.salutation",
                        "guardian1.pronoun.salutation"),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.ofTemplate(max.id(), null)));

        var values = resolved.values();
        assertEquals("Frau", values.get("member.pronoun.salutation"));
        assertEquals("sie", values.get("pronoun.subject"));
        assertEquals("Er", values.get("issuer.pronoun.subject.start"));
        assertEquals("Herr", values.get("issuer.pronoun.salutation"));
        assertEquals("Anna", values.get("guardian2.pronoun.subject"));
        assertEquals("", values.get("guardian2.pronoun.salutation"));
        assertEquals("", values.get("guardian1.pronoun.salutation"));
        assertTrue(resolved.complete(), resolved.missing().toString());
    }

    /** The issuer and whoever creates a document are among the people it is about where it reads their values, once. */
    @Test
    void theIssuerAndTheCreatorAreDataSubjectsWhereTheirValuesAreRead() {
        var resolved = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of("member.fullName", "issuer.email", "generatedBy.fullName"),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.ofTemplate(max.id(), null)));
        var self = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of("member.fullName", "generatedBy.fullName"),
                DocumentLanguage.DE,
                GenerationContext.by(lena.id(), DocumentIssuer.NONE));

        assertEquals(
                List.of(
                        new DataSubject(lena.id(), SubjectRole.MEMBER),
                        new DataSubject(max.id(), SubjectRole.ISSUER),
                        new DataSubject(manager.id(), SubjectRole.CREATOR)),
                resolved.subjects());
        assertEquals(List.of(new DataSubject(lena.id(), SubjectRole.MEMBER)), self.subjects());
    }

    /** The issuer's function is stated by the template and reads nobody's data. */
    @Test
    void theIssuersFunctionAloneReadsNobodysData() {
        var resolved = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of("member.fullName", "issuer.function"),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.ofTemplate(max.id(), "Kassenwart")));

        assertEquals(List.of(new DataSubject(lena.id(), SubjectRole.MEMBER)), resolved.subjects());
    }

    /** A guardian is among the people a document is about only where the template reads their data. */
    @Test
    void theDataSubjectsAreTheMemberAndTheGuardiansNamed() {
        var withGuardian = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of("member.fullName", "guardian2.fullName"),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.NONE));
        var withoutGuardian = resolver.resolve(
                station.id(),
                lena.id(),
                Set.of("member.fullName"),
                DocumentLanguage.DE,
                GenerationContext.by(manager.id(), DocumentIssuer.NONE));

        assertEquals(
                List.of(
                        new DataSubject(lena.id(), SubjectRole.MEMBER),
                        new DataSubject(anna.id(), SubjectRole.GUARDIAN)),
                withGuardian.subjects());
        assertEquals(List.of(new DataSubject(lena.id(), SubjectRole.MEMBER)), withoutGuardian.subjects());
    }

    @Test
    void aPreviewWithoutAMemberKnowsTheStationAndTheDay() {
        var values = resolver.withoutMember(
                new Owner.Station(station.id()),
                DocumentLanguage.DE,
                Set.of("station.name", "today", "today|monthYear", "member.fullName", "member.birthDate|long"));

        assertEquals(
                Map.of("station.name", "Resolver Wache", "today", "02.10.2026", "today|monthYear", "Oktober 2026"),
                values);
    }

    @Test
    void theUserTypeIsWrittenInTheStationsWords() {
        stationMemberRepo.setUserType(max.id(), StationUserType.TRIAL);

        assertEquals("Probe", values(max, "member.userType").get("member.userType"));
        stationMemberRepo.setUserType(max.id(), StationUserType.MEMBER);
    }
}

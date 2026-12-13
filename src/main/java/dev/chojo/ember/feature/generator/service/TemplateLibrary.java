/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static dev.chojo.ember.feature.generator.service.LibraryBlocks.empty;
import static dev.chojo.ember.feature.generator.service.LibraryBlocks.letter;
import static dev.chojo.ember.feature.generator.service.LibraryBlocks.loanLines;
import static dev.chojo.ember.feature.generator.service.LibraryBlocks.positions;
import static dev.chojo.ember.feature.generator.service.LibraryBlocks.signature;
import static dev.chojo.ember.feature.generator.service.LibraryBlocks.text;

/**
 * The templates every station may load, fixed in the product: a rental agreement, an invoice, a donation receipt and a
 * collective donation receipt.
 *
 * <p>Nothing writes the library. Loading an entry makes an ordinary template of the station's own, which it changes
 * like any other, so an entry can be loaded again at any time to start over. A change to an entry ships with a
 * release and reaches only the copies loaded after it.
 */
public final class TemplateLibrary {
    /** The key of the rental agreement. */
    public static final String RENTAL_AGREEMENT = "rental-agreement";
    /** The key of the invoice. */
    public static final String INVOICE = "invoice";
    /** The key of the donation receipt for one donation. */
    public static final String DONATION_RECEIPT = "donation-receipt";
    /** The key of the collective donation receipt. */
    public static final String COLLECTIVE_RECEIPT = "collective-receipt";

    private static final String RENTAL_AGREEMENT_PARTIES = """
            ## Mietvertrag

            **Vermieter:** {{loan.lender}}

            **Mieterin oder Mieter:**\\
            {{coalesce(loan.billingAddress, loan.borrowerName)}}

            {{if(loan.phone, concat("Telefon: ", loan.phone))}}

            ### 1. Mietgegenstände

            Vermietet werden die folgenden Gegenstände:""";

    private static final String RENTAL_AGREEMENT_TERMS = """
            ### 2. Mietzeit

            Die Mietzeit umfasst {{loan.period}}.{{if(loan.occasion, concat(" Anlass: ", loan.occasion, "."))}}

            ### 3. Übergabe und Rückgabe

            Die Gegenstände werden zu Beginn der Mietzeit übergeben und am Ende der Mietzeit sauber und vollständig \
            zurückgegeben. Ort und Uhrzeit der Übergabe und der Rückgabe werden vorab vereinbart.

            ### 4. Sorgfalt und Schäden

            Die Mieterin oder der Mieter behandelt die Gegenstände sorgfältig, nutzt sie nur für den vereinbarten Zweck \
            und gibt sie nicht an Dritte weiter. Schäden und Verluste während der Mietzeit werden sofort gemeldet und \
            nach Aufwand ersetzt.

            ### 5. Miete und Zahlung

            Soweit eine Miete vereinbart ist, ergibt sie sich aus der Aufstellung unter 1. Sie wird nach Rechnung \
            gezahlt und ist 14 Tage nach Ausstellung der Rechnung fällig.\
            {{if(loan.deposit, concat(" Die Kaution beträgt ", loan.deposit, ". Sie wird bei der Übergabe \
            hinterlegt und bei vollständiger Rückgabe ohne Schäden zurückgezahlt; für Schäden und Verluste \
            kann sie ganz oder teilweise einbehalten werden."))}}""";

    private static final String INVOICE_ADDRESS = """
            {{finance.recipientName}}\\
            {{finance.recipientAddress}}

            ## Rechnung {{finance.number}}

            Datum: {{finance.date}}

            {{finance.purpose}}""";

    private static final String INVOICE_CLOSING = """
            {{finance.vatNote}}

            Bitte überweisen Sie den Betrag bis zum {{finance.dueDate}} auf das Konto {{finance.iban}} bei der \
            {{finance.bankName}} und geben Sie die Rechnungsnummer {{finance.number}} als Verwendungszweck an.

            {{finance.holderName}}""";

    private static final String DONATION_RECEIPT_TEXT = """
            **Aussteller:** {{finance.holderName}}, {{finance.holderAddress}}

            ## Bestätigung über Zuwendungen {{finance.number}}

            im Sinne des § 10b des Einkommensteuergesetzes an eine der in § 5 Abs. 1 Nr. 9 des \
            Körperschaftsteuergesetzes bezeichneten Körperschaften, Personenvereinigungen oder Vermögensmassen

            **Name und Anschrift des Zuwendenden:**\\
            {{finance.recipientName}}\\
            {{finance.recipientAddress}}

            **Art der Zuwendung:** {{finance.receiptKind}}

            **Betrag der Zuwendung:** {{finance.amount}} ({{finance.amountInWords}})

            **Tag der Zuwendung:** {{finance.donationDate}}

            {{finance.exemptionStatement}}

            Es wird bestätigt, dass die Zuwendung nur für {{finance.exemptPurposes}} verwendet wird.

            Es handelt sich nicht um den Verzicht auf Erstattung von Aufwendungen.

            {{finance.date}}\\
            {{finance.signatory}}

            **Hinweis:** Wer vorsätzlich oder grob fahrlässig eine unrichtige Zuwendungsbestätigung erstellt oder \
            veranlasst, dass Zuwendungen nicht zu den in der Zuwendungsbestätigung angegebenen steuerbegünstigten \
            Zwecken verwendet werden, haftet für die entgangene Steuer (§ 10b Abs. 4 EStG, § 9 Abs. 3 KStG, \
            § 9 Nr. 5 GewStG).

            Diese Bestätigung wird nicht als Nachweis für die steuerliche Berücksichtigung der Zuwendung \
            anerkannt, wenn das Datum des Freistellungsbescheides länger als 5 Jahre bzw. das Datum der \
            Feststellung der Einhaltung der satzungsmäßigen Voraussetzungen nach § 60a Abs. 1 AO länger als \
            3 Jahre seit Ausstellung des Bescheides zurückliegt (§ 63 Abs. 5 AO).""";

    private static final String COLLECTIVE_RECEIPT_TEXT = """
            **Aussteller:** {{finance.holderName}}, {{finance.holderAddress}}

            ## Sammelbestätigung über Geldzuwendungen/Mitgliedsbeiträge {{finance.number}}

            im Sinne des § 10b des Einkommensteuergesetzes an eine der in § 5 Abs. 1 Nr. 9 des \
            Körperschaftsteuergesetzes bezeichneten Körperschaften, Personenvereinigungen oder Vermögensmassen

            **Name und Anschrift des Zuwendenden:**\\
            {{finance.recipientName}}\\
            {{finance.recipientAddress}}

            **Gesamtbetrag der Zuwendung:** {{finance.amount}} ({{finance.amountInWords}})

            **Zeitraum der Sammelbestätigung:** {{finance.year}}

            {{finance.exemptionStatement}}

            Es wird bestätigt, dass die Zuwendung nur für {{finance.exemptPurposes}} verwendet wird.

            Es wird bestätigt, dass es sich nicht um Mitgliedsbeiträge handelt, deren Abzug nach § 10b Abs. 1 des \
            Einkommensteuergesetzes ausgeschlossen ist.

            Es wird bestätigt, dass über die in der Gesamtsumme enthaltenen Zuwendungen keine weiteren \
            Bestätigungen, weder formelle Zuwendungsbestätigungen noch Beitragsquittungen oder Ähnliches \
            ausgestellt wurden und werden.

            Es handelt sich nicht um den Verzicht auf Erstattung von Aufwendungen.

            {{finance.date}}\\
            {{finance.signatory}}

            **Anlage zur Sammelbestätigung**

            {{finance.donations}}

            **Hinweis:** Wer vorsätzlich oder grob fahrlässig eine unrichtige Zuwendungsbestätigung erstellt oder \
            veranlasst, dass Zuwendungen nicht zu den in der Zuwendungsbestätigung angegebenen steuerbegünstigten \
            Zwecken verwendet werden, haftet für die entgangene Steuer (§ 10b Abs. 4 EStG, § 9 Abs. 3 KStG, \
            § 9 Nr. 5 GewStG).

            Diese Bestätigung wird nicht als Nachweis für die steuerliche Berücksichtigung der Zuwendung \
            anerkannt, wenn das Datum des Freistellungsbescheides länger als 5 Jahre bzw. das Datum der \
            Feststellung der Einhaltung der satzungsmäßigen Voraussetzungen nach § 60a Abs. 1 AO länger als \
            3 Jahre seit Ausstellung des Bescheides zurückliegt (§ 63 Abs. 5 AO).""";

    private static final List<LibraryTemplate> ENTRIES = List.of(
            new LibraryTemplate(
                    RENTAL_AGREEMENT,
                    letter(
                            "Mietvertrag",
                            TemplateFinanceKind.RENTAL_AGREEMENT,
                            List.of(
                                    List.of(text(100, RENTAL_AGREEMENT_PARTIES)),
                                    List.of(loanLines()),
                                    List.of(text(100, RENTAL_AGREEMENT_TERMS)),
                                    List.of(
                                            signature(45, SignatureRole.BORROWER, "Mieterin oder Mieter"),
                                            empty(10),
                                            signature(45, SignatureRole.ISSUER, "Vermieter"))))),
            new LibraryTemplate(
                    INVOICE,
                    letter(
                            "Rechnung",
                            TemplateFinanceKind.INVOICE,
                            List.of(
                                    List.of(text(100, INVOICE_ADDRESS)),
                                    List.of(positions()),
                                    List.of(text(100, INVOICE_CLOSING))))),
            new LibraryTemplate(
                    DONATION_RECEIPT,
                    letter(
                            "Zuwendungsbestätigung",
                            TemplateFinanceKind.DONATION_RECEIPT,
                            List.of(List.of(text(100, DONATION_RECEIPT_TEXT))))),
            new LibraryTemplate(
                    COLLECTIVE_RECEIPT,
                    letter(
                            "Sammelbestätigung über Geldzuwendungen",
                            TemplateFinanceKind.COLLECTIVE_RECEIPT,
                            List.of(List.of(text(100, COLLECTIVE_RECEIPT_TEXT))))));

    private TemplateLibrary() {}

    /** @return every entry, in the order the gallery shows them */
    public static List<LibraryTemplate> entries() {
        return ENTRIES;
    }

    /**
     * @param key the entry's key
     * @return the entry, empty where the library has none of that key
     */
    public static Optional<LibraryTemplate> find(String key) {
        return ENTRIES.stream().filter(entry -> entry.key().equals(key)).findFirst();
    }

    /**
     * @param key the key of an entry the library is known to hold
     * @return the entry
     */
    public static LibraryTemplate require(String key) {
        return find(key).orElseThrow(() -> new IllegalArgumentException("The template library has no " + key));
    }

    /**
     * One entry of the library.
     *
     * @param key      what names it in the gallery and in the address it is loaded from
     * @param template the template a station's copy starts as, its name included
     */
    public record LibraryTemplate(String key, DocumentTemplateRequest template) {
        /** @return which document about no member it draws */
        public TemplateFinanceKind financeKind() {
            return Objects.requireNonNull(template.financeKind(), "every library entry has a kind");
        }

        /** @return the name a station's copy starts with */
        public String name() {
            return Objects.requireNonNull(template.name(), "every library entry has a name");
        }
    }
}

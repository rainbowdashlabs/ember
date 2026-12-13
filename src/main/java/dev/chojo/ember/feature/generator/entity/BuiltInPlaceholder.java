/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The placeholders every station has that belong to no person: the station, its association, the appointment, the
 * document, an invoice or a donation receipt, and the function of the issuer.
 *
 * <p>The values of a person, the member, a guardian, the issuer or whoever creates the document, are
 * {@link PersonPlaceholder}s, the same fields for each. The profile questions add theirs on top as
 * {@code profile.<id>}, and the guardians' answers to them as {@code guardian1.profile.<id>} and
 * {@code guardian2.profile.<id>}; an association's questions the same way with {@code associationProfile.<id>}.
 * The pronouns for the member are {@link PronounKey}s.
 *
 * <p>The values of the {@link PlaceholderCategory#FINANCE finance} category are filled only in an invoice or a
 * donation receipt a finance template draws ({@link FinanceFacts}).
 *
 * <p>The values of the {@link PlaceholderCategory#LOAN loan} category are filled only in a document drawn for a loan
 * ({@link LoanFacts}): a rental agreement, or an invoice issued for the loan. An invoice drawn for anything else
 * prints them empty, since the station draws every invoice from one template.
 *
 * <p>A value that holds a date has one key, whatever it prints like: the format is written after a bar
 * ({@link PlaceholderKey}), so the start of an appointment as a long date is {@code event.start|long}.
 */
public enum BuiltInPlaceholder {
    STATION_NAME("station.name", PlaceholderCategory.STATION, "Name der Organisation", "Station name"),
    STATION_ADDRESS("station.address", PlaceholderCategory.STATION, "Straße der Organisation", "Station street"),
    STATION_POSTAL_CODE(
            "station.postalCode", PlaceholderCategory.STATION, "Postleitzahl der Organisation", "Station postal code"),
    STATION_CITY("station.city", PlaceholderCategory.STATION, "Ort der Organisation", "Station city"),
    ASSOCIATION_NAME("association.name", PlaceholderCategory.ASSOCIATION, "Name des Verbands", "Association name"),
    ASSOCIATION_ADDRESS(
            "association.address", PlaceholderCategory.ASSOCIATION, "Anschrift des Verbands", "Association address"),
    EVENT_NAME("event.name", PlaceholderCategory.APPOINTMENT, "Termin", "Appointment"),
    EVENT_START("event.start", PlaceholderCategory.APPOINTMENT, "Beginn des Termins", "Appointment start"),
    EVENT_END("event.end", PlaceholderCategory.APPOINTMENT, "Ende des Termins", "Appointment end"),
    EVENT_LOCATION("event.location", PlaceholderCategory.APPOINTMENT, "Ort des Termins", "Appointment location"),
    EVENT_MEETING_POINT(
            "event.meetingPoint",
            PlaceholderCategory.APPOINTMENT,
            "Treffpunkt des Termins",
            "Appointment meeting point"),
    ISSUER_FUNCTION("issuer.function", PlaceholderCategory.ISSUER, "Funktion", "Function"),
    TODAY("today", PlaceholderCategory.DOCUMENT, "Heutiges Datum", "Today's date"),
    FINANCE_NUMBER("finance.number", PlaceholderCategory.FINANCE, "Nummer", "Number"),
    FINANCE_DATE("finance.date", PlaceholderCategory.FINANCE, "Ausstellungsdatum", "Date of issue"),
    FINANCE_DUE_DATE("finance.dueDate", PlaceholderCategory.FINANCE, "Fällig am", "Due date"),
    FINANCE_AMOUNT("finance.amount", PlaceholderCategory.FINANCE, "Betrag", "Amount"),
    FINANCE_AMOUNT_IN_WORDS(
            "finance.amountInWords", PlaceholderCategory.FINANCE, "Betrag in Worten", "Amount in words"),
    FINANCE_NET_AMOUNT("finance.netAmount", PlaceholderCategory.FINANCE, "Nettobetrag", "Net amount"),
    FINANCE_VAT_AMOUNTS(
            "finance.vatAmounts", PlaceholderCategory.FINANCE, "Umsatzsteuer je Steuersatz", "VAT per rate"),
    FINANCE_GROSS_AMOUNT("finance.grossAmount", PlaceholderCategory.FINANCE, "Bruttobetrag", "Gross amount"),
    FINANCE_POSITIONS("finance.positions", PlaceholderCategory.FINANCE, "Positionen", "Positions"),
    FINANCE_PURPOSE("finance.purpose", PlaceholderCategory.FINANCE, "Zweck", "Purpose"),
    FINANCE_RECIPIENT_NAME("finance.recipientName", PlaceholderCategory.FINANCE, "Empfänger", "Recipient"),
    FINANCE_RECIPIENT_ADDRESS(
            "finance.recipientAddress", PlaceholderCategory.FINANCE, "Anschrift des Empfängers", "Recipient's address"),
    FINANCE_DONATION_DATE(
            "finance.donationDate", PlaceholderCategory.FINANCE, "Tag der Zuwendung", "Date of the donation"),
    FINANCE_DONATIONS(
            "finance.donations", PlaceholderCategory.FINANCE, "Aufstellung der Zuwendungen", "List of donations"),
    FINANCE_YEAR("finance.year", PlaceholderCategory.FINANCE, "Jahr der Zuwendungen", "Year of the donations"),
    FINANCE_RECEIPT_KIND(
            "finance.receiptKind", PlaceholderCategory.FINANCE, "Art der Zuwendung", "Kind of the donation"),
    FINANCE_HOLDER_NAME("finance.holderName", PlaceholderCategory.FINANCE, "Aussteller", "Issuing holder"),
    FINANCE_HOLDER_ADDRESS(
            "finance.holderAddress", PlaceholderCategory.FINANCE, "Anschrift des Ausstellers", "Holder's address"),
    FINANCE_TAX_NUMBER("finance.taxNumber", PlaceholderCategory.FINANCE, "Steuernummer", "Tax number"),
    FINANCE_TAX_OFFICE("finance.taxOffice", PlaceholderCategory.FINANCE, "Finanzamt", "Tax office"),
    FINANCE_EXEMPTION_DATE(
            "finance.exemptionNoticeDate",
            PlaceholderCategory.FINANCE,
            "Datum des Freistellungsbescheids",
            "Date of the exemption notice"),
    FINANCE_EXEMPTION_PERIOD(
            "finance.exemptionPeriod",
            PlaceholderCategory.FINANCE,
            "Veranlagungszeitraum des Freistellungsbescheids",
            "Assessment period of the exemption notice"),
    FINANCE_EXEMPTION_STATEMENT(
            "finance.exemptionStatement",
            PlaceholderCategory.FINANCE,
            "Satz zur Steuerbegünstigung",
            "Statement of the tax privilege"),
    FINANCE_EXEMPT_PURPOSES(
            "finance.exemptPurposes", PlaceholderCategory.FINANCE, "Begünstigte Zwecke", "Exempt purposes"),
    FINANCE_SIGNATORY("finance.signatory", PlaceholderCategory.FINANCE, "Unterzeichnende Person", "Signatory"),
    FINANCE_VAT_NOTE("finance.vatNote", PlaceholderCategory.FINANCE, "Hinweis zur Umsatzsteuer", "VAT note"),
    FINANCE_IBAN("finance.iban", PlaceholderCategory.FINANCE, "IBAN des Kontos", "Account IBAN"),
    FINANCE_BANK_NAME("finance.bankName", PlaceholderCategory.FINANCE, "Bank des Kontos", "Account bank"),
    LOAN_BORROWER_NAME("loan.borrowerName", PlaceholderCategory.LOAN, "Name der ausleihenden Person", "Borrower"),
    LOAN_BILLING_ADDRESS("loan.billingAddress", PlaceholderCategory.LOAN, "Rechnungsanschrift", "Billing address"),
    LOAN_PHONE("loan.phone", PlaceholderCategory.LOAN, "Telefon", "Phone"),
    LOAN_DATE_FROM("loan.dateFrom", PlaceholderCategory.LOAN, "Erster Tag", "First day"),
    LOAN_DATE_TO("loan.dateTo", PlaceholderCategory.LOAN, "Letzter Tag", "Last day"),
    LOAN_PERIOD("loan.period", PlaceholderCategory.LOAN, "Zeitraum", "Period"),
    LOAN_OCCASION("loan.occasion", PlaceholderCategory.LOAN, "Anlass", "Occasion"),
    LOAN_LINES("loan.lines", PlaceholderCategory.LOAN, "Ausgeliehene Gegenstände", "Items lent"),
    LOAN_PIECES("loan.pieces", PlaceholderCategory.LOAN, "Ausgegebene Stücke", "Pieces handed out"),
    LOAN_LENDER("loan.lender", PlaceholderCategory.LOAN, "Verleihende Organisation", "Lending organisation"),
    LOAN_DEPOSIT("loan.deposit", PlaceholderCategory.LOAN, "Kaution", "Deposit");

    private final String key;
    private final PlaceholderCategory category;
    private final String german;
    private final String english;

    BuiltInPlaceholder(String key, PlaceholderCategory category, String german, String english) {
        this.key = key;
        this.category = category;
        this.german = german;
        this.english = english;
    }

    /** @return the key a template writes */
    public String key() {
        return key;
    }

    /**
     * @return whether its value is known without a member: today's date, and the data of the station and
     *         of its association
     */
    public boolean needsNoMember() {
        return this == TODAY || category == PlaceholderCategory.STATION || category == PlaceholderCategory.ASSOCIATION;
    }

    /**
     * @return whether its value names no person at all: today's date, the data of the station and of its
     *         association, and the appointment a document is generated for
     */
    public boolean needsNoPerson() {
        return needsNoMember() || category == PlaceholderCategory.APPOINTMENT;
    }

    /**
     * @return whether an empty value is a value of its own rather than a missing one: the VAT of an invoice that
     *         charges none prints nothing, and so do the phone and the occasion of a loan that gave none, the
     *         pieces of a loan before any is set aside and the deposit of a loan that asks none
     */
    public boolean mayBeEmpty() {
        return this == FINANCE_VAT_AMOUNTS
                || this == LOAN_PHONE
                || this == LOAN_OCCASION
                || this == LOAN_PIECES
                || this == LOAN_DEPOSIT;
    }

    /** @return whether only a finance template may use it, since only a finance document has its value */
    public boolean financeOnly() {
        return category == PlaceholderCategory.FINANCE;
    }

    /** @return whether only a rental agreement or an invoice may use it, since only a loan has its value */
    public boolean loanOnly() {
        return category == PlaceholderCategory.LOAN;
    }

    /** @return what kind of date it holds, or null where it holds none */
    public @Nullable DateKind dateKind() {
        return switch (this) {
            case TODAY,
                    FINANCE_DATE,
                    FINANCE_DUE_DATE,
                    FINANCE_DONATION_DATE,
                    FINANCE_EXEMPTION_DATE,
                    LOAN_DATE_FROM,
                    LOAN_DATE_TO -> DateKind.DATE;
            case EVENT_START, EVENT_END -> DateKind.DATE_TIME;
            default -> null;
        };
    }

    /**
     * @param language the language the picker speaks
     * @return the placeholder as the catalogue offers it in that language
     */
    public Placeholder in(DocumentLanguage language) {
        String name = language.pick(german, english);
        String categoryWord = category.word(language);
        return new Placeholder(
                key,
                category == PlaceholderCategory.ISSUER ? categoryWord + ": " + name : name,
                category,
                List.of(categoryWord, name),
                false,
                category == PlaceholderCategory.APPOINTMENT,
                dateKind());
    }

    /**
     * @param key a key a template wrote, with or without a format
     * @return the built-in placeholder of that key, or empty where it is none
     */
    public static Optional<BuiltInPlaceholder> of(String key) {
        String base = PlaceholderKey.parse(key).base();
        return Arrays.stream(values()).filter(value -> value.key.equals(base)).findFirst();
    }

    /**
     * @param keys the keys a document names
     * @return whether one of them is a value of the issuer, a field of theirs or their function
     */
    public static boolean namesIssuer(Collection<String> keys) {
        return keys.stream()
                .anyMatch(key -> of(key).filter(value -> value.category == PlaceholderCategory.ISSUER)
                                .isPresent()
                        || PersonPlaceholder.of(key)
                                .filter(value -> value.role() == PersonRole.ISSUER)
                                .isPresent());
    }
}

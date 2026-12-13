/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.generator.entity.BuiltInPlaceholder;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.PlaceholderExpression;
import dev.chojo.ember.feature.generator.entity.PlaceholderKey;
import dev.chojo.ember.feature.generator.entity.TemplateContent;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a template with a purpose has to print before it issues documents: an invoice its positions, a donation
 * receipt what the official form of a donation receipt asks for, a rental agreement the borrower, the items and the
 * period. A piece is printed where the template holds one of its blocks or reads one of its placeholders anywhere in
 * its content; the title and the file name do not count.
 *
 * <p>A template that lacks a piece may still be saved, so it can be written step by step, but it issues no document
 * and cannot be taken back into use until it prints every piece. The editor ticks the pieces off from the rules
 * {@link #rules()} lists, so they are defined here once.
 */
public final class TemplatePurpose {
    private TemplatePurpose() {}

    /** One thing a template of a purpose prints, with the blocks and the placeholders that print it. */
    public enum PurposePiece {
        /** The positions of an invoice, with what they add up to. */
        INVOICE_POSITIONS(
                "Positionen",
                "Positions",
                List.of(CellContentType.FINANCE_POSITIONS),
                List.of(BuiltInPlaceholder.FINANCE_POSITIONS)),
        /** The number the document is filed and paid under. */
        DOCUMENT_NUMBER("Nummer", "Number", List.of(), List.of(BuiltInPlaceholder.FINANCE_NUMBER)),
        /** The day the document is issued. */
        DOCUMENT_DATE("Datum", "Date", List.of(), List.of(BuiltInPlaceholder.FINANCE_DATE)),
        /** Whom an invoice is sent to or whom a receipt confirms a donation of. */
        RECIPIENT_NAME(
                "Name des Empfängers",
                "Recipient's name",
                List.of(),
                List.of(BuiltInPlaceholder.FINANCE_RECIPIENT_NAME)),
        /** The donor's address, which a donation receipt states. */
        RECIPIENT_ADDRESS(
                "Anschrift des Empfängers",
                "Recipient's address",
                List.of(),
                List.of(BuiltInPlaceholder.FINANCE_RECIPIENT_ADDRESS)),
        /** The amount donated, in figures. */
        AMOUNT("Betrag", "Amount", List.of(), List.of(BuiltInPlaceholder.FINANCE_AMOUNT)),
        /** The amount donated, in words. */
        AMOUNT_IN_WORDS(
                "Betrag in Worten", "Amount in words", List.of(), List.of(BuiltInPlaceholder.FINANCE_AMOUNT_IN_WORDS)),
        /** The day of a single donation. */
        DONATION_DATE(
                "Tag der Zuwendung",
                "Date of the donation",
                List.of(),
                List.of(BuiltInPlaceholder.FINANCE_DONATION_DATE)),
        /** The list of every donation a collective receipt confirms. */
        DONATIONS(
                "Aufstellung der Zuwendungen",
                "List of donations",
                List.of(),
                List.of(BuiltInPlaceholder.FINANCE_DONATIONS)),
        /** The year a collective receipt covers. */
        DONATION_YEAR(
                "Jahr der Zuwendungen", "Year of the donations", List.of(), List.of(BuiltInPlaceholder.FINANCE_YEAR)),
        /** The statement of the tax exemption the station holds. */
        EXEMPTION_STATEMENT(
                "Freistellungsvermerk",
                "Exemption statement",
                List.of(),
                List.of(BuiltInPlaceholder.FINANCE_EXEMPTION_STATEMENT)),
        /** Who borrows, by name or by billing address. */
        BORROWER(
                "Mieter",
                "Borrower",
                List.of(),
                List.of(BuiltInPlaceholder.LOAN_BORROWER_NAME, BuiltInPlaceholder.LOAN_BILLING_ADDRESS)),
        /** What is lent, as the items table or the list of items. */
        LOAN_ITEMS(
                "Gegenstände",
                "Items",
                List.of(CellContentType.LOAN_LINES),
                List.of(BuiltInPlaceholder.LOAN_LINES, BuiltInPlaceholder.LOAN_PIECES)),
        /** When the loan begins and ends. */
        LOAN_PERIOD(
                "Mietzeit",
                "Rental period",
                List.of(),
                List.of(BuiltInPlaceholder.LOAN_PERIOD, BuiltInPlaceholder.LOAN_DATE_FROM));

        private final String german;
        private final String english;
        private final List<CellContentType> blocks;
        private final List<BuiltInPlaceholder> placeholders;

        PurposePiece(
                String german, String english, List<CellContentType> blocks, List<BuiltInPlaceholder> placeholders) {
            this.german = german;
            this.english = english;
            this.blocks = blocks;
            this.placeholders = placeholders;
        }

        /** @return the blocks any of which prints the piece */
        public List<CellContentType> blocks() {
            return blocks;
        }

        /** @return the keys of the placeholders any of which prints the piece */
        public List<String> placeholders() {
            return placeholders.stream().map(BuiltInPlaceholder::key).toList();
        }

        /**
         * @param language the language of the template
         * @return the name of the piece in that language
         */
        public String label(DocumentLanguage language) {
            return language.pick(german, english);
        }

        private boolean printedBy(Set<CellContentType> blocksHeld, Set<String> keysRead) {
            return blocks.stream().anyMatch(blocksHeld::contains)
                    || placeholders.stream().map(BuiltInPlaceholder::key).anyMatch(keysRead::contains);
        }
    }

    /**
     * What a template of one purpose prints, for the editor to tick off.
     *
     * @param kind   the purpose
     * @param pieces what it prints, each with the blocks and placeholders that print it
     */
    public record PurposeRule(TemplateFinanceKind kind, List<PurposePieceRule> pieces) {}

    /**
     * One piece of a {@link PurposeRule}.
     *
     * @param piece        the piece
     * @param blocks       the blocks any of which prints it
     * @param placeholders the keys of the placeholders any of which prints it
     */
    public record PurposePieceRule(PurposePiece piece, List<CellContentType> blocks, List<String> placeholders) {}

    /**
     * The pieces a template of a purpose prints.
     *
     * @param kind the purpose
     * @return the pieces, none for a template of member documents
     */
    public static List<PurposePiece> required(TemplateFinanceKind kind) {
        return switch (kind) {
            case NONE -> List.of();
            case INVOICE ->
                List.of(
                        PurposePiece.INVOICE_POSITIONS,
                        PurposePiece.DOCUMENT_NUMBER,
                        PurposePiece.DOCUMENT_DATE,
                        PurposePiece.RECIPIENT_NAME);
            case DONATION_RECEIPT ->
                List.of(
                        PurposePiece.RECIPIENT_NAME,
                        PurposePiece.RECIPIENT_ADDRESS,
                        PurposePiece.AMOUNT,
                        PurposePiece.AMOUNT_IN_WORDS,
                        PurposePiece.DONATION_DATE,
                        PurposePiece.EXEMPTION_STATEMENT);
            case COLLECTIVE_RECEIPT ->
                List.of(
                        PurposePiece.RECIPIENT_NAME,
                        PurposePiece.RECIPIENT_ADDRESS,
                        PurposePiece.AMOUNT,
                        PurposePiece.AMOUNT_IN_WORDS,
                        PurposePiece.DONATIONS,
                        PurposePiece.DONATION_YEAR,
                        PurposePiece.EXEMPTION_STATEMENT);
            case RENTAL_AGREEMENT -> List.of(PurposePiece.BORROWER, PurposePiece.LOAN_ITEMS, PurposePiece.LOAN_PERIOD);
        };
    }

    /** @return the pieces of every purpose, for the editor */
    public static List<PurposeRule> rules() {
        return Arrays.stream(TemplateFinanceKind.values())
                .filter(TemplateFinanceKind::aboutNoMember)
                .map(kind -> new PurposeRule(
                        kind,
                        required(kind).stream()
                                .map(piece -> new PurposePieceRule(piece, piece.blocks(), piece.placeholders()))
                                .toList()))
                .toList();
    }

    /**
     * The pieces a template of a purpose does not print.
     *
     * @param kind    the purpose
     * @param content what the template holds
     * @return the pieces missing, in the order {@link #required(TemplateFinanceKind)} lists them
     */
    public static List<PurposePiece> missing(TemplateFinanceKind kind, TemplateContent content) {
        var required = required(kind);
        if (required.isEmpty()) return List.of();
        var blocksHeld = content instanceof LetterContent letter
                ? Stream.of(letter.header(), letter.footer(), letter.body())
                        .flatMap(LetterContent::blocks)
                        .map(cell -> cell.contentType())
                        .collect(Collectors.toSet())
                : Set.<CellContentType>of();
        var keysRead = PlaceholderCatalogue.expressionsOf("", "", content.texts()).stream()
                .flatMap(TemplatePurpose::keysOf)
                .collect(Collectors.toSet());
        return required.stream()
                .filter(piece -> !piece.printedBy(blocksHeld, keysRead))
                .toList();
    }

    /**
     * Refuses a template of a purpose that does not print every piece of it, naming the pieces missing.
     *
     * @param kind     the purpose
     * @param content  what the template holds
     * @param language the language the pieces are named in
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a piece is missing (D-342)
     */
    public static void requireComplete(TemplateFinanceKind kind, TemplateContent content, DocumentLanguage language) {
        var missing = missing(kind, content);
        if (missing.isEmpty()) return;
        throw DocumentRefusal.DOCUMENT_TEMPLATE_PURPOSE_INCOMPLETE.raise(RefusalDetail.text(
                missing.stream().map(piece -> piece.label(language)).collect(Collectors.joining(", "))));
    }

    private static Stream<String> keysOf(PlaceholderExpression expression) {
        if (expression instanceof PlaceholderExpression.Malformed) return Stream.empty();
        return expression.keys().stream().map(key -> PlaceholderKey.parse(key).base());
    }
}

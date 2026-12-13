/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.TemplatePurpose.PurposePiece;
import dev.chojo.ember.feature.members.entity.StationMember;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.letter;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.loanLines;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.positions;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.row;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a template with a purpose prints before it issues documents: every library entry prints all of it, a template
 * lacking a piece is still saved but is refused when it is taken back into use or issues a document, and a template
 * of member documents has no purpose to fulfil.
 */
class TemplatePurposeTest extends GeneratorTestBase {
    private static Wiring wiring;
    private static StationMember editor;

    @BeforeAll
    static void setup() {
        wiring = wire("Zweck Wache");
        editor = wiring.member("template-purpose@test.com", "Nora", "Fülling");
    }

    @Test
    void everyLibraryEntryPrintsWhatItsPurposeAsksFor() {
        for (var entry : TemplateLibrary.entries()) {
            var template = wiring.templates()
                    .create(wiring.owner(), entry.template().named("Zweck " + entry.key()), editor.id(), true);
            var saved = wiring.templates().requireOwned(wiring.owner(), template.id());
            assertEquals(
                    List.of(),
                    TemplatePurpose.missing(
                            entry.financeKind(), wiring.templates().contentOf(saved)),
                    entry.key());
            retire(template.id());
        }
    }

    @Test
    void anInvoiceListsThePiecesItLacks() {
        var bare = letter("Rechnung leer", "Vielen Dank")
                .financeKind(TemplateFinanceKind.INVOICE)
                .build();
        var template = wiring.templates().create(wiring.owner(), bare, editor.id(), true);
        var saved = wiring.templates().requireOwned(wiring.owner(), template.id());

        assertEquals(
                List.of(
                        PurposePiece.INVOICE_POSITIONS,
                        PurposePiece.DOCUMENT_NUMBER,
                        PurposePiece.DOCUMENT_DATE,
                        PurposePiece.RECIPIENT_NAME),
                TemplatePurpose.missing(
                        TemplateFinanceKind.INVOICE, wiring.templates().contentOf(saved)));
        retire(template.id());
    }

    @Test
    void aPieceCountsWhereABlockOrAFormulaPrintsIt() {
        var agreement = letter("Mietvertrag knapp")
                .body(List.of(
                        row(text("{{coalesce(loan.billingAddress, loan.borrowerName)}} ab {{loan.dateFrom}}")),
                        row(loanLines())))
                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                .build();
        var template = wiring.templates().create(wiring.owner(), agreement, editor.id());
        var saved = wiring.templates().requireOwned(wiring.owner(), template.id());

        assertTrue(TemplatePurpose.missing(
                        TemplateFinanceKind.RENTAL_AGREEMENT, wiring.templates().contentOf(saved))
                .isEmpty());
        wiring.templates().requireFitForPurpose(saved);
    }

    @Test
    void aTemplateLackingAPieceIsSavedButNotTakenBackIntoUse() {
        var draft = letter("Mietvertrag Entwurf")
                .body(List.of(row(text("Mieter: {{loan.borrowerName}}"))))
                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                .build();
        var template = wiring.templates().create(wiring.owner(), draft, editor.id());
        var saved = wiring.templates().requireOwned(wiring.owner(), template.id());
        refused(DocumentRefusal.DOCUMENT_TEMPLATE_PURPOSE_INCOMPLETE, () -> wiring.templates()
                .requireFitForPurpose(saved));

        wiring.templates().setArchived(wiring.owner(), template.id(), true, editor.id());
        refused(DocumentRefusal.DOCUMENT_TEMPLATE_PURPOSE_INCOMPLETE, () -> wiring.templates()
                .setArchived(wiring.owner(), template.id(), false, editor.id()));
    }

    @Test
    void anInvoiceWithItsPositionsBlockPrintsThem() {
        var invoice = letter("Rechnung Block")
                .body(List.of(
                        row(text("{{finance.recipientName}} {{finance.number}} {{finance.date}}")), row(positions())))
                .financeKind(TemplateFinanceKind.INVOICE)
                .build();
        var template = wiring.templates().create(wiring.owner(), invoice, editor.id(), true);
        var saved = wiring.templates().requireOwned(wiring.owner(), template.id());

        wiring.templates().requireFitForPurpose(saved);
        retire(template.id());
    }

    @Test
    void aMemberDocumentHasNoPurposeToFulfil() {
        var template = wiring.templates()
                .create(wiring.owner(), letter("Bescheinigung frei", "Text").build(), editor.id());

        wiring.templates().requireFitForPurpose(wiring.templates().requireOwned(wiring.owner(), template.id()));
        assertTrue(TemplatePurpose.required(TemplateFinanceKind.NONE).isEmpty());
    }

    /** Archives a template, so the next one of its finance kind may be in use. */
    private static void retire(int templateId) {
        wiring.templates().setArchived(wiring.owner(), templateId, true, editor.id(), true);
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.TemplateLibraryService.LibraryEntry;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.PdfText;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The template library: every entry is a valid template, a station loads it as a template of its own, again and again
 * under a counted name, a finance kind only by whoever sets up the finances and archived beside the template in use.
 */
class TemplateLibraryServiceTest extends GeneratorTestBase {
    private static Wiring wiring;
    private static TemplateLibraryService library;
    private static StationMember editor;
    private static int author;

    @BeforeAll
    static void setup() {
        wiring = wire("Bibliothek Wache");
        editor = wiring.member("library@test.com", "Nora", "Fülling");
        author = Objects.requireNonNull(editor.accountId());
        library = new TemplateLibraryService(wiring.templates());
    }

    /** The gallery shows every entry in the library's order, finance kinds only loadable for the finance manager. */
    @Test
    void theEntriesShowWhoMayLoadThem() {
        var station = new Owner.Station(wire("Bibliothek Liste").station().id());
        var asEditor = library.entries(station, false);
        assertEquals(
                List.of(
                        TemplateLibrary.RENTAL_AGREEMENT,
                        TemplateLibrary.INVOICE,
                        TemplateLibrary.DONATION_RECEIPT,
                        TemplateLibrary.COLLECTIVE_RECEIPT),
                asEditor.stream().map(LibraryEntry::key).toList());
        assertEquals(
                List.of(true, false, false, false),
                asEditor.stream().map(LibraryEntry::mayLoad).toList());
        assertTrue(library.entries(station, true).stream().allMatch(LibraryEntry::mayLoad));
        assertTrue(asEditor.stream().noneMatch(LibraryEntry::kindInUse));
    }

    /** Every entry passes the checks of the template editor and is loaded with its kind, in use. */
    @Test
    void everyEntryLoads() {
        var station = new Owner.Station(wire("Bibliothek Alle").station().id());
        for (var entry : TemplateLibrary.entries()) {
            var loaded = library.load(station, entry.key(), author, true);
            assertEquals(entry.name(), loaded.name());
            assertEquals(entry.financeKind(), loaded.financeKind());
            assertNull(loaded.archivedAt(), entry.key());
        }
    }

    /** Loading a rental agreement again gives another one under a counted name, as a station may keep several. */
    @Test
    void aRentalAgreementLoadsAgainUnderACountedName() {
        var station = new Owner.Station(wire("Bibliothek Miete").station().id());
        var first = library.load(station, TemplateLibrary.RENTAL_AGREEMENT, author, false);
        var second = library.load(station, TemplateLibrary.RENTAL_AGREEMENT, author, false);
        assertEquals("Mietvertrag", first.name());
        assertEquals("Mietvertrag (2)", second.name());
        assertEquals(TemplateFinanceKind.RENTAL_AGREEMENT, second.financeKind());
        assertNull(second.archivedAt());
    }

    /** A finance kind already in use is loaded archived, so the template in use stays the one documents come from. */
    @Test
    void aFinanceKindInUseIsLoadedArchived() {
        var station = new Owner.Station(wire("Bibliothek Rechnung").station().id());
        var first = library.load(station, TemplateLibrary.INVOICE, author, true);
        assertTrue(library.entries(station, true).stream()
                .filter(entry -> entry.key().equals(TemplateLibrary.INVOICE))
                .allMatch(LibraryEntry::kindInUse));

        var second = library.load(station, TemplateLibrary.INVOICE, author, true);

        assertNotNull(second.archivedAt());
        assertEquals(
                first.id(),
                wiring.templates()
                        .financeTemplate(station, TemplateFinanceKind.INVOICE)
                        .orElseThrow()
                        .id());
    }

    /** The archived copy of a finance kind takes the place of the template in use once that one is archived. */
    @Test
    void theArchivedCopyIsTakenIntoUseAfterTheOneInUse() {
        var station = new Owner.Station(wire("Bibliothek Ersatz").station().id());
        var first = library.load(station, TemplateLibrary.DONATION_RECEIPT, author, true);
        var copy = library.load(station, TemplateLibrary.DONATION_RECEIPT, author, true);

        wiring.templates().setArchived(station, first.id(), true, author, true);
        var restored = wiring.templates().setArchived(station, copy.id(), false, author, true);

        assertNull(restored.archivedAt());
        assertEquals(
                copy.id(),
                wiring.templates()
                        .financeTemplate(station, TemplateFinanceKind.DONATION_RECEIPT)
                        .orElseThrow()
                        .id());
    }

    /** Only whoever sets up the finances loads an invoice or a donation receipt. */
    @Test
    void aFinanceKindIsTheFinanceManagersOnly() {
        var station = new Owner.Station(wire("Bibliothek Recht").station().id());
        for (String key : List.of(
                TemplateLibrary.INVOICE, TemplateLibrary.DONATION_RECEIPT, TemplateLibrary.COLLECTIVE_RECEIPT)) {
            refused(FinanceRefusal.FINANCE_TEMPLATE_KIND_NOT_YOURS, () -> library.load(station, key, author, false));
        }
        assertFalse(wiring.templates()
                .financeTemplate(station, TemplateFinanceKind.INVOICE)
                .isPresent());
    }

    /** Every entry is shown with made-up values, so no value of a loan or a finance document prints as its label. */
    @Test
    void everyEntryIsShownWithSampleValues() throws IOException {
        var session = as(editor, StationPermission.DOCUMENT_TEMPLATE_EDIT);
        for (var entry : TemplateLibrary.entries()) {
            var preview = wiring.generation()
                    .previewLibrary(session.owner(), session.member().id(), entry.key());
            assertTrue(
                    preview.missing().stream()
                            .noneMatch(missing -> missing.key().startsWith("loan.")
                                    || missing.key().startsWith("finance.")),
                    entry.key() + ": " + preview.missing());
            String text =
                    Objects.requireNonNull(PdfText.extract(Base64.getDecoder().decode(preview.pdfBase64())));
            assertFalse(text.contains("{{"), entry.key() + ": " + text);
        }
        String agreement = Objects.requireNonNull(PdfText.extract(Base64.getDecoder()
                .decode(wiring.generation()
                        .previewLibrary(session.owner(), session.member().id(), TemplateLibrary.RENTAL_AGREEMENT)
                        .pdfBase64())));
        assertTrue(agreement.contains("Sportverein Musterstadt"), agreement);
        assertTrue(agreement.contains("Bierbank"), agreement);
        assertTrue(agreement.contains("Die Kaution beträgt 100,00"), agreement);
    }

    /** The preview of a key the library does not hold is refused like a template that is not there. */
    @Test
    void anUnknownEntryHasNoPreview() {
        refused(DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE, () -> wiring.generation()
                .previewLibrary(wiring.owner(), editor.id(), "lease-of-the-moon"));
    }

    /** A key the library does not hold is refused like a template that is not there. */
    @Test
    void anUnknownEntryIsNotThere() {
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE,
                () -> library.load(wiring.owner(), "lease-of-the-moon", author, true));
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.cluster.entity.Cluster;
import dev.chojo.ember.feature.content.route.BlockRowRequest;
import dev.chojo.ember.feature.generator.entity.EdgeSpacing;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.LetterEdgePart;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.repository.DocumentFontRepository;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.generator.repository.LetterEdgeRepository;
import dev.chojo.ember.feature.generator.repository.PdfTemplateRepository;
import dev.chojo.ember.feature.generator.repository.TemplateStationUseRepository;
import dev.chojo.ember.feature.generator.service.LetterEdgeService.LetterEdgeRequest;
import dev.chojo.ember.feature.generator.service.LetterEdgeService.LetterEdgeResponse;
import dev.chojo.ember.feature.generator.service.font.FontLibrary;
import dev.chojo.ember.feature.knowledgebase.service.KbPdfPictures;
import dev.chojo.ember.feature.media.entity.StationFile;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.media.service.MediaReferenceRegistry;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.image;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.letter;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.row;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.rowsOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Shared headers and footers: a template prints a variant in place of rows of its own, a change to the
 * variant reaches every template printing it, and a station reaches its association's variants but does
 * not change them.
 */
class LetterEdgeServiceTest extends RepositoryTestBase {
    private static final String ASSOCIATION_PICTURE = "a".repeat(64);
    private static final String STATION_PICTURE = "b".repeat(64);

    private static DocumentTemplateService templates;
    private static DocumentTemplateRepository templateRepository;
    private static LetterEdgeService edges;
    private static LetterChecks letters;
    private static LetterRenderer renderer;

    private static Cluster cluster;
    private static Owner.Association association;
    private static Station north;
    private static Owner.Station northOwner;
    private static Owner.Station aloneOwner;
    private static int author;

    @BeforeAll
    static void setup() {
        cluster = clusterService.create("Kopfzeilen Verband", null);
        association = new Owner.Association(cluster.id());
        north = stationRepo.create("Kopfzeilen Wache Nord");
        stationRepo.setCluster(north.id(), cluster.id());
        northOwner = new Owner.Station(north.id());
        aloneOwner =
                new Owner.Station(stationRepo.create("Kopfzeilen Einzelwache").id());
        author = Objects.requireNonNull(stationMemberRepo
                .create(
                        north.id(),
                        accountRepo.create("edges@test.com", "Nora", "Kopf").id())
                .accountId());

        var media = mock(MediaLibraryService.class);
        when(media.findByHash(any(), anyString())).thenReturn(Optional.empty());
        when(media.findByHash(eq(cluster.homeStationId()), eq(ASSOCIATION_PICTURE)))
                .thenReturn(Optional.of(picture(cluster.homeStationId(), ASSOCIATION_PICTURE)));
        when(media.findByHash(eq(north.id()), eq(STATION_PICTURE)))
                .thenReturn(Optional.of(picture(north.id(), STATION_PICTURE)));
        var backend = localStorage();
        var storage = new StorageService(new StorageBackendResolver(backend), backend);
        FontLibrary fonts = newFontLibrary(storage);
        var catalogue = newPlaceholderCatalogue();
        templateRepository = new DocumentTemplateRepository();
        var pdfTemplates = new PdfTemplateRepository();
        var uses = new TemplateStationUseRepository();
        var edgeRepository = new LetterEdgeRepository();
        letters = new LetterChecks(contentBlocks(), media, edgeRepository);
        var checks = new TemplateChecks(
                templateRepository,
                pdfTemplates,
                letters,
                stationRepo,
                catalogue,
                fonts,
                newOwnerStores(),
                new DocumentIssuerService(stationMemberRepo, uses));
        templates = new DocumentTemplateService(
                templateRepository, pdfTemplates, uses, checks, restrictionService, catalogue, newOwnerStores());
        edges = new LetterEdgeService(edgeRepository, templateRepository, letters, fonts, newOwnerStores(), catalogue);
        renderer =
                new LetterRenderer(mock(KbPdfPictures.class), media, newStationLogoService(), fonts, newOwnerStores());
    }

    private static StationFile picture(int stationId, String hash) {
        return new StationFile(1, 0, stationId, hash, "wappen.png", "image/png", 1, Instant.EPOCH, null, null, null);
    }

    private static LetterEdgeResponse header(Owner owner, String name, String... texts) {
        return edges.create(owner, request(LetterEdgePart.HEADER, name, rowsOf(texts), false), author);
    }

    private static LetterEdgeRequest request(
            LetterEdgePart part, String name, List<BlockRowRequest> rows, boolean isDefault) {
        return new LetterEdgeRequest(part, name, rows, null, isDefault);
    }

    private static LetterContent letterOf(int templateId) {
        return (LetterContent)
                templates.contentOf(templateRepository.findById(templateId).orElseThrow());
    }

    private static void refused(Refusal refusal, Executable action) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, action).refusal());
    }

    @Test
    void aTemplatePrintsTheVariantAndEveryChangeReachesIt() {
        var variant = header(northOwner, "Standard", "Freiwillige Feuerwehr Nord");
        var created = templates.create(
                northOwner,
                letter("Bescheinigung", "Text").headerEdge(variant.id()).build(),
                author);
        assertEquals(variant.id(), created.headerEdgeId());
        assertEquals(
                List.of("Freiwillige Feuerwehr Nord"),
                LetterContent.textsOf(letterOf(created.id()).header()).toList());

        var changed = edges.update(
                northOwner,
                variant.id(),
                request(LetterEdgePart.HEADER, "Standard", rowsOf("Neue Telefonnummer"), false),
                author);
        assertEquals(1, changed.uses());
        assertEquals(
                List.of("Neue Telefonnummer"),
                LetterContent.textsOf(letterOf(created.id()).header()).toList());
        assertEquals(
                created.version() + 1,
                templateRepository.findById(created.id()).orElseThrow().version());
    }

    @Test
    void aStationPrintsItsAssociationsVariantButDoesNotChangeIt() {
        var variant = edges.create(
                association,
                request(LetterEdgePart.FOOTER, "Verband", List.of(row(image(ASSOCIATION_PICTURE))), false),
                author);
        var created = templates.create(
                northOwner,
                letter("Mit Verbandsfuß", "Text").footerEdge(variant.id()).build(),
                author);
        var letter = letterOf(created.id());
        assertEquals(variant.id(), Objects.requireNonNull(letter.footerEdge()).id());

        var setting = renderer.setting(northOwner, letter);
        assertEquals(north.id(), setting.library());
        assertEquals(cluster.homeStationId(), setting.footerLibrary());
        assertEquals(north.id(), setting.headerLibrary());

        var listed = edges.list(northOwner).stream()
                .filter(edge -> edge.id() == variant.id())
                .findFirst()
                .orElseThrow();
        assertTrue(listed.ofAssociation());
        assertEquals(stationRepo.requireUid(cluster.homeStationId()), listed.libraryUid());
        refused(
                DocumentRefusal.LETTER_EDGE_KEPT_BY_ASSOCIATION,
                () -> edges.update(
                        northOwner, variant.id(), request(LetterEdgePart.FOOTER, "Anders", List.of(), false), author));
        refused(DocumentRefusal.LETTER_EDGE_KEPT_BY_ASSOCIATION, () -> edges.delete(northOwner, variant.id()));
        refused(
                DocumentRefusal.LETTER_EDGE_NOT_HERE,
                () -> templates.create(
                        aloneOwner,
                        letter("Fremd", "Text").footerEdge(variant.id()).build(),
                        author));
        assertTrue(edges.list(aloneOwner).stream().noneMatch(other -> other.id() == variant.id()));
    }

    @Test
    void aVariantPrintsOnlyInItsOwnPart() {
        var variant = header(northOwner, "Nur Kopf", "Kopf");
        refused(
                DocumentRefusal.LETTER_EDGE_WRONG_PART,
                () -> templates.create(
                        northOwner,
                        letter("Falsch", "Text").footerEdge(variant.id()).build(),
                        author));
    }

    @Test
    void aVariantInUseStaysUntilItsTemplatesAreArchived() {
        var variant = header(northOwner, "Im Gebrauch", "Kopf im Gebrauch");
        var created = templates.create(
                northOwner, letter("Benutzt", "Text").headerEdge(variant.id()).build(), author);
        refused(DocumentRefusal.LETTER_EDGE_IN_USE, () -> edges.delete(northOwner, variant.id()));

        templates.setArchived(northOwner, created.id(), true, author);
        edges.delete(northOwner, variant.id());

        var kept = letterOf(created.id());
        assertNull(kept.headerEdge());
        assertEquals(
                List.of("Kopf im Gebrauch"),
                LetterContent.textsOf(kept.header()).toList());
    }

    @Test
    void namesAreRequiredAndUniquePerPart() {
        header(northOwner, "Doppelt", "eins");
        refused(DocumentRefusal.LETTER_EDGE_NAME_TAKEN, () -> header(northOwner, "doppelt", "zwei"));
        refused(DocumentRefusal.LETTER_EDGE_NAME_MISSING, () -> header(northOwner, "  ", "drei"));
        edges.create(northOwner, request(LetterEdgePart.FOOTER, "Doppelt", List.of(), false), author);
    }

    @Test
    void oneVariantPerPartIsTheDefault() {
        var owner =
                new Owner.Station(stationRepo.create("Kopfzeilen Standardwache").id());
        var first = edges.create(owner, request(LetterEdgePart.HEADER, "Erste", List.of(), true), author);
        var second = edges.create(owner, request(LetterEdgePart.HEADER, "Zweite", List.of(), true), author);
        var footer = edges.create(owner, request(LetterEdgePart.FOOTER, "Fuß", List.of(), true), author);

        var listed = edges.list(owner);
        assertFalse(isDefault(listed, first.id()));
        assertTrue(isDefault(listed, second.id()));
        assertTrue(isDefault(listed, footer.id()));
    }

    private static boolean isDefault(List<LetterEdgeResponse> listed, int id) {
        return listed.stream()
                .filter(edge -> edge.id() == id)
                .findFirst()
                .orElseThrow()
                .isDefault();
    }

    @Test
    void aVariantTakesPicturesOnlyFromItsOwnersLibrary() {
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PICTURE_NOT_HERE,
                () -> edges.create(
                        northOwner,
                        request(LetterEdgePart.HEADER, "Fremdes Bild", List.of(row(image(ASSOCIATION_PICTURE))), false),
                        author));
        edges.create(
                northOwner,
                request(LetterEdgePart.HEADER, "Eigenes Bild", List.of(row(image(STATION_PICTURE))), false),
                author);

        var registry = new MediaReferenceRegistry(contentContainerRepo);
        assertTrue(registry.collect(north.id()).contains(STATION_PICTURE));
    }

    @Test
    void aLetterKeepsAsRowsAVariantItsNewOwnerDoesNotReach() {
        var variant = edges.create(
                association, request(LetterEdgePart.HEADER, "Für Kopien", rowsOf("Verbandskopf"), false), author);
        var created = templates.create(
                northOwner,
                letter("Zum Kopieren", "Text").headerEdge(variant.id()).build(),
                author);
        var letter = letterOf(created.id());

        assertEquals(letter, letters.keepingReachable(northOwner, letter));
        var detached = letters.keepingReachable(aloneOwner, letter);
        assertNull(detached.headerEdge());
        assertEquals(
                List.of("Verbandskopf"),
                LetterContent.textsOf(detached.header()).toList());
    }

    /**
     * The space a variant brings replaces the letter's own where it is set and leaves it where it is not, and
     * the letter keeps its own values for when it lets go of the variant.
     */
    @Test
    void aVariantsSpacingReplacesTheLettersOwnWhereItIsSet() {
        var header = new LetterEdgeRepository()
                .create(
                        northOwner,
                        LetterEdgePart.HEADER,
                        "Mit Abstand",
                        List.of(),
                        null,
                        new EdgeSpacing(30, null),
                        false);
        var footer = new LetterEdgeRepository()
                .create(
                        northOwner,
                        LetterEdgePart.FOOTER,
                        "Fuß mit Abstand",
                        List.of(),
                        null,
                        new EdgeSpacing(null, 20),
                        false);
        var created = templates.create(northOwner, letter("Abstände", "Text").build(), author);
        var own = letterOf(created.id()).page();
        templateRepository.writeLetter(
                created.id(),
                letterOf(created.id()).printing(LetterEdgePart.HEADER, header).printing(LetterEdgePart.FOOTER, footer));

        var letter = letterOf(created.id());
        var printed = letter.printedPage();

        assertEquals(30, printed.marginTopMm());
        assertEquals(own.headerGapMm(), printed.headerGapMm());
        assertEquals(20, printed.footerGapMm());
        assertEquals(own.marginBottomMm(), printed.marginBottomMm());
        assertEquals(own.marginTopMm(), letter.page().marginTopMm(), "the letter keeps its own top margin");
    }

    @Test
    void aSpacingOutsideWhatALetterMayHaveIsRefused() {
        var request = new LetterEdgeRequest(LetterEdgePart.HEADER, "Zu weit", List.of(), null, 90, null, false);

        refused(DocumentRefusal.LETTER_EDGE_SPACING_OUT_OF_BOUNDS, () -> edges.create(northOwner, request, author));
    }

    @Test
    void aFontAVariantPrintsInCountsAsUsedByTheTemplatesPrintingIt() {
        var variant = new LetterEdgeRepository()
                .create(
                        northOwner,
                        LetterEdgePart.HEADER,
                        "Mit Hausschrift",
                        List.of(),
                        "Hausschrift",
                        EdgeSpacing.NONE,
                        false);
        var created =
                templates.create(northOwner, letter("Schriftnutzer", "Text").build(), author);
        templateRepository.writeLetter(created.id(), letterOf(created.id()).printing(LetterEdgePart.HEADER, variant));

        assertEquals("Hausschrift", letterOf(created.id()).page().headerFont());
        assertNull(storedPage(created.id()).headerFont());
        assertTrue(new DocumentFontRepository()
                .templatesNaming("hausschrift", northOwner).stream().anyMatch(use -> use.templateId() == created.id()));
    }

    private static LetterPage storedPage(int templateId) {
        return query("SELECT page::text AS page FROM document_template_letter WHERE template_id = :id;")
                .single(call().bind("id", templateId))
                .map(row -> LetterPage.parse(row.getString("page")))
                .first()
                .orElseThrow();
    }

    @Test
    void aVariantHoldsOnlyPlaceholdersItsOwnerAndItsTemplatesTake() {
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PLACEHOLDER_UNKNOWN,
                () -> header(northOwner, "Tippfehler", "{{tippfehler}}"));
        var variant = header(northOwner, "Platzhalter", "{{station.name}}");
        var legal = templates.create(
                northOwner,
                letter("Rechtlich", "Text").legal().headerEdge(variant.id()).build(),
                author);
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_CALLED_NAME_IN_LEGAL,
                () -> edges.update(
                        northOwner,
                        variant.id(),
                        request(LetterEdgePart.HEADER, "Platzhalter", rowsOf("{{member.calledName}}"), false),
                        author));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_APPOINTMENT_VALUES_OUTSIDE,
                () -> edges.update(
                        northOwner,
                        variant.id(),
                        request(LetterEdgePart.HEADER, "Platzhalter", rowsOf("{{event.name}}"), false),
                        author));
        refused(
                FederationRefusal.LENDING_LOAN_VALUES_OUTSIDE,
                () -> edges.update(
                        northOwner,
                        variant.id(),
                        request(LetterEdgePart.HEADER, "Platzhalter", rowsOf("{{loan.borrowerName}}"), false),
                        author));
        assertEquals(1, templateRepository.findById(legal.id()).orElseThrow().version());
    }

    @Test
    void aRenameKeepsToFreeNames() {
        header(northOwner, "Vergeben", "eins");
        var other = header(northOwner, "Frei", "zwei");
        refused(
                DocumentRefusal.LETTER_EDGE_NAME_TAKEN,
                () -> edges.update(
                        northOwner,
                        other.id(),
                        request(LetterEdgePart.HEADER, "VERGEBEN", rowsOf("zwei"), false),
                        author));
        assertEquals(
                "Frei umbenannt",
                edges.update(
                                northOwner,
                                other.id(),
                                request(LetterEdgePart.HEADER, "Frei umbenannt", rowsOf("zwei"), false),
                                author)
                        .name());
    }

    @Test
    void aVariantPrintsOnlyInFontsItsOwnerReaches() {
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FONT_UNKNOWN,
                () -> edges.create(
                        northOwner,
                        new LetterEdgeRequest(
                                LetterEdgePart.FOOTER, "Fremde Schrift", List.of(), "Niemandsschrift", false),
                        author));
        refused(
                DocumentRefusal.LETTER_EDGE_PART_MISSING,
                () -> edges.create(
                        northOwner, new LetterEdgeRequest(null, "Ohne Teil", List.of(), null, false), author));
    }

    @Test
    void anAssociationsTemplatePrintsItsVariantAndOtherStationsDoNotReachAStationsOwn() {
        var associationVariant = edges.create(
                association, request(LetterEdgePart.HEADER, "Verbandskopf", rowsOf("Verband"), false), author);
        var ofAssociation = templates.create(
                association,
                letter("Verbandsbrief", "Text")
                        .headerEdge(associationVariant.id())
                        .build(),
                author);
        assertEquals(associationVariant.id(), ofAssociation.headerEdgeId());

        var northVariant = header(northOwner, "Nur Nord", "Nord");
        var south = new Owner.Station(stationRepo.create("Kopfzeilen Wache Süd").id());
        stationRepo.setCluster(south.stationId(), cluster.id());
        refused(
                DocumentRefusal.LETTER_EDGE_NOT_HERE,
                () -> templates.create(
                        south,
                        letter("Fremder Kopf", "Text")
                                .headerEdge(northVariant.id())
                                .build(),
                        author));
        refused(
                DocumentRefusal.LETTER_EDGE_NOT_HERE,
                () -> templates.create(
                        association,
                        letter("Stationskopf", "Text")
                                .headerEdge(northVariant.id())
                                .build(),
                        author));
        assertTrue(edges.list(south).stream().noneMatch(listed -> listed.id() == northVariant.id()));
        refused(DocumentRefusal.LETTER_EDGE_NOT_HERE, () -> edges.delete(south, northVariant.id()));
    }

    @Test
    void aStationLeavingTheAssociationKeepsItsVariantsAsRows() {
        var leaving = stationRepo.create("Kopfzeilen Wache Abschied");
        stationRepo.setCluster(leaving.id(), cluster.id());
        var leavingOwner = new Owner.Station(leaving.id());
        var variant = edges.create(
                association, request(LetterEdgePart.FOOTER, "Abschiedsfuß", rowsOf("Verbandsfuß"), false), author);
        var created = templates.create(
                leavingOwner, letter("Bleibt", "Text").footerEdge(variant.id()).build(), author);

        clusterService.releaseStation(cluster.id(), leaving.id());

        var kept = letterOf(created.id());
        assertNull(kept.footerEdge());
        assertEquals(
                List.of("Verbandsfuß"), LetterContent.textsOf(kept.footer()).toList());
        edges.delete(association, variant.id());
    }
}

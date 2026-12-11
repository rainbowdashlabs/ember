/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.MovableClock;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateKind;
import dev.chojo.ember.feature.generator.entity.FieldRect;
import dev.chojo.ember.feature.generator.entity.FillInField;
import dev.chojo.ember.feature.generator.entity.FontStyle;
import dev.chojo.ember.feature.generator.entity.FormBinding;
import dev.chojo.ember.feature.generator.entity.FormField;
import dev.chojo.ember.feature.generator.entity.FormFieldKind;
import dev.chojo.ember.feature.generator.entity.MissingValue;
import dev.chojo.ember.feature.generator.entity.PdfField;
import dev.chojo.ember.feature.generator.entity.PdfFieldKind;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TextAlign;
import dev.chojo.ember.feature.generator.repository.DocumentGenerationRepository;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.generator.repository.LetterEdgeRepository;
import dev.chojo.ember.feature.generator.repository.PdfTemplateRepository;
import dev.chojo.ember.feature.generator.repository.TemplateStationUseRepository;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService.DocumentTemplateResponse;
import dev.chojo.ember.feature.generator.service.font.DefaultFont;
import dev.chojo.ember.feature.generator.service.pdf.FillInFields;
import dev.chojo.ember.feature.generator.service.pdf.PdfStamper;
import dev.chojo.ember.feature.generator.service.pdf.SignatureFields;
import dev.chojo.ember.feature.generator.service.pdf.StampFonts;
import dev.chojo.ember.feature.generator.service.pdf.TestPdfs;
import dev.chojo.ember.feature.knowledgebase.service.KbPdfPictures;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.PdfText;
import dev.chojo.ember.util.Sha256;
import io.javalin.http.UploadedFile;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;

/**
 * PDF templates end to end below the routes: the upload and what is refused at it, the fields checked
 * against the pages, a new version of the PDF keeping the fields, and generating, previewing and self
 * service through the same flow as letters. The PDFs are filled for real and read back.
 */
class PdfTemplateServiceTest extends RepositoryTestBase {
    private static final Instant NOW = Instant.parse("2026-10-03T10:00:00Z");
    private static final FieldRect NAME = new FieldRect(1, 100, 700, 250, 20);

    private static DocumentTemplateService templates;
    private static PdfTemplateService pdfs;
    private static WordFormImportService forms;
    private static DocumentGenerationService generation;
    private static DocumentGeneratorService generator;
    private static SelfServiceDocumentService selfService;
    private static DocumentGenerationRepository log;
    private static DocumentService documents;
    private static Station station;
    private static Owner.Station owner;
    private static StationMember manager;
    private static int author;
    private static StationMember lena;
    private static StationMember ren;
    private static int names;

    @BeforeAll
    static void setup() {
        var clock = new MovableClock(NOW);
        station = stationRepo.create("PDF Vorlagen Wache");
        owner = new Owner.Station(station.id());
        manager = member("pdf-manager@test.com", "Nora", "Fülling");
        author = Objects.requireNonNull(manager.accountId());
        lena = member("pdf-lena@test.com", "Lena", "Schmidt");
        ren = member("pdf-ren@test.com", "Ren", "漢字");

        var backend = localStorage();
        var storage = new StorageService(new StorageBackendResolver(backend), backend);
        documents = newDocumentService(storage);
        var catalogue = newPlaceholderCatalogue();
        var templateRepository = new DocumentTemplateRepository();
        var pdfTemplates = new PdfTemplateRepository();
        var uses = new TemplateStationUseRepository();
        var media = mock(MediaLibraryService.class);
        var fonts = newFontLibrary(storage);
        var issuers = new DocumentIssuerService(stationMemberRepo, uses);
        var checks = new TemplateChecks(
                templateRepository,
                pdfTemplates,
                new LetterChecks(contentBlocks(), media, new LetterEdgeRepository()),
                stationRepo,
                catalogue,
                fonts,
                newOwnerStores(),
                issuers);
        templates = new DocumentTemplateService(
                templateRepository, pdfTemplates, uses, checks, restrictionService, catalogue, newOwnerStores());
        pdfs = new PdfTemplateService(
                templates, templateRepository, pdfTemplates, newDocumentIntake(), storage, newOwnerStores());
        var renderer = new PdfTemplateRenderer(pdfs, new PdfStamper(new StampFonts(DefaultFont.absent())), fonts);
        forms = new WordFormImportService(templates, pdfs, checks, catalogue, fonts, renderer);
        generator = new DocumentGeneratorService(
                templates,
                newPlaceholderResolver(clock),
                catalogue,
                new LetterRenderer(mock(KbPdfPictures.class), media, newStationLogoService(), fonts, newOwnerStores()),
                renderer,
                stationRepo,
                restrictionService,
                clock);
        log = new DocumentGenerationRepository();
        generation = new DocumentGenerationService(
                templates, generator, documents, newDocumentIntake(), log, checks, issuers, clock);
        selfService = new SelfServiceDocumentService(
                templateRepository,
                templates,
                new TemplateStationUseService(templates, uses, restrictionService, issuers),
                generator,
                generation,
                log,
                restrictionService,
                new GuardianPolicy(stationMemberRepo),
                documents,
                stationRepo,
                issuers,
                clock);
    }

    private static StationMember member(String email, String first, String last) {
        return stationMemberRepo.create(
                station.id(), accountRepo.create(email, first, last).id());
    }

    private static StationSession as(StationMember member, StationPermission... permissions) {
        return stationSession(member, permissions);
    }

    private static void refused(Refusal refusal, Executable action) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, action).refusal());
    }

    private static DocumentTemplateRequest request(
            String name, String title, List<PdfField> fields, List<FormBinding> bindings, boolean selfService) {
        return TemplateRequestBuilder.pdf(name)
                .title(title)
                .legal()
                .selfService(selfService)
                .cooldown(30)
                .audience(RestrictionAudience.empty())
                .fields(fields)
                .formBindings(bindings)
                .build();
    }

    private static DocumentTemplateRequest request(String name, PdfField... fields) {
        return request(name, null, List.of(fields), List.of(), false);
    }

    private static PdfField text(FieldRect rect, @Nullable String text) {
        return new PdfField(PdfFieldKind.TEXT, rect, text, 11, TextAlign.LEFT, false, null);
    }

    private static PdfField signature(FieldRect rect, @Nullable SignatureRole role) {
        return new PdfField(PdfFieldKind.SIGNATURE, rect, null, 0, null, false, role);
    }

    /** A PDF template with its PDF, ready for fields. */
    private static DocumentTemplateResponse uploaded(String name, byte[] pdf) {
        var created = templates.create(owner, request(name), author);
        return pdfs.upload(owner, created.id(), TestUploads.of("form.pdf", "application/pdf", pdf), author);
    }

    private static DocumentTemplateResponse withFields(
            DocumentTemplateResponse template, DocumentTemplateRequest change) {
        return templates.update(owner, template.id(), change, author);
    }

    @Test
    void aPdfIsTakenWithItsPagesAndFormFields() throws IOException {
        byte[] form = TestPdfs.withForm();

        var template = uploaded("Formular", form);

        var pdf = Objects.requireNonNull(template.pdf());
        assertEquals(DocumentTemplateKind.PDF, template.kind());
        assertEquals(2, template.version());
        assertEquals(1, pdf.inspection().pages().size());
        assertEquals("form.pdf", pdf.fileName());
        assertEquals(Sha256.hex(form), pdf.sha256());
        assertEquals(
                List.of(
                        new FormField(
                                "person.name",
                                FormFieldKind.TEXT,
                                new FieldRect(1, 100, 600, 200, 20),
                                "Name der Person",
                                "Alt"),
                        new FormField("agree", FormFieldKind.CHECK, new FieldRect(1, 100, 500, 20, 20), null, null)),
                pdf.inspection().formFields());
        assertArrayEquals(form, pdfs.current(owner, template.id()).orElseThrow().data());
    }

    @Test
    void aTurnedAndCroppedPageIsReadAsItIs() throws IOException {
        var template = uploaded("Quer", TestPdfs.turned(90, new PDRectangle(20, 30, 500, 700)));

        var page = Objects.requireNonNull(template.pdf()).inspection().pages().getFirst();

        assertEquals(90, page.rotation());
        assertEquals(20, page.x(), 0.01);
        assertEquals(30, page.y(), 0.01);
        assertEquals(500, page.width(), 0.01);
    }

    @Test
    void onlyAPdfThatOpensWithoutAPasswordIsTaken() throws IOException {
        var letter = templates.create(
                owner, TemplateRequestBuilder.letter("Brief für PDF").build(), author);
        var template = templates.create(owner, request("Geschützt"), author);
        byte[] locked = TestPdfs.protectedBy("owner", "user");

        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_NOT_PDF,
                () -> pdfs.upload(
                        owner, letter.id(), TestUploads.of("a.pdf", "application/pdf", TestPdfs.plain(1)), 0));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PDF_NOT_A_PDF,
                () -> pdfs.upload(owner, template.id(), TestUploads.of("a.txt", "text/plain", "Hallo".getBytes()), 0));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PDF_PASSWORD,
                () -> pdfs.upload(owner, template.id(), TestUploads.of("a.pdf", "application/pdf", locked), 0));
        refused(DocumentRefusal.DOCUMENT_UPLOAD_MISSING_FILE, () -> pdfs.upload(owner, template.id(), null, author));

        var taken = pdfs.upload(
                owner,
                template.id(),
                TestUploads.of("a.pdf", "application/pdf", TestPdfs.protectedBy("owner", "")),
                author);
        assertNotNull(taken.pdf());
        assertTrue(pdfs.current(owner, letter.id()).isEmpty());
    }

    @Test
    void fieldsWaitForThePdf() {
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PDF_MISSING,
                () -> templates.create(owner, request("Ohne PDF", text(NAME, "x")), author));
        var empty = templates.create(owner, request("Noch leer"), author);
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PDF_MISSING,
                () -> generation.generate(as(manager), empty.id(), lena.id(), null));
    }

    @Test
    void aWordFormBecomesATemplateFilledFromDataAndAnswers() throws IOException {
        byte[] docx;
        try (var in =
                Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("generator/change-form.docx"))) {
            docx = in.readAllBytes();
        }
        var upload = TestUploads.of(
                "Änderungsmeldung.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docx);
        WordFormImportService.WordFormImport imported;
        try {
            imported = forms.importForm(owner, upload, Map.of(), author);
        } catch (RefusalResponse refused) {
            assumeTrue(
                    refused.refusal() != DocumentRefusal.DOCUMENT_FORM_IMPORT_FAILED, "LibreOffice is not available");
            throw refused;
        }

        var template = imported.template();
        assertEquals("Änderungsmeldung", template.name());
        assertEquals(DocumentTemplateKind.PDF, template.kind());
        assertEquals(17, template.fields().size());
        assertEquals(10, template.questions().size(), "the station keeps no id number, so it is asked");
        assertEquals(List.of(), imported.unplaced());
        assertEquals(List.of(), imported.fonts(), "the form is drawn in a font every server has");

        var generated = generation.generate(
                as(manager),
                template.id(),
                lena.id(),
                null,
                Map.of("ist_am", "2026-09-30", "aus_dem_verein_ausgetreten", "true", "sonstiges", "Umzug"));
        var document = documents
                .read(memberDocumentRepo.findById(generated.documentId()).orElseThrow())
                .orElseThrow();
        String text = PdfText.extract(document);
        for (String printed : List.of("PDF Vorlagen Wache", "Nora Fülling", "Schmidt", "Lena", "30.09.2026", "Umzug")) {
            assertTrue(text.contains(printed), printed + " in " + text);
        }
        assertTrue(!text.contains("keine"), "an answer replaces the suggestion");
        refused(
                DocumentRefusal.DOCUMENT_FORM_IMPORT_NO_FIELDS,
                () -> forms.importForm(
                        owner,
                        TestUploads.of(
                                "brief.docx",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                certificateDocx()),
                        Map.of(),
                        author));
    }

    @Test
    void aFontTheStationLacksIsReplacedOnlyByOneChosenForIt() throws IOException {
        byte[] docx = withFont("Frutiger 45 Light");
        var missing = forms.fontsOf(owner, wordUpload(docx));
        assertEquals(List.of("Frutiger 45 Light"), missing.missing());
        assertEquals(
                Map.of("Frutiger 45 Light", new WordFormImportService.Suggestion("Open Sans", false)),
                missing.suggested(),
                "a look-alike is offered first");

        refused(
                DocumentRefusal.DOCUMENT_FORM_IMPORT_FONT_UNCHOSEN,
                () -> forms.importForm(owner, wordUpload(docx), Map.of(), author));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FONT_UNKNOWN,
                () -> forms.importForm(
                        owner, wordUpload(docx), drawnIn("Frutiger 45 Light", "Nirgendwo Sans", null), author));
        refused(
                DocumentRefusal.DOCUMENT_FORM_IMPORT_FONT_SIZE_INVALID,
                () -> forms.importForm(
                        owner, wordUpload(docx), drawnIn("Frutiger 45 Light", "Open Sans", 151), author));

        WordFormImportService.WordFormImport imported;
        try {
            imported = forms.importForm(owner, wordUpload(docx), drawnIn("Frutiger 45 Light", "", null), author);
        } catch (RefusalResponse refused) {
            assumeTrue(
                    refused.refusal() != DocumentRefusal.DOCUMENT_FORM_IMPORT_FAILED, "LibreOffice is not available");
            throw refused;
        }
        assertEquals(
                List.of(new WordFormImportService.FontReplacement("Frutiger 45 Light", missing.defaultFamily(), 100)),
                imported.fonts());

        var lookalike =
                forms.importForm(owner, wordUpload(docx), drawnIn("Frutiger 45 Light", "Open Sans", 90), author);
        assertEquals(
                List.of(new WordFormImportService.FontReplacement("Frutiger 45 Light", "Open Sans Light", 90)),
                lookalike.fonts(),
                "a light weight is drawn in the light cut");

        var regular = forms.importForm(
                owner,
                wordUpload(docx),
                Map.of(
                        "Frutiger 45 Light",
                        new WordFormImportService.ChosenFont(
                                "Open Sans", null, WordFormImportService.FontWeight.REGULAR)),
                author);
        assertEquals(
                List.of(new WordFormImportService.FontReplacement("Frutiger 45 Light", "Open Sans", 100)),
                regular.fonts(),
                "a weight asked for wins over the one the name says");
        refused(
                DocumentRefusal.DOCUMENT_FORM_IMPORT_FONT_WEIGHT_UNAVAILABLE,
                () -> forms.importForm(
                        owner,
                        wordUpload(docx),
                        Map.of(
                                "Frutiger 45 Light",
                                new WordFormImportService.ChosenFont(
                                        "Carlito", null, WordFormImportService.FontWeight.LIGHT)),
                        author));
        var missing2 = forms.fontsOf(owner, wordUpload(docx));
        assertEquals(List.of("Frutiger 45 Light"), missing2.light());
        assertTrue(missing2.lightCuts().contains("Open Sans"));
    }

    @Test
    void aFormIsDrawnInItsOwnFontsAndWithTheReplacementsToCompare() throws IOException {
        byte[] docx = withFont("Frutiger 45 Light");
        byte[] replaced;
        try {
            replaced = forms.preview(
                    owner,
                    wordUpload(docx),
                    drawnIn("Frutiger 45 Light", "Open Sans", 95),
                    WordFormImportService.PreviewVersion.REPLACED,
                    List.of());
        } catch (RefusalResponse refused) {
            assumeTrue(
                    refused.refusal() != DocumentRefusal.DOCUMENT_FORM_IMPORT_FAILED, "LibreOffice is not available");
            throw refused;
        }
        assertTrue(
                fontsIn(replaced).stream().anyMatch(font -> font.contains("OpenSans-Light")),
                fontsIn(replaced).toString());

        byte[] guessed = forms.preview(
                owner, wordUpload(docx), Map.of(), WordFormImportService.PreviewVersion.ORIGINAL, List.of());
        for (byte[] pdf : List.of(replaced, guessed)) {
            String text = PdfText.extract(pdf);
            for (String sample : List.of("Mustermann", "Max", "30.09.2026", "keine")) {
                assertTrue(text.contains(sample), "both sides show the example values: " + sample + " in " + text);
            }
        }
        var guessedFonts = fontsIn(guessed);
        assertTrue(
                guessedFonts.stream().anyMatch(font -> font.contains("OpenSans-Light")),
                "without its file the original is drawn in the look-alike, not in a serif fallback: " + guessedFonts);

        var ownFile = new WordFormImportService.OriginalFont(
                "Frutiger 45 Light",
                TestUploads.of("Frutiger.ttf", "font/ttf", resourceBytes("fonts/LiberationSerif-Regular.ttf")));
        var withFile = fontsIn(forms.preview(
                owner, wordUpload(docx), Map.of(), WordFormImportService.PreviewVersion.ORIGINAL, List.of(ownFile)));
        assertTrue(
                withFile.stream().anyMatch(font -> font.contains("LiberationSerif")),
                "a file handed in draws its family whatever the file calls itself: " + withFile);
        assertEquals(List.of(), forms.fontsOf(owner, wordUpload(docx)).embedded());

        var nineFonts = new ArrayList<WordFormImportService.OriginalFont>();
        for (int index = 0; index < 9; index++) {
            nineFonts.add(new WordFormImportService.OriginalFont(
                    "Frutiger 45 Light", TestUploads.of("font" + index + ".ttf", "font/ttf", new byte[] {0, 1, 0, 0})));
        }
        refused(
                DocumentRefusal.DOCUMENT_FORM_PREVIEW_TOO_MANY_FONTS,
                () -> forms.preview(
                        owner, wordUpload(docx), Map.of(), WordFormImportService.PreviewVersion.ORIGINAL, nineFonts));
    }

    private static List<String> fontsIn(byte[] pdf) throws IOException {
        var names = new ArrayList<String>();
        try (var document = Loader.loadPDF(pdf)) {
            for (var page : document.getPages()) {
                var resources = page.getResources();
                for (var name : resources.getFontNames())
                    names.add(resources.getFont(name).getName());
            }
        }
        return names;
    }

    private byte[] resourceBytes(String name) throws IOException {
        try (var in = Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(name))) {
            return in.readAllBytes();
        }
    }

    private static Map<String, WordFormImportService.ChosenFont> drawnIn(
            String family, String replacement, @Nullable Integer size) {
        return Map.of(family, new WordFormImportService.ChosenFont(replacement, size, null));
    }

    @Test
    void aFontWithAStandInOfTheSameMeasureIsStillAsked() throws IOException {
        byte[] docx = withFont("Calibri");
        var missing = forms.fontsOf(owner, wordUpload(docx));
        assertEquals(List.of("Calibri"), missing.missing());
        assertEquals(Map.of("Calibri", new WordFormImportService.Suggestion("Carlito", true)), missing.suggested());
        refused(
                DocumentRefusal.DOCUMENT_FORM_IMPORT_FONT_UNCHOSEN,
                () -> forms.importForm(owner, wordUpload(docx), Map.of(), author));

        WordFormImportService.WordFormImport imported;
        try {
            imported = forms.importForm(owner, wordUpload(docx), drawnIn("Calibri", "Carlito", null), author);
        } catch (RefusalResponse refused) {
            assumeTrue(
                    refused.refusal() != DocumentRefusal.DOCUMENT_FORM_IMPORT_FAILED, "LibreOffice is not available");
            throw refused;
        }
        assertEquals(List.of(new WordFormImportService.FontReplacement("Calibri", "Carlito", 100)), imported.fonts());
    }

    private static UploadedFile wordUpload(byte[] docx) {
        return TestUploads.of(
                "Schriftprobe.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docx);
    }

    /** The stand-in form with its text set in another family than the one every server has. */
    private byte[] withFont(String family) throws IOException {
        byte[] docx;
        try (var in =
                Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("generator/change-form.docx"))) {
            docx = in.readAllBytes();
        }
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(docx));
                var copy = new ZipOutputStream(out)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                byte[] part = zip.readAllBytes();
                if (entry.getName().equals("word/document.xml")) {
                    part = new String(part, StandardCharsets.UTF_8)
                            .replace("Liberation Sans", family)
                            .getBytes(StandardCharsets.UTF_8);
                }
                copy.putNextEntry(new ZipEntry(entry.getName()));
                copy.write(part);
                copy.closeEntry();
            }
        }
        return out.toByteArray();
    }

    private byte[] certificateDocx() throws IOException {
        try (var in =
                Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("generator/certificate.docx"))) {
            return in.readAllBytes();
        }
    }

    @Test
    void fieldsAreHeldToThePagesAndTheirKind() throws IOException {
        var template = uploaded("Prüfung", TestPdfs.withForm());
        var tooMany = new ArrayList<PdfField>();
        for (int index = 0; index <= PdfLayoutChecks.MAX_FIELDS; index++) tooMany.add(text(NAME, "x"));

        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_OFF_PAGE,
                () -> withFields(template, request("Prüfung", text(new FieldRect(1, 500, 700, 200, 20), "x"))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_OFF_PAGE,
                () -> withFields(template, request("Prüfung", text(new FieldRect(2, 100, 700, 200, 20), "x"))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_INCOMPLETE,
                () -> withFields(template, request("Prüfung", text(NAME, " "))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_INCOMPLETE,
                () -> withFields(template, request("Prüfung", signature(NAME, null))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_SIZE_OUT_OF_BOUNDS,
                () -> withFields(
                        template,
                        request(
                                "Prüfung",
                                new PdfField(PdfFieldKind.TEXT, NAME, "x", 100, TextAlign.LEFT, false, null))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_SIGNER_TWICE,
                () -> withFields(
                        template,
                        request(
                                "Prüfung",
                                signature(NAME, SignatureRole.PARTICIPANT),
                                signature(NAME, SignatureRole.PARTICIPANT))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FORM_FIELD_UNKNOWN,
                () -> withFields(
                        template, request("Prüfung", null, List.of(), List.of(new FormBinding("person", "x")), false)));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_SIGNER_TWICE,
                () -> withFields(
                        template,
                        request(
                                "Prüfung",
                                signature(NAME, SignatureRole.EACH_GUARDIAN),
                                signature(NAME, SignatureRole.GUARDIAN_2))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PLACEHOLDER_UNKNOWN,
                () -> withFields(template, request("Prüfung", text(NAME, "{{signature.issuer}}"))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PLACEHOLDER_UNKNOWN,
                () -> withFields(template, request("Prüfung", text(NAME, "{{member.shoeSize}}"))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_TOO_MANY_FIELDS,
                () -> withFields(template, request("Prüfung", null, tooMany, List.of(), false)));
    }

    @Test
    void whatIsWrittenComesBackAsWritten() throws IOException {
        var template = uploaded("Gespeichert", TestPdfs.withForm());
        var field = new PdfField(PdfFieldKind.CHECK, NAME, "{{member.fullName}}", 0, null, true, null);

        var saved = withFields(
                template,
                request(
                        "Gespeichert",
                        null,
                        List.of(field, signature(new FieldRect(1, 100, 100, 150, 40), SignatureRole.ISSUER)),
                        List.of(new FormBinding("person.name", " {{member.fullName}} "), new FormBinding("agree", "")),
                        false));

        assertEquals(
                List.of(
                        new PdfField(
                                PdfFieldKind.CHECK,
                                NAME,
                                "{{member.fullName}}",
                                PdfLayoutChecks.DEFAULT_FONT_SIZE,
                                TextAlign.LEFT,
                                false,
                                null),
                        new PdfField(
                                PdfFieldKind.SIGNATURE,
                                new FieldRect(1, 100, 100, 150, 40),
                                null,
                                PdfLayoutChecks.DEFAULT_FONT_SIZE,
                                TextAlign.LEFT,
                                false,
                                SignatureRole.ISSUER)),
                saved.fields());
        assertEquals(List.of(new FormBinding("person.name", "{{member.fullName}}")), saved.formBindings());
        assertEquals(3, saved.version());
    }

    /**
     * A check field and the binding of a check box keep their condition, trimmed, and a blank one as none; a
     * text field and the binding of a text field drop one.
     */
    @Test
    void onlyACheckKeepsACondition() throws IOException {
        var template = uploaded("Geschlecht", TestPdfs.withForm());
        var other = new FieldRect(1, 100, 600, 250, 20);
        String divers = "member.userType != \"weiblich\" && member.userType != \"männlich\"";
        var sent = List.of(
                compared(PdfFieldKind.CHECK, NAME, " " + divers + " "),
                compared(PdfFieldKind.CHECK, other, "   "),
                compared(PdfFieldKind.TEXT, new FieldRect(1, 100, 500, 250, 20), "member.userType == \"divers\""));
        var bindings = List.of(
                new FormBinding("agree", "{{member.fullName}}", " member.userType == \"weiblich\" "),
                new FormBinding("person.name", "{{member.fullName}}", "member.userType == \"weiblich\""));

        var saved = withFields(template, request("Geschlecht", null, sent, bindings, false));

        assertEquals(
                Arrays.asList(divers, null, null),
                saved.fields().stream().map(PdfField::checkCondition).toList());
        assertEquals(
                List.of(
                        new FormBinding("agree", "{{member.fullName}}", "member.userType == \"weiblich\""),
                        new FormBinding("person.name", "{{member.fullName}}", null)),
                saved.formBindings());
        assertEquals(saved.fields(), templates.detail(owner, template.id()).fields());
    }

    /** A check with a condition needs no text of its own; the condition decides and its keys are checked. */
    @Test
    void aConditionStandsInForTheTextOfACheck() throws IOException {
        var template = uploaded("Bedingung ohne Text", TestPdfs.withForm());
        var field = new PdfField(
                PdfFieldKind.CHECK,
                NAME,
                "",
                11,
                TextAlign.LEFT,
                false,
                null,
                null,
                FontStyle.REGULAR,
                false,
                false,
                null,
                false,
                null,
                false,
                "member.userType == \"divers\"");
        var binding = new FormBinding("agree", "", "!empty(member.userType)");

        var saved = withFields(template, request("Bedingung ohne Text", null, List.of(field), List.of(binding), false));

        assertEquals("member.userType == \"divers\"", saved.fields().getFirst().checkCondition());
        assertEquals(List.of(binding), saved.formBindings());
    }

    /**
     * A condition that cannot be read, that refers to a placeholder the template does not know or that is too
     * long is refused.
     */
    @Test
    void aConditionThatCannotBeUsedIsRefused() throws IOException {
        var template = uploaded("Bedingung abgelehnt", TestPdfs.withForm());
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_CONDITION_NOT_READ,
                () -> withFields(
                        template,
                        request("Bedingung abgelehnt", compared(PdfFieldKind.CHECK, NAME, "member.userType == "))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PLACEHOLDER_UNKNOWN,
                () -> withFields(
                        template,
                        request("Bedingung abgelehnt", compared(PdfFieldKind.CHECK, NAME, "member.nothing == \"x\""))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_CONDITION_NOT_READ,
                () -> withFields(
                        template,
                        request(
                                "Bedingung abgelehnt",
                                null,
                                List.of(),
                                List.of(new FormBinding("agree", "{{member.fullName}}", "wenn(1, 2)")),
                                false)));
        String tooLong = "x".repeat(PdfLayoutChecks.MAX_CHECK_CONDITION + 1);
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_TEXT_TOO_LONG,
                () -> withFields(
                        template, request("Bedingung abgelehnt", compared(PdfFieldKind.CHECK, NAME, tooLong))));
    }

    private static PdfField compared(PdfFieldKind kind, FieldRect rect, String condition) {
        return new PdfField(
                kind,
                rect,
                "{{member.fullName}}",
                11,
                TextAlign.LEFT,
                false,
                null,
                null,
                FontStyle.REGULAR,
                false,
                false,
                null,
                false,
                null,
                false,
                condition);
    }

    /** A signature field keeps its text, trimmed, and whether it draws its line and prints the text. */
    @Test
    void aSignatureFieldKeepsItsTextAndItsTwoSwitches() throws IOException {
        var template = uploaded("Unterschrift", TestPdfs.plain(1));
        var rect = new FieldRect(1, 100, 100, 150, 40);
        var sent = new PdfField(
                PdfFieldKind.SIGNATURE,
                rect,
                "  Unterschrift {{guardian1.fullName}} ",
                9,
                TextAlign.CENTER,
                false,
                SignatureRole.GUARDIAN_1,
                null,
                FontStyle.REGULAR,
                true,
                true);

        var saved = withFields(template, request("Unterschrift", null, List.of(sent), List.of(), false));

        assertEquals(
                List.of(new PdfField(
                        PdfFieldKind.SIGNATURE,
                        rect,
                        "Unterschrift {{guardian1.fullName}}",
                        9,
                        TextAlign.CENTER,
                        false,
                        SignatureRole.GUARDIAN_1,
                        null,
                        FontStyle.REGULAR,
                        true,
                        true)),
                saved.fields());
    }

    /**
     * A signature field keeps what its signer confirms, trimmed, and an empty one leaves the default. Every
     * field a box asks for, here the one of the guardian a member without guardians still gets, confirms
     * it; a statement longer than one is refused.
     */
    @Test
    void aSignatureFieldKeepsWhatItsSignerConfirms() throws IOException {
        var template = uploaded("Erklärung", TestPdfs.plain(1));
        var guardians = stated(new FieldRect(1, 100, 100, 150, 40), SignatureRole.EACH_GUARDIAN, "  Ich bin dafür. ");
        var participant = stated(new FieldRect(1, 100, 200, 150, 40), SignatureRole.PARTICIPANT, "   ");

        var saved = withFields(template, request("Erklärung", null, List.of(guardians, participant), List.of(), false));

        assertEquals("Ich bin dafür.", saved.fields().get(0).statement());
        assertNull(saved.fields().get(1).statement());
        var statements = generator.fieldStatements(template.id(), lena.id());
        assertEquals(DocumentLanguage.DE, statements.language());
        assertEquals(Map.of("guardian1", "Ich bin dafür."), statements.byField());
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_STATEMENT_TOO_LONG,
                () -> withFields(
                        template,
                        request(
                                "Erklärung",
                                null,
                                List.of(stated(
                                        new FieldRect(1, 100, 100, 150, 40),
                                        SignatureRole.PARTICIPANT,
                                        "x".repeat(SignatureStatementChecks.MAX_STATEMENT + 1))),
                                List.of(),
                                false)));
        assertEquals(
                Map.of(),
                generator.fieldStatements(Integer.MAX_VALUE, lena.id()).byField(),
                "a template that is gone leaves every field to its default");
    }

    /**
     * A field to fill in keeps its signer, its label, whether it is required and its length, and becomes an
     * empty text field in the generated document named after the signature field of its signer, carrying
     * label, required flag and length. One without a label or a signer, with a length outside 1 to 500, or
     * for a signer without a signature field is refused.
     */
    @Test
    void aFieldToFillInBecomesATextFieldOfItsSigner() throws IOException {
        var template = uploaded("Notfall", TestPdfs.plain(1));
        var rect = new FieldRect(1, 100, 300, 150, 20);
        var signatureField = signature(new FieldRect(1, 100, 100, 150, 40), SignatureRole.PARTICIPANT);

        var saved = withFields(
                template,
                request(
                        "Notfall",
                        null,
                        List.of(signatureField, fillIn(rect, SignatureRole.PARTICIPANT, "  Notfallnummer ", true, 30)),
                        List.of(),
                        false));

        var kept = saved.fields().get(1);
        assertEquals(PdfFieldKind.FILL_IN, kept.kind());
        assertEquals("Notfallnummer", kept.text());
        assertEquals(SignatureRole.PARTICIPANT, kept.role());
        assertTrue(kept.required());
        assertEquals(30, kept.maxLength());

        var filed = generation.generate(as(manager), template.id(), lena.id(), null);
        var document = memberDocumentRepo.findById(filed.documentId()).orElseThrow();
        byte[] pdf = documents.open(document, DocumentDoor.STATION).orElseThrow();
        assertEquals(
                List.of(new FillInField("fill-participant-1", "participant", "Notfallnummer", true, 30)),
                FillInFields.of(pdf));
        assertEquals(List.of("participant"), SignatureFields.unsigned(pdf));

        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FILL_IN_INCOMPLETE,
                () -> withFields(
                        template, request("Notfall", signatureField, fillIn(rect, null, "Nummer", false, null))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FILL_IN_INCOMPLETE,
                () -> withFields(
                        template,
                        request("Notfall", signatureField, fillIn(rect, SignatureRole.PARTICIPANT, " ", false, null))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FILL_IN_LABEL_TOO_LONG,
                () -> withFields(
                        template,
                        request(
                                "Notfall",
                                signatureField,
                                fillIn(rect, SignatureRole.PARTICIPANT, "x".repeat(101), false, null))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FILL_IN_LENGTH_OUT_OF_RANGE,
                () -> withFields(
                        template,
                        request(
                                "Notfall",
                                signatureField,
                                fillIn(rect, SignatureRole.PARTICIPANT, "Nummer", false, 501))));
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_FILL_IN_WITHOUT_SIGNATURE,
                () -> withFields(
                        template,
                        request(
                                "Notfall",
                                signatureField,
                                fillIn(rect, SignatureRole.EACH_GUARDIAN, "Nummer", false, null))));
    }

    private static PdfField fillIn(
            FieldRect rect, @Nullable SignatureRole role, String label, boolean required, @Nullable Integer maxLength) {
        return new PdfField(
                PdfFieldKind.FILL_IN,
                rect,
                label,
                0,
                TextAlign.LEFT,
                false,
                role,
                null,
                FontStyle.REGULAR,
                false,
                false,
                null,
                required,
                maxLength);
    }

    private static PdfField stated(FieldRect rect, SignatureRole role, String statement) {
        return new PdfField(
                PdfFieldKind.SIGNATURE,
                rect,
                null,
                0,
                TextAlign.LEFT,
                false,
                role,
                null,
                FontStyle.REGULAR,
                false,
                false,
                statement);
    }

    /** A new version of the PDF keeps the fields; documents filled before keep naming the old one. */
    @Test
    void aNewUploadKeepsTheFieldsAndTheOldDocumentsTheirPdf() throws IOException {
        var template = withFields(
                uploaded("Neue Fassung", TestPdfs.plain(1)),
                request("Neue Fassung", text(NAME, "{{member.fullName}}")));
        var before = generation.generate(as(manager), template.id(), lena.id(), null);

        var reuploaded = pdfs.upload(
                owner, template.id(), TestUploads.of("neu.pdf", "application/pdf", TestPdfs.plain(2)), author);
        var after = generation.generate(as(manager), template.id(), lena.id(), null);

        var oldOriginal = Objects.requireNonNull(template.pdf()).id();
        var newOriginal = Objects.requireNonNull(reuploaded.pdf()).id();
        assertNotEquals(oldOriginal, newOriginal);
        assertEquals(template.version() + 1, reuploaded.version());
        assertEquals(template.fields(), reuploaded.fields());
        assertEquals(2, reuploaded.pdf().inspection().pages().size());
        assertEquals(
                oldOriginal, log.findById(before.generationId()).orElseThrow().pdfOriginalId());
        assertEquals(
                newOriginal, log.findById(after.generationId()).orElseThrow().pdfOriginalId());
    }

    @Test
    void aPdfTemplateIsGeneratedAndFiledLikeALetter() throws IOException {
        var template = withFields(
                uploaded("Einverständnis", TestPdfs.withForm()),
                request(
                        "Einverständnis",
                        "Einverständnis {{member.fullName}}",
                        List.of(
                                text(NAME, "{{member.fullName}}"),
                                signature(new FieldRect(1, 100, 100, 150, 40), SignatureRole.GUARDIAN_1)),
                        List.of(new FormBinding("person.name", "{{station.name}}")),
                        false));

        var filed = generation.generate(as(manager), template.id(), lena.id(), null);

        assertEquals("Einverständnis Lena Schmidt", filed.title());
        var document = memberDocumentRepo.findById(filed.documentId()).orElseThrow();
        byte[] pdf = documents.open(document, DocumentDoor.STATION).orElseThrow();
        String text = Objects.requireNonNull(PdfText.extract(pdf));
        assertTrue(text.contains("Lena Schmidt"), text);
        assertTrue(text.contains("PDF Vorlagen Wache"), text);
        try (var read = Loader.loadPDF(pdf)) {
            assertNotNull(read.getDocumentCatalog().getAcroForm(null).getField("guardian1"));
        }
        var entry = log.findById(filed.generationId()).orElseThrow();
        assertEquals(Sha256.hex(pdf), entry.fileSha256());
        assertEquals(Objects.requireNonNull(template.pdf()).id(), entry.pdfOriginalId());
    }

    @Test
    void selfServiceFillsAPdfTemplateAndWaitsLikeALetter() throws IOException {
        var template = withFields(
                uploaded("Selbst", TestPdfs.plain(1)),
                request("Selbst", null, List.of(text(NAME, "{{member.fullName}}")), List.of(), true));

        var filed = selfService.generate(as(lena), template.id(), lena.id());

        assertTrue(filed.documentId() > 0);
        refused(
                DocumentRefusal.DOCUMENT_SELF_SERVICE_COOLING_DOWN,
                () -> selfService.generate(as(lena), template.id(), lena.id()));
    }

    /**
     * Text and check fields take functions of placeholders: the first value there is, those there are joined,
     * a check whose condition reads a function, and a function none of whose values is there is missing.
     */
    @Test
    void fieldsTakeFunctionsOfPlaceholders() throws IOException {
        var first = new FieldRect(1, 100, 600, 250, 20);
        var missing = new FieldRect(1, 100, 400, 250, 20);
        var crossed = new FieldRect(1, 100, 500, 20, 20);
        var empty = new FieldRect(1, 200, 500, 20, 20);
        String firstName = "coalesce(guardian1.fullName, member.firstName)";
        var template = withFields(
                uploaded("Funktionen PDF", TestPdfs.plain(1)),
                request(
                        "Funktionen PDF",
                        text(NAME, "{{join(\" / \", guardian1.fullName, station.name, member.firstName)}}"),
                        text(first, "{{ coalesce( guardian1.fullName ,member.fullName ) }}"),
                        text(missing, "{{coalesce(guardian1.fullName, guardian2.fullName)}}"),
                        checkOn(crossed, firstName + " == \"lena\""),
                        checkOn(empty, firstName + " == \"Max\"")));

        var preview = generation.preview(as(manager), template.id(), lena.id(), null);

        byte[] pdf = Base64.getDecoder().decode(preview.pdfBase64());
        String text = Objects.requireNonNull(PdfText.extract(pdf));
        assertTrue(text.contains("PDF Vorlagen Wache / Lena"), text);
        assertTrue(text.contains("Lena Schmidt"), text);
        var picture = TestPdfs.picture(pdf);
        assertTrue(TestPdfs.darkAt(picture, 110, 510));
        assertFalse(TestPdfs.darkAt(picture, 210, 510));
        assertEquals(
                List.of("coalesce(guardian1.fullName, guardian2.fullName)"),
                preview.missing().stream().map(MissingValue::key).toList());
        assertTrue(
                preview.missing().getFirst().label().startsWith("erstes von: "),
                preview.missing().toString());
    }

    private static PdfField checkOn(FieldRect rect, String condition) {
        return new PdfField(
                PdfFieldKind.CHECK,
                rect,
                "",
                10,
                TextAlign.LEFT,
                false,
                null,
                null,
                FontStyle.REGULAR,
                false,
                false,
                null,
                false,
                null,
                false,
                condition);
    }

    /** The preview names the characters no font can print, and shows labels where there is no member. */
    @Test
    void thePreviewNamesWhatCannotBePrinted() throws IOException {
        var template = withFields(
                uploaded("Vorschau PDF", TestPdfs.plain(1)),
                request("Vorschau PDF", text(NAME, "{{member.fullName}}")));

        var forRen = generation.preview(as(manager), template.id(), ren.id(), null);
        var labelled = generation.previewDraft(
                as(manager, StationPermission.DOCUMENT_TEMPLATE_EDIT),
                request("Vorschau PDF", text(NAME, "{{member.fullName}}")),
                template.id(),
                null);

        assertEquals(List.of("漢", "字"), forRen.unprintable());
        String text = Objects.requireNonNull(PdfText.extract(Base64.getDecoder().decode(labelled.pdfBase64())));
        assertTrue(text.contains("[Vor- und Nachname]"), text);
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PDF_MISSING,
                () -> generation.previewDraft(
                        as(manager, StationPermission.DOCUMENT_TEMPLATE_EDIT),
                        request("Vorschau PDF", text(NAME, "{{member.fullName}}")),
                        null,
                        null));
    }

    /** A preview without a member leaves a box with a condition empty rather than showing it as ticked. */
    @Test
    void aPreviewWithoutAMemberLeavesConditionsUnticked() throws IOException {
        var box = new FieldRect(1, 100, 500, 20, 20);
        var draft = request("Bedingung Vorschau", checkOn(box, "member.userType == \"Mitglied\""));
        var template = withFields(uploaded("Bedingung Vorschau", TestPdfs.plain(1)), draft);

        var labelled = generation.previewDraft(
                as(manager, StationPermission.DOCUMENT_TEMPLATE_EDIT), draft, template.id(), null);

        assertFalse(TestPdfs.darkAt(TestPdfs.picture(Base64.getDecoder().decode(labelled.pdfBase64())), 110, 510));
    }

    /** A text field prints the part of an if that its condition picks; an unknown key inside an if is refused. */
    @Test
    void aTextFieldPrintsThePartAnIfPicks() throws IOException {
        var template = withFields(
                uploaded("Wenn PDF", TestPdfs.plain(1)),
                request(
                        "Wenn PDF",
                        text(NAME, "{{if(member.firstName == \"Lena\", \"Hallo Lena\", \"Hallo Gast\")}}"),
                        text(new FieldRect(1, 100, 500, 250, 20), "{{if(age(member.birthDate) >= 0, \"geboren\")}}")));

        var preview = generation.preview(as(manager), template.id(), lena.id(), null);

        String text = Objects.requireNonNull(PdfText.extract(Base64.getDecoder().decode(preview.pdfBase64())));
        assertTrue(text.contains("Hallo Lena"), text);
        assertFalse(text.contains("Hallo Gast"), text);
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_PLACEHOLDER_UNKNOWN,
                () -> withFields(template, request("Wenn PDF", text(NAME, "{{if(member.nothing == \"x\", \"a\")}}"))));
    }
}

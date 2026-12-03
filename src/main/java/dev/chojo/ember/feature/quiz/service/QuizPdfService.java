/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.entity.PaperSheetSnapshot;
import dev.chojo.ember.feature.quiz.entity.PaperSheetSnapshot.PrintedQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.DocumentName;
import dev.chojo.ember.util.DocumentNumber;
import dev.chojo.ember.util.DocumentWord;
import dev.chojo.ember.util.ExportedDocument;
import dev.chojo.ember.util.TypstCompiler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Prints a test as a sheet, either the questions to hand out or the answers to mark against. The
 * sheet is the {@code quiz-sheet.typ} template in the station's document language, fed with the
 * test as data, so nothing a question contains is ever read as markup.
 */
@Singleton
public class QuizPdfService {
    private static final String TEMPLATE = "quiz-sheet.typ";
    /** The longest side a further picture is printed from. */
    private static final int PICTURE_SIDE = 1024;

    private final QuizTestRepository testRepository;
    private final QuizCatalogRepository catalogRepository;
    private final QuizQuestionImageService imageService;
    private final QuizQuestionPictureService pictureService;
    private final StationRepository stationRepository;

    @Inject
    public QuizPdfService(
            QuizTestRepository testRepository,
            QuizCatalogRepository catalogRepository,
            QuizQuestionImageService imageService,
            QuizQuestionPictureService pictureService,
            StationRepository stationRepository) {
        this.testRepository = testRepository;
        this.catalogRepository = catalogRepository;
        this.imageService = imageService;
        this.pictureService = pictureService;
        this.stationRepository = stationRepository;
    }

    private static String extensionFor(String contentType) {
        return switch (contentType == null ? "" : contentType.toLowerCase()) {
            case "image/jpeg" -> ".jpg";
            case "image/webp" -> ".webp";
            case "image/gif" -> ".gif";
            default -> ".png";
        };
    }

    public ExportedDocument exportQuestionPdf(int testId) throws IOException, InterruptedException {
        return export(testId, false);
    }

    public ExportedDocument exportSolutionPdf(int testId) throws IOException, InterruptedException {
        return export(testId, true);
    }

    /**
     * The questions of a test in the order a sheet numbers them, each as it would be printed now.
     *
     * @param testId the test
     * @return the questions, numbered from one across all sections
     */
    public List<PrintedQuestion> printableQuestions(int testId) {
        var printed = new ArrayList<PrintedQuestion>();
        int number = 1;
        for (var section : collectSections(testId)) {
            for (var question : section.questions()) {
                printed.add(new PrintedQuestion(
                        question.id(),
                        number++,
                        section.title(),
                        question.quizQuestionType(),
                        question.title(),
                        question.description() == null ? "" : question.description(),
                        question.points(),
                        question.imageUrl(),
                        question.configNode()));
            }
        }
        return printed;
    }

    /**
     * Prints sheets of a test in one document, each with its code, QR code and, where it was printed for
     * someone, the person's name. Every sheet shuffles with its own seed, so the order printed on it can
     * be told again from its snapshot.
     *
     * @param testId the test the sheets belong to
     * @param sheets    the sheets to print
     * @param practical the test's practical part, printed under the title of every sheet; null for none
     * @return the document
     */
    public ExportedDocument exportSheets(
            int testId, List<PrintedSheet> sheets, QuizPracticalService.@Nullable PracticalNote practical)
            throws IOException, InterruptedException {
        var test = testRepository.findById(testId).orElseThrow();
        Station station = stationRepository.findById(test.stationId()).orElse(null);
        String language = StationFormat.languageOf(station);
        Locale locale = StationFormat.localeOf(station);
        var images = new SheetFiles();
        var printed = new ArrayList<Map<String, Object>>();
        for (var sheet : sheets) {
            String qr = "qr-" + sheet.code() + ".png";
            images.files().put(qr, sheet.qrPng());
            var rendered = render(test.stationId(), sheet.snapshot(), false, images, locale);
            var data = new LinkedHashMap<String, Object>();
            data.put("code", sheet.code());
            data.put("name", sheet.name());
            data.put("qr", qr);
            data.put("totalPoints", rendered.totalPoints());
            data.put("sections", rendered.sections());
            printed.add(data);
        }
        var data = new LinkedHashMap<String, Object>();
        data.put("title", test.title());
        data.put("withAnswers", false);
        data.put("practical", practical == null ? null : practicalData(practical, locale));
        data.put("sheets", printed);
        String filename = DocumentName.of("pdf", DocumentName.part(test.title()), DocumentWord.QUESTIONS.in(language));
        byte[] pdf = TypstCompiler.compileTemplate(data, language + "/" + TEMPLATE, null, Map.of(), images.files());
        return new ExportedDocument(pdf, filename);
    }

    /**
     * The practical part as the template prints it, its day written the station's way.
     */
    private static Map<String, Object> practicalData(QuizPracticalService.PracticalNote practical, Locale locale) {
        var data = new LinkedHashMap<String, Object>();
        data.put("run", practical.run());
        data.put(
                "date",
                LocalDate.parse(practical.date())
                        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                                .withLocale(locale)));
        data.put("stops", practical.stops());
        return data;
    }

    /**
     * The random a sheet's question is shuffled with: the same for the same sheet and question every
     * time, so entering a sheet's answers can retrace what was printed on it.
     *
     * @param seed   the sheet's seed
     * @param number the question's number on the sheet
     */
    public static Random shuffleOf(long seed, int number) {
        return new Random(seed * 1_000_003L + number);
    }

    private ExportedDocument export(int testId, boolean withAnswers) throws IOException, InterruptedException {
        var test = testRepository.findById(testId).orElseThrow();
        Station station = stationRepository.findById(test.stationId()).orElse(null);
        String language = StationFormat.languageOf(station);
        Locale locale = StationFormat.localeOf(station);

        var images = new SheetFiles();
        var snapshot = new PaperSheetSnapshot(new Random().nextLong(), printableQuestions(testId));
        var rendered = render(test.stationId(), snapshot, withAnswers, images, locale);

        var data = new LinkedHashMap<String, Object>();
        data.put("title", test.title());
        data.put("withAnswers", withAnswers);
        data.put("totalPoints", rendered.totalPoints());
        data.put("sections", rendered.sections());

        String filename = DocumentName.of(
                "pdf",
                DocumentName.part(test.title()),
                (withAnswers ? DocumentWord.ANSWERS : DocumentWord.QUESTIONS).in(language));
        byte[] pdf = TypstCompiler.compileTemplate(data, language + "/" + TEMPLATE, null, Map.of(), images.files());
        return new ExportedDocument(pdf, filename);
    }

    /**
     * The sections of one sheet as the template prints them, built from a snapshot. Pictures are read
     * from the station's storage and placed next to the template.
     */
    private RenderedSheet render(
            int stationId, PaperSheetSnapshot snapshot, boolean withAnswers, SheetFiles images, Locale locale) {
        var sections = new ArrayList<SheetSection>();
        var current = new ArrayList<SheetQuestion>();
        String currentTitle = null;
        double sectionPoints = 0;
        double totalPoints = 0;
        for (var question : snapshot.questions()) {
            if (currentTitle != null && !currentTitle.equals(question.section())) {
                sections.add(new SheetSection(currentTitle, DocumentNumber.of(sectionPoints, locale), current));
                current = new ArrayList<>();
                sectionPoints = 0;
            }
            currentTitle = question.section();
            sectionPoints += question.points();
            totalPoints += question.points();
            String image = resolveImage(stationId, question, images);
            QuizSheetBody.PictureFiles pictures = key -> resolvePicture(stationId, key, images);
            current.add(new SheetQuestion(
                    question.number(),
                    question.title(),
                    question.description(),
                    DocumentNumber.of(question.points(), locale),
                    image,
                    QuizSheetBody.of(
                            question.typedConfig(),
                            withAnswers,
                            pictures,
                            shuffleOf(snapshot.seed(), question.number()))));
        }
        if (currentTitle != null) {
            sections.add(new SheetSection(currentTitle, DocumentNumber.of(sectionPoints, locale), current));
        }
        return new RenderedSheet(sections, DocumentNumber.of(totalPoints, locale));
    }

    /**
     * The test's sections in order, each with the frozen questions it drew. A question frozen
     * without a section belongs to the first one.
     */
    private List<SectionQuestions> collectSections(int testId) {
        var sections = testRepository.findSections(testId);
        var questionsBySection = new LinkedHashMap<Integer, List<QuizQuestion>>();
        for (var section : sections) {
            questionsBySection.put(section.id(), new ArrayList<>());
        }
        for (var frozen : testRepository.findFrozenQuestions(testId)) {
            catalogRepository.findQuestionById(frozen.questionId()).ifPresent(question -> {
                int sectionId = frozen.sectionId() != null
                        ? frozen.sectionId()
                        : sections.getFirst().id();
                questionsBySection
                        .computeIfAbsent(sectionId, _ -> new ArrayList<>())
                        .add(question);
            });
        }
        return sections.stream()
                .map(section ->
                        new SectionQuestions(section.title(), questionsBySection.getOrDefault(section.id(), List.of())))
                .toList();
    }

    /**
     * Places the question's picture next to the template once, however many sheets print it, and
     * answers with its file name, or {@code null} when the question has none or it cannot be read.
     */
    private @Nullable String resolveImage(int stationId, PrintedQuestion question, SheetFiles images) {
        String imageUrl = question.imageUrl();
        if (imageUrl == null || imageUrl.isBlank()) return null;
        return images.resolve(
                "img-" + question.questionId(),
                () -> imageService.read(stationId, question.questionId(), 0).orElse(null));
    }

    /**
     * Places a further picture of a question next to the template once, however many sheets print it,
     * and answers with its file name, or {@code null} when it cannot be read or is no picture of the
     * test's station, whose catalogs hold every question it prints.
     */
    private @Nullable String resolvePicture(int stationId, String key, SheetFiles images) {
        UUID pictureKey;
        try {
            pictureKey = UUID.fromString(key);
        } catch (IllegalArgumentException e) {
            return null;
        }
        return images.resolve(
                "pic-" + pictureKey,
                () -> pictureService.read(stationId, pictureKey, PICTURE_SIDE).orElse(null));
    }

    /**
     * The files placed next to the template for one document, and which pictures were looked up already,
     * found or not, so a picture printed on many sheets is read once.
     */
    private record SheetFiles(Map<String, byte[]> files, Map<String, Optional<String>> resolved) {
        SheetFiles() {
            this(new HashMap<>(), new HashMap<>());
        }

        @Nullable
        String resolve(String name, Supplier<@Nullable MediaContent> read) {
            return resolved.computeIfAbsent(name, _ -> {
                        var image = read.get();
                        if (image == null) return Optional.empty();
                        String filename = name + extensionFor(image.contentType());
                        files.put(filename, image.data());
                        return Optional.of(filename);
                    })
                    .orElse(null);
        }
    }

    /**
     * A sheet to print.
     *
     * @param code     the code printed on it
     * @param name     the name of the person it is for, null for a blank sheet
     * @param qrPng    the QR code leading to its entry page
     * @param snapshot its questions and seed
     */
    public record PrintedSheet(String code, @Nullable String name, byte[] qrPng, PaperSheetSnapshot snapshot) {}

    private record RenderedSheet(List<SheetSection> sections, String totalPoints) {}

    private record SectionQuestions(String title, List<QuizQuestion> questions) {}

    /**
     * A section as the sheet prints it.
     *
     * @param title the section's heading
     * @param points the points the section's questions are worth together, formatted
     * @param questions the questions in the order they are numbered
     */
    public record SheetSection(String title, String points, List<SheetQuestion> questions) {}

    /**
     * A question as the sheet prints it.
     *
     * @param number the question's number, counted across the whole test
     * @param title the question itself
     * @param description the hint printed under it, empty without one
     * @param points the points it is worth, formatted
     * @param image the file name of its picture next to the template, or {@code null}
     * @param body what is printed below the title, by question type
     */
    public record SheetQuestion(
            int number,
            String title,
            String description,
            String points,
            @Nullable String image,
            QuizSheetBody body) {}
}

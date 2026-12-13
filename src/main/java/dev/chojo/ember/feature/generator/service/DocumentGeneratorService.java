/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.generator.entity.BuiltInPlaceholder;
import dev.chojo.ember.feature.generator.entity.DocumentIssuer;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateDraft;
import dev.chojo.ember.feature.generator.entity.FieldStatements;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.feature.generator.entity.GenerationContext;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.LoanFacts;
import dev.chojo.ember.feature.generator.entity.MemberView;
import dev.chojo.ember.feature.generator.entity.MissingValue;
import dev.chojo.ember.feature.generator.entity.PdfContent;
import dev.chojo.ember.feature.generator.entity.PersonField;
import dev.chojo.ember.feature.generator.entity.PersonPlaceholder;
import dev.chojo.ember.feature.generator.entity.PersonRole;
import dev.chojo.ember.feature.generator.entity.Placeholder;
import dev.chojo.ember.feature.generator.entity.PlaceholderContributor;
import dev.chojo.ember.feature.generator.entity.PlaceholderExpression;
import dev.chojo.ember.feature.generator.entity.PlaceholderTokens;
import dev.chojo.ember.feature.generator.entity.ResolvedValues;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.SignerCaptions;
import dev.chojo.ember.feature.generator.entity.TemplateContent;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.entity.TemplateQuestion;
import dev.chojo.ember.feature.generator.service.pdf.PdfStamper;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.owner.Owner;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Turns a template into the PDF of one member, without filing it.
 *
 * <p>It works in two steps so a caller can refuse before anything is drawn: {@link #prepare} reads the
 * values of every placeholder the template names and reports the ones that are missing, and
 * {@link #render} draws the document from them. Filing the result is {@link DocumentGenerationService}'s.
 *
 * <p>A letter is drawn by {@link LetterRenderer}, where a placeholder without a value becomes a line to
 * fill in by hand. A PDF template fills its uploaded PDF through {@link PdfTemplateRenderer}, where the
 * form already has its own lines and a placeholder without a value stays empty.
 *
 * <p>A legal template is checked again here, not only when it is saved: a document that names a member
 * by the name they are called by is refused, whatever state the template got into.
 *
 * <p>A template carries its owner, a station or an association, which decides where its files and
 * pictures are read from, which fonts it reaches and what its placeholders are called. A document is
 * always drawn at the station of the member it is about: its values, the station logo and the day it
 * is dated come from there, whoever keeps the template.
 */
@Singleton
public class DocumentGeneratorService {
    /** Characters a file name may not carry on any system the file is downloaded to. */
    private static final Pattern UNSAFE_IN_FILE_NAME = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");

    private static final Pattern SPACES = Pattern.compile("\\s+");

    /** The longest file name, before its extension. */
    private static final int MAX_FILE_NAME = 150;

    /**
     * What a document about nobody in particular shows: no block meant for some only, and one guardian, so
     * a guardian's line stands once.
     */
    private static final MemberView NOBODY_IN_PARTICULAR = MemberView.anyMember(1);

    private final DocumentTemplateService templates;
    private final PlaceholderResolver resolver;
    private final PlaceholderCatalogue catalogue;
    private final LetterRenderer letters;
    private final PdfTemplateRenderer pdfs;
    private final StationRepository stations;
    private final RestrictionService restrictions;
    private final Clock clock;

    @Inject
    public DocumentGeneratorService(
            DocumentTemplateService templates,
            PlaceholderResolver resolver,
            PlaceholderCatalogue catalogue,
            LetterRenderer letters,
            PdfTemplateRenderer pdfs,
            StationRepository stations,
            RestrictionService restrictions) {
        this(templates, resolver, catalogue, letters, pdfs, stations, restrictions, Clock.systemUTC());
    }

    /**
     * @param clock what the day a document is dated is read from, which a test moves
     */
    public DocumentGeneratorService(
            DocumentTemplateService templates,
            PlaceholderResolver resolver,
            PlaceholderCatalogue catalogue,
            LetterRenderer letters,
            PdfTemplateRenderer pdfs,
            StationRepository stations,
            RestrictionService restrictions,
            Clock clock) {
        this.templates = templates;
        this.resolver = resolver;
        this.catalogue = catalogue;
        this.letters = letters;
        this.pdfs = pdfs;
        this.stations = stations;
        this.restrictions = restrictions;
        this.clock = clock;
    }

    /**
     * What a document is drawn from: the state of the template, the station it is drawn at, what of it
     * the member sees, and the values of one member.
     *
     * @param source    the template
     * @param stationId the station of the member, where the document is drawn and filed
     * @param view      which blocks of a letter the member sees and how many guardians sign for them
     * @param resolved  the values and what is missing
     * @param issuer    the issuer as the document names them
     * @param signers   the names printed under the signature fields
     * @param missing   the placeholders without a value, in the words of the template's owner
     * @param answers   what the template's questions were answered with, by the key of the question, as an
     *                  answer is sent; empty where it asks nothing
     * @param invoice   the positions of an invoice a letter prints as a table, null for every other document
     * @param loan      the loan whose items a letter prints as a table, null for a document drawn for no loan
     */
    public record Prepared(
            Source source,
            int stationId,
            MemberView view,
            ResolvedValues resolved,
            IssuerUse issuer,
            SignerCaptions signers,
            List<MissingValue> missing,
            Map<String, String> answers,
            FinanceFacts.@Nullable Invoice invoice,
            @Nullable LoanFacts loan) {

        /**
         * What a document other than an invoice is drawn from.
         *
         * @param source    the template
         * @param stationId the station the document is drawn and filed at
         * @param view      which blocks of a letter the member sees
         * @param resolved  the values and what is missing
         * @param issuer    the issuer as the document names them
         * @param signers   the names printed under the signature fields
         * @param missing   the placeholders without a value
         * @param answers   what the template's questions were answered with
         */
        public Prepared(
                Source source,
                int stationId,
                MemberView view,
                ResolvedValues resolved,
                IssuerUse issuer,
                SignerCaptions signers,
                List<MissingValue> missing,
                Map<String, String> answers) {
            this(source, stationId, view, resolved, issuer, signers, missing, answers, null, null);
        }
    }

    /**
     * The issuer as one member's document names them.
     *
     * @param issuer who issues it, as the template names them or a manager picked them
     * @param named  whether the document names the issuer at all, by one of their values or by their
     *               signature field, which is what makes a missing issuer missing data
     * @param signs  whether the document carries the signature field named {@code issuer}
     * @param name   the issuer's official name as the document prints it, or null where nobody could be
     *               named: none was chosen, or the one chosen is no current member of the station
     */
    public record IssuerUse(
            DocumentIssuer issuer,
            boolean named,
            boolean signs,
            @Nullable String name) {

        /** @return the member the document is issued by, as the generation log keeps it, or null */
        public @Nullable Integer memberOfRecord() {
            return named && name != null ? issuer.memberId() : null;
        }

        /** @return the issuer as a preview shows it, or null where the document names none */
        public @Nullable PreviewIssuer preview() {
            return named ? new PreviewIssuer(memberOfRecord(), name, issuer.function(), issuer.fixed()) : null;
        }
    }

    /**
     * The issuer a drawn document names, for the screen to show beside it.
     *
     * @param memberId the member, or null where nobody could be named
     * @param name     their official name, or null where nobody could be named
     * @param function what they do at the station, or null where nothing is set
     * @param fixed    whether it is the issuer the template names, rather than one picked for this document
     */
    public record PreviewIssuer(
            @Nullable Integer memberId,
            @Nullable String name,
            @Nullable String function,
            boolean fixed) {}

    /**
     * A template as the generator reads it, saved or still a draft in the editor.
     *
     * @param owner           the station or the association that keeps it
     * @param name            what it is called, which a document without a title is called after
     * @param titlePattern    the title, with placeholders
     * @param fileNamePattern the file name, with placeholders
     * @param content         the letter, or the PDF with what is laid over it
     * @param language        the language its documents are written in
     * @param legal           whether it makes a legal document
     * @param questions       what it asks the person generating a document
     */
    public record Source(
            Owner owner,
            String name,
            String titlePattern,
            String fileNamePattern,
            TemplateContent content,
            DocumentLanguage language,
            boolean legal,
            List<TemplateQuestion> questions) {

        /**
         * @param known the placeholders of the owner by key
         * @return the words each placeholder the template can name is shown by, its answers included
         */
        Map<String, Placeholder> labelled(Map<String, Placeholder> known) {
            return PlaceholderCatalogue.withQuestions(known, questions, language);
        }

        /**
         * The keys that stand for values in what a member sees of the template: the title, the file
         * name, of a letter only the blocks meant for them, and what the signers of its fields confirm.
         *
         * @param view what of a letter the member sees
         * @return the keys, in the order they first appear
         */
        public Set<String> valueKeys(MemberView view) {
            var keys = new LinkedHashSet<String>();
            valueExpressions(view).forEach(expression -> keys.addAll(expression.keys()));
            return keys;
        }

        /**
         * The placeholders and functions of placeholders in what a member sees of the template, each once,
         * as {@link #valueKeys} reads their keys.
         *
         * @param view what of a letter the member sees
         * @return the placeholders, in the order they first appear
         */
        public Collection<PlaceholderExpression> valueExpressions(MemberView view) {
            var texts =
                    switch (content) {
                        case LetterContent letter -> LetterLayout.visibleTexts(letter, view).stream();
                        case PdfContent pdf -> pdf.texts();
                    };
            var statements = signatureStatements(view).values().stream();
            return PlaceholderCatalogue.expressionsOf(titlePattern, fileNamePattern, Stream.concat(texts, statements));
        }

        /**
         * @param view what of a letter the member sees
         * @return whether the member's document carries the signature field of the issuer
         */
        public boolean asksIssuerToSign(MemberView view) {
            return switch (content) {
                case LetterContent letter ->
                    LetterLayout.signatureFields(letter, view).stream()
                            .anyMatch(SignatureRole.ISSUER.fieldNames(view.guardians())::contains);
                case PdfContent pdf ->
                    pdf.layout().fields().stream().anyMatch(field -> field.role() == SignatureRole.ISSUER);
            };
        }

        /**
         * @param view what of a letter the member sees
         * @return whether the member's document carries a signature field for somebody other than the
         *         issuer and the borrower of a loan: the member or a guardian
         */
        public boolean asksMemberSideToSign(MemberView view) {
            return switch (content) {
                case LetterContent letter -> {
                    var notMemberSide = new HashSet<>(SignatureRole.ISSUER.fieldNames(view.guardians()));
                    notMemberSide.addAll(SignatureRole.BORROWER.fieldNames(view.guardians()));
                    yield LetterLayout.signatureFields(letter, view).stream()
                            .anyMatch(name -> !notMemberSide.contains(name));
                }
                case PdfContent pdf ->
                    pdf.layout().fields().stream()
                            .anyMatch(field -> field.role() != null
                                    && field.role() != SignatureRole.ISSUER
                                    && field.role() != SignatureRole.BORROWER);
            };
        }

        /** @return whether the document carries the signature field of the borrower of a loan */
        public boolean asksBorrowerToSign() {
            return switch (content) {
                case LetterContent letter ->
                    LetterLayout.signatureFields(letter, MemberView.EVERYBODY).stream()
                            .anyMatch(SignatureRole.BORROWER.fieldNames(0)::contains);
                case PdfContent pdf ->
                    pdf.layout().fields().stream().anyMatch(field -> field.role() == SignatureRole.BORROWER);
            };
        }

        /**
         * @param view what of a letter the member sees
         * @return what the signer of each signature field of the member's document confirms, by the name of
         *         the field, for the fields whose line or box has one
         */
        public Map<String, String> signatureStatements(MemberView view) {
            return switch (content) {
                case LetterContent letter -> LetterLayout.signatureStatements(letter, view);
                case PdfContent pdf -> {
                    var statements = new LinkedHashMap<String, String>();
                    for (var field : pdf.layout().fields()) {
                        var role = field.role();
                        String statement = field.statement();
                        if (role == null || statement == null || statement.isBlank()) continue;
                        role.fieldNames(view.guardians())
                                .forEach(name -> statements.putIfAbsent(name, statement.strip()));
                    }
                    yield statements;
                }
            };
        }

        /** @return the uploaded PDF the document is filled from, or null for a letter */
        public @Nullable Integer pdfOriginalId() {
            if (!(content instanceof PdfContent pdf)) return null;
            var original = pdf.original();
            return original == null ? null : original.id();
        }
    }

    /**
     * A drawn document.
     *
     * @param pdf         the file
     * @param title       the title it is filed under
     * @param fileName    the file name it is filed under, ending in {@code .pdf}
     * @param resolved    the values it was drawn from
     * @param unprintable the characters of the values no font could print, which the file leaves out
     */
    public record Rendered(
            byte[] pdf, String title, String fileName, ResolvedValues resolved, List<String> unprintable) {}

    /**
     * A document drawn for a look before it is generated.
     *
     * @param pdfBase64   the PDF, Base64 encoded
     * @param missing     the placeholders without a value
     * @param unprintable the characters no font could print, which the document leaves out
     * @param issuer      the issuer the document names, or null where it names none or is drawn without a
     *                    member
     */
    public record PreviewResponse(
            String pdfBase64,
            List<MissingValue> missing,
            List<String> unprintable,
            @Nullable PreviewIssuer issuer) {}

    /**
     * @param template a saved template
     * @return the template as the generator reads it
     */
    public Source sourceOf(DocumentTemplate template) {
        return new Source(
                template.owner(),
                template.name(),
                template.titlePattern(),
                template.fileNamePattern(),
                templates.contentOf(template),
                template.language(),
                template.legal(),
                templates.questionsOf(template));
    }

    /**
     * @param owner the station or the association the editor works for
     * @param draft a template still in the editor
     * @return the template as the generator reads it
     */
    public static Source sourceOf(Owner owner, DocumentTemplateDraft draft) {
        return new Source(
                owner,
                draft.name(),
                draft.titlePattern(),
                draft.fileNamePattern(),
                draft.content(),
                draft.language(),
                draft.legal(),
                draft.questions());
    }

    /**
     * Reads the values of one member for a template.
     *
     * <p>A letter whose signature lines would ask one person of this member's to sign twice is refused
     * here: two lines for one signer may stand in a template as alternatives, but never meet in one
     * document.
     *
     * <p>A document that names its issuer, by a value or by the issuer's signature field, needs the
     * issuer's name: where nobody can be named, that name is missing like any other value.
     *
     * @param source   the template
     * @param memberId the member the document is about
     * @param context  who generates it, for which appointment and who issues it
     * @return the values and what is missing
     */
    public Prepared prepare(Source source, int memberId, GenerationContext context) {
        return batch(List.of(memberId)).prepare(source, memberId, context);
    }

    /**
     * Prepares and draws documents for many members, or many templates for one member, reading what
     * they share once.
     *
     * @param memberIds the members documents are drawn for
     * @return what prepares and draws them
     */
    public Batch batch(Collection<Integer> memberIds) {
        return new Batch(memberIds);
    }

    /**
     * Reads the values of a document from a saved template, as {@link #prepare(Source, int,
     * GenerationContext)} does.
     *
     * @param template the template
     * @param memberId the member the document is about
     * @param context  who generates it, for which appointment and who issues it
     * @return the values and what is missing
     */
    public Prepared prepare(DocumentTemplate template, int memberId, GenerationContext context) {
        return prepare(sourceOf(template), memberId, context);
    }

    /**
     * Whether a member's document from a template asks the member or a guardian to sign, matched to the
     * member as a document drawn now would be. A document that asks only the issuer does not.
     *
     * @param template the template
     * @param memberId the member the document would be about
     * @return whether it carries a signature field for the member or a guardian
     */
    public boolean asksMemberSideToSign(DocumentTemplate template, int memberId) {
        var view = batch(List.of(memberId)).viewOf(memberId);
        return sourceOf(template).asksMemberSideToSign(view);
    }

    /**
     * What the signers of a member's document from a template confirm, as the template defines now. The lines
     * and boxes are matched to the member as a document drawn now would be: the blocks they see and the
     * guardians they have.
     *
     * @param templateId the template the document came from
     * @param memberId   the member the document is about
     * @return the statements, all of them the defaults of their signers in German where the template is gone
     */
    public FieldStatements fieldStatements(int templateId, int memberId) {
        var template = templates.find(templateId).orElse(null);
        if (template == null) return FieldStatements.defaults(DocumentLanguage.DE);
        var view = batch(List.of(memberId)).viewOf(memberId);
        return new FieldStatements(
                template.language(), filled(sourceOf(template).signatureStatements(view), Map.of()));
    }

    /**
     * Refuses a document whose values are not all there, naming the missing ones in the words of the
     * template's owner.
     *
     * @param prepared what a document is about to be drawn from
     * @param refusal  what to refuse with
     */
    public void requireComplete(Prepared prepared, Refusal refusal) {
        var missing = prepared.missing();
        if (missing.isEmpty()) return;
        String labels = missing.stream().map(MissingValue::label).collect(Collectors.joining(", "));
        throw refusal.raise(RefusalDetail.text(labels));
    }

    /**
     * Draws the document of one member.
     *
     * @param prepared the template and the member's values
     * @return the document
     */
    public Rendered render(Prepared prepared) {
        return render(prepared, drawingOf(prepared.source()), () -> today(prepared.stationId()));
    }

    private Rendered render(Prepared prepared, Drawing drawing, Supplier<LocalDate> today) {
        var source = prepared.source();
        var values = prepared.resolved().values();
        String title = title(source, values);
        var labels = new LinkedHashMap<String, String>();
        prepared.missing().forEach(missing -> labels.put(missing.key(), missing.label()));
        var drawn = drawing.draw(new Sheet(
                prepared.stationId(),
                prepared.view(),
                title,
                values,
                labels,
                false,
                prepared.signers(),
                today,
                prepared.invoice(),
                prepared.loan()));
        return new Rendered(drawn.pdf(), title, fileName(source, values), prepared.resolved(), drawn.unprintable());
    }

    /**
     * Draws a template about nobody in particular for one date of an appointment, as the one copy every
     * partner's signer signs alike: the values of the appointment, today's date and the station's data. A
     * value without one is left as a line, as in a member's document; the template is meant to name no
     * person ({@link MemberNeutralTemplates}), and a person it names all the same stays empty.
     *
     * @param template  the template, which reads alike for every member
     * @param stationId the station that holds the appointment, where the document is drawn
     * @param event     the appointment on that date
     * @return the document
     */
    public Rendered drawForAppointment(DocumentTemplate template, int stationId, GenerationContext.EventFacts event) {
        return render(preparedForAppointment(template, stationId, event));
    }

    private Prepared preparedForAppointment(
            DocumentTemplate template, int stationId, GenerationContext.EventFacts event) {
        var source = sourceOf(template);
        var view = NOBODY_IN_PARTICULAR;
        var keys = new LinkedHashSet<>(source.valueKeys(view));
        var asked = QuestionAnswers.askedIn(keys);
        var read = new LinkedHashSet<>(keys);
        read.removeAll(asked);
        read.addAll(QuestionAnswers.suggestionKeys(source.questions()));
        var values = resolver.forAppointment(stationId, read, source.language(), event);
        var today = today(stationId);
        var answers = QuestionAnswers.answers(
                source.questions(),
                Map.of(),
                QuestionAnswers.suggested(source.questions(), values.values(), today),
                today);
        var resolved = withFunctions(
                QuestionAnswers.printed(values, keys, source.questions(), answers, source.language()),
                source.valueExpressions(view));
        var known = source.labelled(catalogue.byKey(source.owner()));
        var language = catalogue.language(source.owner());
        var missing = resolved.missing().stream()
                .map(token -> new MissingValue(token, labelOf(known, token, language)))
                .toList();
        var prepared = new Prepared(
                source,
                stationId,
                view,
                resolved,
                new IssuerUse(DocumentIssuer.NONE, false, false, null),
                SignerCaptions.roles(source.language()),
                missing,
                answers);
        return prepared;
    }

    /**
     * Draws an invoice or a donation receipt from a finance template, about no member: what the document
     * states ({@link GenerationContext#finance()}), today's date, the station's data and the template's issuer.
     * A value that reads a member stays a line to fill in, and every missing value is listed, so the caller
     * refuses an incomplete document before filing it.
     *
     * @param template  the finance template
     * @param stationId the station that issues the document
     * @param context   who draws it, who issues it and what it states
     * @return the values and what is missing, ready for {@link #render(Prepared)}
     */
    public Prepared prepareFinance(DocumentTemplate template, int stationId, GenerationContext context) {
        return prepareFinance(template, stationId, context, PlaceholderContributor.NONE);
    }

    /**
     * Draws an invoice or a donation receipt from a finance template as {@link #prepareFinance(DocumentTemplate, int,
     * GenerationContext)} does, with the values the feature issuing it adds for the keys the document itself leaves
     * without one.
     *
     * @param template  the finance template
     * @param stationId the station that issues the document
     * @param context   who draws it, who issues it and what it states
     * @param extra     the values the issuing feature adds
     * @return the values and what is missing, ready for {@link #render(Prepared)}
     */
    public Prepared prepareFinance(
            DocumentTemplate template, int stationId, GenerationContext context, PlaceholderContributor extra) {
        return prepareAboutNoMember(
                template,
                stationId,
                context,
                (station, keys, language, read) -> resolver.forFinance(station, keys, language, read, extra));
    }

    /**
     * Draws a rental agreement or another document for a loan of the station, about no member: what it states about
     * the loan ({@link GenerationContext#loan()}), today's date, the station's data and the template's issuer. A
     * value that reads a member stays a line to fill in, and every missing value is listed, so the caller refuses an
     * incomplete document before filing it.
     *
     * @param template  the template, one of rental agreements
     * @param stationId the station that lends
     * @param context   who draws it, who issues it and the loan
     * @return the values and what is missing, ready for {@link #render(Prepared)}
     */
    public Prepared prepareLoan(DocumentTemplate template, int stationId, GenerationContext context) {
        return prepareAboutNoMember(template, stationId, context, resolver::forLoan);
    }

    /** Reads the values of a document about no member, as the resolver given reads them for its kind. */
    @FunctionalInterface
    private interface NoMemberValues {
        ResolvedValues read(int stationId, Set<String> keys, DocumentLanguage language, GenerationContext context);
    }

    /**
     * Draws a document about no member that is not saved as a template, such as an entry of the template library
     * before a station loads it, with the values the context states: a rental agreement with the loan's, an invoice
     * or a donation receipt with the finance document's.
     *
     * @param source    the template as drawn
     * @param kind      which document about no member it draws
     * @param stationId the station it is drawn for
     * @param context   who draws it and what it states
     * @return the document with what is missing
     */
    public PreviewResponse previewAboutNoMember(
            Source source, TemplateFinanceKind kind, int stationId, GenerationContext context) {
        NoMemberValues reader = kind == TemplateFinanceKind.RENTAL_AGREEMENT
                ? resolver::forLoan
                : (station, keys, language, read) ->
                        resolver.forFinance(station, keys, language, read, PlaceholderContributor.NONE);
        var prepared = prepareAboutNoMember(source, stationId, context, reader);
        var rendered = render(prepared);
        return new PreviewResponse(encode(rendered.pdf()), prepared.missing(), rendered.unprintable(), null);
    }

    private Prepared prepareAboutNoMember(
            DocumentTemplate template, int stationId, GenerationContext context, NoMemberValues reader) {
        return prepareAboutNoMember(sourceOf(template), stationId, context, reader);
    }

    private Prepared prepareAboutNoMember(
            Source source, int stationId, GenerationContext context, NoMemberValues reader) {
        var view = NOBODY_IN_PARTICULAR;
        var keys = new LinkedHashSet<>(source.valueKeys(view));
        var asked = QuestionAnswers.askedIn(keys);
        var read = new LinkedHashSet<>(keys);
        read.removeAll(asked);
        read.addAll(QuestionAnswers.suggestionKeys(source.questions()));
        var values = reader.read(stationId, read, source.language(), context);
        var today = today(stationId);
        var answers = QuestionAnswers.answers(
                source.questions(),
                Map.of(),
                QuestionAnswers.suggested(source.questions(), values.values(), today),
                today);
        var resolved = withFunctions(
                QuestionAnswers.printed(values, keys, source.questions(), answers, source.language()),
                source.valueExpressions(view));
        var known = source.labelled(catalogue.byKey(source.owner()));
        var language = catalogue.language(source.owner());
        var missing = resolved.missing().stream()
                .map(token -> new MissingValue(token, labelOf(known, token, language)))
                .toList();
        return new Prepared(
                source,
                stationId,
                view,
                resolved,
                new IssuerUse(context.issuer(), false, false, null),
                SignerCaptions.roles(source.language()),
                missing,
                answers,
                invoiceOf(context),
                context.loan());
    }

    private static FinanceFacts.@Nullable Invoice invoiceOf(GenerationContext context) {
        var facts = context.finance();
        return facts == null ? null : facts.invoice();
    }

    /**
     * What the signers of a template's document about nobody in particular confirm, as {@link
     * #drawForAppointment} draws it, with its placeholders filled in from the same values.
     *
     * @param template  the template
     * @param stationId the station that holds the appointment
     * @param event     the appointment on that date
     * @return the statements the template words itself, in the template's language
     */
    public FieldStatements statementsForAppointment(
            DocumentTemplate template, int stationId, GenerationContext.EventFacts event) {
        return new FieldStatements(
                template.language(), filledStatements(preparedForAppointment(template, stationId, event)));
    }

    /**
     * What the signers of a document confirm, with the placeholders of each statement filled in from the values
     * the document is drawn from, so a signer confirms the very words the document was drawn with.
     *
     * @param prepared what the document is drawn from
     * @return the statement by the name of the field, without the fields that keep the default statement
     */
    public Map<String, String> filledStatements(Prepared prepared) {
        return filled(
                prepared.source().signatureStatements(prepared.view()),
                prepared.resolved().values());
    }

    /**
     * The values of a document with its functions worked out: the value of each under its token, and a
     * function that fills in nothing missing in place of its missing keys ({@link PlaceholderTokens#missing}).
     */
    private static ResolvedValues withFunctions(
            ResolvedValues resolved, Collection<PlaceholderExpression> expressions) {
        return new ResolvedValues(
                PlaceholderTokens.withFunctions(resolved.values(), expressions),
                PlaceholderTokens.missing(resolved.missing(), resolved.values(), expressions),
                resolved.subjects());
    }

    /** The words a missing placeholder or function is shown by, from its token. */
    private static String labelOf(Map<String, Placeholder> known, String token, DocumentLanguage language) {
        return PlaceholderCatalogue.labelOf(known, PlaceholderTokens.ofToken(token), language);
    }

    private static Map<String, String> filled(Map<String, String> statements, Map<String, String> values) {
        var out = new LinkedHashMap<String, String>();
        statements.forEach((field, statement) ->
                out.put(field, PlaceholderTokens.fill(statement, values).strip()));
        return out;
    }

    /**
     * Draws a template for a look in the editor, for a member or, without one, with the placeholders
     * shown by their labels. Without a member a station's template is drawn at that station, and an
     * association's at none: what only a station knows shows by its label.
     *
     * @param source   the template, saved or a draft
     * @param memberId the member to draw it for, or null for no member
     * @param context  who looks at it
     * @return the document and what is missing
     */
    public PreviewResponse preview(Source source, @Nullable Integer memberId, GenerationContext context) {
        if (memberId != null) {
            var batch = batch(List.of(memberId));
            return batch.preview(batch.prepare(source, memberId, context));
        }
        var drawn = drawnWithoutMember(source);
        return new PreviewResponse(encode(drawn.pdf()), List.of(), drawn.unprintable(), null);
    }

    /**
     * A template drawn without a member, its placeholders shown by their labels: what its picture shows,
     * so a picture never carries anybody's data.
     *
     * @param source the template
     * @return the PDF
     */
    public byte[] drawWithoutMember(Source source) {
        return drawnWithoutMember(source).pdf();
    }

    private PdfStamper.Stamped drawnWithoutMember(Source source) {
        var expressions = PlaceholderCatalogue.expressionsOf(
                source.titlePattern(),
                source.fileNamePattern(),
                source.content().texts());
        var keys = new LinkedHashSet<String>();
        expressions.forEach(expression -> keys.addAll(expression.keys()));
        var values = PlaceholderTokens.withFunctions(
                resolver.withoutMember(source.owner(), source.language(), keys), expressions);
        var known = source.labelled(catalogue.byKey(source.owner()));
        var language = catalogue.language(source.owner());
        var labels = new LinkedHashMap<String, String>();
        keys.forEach(key -> labels.put(key, PlaceholderCatalogue.labelOf(known, key)));
        expressions.forEach(expression ->
                labels.putIfAbsent(expression.token(), PlaceholderCatalogue.labelOf(known, expression, language)));
        Integer stationId = source.owner() instanceof Owner.Station station ? station.stationId() : null;
        return drawingOf(source)
                .draw(new Sheet(
                        stationId,
                        MemberView.EVERYBODY,
                        title(source, values),
                        values,
                        labels,
                        true,
                        SignerCaptions.roles(source.language()),
                        () -> today(stationId),
                        null,
                        null));
    }

    /**
     * Documents prepared and drawn as {@link #prepare} and {@link #render} do for one: those of one template
     * for many members, as a run draws them, or those of many templates for one member, as the offers of
     * self service list them.
     *
     * <p>What is the same for every member is read once: the station and the questions asked there
     * ({@link PlaceholderResolver.Batch}), the words of each owner's placeholders, needed only where
     * something is missing, and what each template is drawn with, its fonts or its uploaded PDF. What each
     * member needs is read for all of the members at once: their groups and tags, their memberships,
     * their guardians and their answers.
     *
     * <p>It is meant for one run or one request, and one thread.
     */
    public final class Batch {
        private final Set<Integer> memberIds;
        private final PlaceholderResolver.Batch values;
        private final Map<Owner, Map<String, Placeholder>> labels = new HashMap<>();
        private final Map<Owner, DocumentLanguage> languages = new HashMap<>();
        private final Map<Source, Drawing> drawings = new IdentityHashMap<>();
        private @Nullable Map<Integer, RestrictionMember> audiences;

        private Batch(Collection<Integer> memberIds) {
            this.memberIds = Set.copyOf(memberIds);
            this.values = resolver.batch(this.memberIds);
        }

        /**
         * Reads the values of one member for a template.
         *
         * <p>A letter whose signature lines would ask one person of this member's to sign twice is
         * refused here: two lines for one signer may stand in a template as alternatives, but never meet
         * in one document.
         *
         * <p>A document that names its issuer, by a value or by the issuer's signature field, needs the
         * issuer's name: where nobody can be named, that name is missing like any other value.
         *
         * @param source   the template
         * @param memberId the member the document is about
         * @param context  who generates it, for which appointment and who issues it
         * @return the values and what is missing
         */
        public Prepared prepare(Source source, int memberId, GenerationContext context) {
            int stationId = values.stationOf(memberId).orElseThrow(MemberRefusal.MEMBER_NOT_HERE::raise);
            var view = viewOf(memberId);
            if (source.content() instanceof LetterContent letter) {
                LetterLayout.requireSignersOnce(letter, view, DocumentRefusal.DOCUMENT_SIGNER_TWICE_FOR_MEMBER);
            }
            var keys = new LinkedHashSet<>(source.valueKeys(view));
            if (source.legal()) PlaceholderCatalogue.requireOfficial(keys);
            boolean signs = source.asksIssuerToSign(view);
            boolean named = signs || BuiltInPlaceholder.namesIssuer(keys);
            if (named) keys.add(PersonPlaceholder.key(PersonRole.ISSUER, PersonField.FULL_NAME));
            var read = new LinkedHashSet<>(keys);
            read.removeAll(QuestionAnswers.askedIn(keys));
            var data = values.resolve(stationId, memberId, read, source.language(), context);
            var answers = QuestionAnswers.answers(
                    source.questions(),
                    context.answers(),
                    suggested(source, stationId, memberId, context),
                    today(stationId));
            var resolved = withFunctions(
                    QuestionAnswers.printed(data, keys, source.questions(), answers, source.language()),
                    source.valueExpressions(view));
            String issuerName = resolved.values().get(PersonPlaceholder.key(PersonRole.ISSUER, PersonField.FULL_NAME));
            var issuer = new IssuerUse(context.issuer(), named, signs, issuerName);
            var signers = values.captions(memberId, source.language(), issuerName);
            return new Prepared(
                    source, stationId, view, resolved, issuer, signers, missingOf(source, resolved), answers);
        }

        /**
         * What each question of a template suggests for one member, as the screen prefills it.
         *
         * @param source   the template
         * @param memberId the member the document would be about
         * @param context  who generates it and who issues it
         * @return the suggested answer of every question by its key, as an answer is sent
         */
        public Map<String, String> suggestions(Source source, int memberId, GenerationContext context) {
            int stationId = values.stationOf(memberId).orElseThrow(MemberRefusal.MEMBER_NOT_HERE::raise);
            return suggested(source, stationId, memberId, context);
        }

        private Map<String, String> suggested(Source source, int stationId, int memberId, GenerationContext context) {
            if (source.questions().isEmpty()) return Map.of();
            var keys = QuestionAnswers.suggestionKeys(source.questions());
            var read = values.resolve(stationId, memberId, keys, source.language(), context);
            return QuestionAnswers.suggested(source.questions(), read.values(), today(stationId));
        }

        /**
         * Draws the document of one member.
         *
         * @param prepared the template and the member's values, prepared by this batch
         * @return the document
         */
        public Rendered render(Prepared prepared) {
            return DocumentGeneratorService.this.render(
                    prepared, drawing(prepared.source()), () -> today(prepared.stationId()));
        }

        /**
         * Draws the document of one member for a look before it is generated.
         *
         * @param prepared the template and the member's values, prepared by this batch
         * @return the document and what is missing
         */
        public PreviewResponse preview(Prepared prepared) {
            var rendered = render(prepared);
            return new PreviewResponse(
                    encode(rendered.pdf()),
                    prepared.missing(),
                    rendered.unprintable(),
                    prepared.issuer().preview());
        }

        /**
         * @param memberId a member of this batch
         * @return which blocks of a letter the member sees and how many guardians sign for them
         */
        public MemberView viewOf(int memberId) {
            var member = audienceOf(memberId);
            Predicate<RestrictionAudience> audience =
                    member == null ? restriction -> false : restriction -> restriction.includes(member);
            return MemberView.of(audience, values.guardians(memberId));
        }

        private @Nullable RestrictionMember audienceOf(int memberId) {
            if (!memberIds.contains(memberId))
                return restrictions.memberOf(memberId).orElse(null);
            if (audiences == null) audiences = restrictions.membersOf(memberIds);
            return audiences.get(memberId);
        }

        private List<MissingValue> missingOf(Source source, ResolvedValues resolved) {
            if (resolved.missing().isEmpty()) return List.of();
            var known = source.labelled(labels.computeIfAbsent(source.owner(), catalogue::byKey));
            var language = languages.computeIfAbsent(source.owner(), catalogue::language);
            return resolved.missing().stream()
                    .map(token -> new MissingValue(token, labelOf(known, token, language)))
                    .toList();
        }

        /**
         * What a template is drawn with, read once it is first needed, and again where that failed. A
         * template is known by the very source its documents were prepared from.
         */
        private Drawing drawing(Source source) {
            return drawings.computeIfAbsent(source, DocumentGeneratorService.this::drawingOf);
        }

        private LocalDate today(int stationId) {
            return LocalDate.now(clock.withZone(StationFormat.timezoneOf(values.station(stationId))));
        }
    }

    /**
     * What one document is drawn from.
     *
     * @param stationId  the station it is drawn at, or null for a look at an association's template
     * @param view       what of a letter the member sees
     * @param title      the title it carries
     * @param values     the value of every placeholder that has one
     * @param labels     the words of the placeholders shown where there is no value
     * @param showLabels whether a placeholder without a value shows its label
     * @param signers    the names printed under the signature fields
     * @param today      the day the document is dated, read only where it prints one
     * @param invoice    the positions of an invoice, or null for any other document and for a look at a template
     */
    private record Sheet(
            @Nullable Integer stationId,
            MemberView view,
            String title,
            Map<String, String> values,
            Map<String, String> labels,
            boolean showLabels,
            SignerCaptions signers,
            Supplier<LocalDate> today,
            FinanceFacts.@Nullable Invoice invoice,
            @Nullable LoanFacts loan) {}

    /** What a template is drawn with, read once for as many documents as are drawn from it. */
    private sealed interface Drawing permits LetterDrawing, PdfDrawing {
        PdfStamper.Stamped draw(Sheet sheet);
    }

    /**
     * A letter with its pictures' library and its fonts.
     *
     * @param letters the renderer
     * @param source  the template
     * @param letter  the letter
     * @param setting what it is printed with
     */
    private record LetterDrawing(
            LetterRenderer letters, Source source, LetterContent letter, LetterRenderer.Setting setting)
            implements Drawing {
        @Override
        public PdfStamper.Stamped draw(Sheet sheet) {
            var job = new LetterRenderer.LetterJob(
                    source.owner(),
                    sheet.stationId(),
                    sheet.title(),
                    letter,
                    sheet.view(),
                    source.language(),
                    sheet.values(),
                    sheet.labels(),
                    sheet.showLabels(),
                    sheet.signers(),
                    sheet.today().get(),
                    sheet.invoice(),
                    sheet.loan());
            return new PdfStamper.Stamped(letters.render(job, setting), List.of());
        }
    }

    /**
     * An uploaded PDF with the fonts of its fields.
     *
     * @param pdfs     the renderer
     * @param original what it is filled from
     */
    private record PdfDrawing(PdfTemplateRenderer pdfs, PdfTemplateRenderer.Original original) implements Drawing {
        @Override
        public PdfStamper.Stamped draw(Sheet sheet) {
            return pdfs.render(
                    original,
                    sheet.view().guardians(),
                    text -> PlaceholderTokens.replace(text, expression -> {
                        var value = PlaceholderTokens.valueOf(expression, sheet.values());
                        if (value.isPresent()) return value.get();
                        if (!sheet.showLabels() || expression instanceof PlaceholderExpression.Check) return "";
                        String token = expression.token();
                        return "[" + sheet.labels().getOrDefault(token, token) + "]";
                    }),
                    sheet.signers());
        }
    }

    private Drawing drawingOf(Source source) {
        return switch (source.content()) {
            case LetterContent letter ->
                new LetterDrawing(letters, source, letter, letters.setting(source.owner(), letter));
            case PdfContent pdf -> new PdfDrawing(pdfs, pdfs.original(source.owner(), pdf));
        };
    }

    private static String encode(byte[] pdf) {
        return Base64.getEncoder().encodeToString(pdf);
    }

    private static String title(Source source, Map<String, String> values) {
        String title = SPACES.matcher(PlaceholderTokens.fill(source.titlePattern(), values))
                .replaceAll(" ")
                .strip();
        return title.isEmpty() ? source.name() : title;
    }

    /**
     * The file name the document is filed under: the pattern filled in, stripped of what no file system
     * takes, and ending in {@code .pdf}.
     */
    static String fileName(Source source, Map<String, String> values) {
        String filled = PlaceholderTokens.fill(source.fileNamePattern(), values);
        String safe = SPACES.matcher(UNSAFE_IN_FILE_NAME.matcher(filled).replaceAll("_"))
                .replaceAll(" ")
                .strip();
        if (safe.toLowerCase(Locale.ROOT).endsWith(".pdf"))
            safe = safe.substring(0, safe.length() - 4).strip();
        if (safe.isEmpty())
            safe = UNSAFE_IN_FILE_NAME.matcher(source.name()).replaceAll("_").strip();
        if (safe.length() > MAX_FILE_NAME)
            safe = safe.substring(0, MAX_FILE_NAME).strip();
        return safe + ".pdf";
    }

    private LocalDate today(@Nullable Integer stationId) {
        var station = stationId == null ? null : stations.findById(stationId).orElse(null);
        return LocalDate.now(clock.withZone(StationFormat.timezoneOf(station)));
    }
}

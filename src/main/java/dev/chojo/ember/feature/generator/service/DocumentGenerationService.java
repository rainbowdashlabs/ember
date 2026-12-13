/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.ProcedureRefusal;
import dev.chojo.ember.feature.documents.entity.Document;
import dev.chojo.ember.feature.documents.entity.DocumentKind;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.generator.entity.DocumentGeneration;
import dev.chojo.ember.feature.generator.entity.DocumentIssuer;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.GenerationContext;
import dev.chojo.ember.feature.generator.entity.GenerationOrigin;
import dev.chojo.ember.feature.generator.entity.MemberView;
import dev.chojo.ember.feature.generator.entity.MissingValue;
import dev.chojo.ember.feature.generator.entity.TemplateQuestion;
import dev.chojo.ember.feature.generator.repository.DocumentGenerationRepository;
import dev.chojo.ember.feature.generator.service.DocumentGeneratorService.PreviewResponse;
import dev.chojo.ember.feature.generator.service.DocumentIssuerService.IssuerChoice;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.Sha256;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Generates a document from a template and files it in the documents of the member it is about.
 *
 * <p>The file takes the same way in as an upload: the station has to keep documents, and the intake
 * decides whether there is room and what the file is. It is filed under the template's title and file
 * name, with its tags, kept past the membership where the template defines it, and the person who
 * generated it is its uploader. A document a member or their guardian generates is never hidden from
 * the member; one a manager generates follows the template.
 *
 * <p>Every document is written to the generation log with the template's version, the SHA-256 of the
 * file and everybody whose data went into it, which is what a signature later binds to. The log also
 * names the issuer the document names, whether that is the template's own issuer and whether the
 * document carries the issuer's signature field, so whatever signs it later knows who signs there.
 *
 * <p>A document about no member, such as the rental agreement of a loan, is filed bound to nobody as a kind kept
 * apart from every document list ({@link #drawAboutNoMember}, {@link #fileAboutNoMember}); its log entry records whom it is for instead of a
 * member, and the station's generation log leaves it out.
 *
 * <p>A manager may pick another issuer for one document ({@link DocumentIssuerService}); every other way
 * of generating takes the template's.
 *
 * <p>Before a document is filed, {@link IssuerSigning} may sign it for its issuer, where the issuer agreed
 * to that; what is filed and logged is then the signed file.
 *
 * <p>A manager may generate a document whose values are not all there; the gaps print as lines to fill
 * in by hand on a letter and stay empty on a filled-in PDF, and the screen has warned before. Self service refuses that instead
 * ({@link SelfServiceDocumentService}).
 */
@Singleton
public class DocumentGenerationService {
    private static final Logger log = LoggerFactory.getLogger(DocumentGenerationService.class);
    private static final String PDF = "application/pdf";

    private final DocumentTemplateService templates;
    private final DocumentGeneratorService generator;
    private final DocumentService documents;
    private final DocumentIntake intake;
    private final DocumentGenerationRepository generations;
    private final TemplateChecks checks;
    private final DocumentIssuerService issuers;
    private final IssuerSigning issuerSigning;
    private final Clock clock;

    @Inject
    public DocumentGenerationService(
            DocumentTemplateService templates,
            DocumentGeneratorService generator,
            DocumentService documents,
            DocumentIntake intake,
            DocumentGenerationRepository generations,
            TemplateChecks checks,
            DocumentIssuerService issuers,
            IssuerSigning issuerSigning) {
        this(templates, generator, documents, intake, generations, checks, issuers, issuerSigning, Clock.systemUTC());
    }

    /** Files every letter as it was drawn, signing none for its issuer. */
    public DocumentGenerationService(
            DocumentTemplateService templates,
            DocumentGeneratorService generator,
            DocumentService documents,
            DocumentIntake intake,
            DocumentGenerationRepository generations,
            TemplateChecks checks,
            DocumentIssuerService issuers) {
        this(templates, generator, documents, intake, generations, checks, issuers, IssuerSigning.NONE);
    }

    /**
     * Files every letter as it was drawn, signing none for its issuer.
     *
     * @param clock when a document is logged as generated, which a test moves
     */
    public DocumentGenerationService(
            DocumentTemplateService templates,
            DocumentGeneratorService generator,
            DocumentService documents,
            DocumentIntake intake,
            DocumentGenerationRepository generations,
            TemplateChecks checks,
            DocumentIssuerService issuers,
            Clock clock) {
        this(templates, generator, documents, intake, generations, checks, issuers, IssuerSigning.NONE, clock);
    }

    /**
     * @param issuerSigning signs a letter for its issuer before it is filed, where the issuer agreed to it
     * @param clock         when a document is logged as generated, which a test moves
     */
    public DocumentGenerationService(
            DocumentTemplateService templates,
            DocumentGeneratorService generator,
            DocumentService documents,
            DocumentIntake intake,
            DocumentGenerationRepository generations,
            TemplateChecks checks,
            DocumentIssuerService issuers,
            IssuerSigning issuerSigning,
            Clock clock) {
        this.templates = templates;
        this.generator = generator;
        this.documents = documents;
        this.intake = intake;
        this.generations = generations;
        this.checks = checks;
        this.issuers = issuers;
        this.issuerSigning = issuerSigning;
        this.clock = clock;
    }

    /**
     * A document that was generated and filed.
     *
     * @param documentId   the member document it was filed as
     * @param generationId its entry in the generation log
     * @param title        the title it was filed under
     * @param missing      the placeholders that had no value and print as lines to fill in
     */
    public record GeneratedDocumentResponse(
            int documentId, int generationId, String title, List<MissingValue> missing) {}

    /**
     * The templates in use a manager can generate documents from: the station's own and those of its
     * association, only those meant for the member where one is named.
     *
     * @param owner    the station
     * @param query    the search, order and page
     * @param memberId the member the document is for, or null where none is chosen yet
     * @return the page of templates asked for
     */
    public TemplateQuery.TemplatePage usable(Owner.Station owner, TemplateQuery query, @Nullable Integer memberId) {
        var listed = templates.list(owner, false).stream()
                .filter(template -> !template.financeKind().aboutNoMember())
                .toList();
        if (memberId == null) return query.pageOf(listed);
        var fit = templates.fitFor(owner.stationId(), memberId);
        return query.pageOf(listed.stream()
                .filter(template -> fit.meantFor(template.id(), template.ofAssociation(), memberId))
                .toList());
    }

    /**
     * Draws a saved template for a member of the station, for a look before it is generated.
     *
     * @param session    the manager
     * @param templateId the template, the station's own or one of its association
     * @param memberId   the member, already checked to be of the station
     * @param issuer     the member the manager picked to issue it, or null for the template's issuer
     * @return the document and what is missing
     */
    public PreviewResponse preview(
            StationSession session, int templateId, int memberId, @Nullable IssuerChoice issuer) {
        return preview(session, templateId, memberId, issuer, Map.of());
    }

    /**
     * Draws a saved template for a member of the station with the manager's answers to its questions, for
     * a look before it is generated.
     *
     * @param session    the manager
     * @param templateId the template, the station's own or one of its association
     * @param memberId   the member, already checked to be of the station
     * @param issuer     the member the manager picked to issue it, or null for the template's issuer
     * @param answers    the answers by the key of the question; a question left out takes its suggestion
     * @return the document and what is missing
     */
    public PreviewResponse preview(
            StationSession session,
            int templateId,
            int memberId,
            @Nullable IssuerChoice issuer,
            Map<String, String> answers) {
        var template = templates.requireInUse(session.stationId(), templateId);
        templates.requireMeantFor(template, session.stationId(), memberId);
        return generator.preview(
                generator.sourceOf(template), memberId, managerContext(session, template, issuer, answers));
    }

    /**
     * The questions a saved template asks, each with what it suggests for a member of the station, as the
     * manager is shown them before generating.
     *
     * @param session    the manager
     * @param templateId the template, the station's own or one of its association
     * @param memberId   the member, already checked to be of the station
     * @param issuer     the member the manager picked to issue it, or null for the template's issuer
     * @return the questions in the order they are asked
     */
    public List<SuggestedAnswer> suggestions(
            StationSession session, int templateId, int memberId, @Nullable IssuerChoice issuer) {
        var template = templates.requireInUse(session.stationId(), templateId);
        var source = generator.sourceOf(template);
        var suggested = generator
                .batch(List.of(memberId))
                .suggestions(source, memberId, managerContext(session, template, issuer, Map.of()));
        return source.questions().stream()
                .map(question -> new SuggestedAnswer(question, suggested.getOrDefault(question.key(), "")))
                .toList();
    }

    /**
     * A question of a template with the answer it suggests for one member.
     *
     * @param question   the question
     * @param suggestion the answer it suggests, as an answer is sent: a text, an ISO date, or true or false
     */
    public record SuggestedAnswer(TemplateQuestion question, String suggestion) {}

    private GenerationContext managerContext(
            StationSession session,
            DocumentTemplate template,
            @Nullable IssuerChoice issuer,
            Map<String, String> answers) {
        return GenerationContext.by(session.member().id(), issuers.forManager(template, session.stationId(), issuer))
                .answering(answers);
    }

    /**
     * Draws a template still in the editor, for a member or without one.
     *
     * @param session    the editor of templates
     * @param request    the template as the editor holds it
     * @param templateId the saved template the draft changes, whose kind it keeps and whose PDF a PDF
     *                   template fills, or null for one not saved yet
     * @param memberId   the member to draw it for, already checked to be of the station, or null
     * @return the document and what is missing
     */
    public PreviewResponse previewDraft(
            StationSession session,
            DocumentTemplateRequest request,
            @Nullable Integer templateId,
            @Nullable Integer memberId) {
        if (memberId != null && !session.hasPermission(StationPermission.DOCUMENT_EDIT_MEMBER)) {
            throw DocumentRefusal.DOCUMENT_GENERATE_NOT_YOURS.raise();
        }
        return previewDraft(
                session.owner(),
                request,
                templateId,
                memberId,
                GenerationContext.by(
                        session.member().id(),
                        DocumentIssuerService.drafted(request.issuerId(), request.issuerFunction())));
    }

    /**
     * Draws a template of the library before the station loads it, with made-up values for a loan and a finance
     * document, so its placeholders print as a real document would.
     *
     * @param station  the station it is drawn for, with its letterhead and data
     * @param memberId the editor of templates asking
     * @param key      the entry's key
     * @return the document
     */
    public PreviewResponse previewLibrary(Owner.Station station, int memberId, String key) {
        var entry = TemplateLibrary.find(key).orElseThrow(DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE::raise);
        var today = LocalDate.now(clock);
        var context = new GenerationContext(
                memberId,
                null,
                DocumentIssuer.NONE,
                Map.of(),
                LibrarySamples.finance(today),
                LibrarySamples.loan(today));
        var draft = checks.preview(station, entry.template(), null);
        return generator.previewAboutNoMember(
                DocumentGeneratorService.sourceOf(station, draft), entry.financeKind(), station.stationId(), context);
    }

    /**
     * Draws a template of an association still in its editor. The association has no members of its own,
     * so it is drawn without one, its placeholders shown by their labels.
     *
     * @param owner      the association
     * @param request    the template as the editor holds it
     * @param templateId the saved template the draft changes, or null for one not saved yet
     * @param memberId   a member asked for, which an association's preview refuses
     * @return the document
     */
    public PreviewResponse previewAssociationDraft(
            Owner.Association owner,
            DocumentTemplateRequest request,
            @Nullable Integer templateId,
            @Nullable Integer memberId) {
        if (memberId != null) throw DocumentRefusal.DOCUMENT_ASSOCIATION_PREVIEW_WITH_MEMBER.raise();
        return previewDraft(owner, request, templateId, null, GenerationContext.NOBODY);
    }

    private PreviewResponse previewDraft(
            Owner owner,
            DocumentTemplateRequest request,
            @Nullable Integer templateId,
            @Nullable Integer memberId,
            GenerationContext context) {
        var saved = templateId == null ? null : templates.requireOwned(owner, templateId);
        var draft = checks.preview(owner, request, saved);
        return generator.preview(DocumentGeneratorService.sourceOf(owner, draft), memberId, context);
    }

    /**
     * Generates a document for a member of the station and files it, as a manager does.
     *
     * @param session    the manager
     * @param templateId the template, the station's own or one of its association
     * @param memberId   the member, already checked to be of the station
     * @param issuer     the member the manager picked to issue it, or null for the template's issuer
     * @return the filed document and what was missing
     */
    public GeneratedDocumentResponse generate(
            StationSession session, int templateId, int memberId, @Nullable IssuerChoice issuer) {
        return generate(session, templateId, memberId, issuer, Map.of());
    }

    /**
     * Generates a document for a member of the station with the manager's answers to its questions, and
     * files it.
     *
     * @param session    the manager
     * @param templateId the template, the station's own or one of its association
     * @param memberId   the member, already checked to be of the station
     * @param issuer     the member the manager picked to issue it, or null for the template's issuer
     * @param answers    the answers by the key of the question; a question left out takes its suggestion
     * @return the filed document and what was missing
     */
    public GeneratedDocumentResponse generate(
            StationSession session,
            int templateId,
            int memberId,
            @Nullable IssuerChoice issuer,
            Map<String, String> answers) {
        var template = templates.requireInUse(session.stationId(), templateId);
        templates.requireMeantFor(template, session.stationId(), memberId);
        var prepared = generator.prepare(template, memberId, managerContext(session, template, issuer, answers));
        return file(template, memberId, session.member().id(), GenerationOrigin.MANAGER, prepared);
    }

    /**
     * The templates in use a witness can generate a document from for the person in front of them: those
     * meant for the person whose documents ask the member or a guardian to sign.
     *
     * @param station  the station
     * @param memberId the person
     * @return the templates by name
     */
    public List<DocumentTemplate> askingMemberSignatures(Owner.Station station, int memberId) {
        var fit = templates.fitFor(station.stationId(), memberId);
        return templates.inUse(station).stream()
                .filter(template -> fit.meantFor(template, memberId))
                .filter(template -> generator.sourceOf(template).asksMemberSideToSign(MemberView.EVERYBODY))
                .toList();
    }

    /**
     * Which templates are meant for which members of a station, for a run that generates for many.
     *
     * @param stationId the station the documents would be filed at
     * @return the answer for the station, reading each audience once
     */
    public TemplateFit fitAt(int stationId) {
        return templates.fitAt(stationId);
    }

    /**
     * Generates a document for the person in front of a witness and files it with that person alone, never
     * hidden from them, issued by the template's issuer. Data the document needs and the profile lacks
     * refuses it, as self service does, since nobody fills in a line by hand on the spot.
     *
     * @param session    the witness
     * @param templateId the template, which has to ask the member or a guardian to sign
     * @param memberId   the person, already checked to be one the witness reaches
     * @return the filed document
     */
    public GeneratedDocumentResponse generateForWitness(StationSession session, int templateId, int memberId) {
        var template = requireSignableFor(session.stationId(), templateId, memberId);
        var context = GenerationContext.by(session.member().id(), issuers.ofTemplate(template, session.stationId()));
        var prepared = generator.prepare(template, memberId, context);
        generator.requireComplete(prepared, DocumentRefusal.DOCUMENT_SELF_SERVICE_VALUES_MISSING);
        return file(template, memberId, session.member().id(), GenerationOrigin.WITNESS, prepared);
    }

    /**
     * Generates a document a step of a procedure asks to sign, for the member the procedure is about, and
     * files it with them, never hidden from them. It is issued by the template's issuer and generated on
     * behalf of a member who generates documents for members; data the profile lacks prints as lines to
     * fill in, as for a manager.
     *
     * @param stationId   the procedure's station
     * @param templateId  the template, which has to ask the member or a guardian to sign
     * @param memberId    the member the procedure is about
     * @param generatedBy on whose behalf the procedure generates it
     * @return the filed document
     */
    public GeneratedDocumentResponse generateForProcedure(
            int stationId, int templateId, int memberId, int generatedBy) {
        var template = requireSignableFor(stationId, templateId, memberId);
        if (!ProcedureDocumentTemplates.mayBeAStep(template)) {
            throw ProcedureRefusal.PROCEDURE_STEP_DOCUMENT_UNSUITABLE.raise();
        }
        var context = GenerationContext.by(generatedBy, issuers.ofTemplate(template, stationId));
        var prepared = generator.prepare(template, memberId, context);
        return file(template, memberId, generatedBy, GenerationOrigin.PROCEDURE, prepared);
    }

    /**
     * A template in use at the station, meant for the member, whose document asks the member or a guardian
     * to sign, as a document generated to be signed right away has to be.
     *
     * @param stationId  the station the document is filed at
     * @param templateId the template
     * @param memberId   the member it is about
     * @return the template
     */
    private DocumentTemplate requireSignableFor(int stationId, int templateId, int memberId) {
        var template = templates.requireInUse(stationId, templateId);
        templates.requireMeantFor(template, stationId, memberId);
        if (!generator.sourceOf(template).asksMemberSideToSign(MemberView.EVERYBODY)) {
            throw DocumentRefusal.SIGNING_NO_FIELDS.raise();
        }
        return template;
    }

    /**
     * Draws a document and files it, with its entry in the generation log, at the station of the member it
     * is about, whoever keeps the template.
     *
     * @param template    the template
     * @param memberId    the member it is about
     * @param generatedBy the member who generates it
     * @param origin      in which role it is generated, and for which appointment
     * @param prepared    the values it is drawn from
     * @return the filed document
     */
    GeneratedDocumentResponse file(
            DocumentTemplate template,
            int memberId,
            int generatedBy,
            GenerationOrigin origin,
            DocumentGeneratorService.Prepared prepared) {
        requireKept(prepared);
        return file(
                template, memberId, generatedBy, origin, prepared, signForIssuer(prepared, generator.render(prepared)));
    }

    /**
     * Signs a drawn letter for its issuer where they agreed to it, before it is filed. It may wait for
     * outside services, so a caller filing inside a transaction calls this first.
     *
     * @param prepared what the letter was drawn from
     * @param rendered the letter as drawn
     * @return the letter to file
     */
    IssuerSigning.Signed signForIssuer(
            DocumentGeneratorService.Prepared prepared, DocumentGeneratorService.Rendered rendered) {
        return issuerSigning.sign(prepared, rendered);
    }

    /**
     * Refuses a document of a station that keeps no documents, before it is drawn.
     *
     * @param prepared the values a document is about to be drawn from
     */
    void requireKept(DocumentGeneratorService.Prepared prepared) {
        documents.requireKept(prepared.stationId(), DocumentDoor.STATION);
    }

    /**
     * Files a document drawn before, with its entry in the generation log, at the station of the member it
     * is about. Nothing here draws, so a caller holding a transaction around it holds it only while the
     * file is stored and logged.
     *
     * @param template    the template
     * @param memberId    the member it is about
     * @param generatedBy the member who generates it
     * @param origin      in which role it is generated, and for which appointment
     * @param prepared    the values it was drawn from
     * @param signed      the document drawn from them, signed for its issuer where that applies
     * @return the filed document
     */
    GeneratedDocumentResponse file(
            DocumentTemplate template,
            int memberId,
            int generatedBy,
            GenerationOrigin origin,
            DocumentGeneratorService.Prepared prepared,
            IssuerSigning.Signed signed) {
        var rendered = signed.rendered();
        int stationId = prepared.stationId();
        String mimeType = admitted(stationId, rendered);
        var document = documents.store(
                stationId,
                List.of(memberId),
                rendered.title(),
                rendered.fileName(),
                mimeType,
                rendered.pdf(),
                template.hidden() && origin.byManager(),
                template.keepOnArchive(),
                Uploader.member(generatedBy),
                template.tags());
        var response = logged(template, memberId, null, generatedBy, origin, prepared, signed, document);
        log.info(
                "Document {} generated from template {} (version {}) for member {}",
                document.id(),
                template.id(),
                template.version(),
                memberId);
        return response;
    }

    /**
     * Draws a document about no member and signs it for its issuer where the issuer agreed to it. It may wait for
     * outside services, so a caller filing inside a transaction calls this first and files with
     * {@link #fileAboutNoMember} inside it.
     *
     * @param prepared the values it is drawn from, complete as the caller required
     * @return the document to file
     */
    public IssuerSigning.Signed drawAboutNoMember(DocumentGeneratorService.Prepared prepared) {
        return signForIssuer(prepared, generator.render(prepared));
    }

    /**
     * Files a document about no member drawn before ({@link #drawAboutNoMember}) bound to nobody, as a kind kept
     * apart from every document list, with its entry in the generation log recording whom it is for. The feature that
     * asks for it links the document and serves it to whoever may read it there; the station need not keep documents,
     * as for an invoice. Nothing here draws, so a caller may hold a transaction around it.
     *
     * @param template    the template, one that draws documents about no member
     * @param prepared    the values it was drawn from
     * @param signed      the document drawn from them, signed for its issuer where that applies
     * @param generatedBy the member who draws it, or null where nobody does
     * @param subjectName the name of whom it is for, such as the borrower of a loan
     * @param kind        what it is filed as, a kind kept apart
     * @param origin      in which way it is generated
     * @return the filed document
     */
    public GeneratedDocumentResponse fileAboutNoMember(
            DocumentTemplate template,
            DocumentGeneratorService.Prepared prepared,
            IssuerSigning.Signed signed,
            @Nullable Integer generatedBy,
            String subjectName,
            DocumentKind kind,
            GenerationOrigin origin) {
        var rendered = signed.rendered();
        int stationId = prepared.stationId();
        var document = documents.storeKeptApart(
                stationId,
                kind,
                rendered.title(),
                rendered.fileName(),
                admitted(stationId, rendered),
                rendered.pdf(),
                generatedBy == null ? Uploader.nobody() : Uploader.member(generatedBy));
        var response = logged(template, null, subjectName, generatedBy, origin, prepared, signed, document);
        log.info(
                "Document {} of kind {} generated from template {} (version {}) at station {}",
                document.id(),
                kind,
                template.id(),
                template.version(),
                stationId);
        return response;
    }

    /** Lets a drawn document in as an upload would come in, which decides whether there is room for it. */
    private String admitted(int stationId, DocumentGeneratorService.Rendered rendered) {
        var upload = new DocumentIntake.Upload(rendered.fileName(), PDF, rendered.pdf());
        return intake.take(stationId, StorageCategory.MEMBER_DOCUMENTS, upload, DocumentDoor.STATION.intake());
    }

    /**
     * Writes the generation log entry of a filed document with its answers and the statements its signers confirm,
     * and hands the entry to whatever signed it for its issuer.
     */
    private GeneratedDocumentResponse logged(
            DocumentTemplate template,
            @Nullable Integer memberId,
            @Nullable String subjectName,
            @Nullable Integer generatedBy,
            GenerationOrigin origin,
            DocumentGeneratorService.Prepared prepared,
            IssuerSigning.Signed signed,
            Document document) {
        var rendered = signed.rendered();
        var issuer = prepared.issuer();
        var entry = generations.log(
                new DocumentGeneration(
                        0,
                        prepared.stationId(),
                        template.id(),
                        template.version(),
                        memberId,
                        generatedBy,
                        clock.instant(),
                        origin.selfService(),
                        document.id(),
                        Sha256.hex(rendered.pdf()),
                        prepared.source().pdfOriginalId(),
                        origin.eventId(),
                        origin.eventDate(),
                        issuer.memberOfRecord(),
                        issuer.named() ? issuer.issuer().function() : null,
                        issuer.issuer().fixed(),
                        issuer.signs(),
                        subjectName),
                rendered.resolved().subjects());
        if (!prepared.answers().isEmpty()) generations.recordAnswers(entry.id(), prepared.answers());
        var statements = generator.filledStatements(prepared);
        if (!statements.isEmpty()) generations.recordStatements(entry.id(), statements);
        signed.record().accept(entry.id());
        return new GeneratedDocumentResponse(document.id(), entry.id(), rendered.title(), prepared.missing());
    }
}

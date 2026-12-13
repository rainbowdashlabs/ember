/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.content.entity.ContentRow;
import dev.chojo.ember.feature.generator.entity.DateFormat;
import dev.chojo.ember.feature.generator.entity.DateKind;
import dev.chojo.ember.feature.generator.entity.DatePreset;
import dev.chojo.ember.feature.generator.entity.DateToken;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateDraft;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateKind;
import dev.chojo.ember.feature.generator.entity.FormBinding;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.LetterEdgePart;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.entity.LetterPart;
import dev.chojo.ember.feature.generator.entity.PdfContent;
import dev.chojo.ember.feature.generator.entity.PdfField;
import dev.chojo.ember.feature.generator.entity.PdfLayout;
import dev.chojo.ember.feature.generator.entity.PdfOriginal;
import dev.chojo.ember.feature.generator.entity.Placeholder;
import dev.chojo.ember.feature.generator.entity.TemplateContent;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.entity.TemplateQuestion;
import dev.chojo.ember.feature.generator.entity.TemplateSigning;
import dev.chojo.ember.feature.generator.entity.TemplateStationUse;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.generator.repository.PdfTemplateRepository;
import dev.chojo.ember.feature.generator.repository.TemplateQuestionRepository;
import dev.chojo.ember.feature.generator.repository.TemplateStationUseRepository;
import dev.chojo.ember.feature.generator.service.store.OwnerStores;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The document templates of a station or an association: listing, writing and archiving them, and which
 * of them a station may use.
 *
 * <p>A template is never deleted. Documents generated from it name it in the generation log, so one its
 * owner no longer wants is archived: it leaves the lists, generates nothing more, and can be taken back
 * into use. Every change counts its version up, so the log shows which state a document came from.
 *
 * <p>Only the owner writes a template. A station uses the templates of its association in use next to
 * its own and lists them, marked as the association's, but a change to one is refused with words of its
 * own. For whom of its members one of them is meant, and whether they generate it through self service,
 * the station decides ({@link TemplateStationUseService}); an association sets no audience.
 */
@Singleton
public class DocumentTemplateService {
    private static final Logger log = LoggerFactory.getLogger(DocumentTemplateService.class);

    private final DocumentTemplateRepository templates;
    private final PdfTemplateRepository pdfTemplates;
    private final TemplateStationUseRepository uses;
    private final TemplateChecks checks;
    private final RestrictionService restrictions;
    private final PlaceholderCatalogue catalogue;
    private final OwnerStores stores;
    private final TemplateQuestionRepository questions;

    /** A service reading and writing the questions of templates in the database it reads everything else from. */
    public DocumentTemplateService(
            DocumentTemplateRepository templates,
            PdfTemplateRepository pdfTemplates,
            TemplateStationUseRepository uses,
            TemplateChecks checks,
            RestrictionService restrictions,
            PlaceholderCatalogue catalogue,
            OwnerStores stores) {
        this(templates, pdfTemplates, uses, checks, restrictions, catalogue, stores, new TemplateQuestionRepository());
    }

    @Inject
    public DocumentTemplateService(
            DocumentTemplateRepository templates,
            PdfTemplateRepository pdfTemplates,
            TemplateStationUseRepository uses,
            TemplateChecks checks,
            RestrictionService restrictions,
            PlaceholderCatalogue catalogue,
            OwnerStores stores,
            TemplateQuestionRepository questions) {
        this.templates = templates;
        this.pdfTemplates = pdfTemplates;
        this.uses = uses;
        this.checks = checks;
        this.restrictions = restrictions;
        this.catalogue = catalogue;
        this.stores = stores;
        this.questions = questions;
    }

    /**
     * The templates of an owner by name. A station's list in use also holds the templates of its
     * association in use, marked as such, each showing whether the station offers it for self service.
     * Each shows when it was last generated from: at the station for a station, at any of its stations for
     * an association.
     *
     * @param owner    the station or the association
     * @param archived whether to list the owner's archived ones instead of those in use
     * @return the templates
     */
    public List<DocumentTemplateSummary> list(Owner owner, boolean archived) {
        var lastUsed = templates.lastUsedAt(owner);
        var own = templates.findByOwner(owner, archived).stream()
                .map(template ->
                        DocumentTemplateSummary.of(template, template.selfService(), lastUsed.get(template.id())));
        if (archived || !(owner instanceof Owner.Station station)) return own.toList();
        Map<Integer, TemplateStationUse> used = uses.findByStation(station.stationId()).stream()
                .collect(Collectors.toMap(TemplateStationUse::templateId, Function.identity()));
        var association = templates.findOfAssociationOf(station.stationId()).stream()
                .map(template -> DocumentTemplateSummary.of(
                        template,
                        template.selfService() && offeredAt(used.get(template.id())),
                        lastUsed.get(template.id())));
        return Stream.concat(own, association).toList();
    }

    /**
     * The templates a station generates from: its own in use and those of its association in use, as
     * {@link #list} names them, by name.
     *
     * @param station the station
     * @return the templates
     */
    public List<DocumentTemplate> inUse(Owner.Station station) {
        return Stream.concat(
                        templates.findByOwner(station, false).stream(),
                        templates.findOfAssociationOf(station.stationId()).stream())
                .filter(template -> !template.archived())
                .sorted(Comparator.comparing(DocumentTemplate::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static boolean offeredAt(@Nullable TemplateStationUse use) {
        return use != null && use.selfService();
    }

    /**
     * A template of the owner, refusing one that is not theirs. A station asking for a template of its
     * association is shown that only the association changes it.
     *
     * @param owner      the station or the association
     * @param templateId the template
     * @return the template
     */
    public DocumentTemplate requireOwned(Owner owner, int templateId) {
        var template = templates.findById(templateId).orElseThrow(DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE::raise);
        if (template.owner().equals(owner)) return template;
        if (owner instanceof Owner.Station station && keptForStation(template, station.stationId())) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_KEPT_BY_ASSOCIATION.raise();
        }
        throw DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE.raise();
    }

    /**
     * @param templateId the template
     * @return the template, whoever keeps it, or empty where it does not exist
     */
    public Optional<DocumentTemplate> find(int templateId) {
        return templates.findById(templateId);
    }

    /**
     * A template a station may generate documents from: its own, or one of its association.
     *
     * @param stationId  the station
     * @param templateId the template
     * @return the template
     */
    public DocumentTemplate requireUsable(int stationId, int templateId) {
        return templates
                .findById(templateId)
                .filter(template ->
                        template.owner().equals(new Owner.Station(stationId)) || keptForStation(template, stationId))
                .orElseThrow(DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE::raise);
    }

    /**
     * Which templates are meant for which current members of a station: the members its documents may be
     * generated for, by a manager, a bulk run, a witness, an appointment or the member themselves.
     *
     * <p>A station's own template carries it in its audience. A template of the association carries it per
     * station, in the audience the station chose for it; a station that chose nothing takes in everybody.
     * An audience naming nobody takes in every member.
     *
     * <p>Former members count as well: a document such as a leaving certificate is still generated for
     * somebody who left, by the same audience.
     *
     * @param stationId the station the documents would be filed at
     * @return the answer for every member of the station, reading each audience once
     */
    public TemplateFit fitAt(int stationId) {
        return fitOf(stationId, null);
    }

    /**
     * Which templates are meant for one member of a station, reading only that member, as a single document
     * or a template picker for one member asks.
     *
     * @param stationId the station the documents would be filed at
     * @param memberId  the member
     * @return the answer for the member, nothing being meant for somebody not of the station
     */
    public TemplateFit fitFor(int stationId, int memberId) {
        return fitOf(stationId, List.of(memberId));
    }

    private TemplateFit fitOf(int stationId, @Nullable List<Integer> memberIds) {
        var members = new HashMap<Integer, RestrictionMember>();
        restrictions.membersAt(stationId, memberIds).forEach(member -> members.put(member.memberId(), member));
        return new TemplateFit(
                members, (templateId, ofAssociation) -> audienceAt(templateId, ofAssociation, stationId));
    }

    /**
     * Refuses a template for a member it is not meant for.
     *
     * @param template  the template
     * @param stationId the station the document would be filed at
     * @param memberId  the member
     */
    public void requireMeantFor(DocumentTemplate template, int stationId, int memberId) {
        if (!fitFor(stationId, memberId).meantFor(template, memberId)) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_NOT_FOR_MEMBER.raise();
        }
    }

    private RestrictionAudience audienceAt(int templateId, boolean ofAssociation, int stationId) {
        if (!ofAssociation) return find(templateId).map(this::audienceOf).orElseGet(RestrictionAudience::empty);
        return uses.find(templateId, stationId)
                .map(use -> RestrictionAudience.of(restrictions.findRestrictionSet(
                        RestrictionType.DOCUMENT_TEMPLATE_STATION_USE, use.id(), use.restrictionMode())))
                .orElseGet(RestrictionAudience::empty);
    }

    /**
     * A template a station may generate documents from that is in use, refusing an archived one.
     *
     * @param stationId  the station
     * @param templateId the template
     * @return the template
     */
    public DocumentTemplate requireInUse(int stationId, int templateId) {
        var template = requireUsable(stationId, templateId);
        if (template.archived()) throw DocumentRefusal.DOCUMENT_TEMPLATE_ARCHIVED.raise();
        return template;
    }

    /**
     * A template the owner may copy: one of its own, archived or in use, or for a station one of its
     * association in use, which the station's list shows.
     *
     * @param owner      the station or the association the copy is for
     * @param templateId the template
     * @return the template
     */
    public DocumentTemplate requireCopyable(Owner owner, int templateId) {
        var template = templates.findById(templateId).orElseThrow(DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE::raise);
        if (template.owner().equals(owner)) return template;
        if (owner instanceof Owner.Station station
                && !template.archived()
                && keptForStation(template, station.stationId())) {
            return template;
        }
        throw DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE.raise();
    }

    /** Whether a template is one of the association a station belongs to. */
    private boolean keptForStation(DocumentTemplate template, int stationId) {
        return template.ofAssociation()
                && stores.associationOf(stationId)
                        .map(association -> association.equals(template.owner()))
                        .orElse(false);
    }

    /**
     * What a template is made of: what its letter contains, an empty one where none was written, or the PDF
     * it fills now with what is laid over it.
     *
     * @param template the template
     * @return the content
     */
    public TemplateContent contentOf(DocumentTemplate template) {
        return switch (template.kind()) {
            case LETTER -> templates.findLetter(template.id()).orElseGet(LetterContent::blank);
            case PDF ->
                new PdfContent(
                        pdfTemplates.findCurrentOriginal(template.id()).orElse(null),
                        pdfTemplates.findLayout(template.id()));
        };
    }

    /**
     * @param template the template
     * @return what it asks the person generating a document, in the order it asks
     */
    public List<TemplateQuestion> questionsOf(DocumentTemplate template) {
        return questions.findByTemplate(template.id());
    }

    /**
     * A template with everything the editor shows of it.
     *
     * @param owner      the station or the association
     * @param templateId the template
     * @return the template
     */
    public DocumentTemplateResponse detail(Owner owner, int templateId) {
        return response(requireOwned(owner, templateId));
    }

    /**
     * Creates a template.
     *
     * @param owner    the station or the association
     * @param request  what the editor sent
     * @param authorId the account that creates it
     * @return the template as written
     */
    public DocumentTemplateResponse create(Owner owner, DocumentTemplateRequest request, int authorId) {
        return create(owner, request, authorId, false);
    }

    /**
     * Creates a template, with a finance kind where the author sets up the station's finances.
     *
     * @param owner           the station or the association
     * @param request         what the editor sent
     * @param authorId        the account that creates it
     * @param managesFinances whether the author holds the permission to set up the station's finances, which
     *                        alone sets a finance kind
     * @return the template as written
     */
    public DocumentTemplateResponse create(
            Owner owner, DocumentTemplateRequest request, int authorId, boolean managesFinances) {
        requireFinanceKindAllowed(request, null, managesFinances);
        requireAudienceAllowed(owner, request);
        var draft = checks.draft(owner, request, null, List.of());
        requireFinanceKindFree(owner, draft.financeKind(), null);
        var template = Transactions.call(() -> write(owner, draft, request.audience(), authorId));
        log.info("Document template {} created for {}", template.id(), owner);
        return response(template);
    }

    /**
     * Creates a station's copy of a template of the library, under its name or, where a template in use carries it,
     * that name counted on. A copy whose finance kind a template in use already draws is written archived, so it never
     * takes the place of the template in use on its own.
     *
     * @param station         the station that keeps it
     * @param request         the library's template
     * @param authorId        the account that loads it
     * @param managesFinances whether the author sets up the station's finances, which alone loads a finance kind
     * @return the template as written
     */
    public DocumentTemplateResponse createFromLibrary(
            Owner.Station station, DocumentTemplateRequest request, int authorId, boolean managesFinances) {
        requireFinanceKindAllowed(request, null, managesFinances);
        var named = request.named(checks.freeCopyName(station, request.name()));
        var draft = checks.draft(station, named, null, List.of());
        boolean archived = draft.financeKind().drawsFinance()
                && financeTemplate(station, draft.financeKind()).isPresent();
        var template = Transactions.call(() -> write(station, draft, named.audience(), authorId, archived));
        log.info("Library template {} created for {}{}", template.id(), station, archived ? ", archived" : "");
        return detail(station, template.id());
    }

    /**
     * Creates a template a station is given from the start, such as its starter template for donation receipts.
     * Nobody is recorded as its author, and it may carry a finance kind.
     *
     * @param station the station that keeps it
     * @param request the template
     * @return the template as written
     */
    public DocumentTemplate createStarter(Owner.Station station, DocumentTemplateRequest request) {
        requireAudienceAllowed(station, request);
        var draft = checks.draft(station, request, null, List.of());
        requireFinanceKindFree(station, draft.financeKind(), null);
        var template = Transactions.call(() -> write(station, draft, request.audience(), null));
        log.info("Starter document template {} created for {}", template.id(), station);
        return template;
    }

    /**
     * Writes a new template with its content and its audience, as it stands, for a caller
     * that has checked it and holds the transaction.
     *
     * @param owner    the station or the association that keeps it
     * @param draft    the template
     * @param audience for whom it is meant, everybody where null
     * @param authorId the account that creates it, or null for a template the product sets up itself
     * @return the template as written
     */
    DocumentTemplate write(
            Owner owner,
            DocumentTemplateDraft draft,
            @Nullable RestrictionAudience audience,
            @Nullable Integer authorId) {
        return write(owner, draft, audience, authorId, false);
    }

    private DocumentTemplate write(
            Owner owner,
            DocumentTemplateDraft draft,
            @Nullable RestrictionAudience audience,
            @Nullable Integer authorId,
            boolean archived) {
        var written = templates.create(owner, draft, authorId, archived);
        writeContent(written.id(), draft.content());
        questions.write(written.id(), draft.questions());
        writeAudience(written.id(), audience);
        return written;
    }

    /**
     * @param template a template
     * @return who may generate it through self service, as its owner chose
     */
    RestrictionAudience audienceOf(DocumentTemplate template) {
        return RestrictionAudience.of(restrictions.findRestrictionSet(
                RestrictionType.DOCUMENT_TEMPLATE, template.id(), template.restrictionMode()));
    }

    /**
     * Changes a template, counting its version up.
     *
     * @param owner      the station or the association
     * @param templateId the template
     * @param request    what the editor sent
     * @param authorId   the account that changes it
     * @return the template as written
     */
    public DocumentTemplateResponse update(Owner owner, int templateId, DocumentTemplateRequest request, int authorId) {
        return update(owner, templateId, request, authorId, false);
    }

    /**
     * Changes a template, counting its version up, its finance kind only where the author sets up the station's
     * finances. A template for invoices or donation receipts is changed only by whoever sets up the finances.
     *
     * @param owner           the station or the association
     * @param templateId      the template
     * @param request         what the editor sent
     * @param authorId        the account that changes it
     * @param managesFinances whether the author holds the permission to set up the station's finances, which
     *                        alone changes a finance kind
     * @return the template as written
     */
    public DocumentTemplateResponse update(
            Owner owner, int templateId, DocumentTemplateRequest request, int authorId, boolean managesFinances) {
        var existing = requireOwned(owner, templateId);
        requireMayChange(existing, managesFinances);
        requireFinanceKindAllowed(request, existing, managesFinances);
        requireAudienceAllowed(owner, request);
        var draft = checks.draft(owner, request, existing, questionsOf(existing));
        if (!existing.archived()) requireFinanceKindFree(owner, draft.financeKind(), templateId);
        var template = Transactions.call(() -> {
            var written = templates
                    .update(templateId, draft, authorId)
                    .orElseThrow(DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE::raise);
            writeContent(templateId, draft.content());
            questions.write(templateId, draft.questions());
            writeAudience(templateId, request.audience());
            return written;
        });
        log.info("Document template {} changed to version {}", templateId, template.version());
        return response(template);
    }

    /**
     * The station's own template in use that draws a kind of finance document. A station has at most one per kind,
     * and every document of that kind is drawn from it.
     *
     * @param station the station
     * @param kind    the kind of finance document
     * @return the template, empty where the station uses none of that kind
     */
    public Optional<DocumentTemplate> financeTemplate(Owner.Station station, TemplateFinanceKind kind) {
        return templates.findByOwner(station, false).stream()
                .filter(template -> template.financeKind() == kind)
                .findFirst();
    }

    /**
     * The station's own templates in use that draw rental agreements, by name.
     *
     * @param station the station
     * @return the templates
     */
    public List<DocumentTemplate> rentalAgreementTemplates(Owner.Station station) {
        return templates.findByOwner(station, false).stream()
                .filter(template -> template.financeKind() == TemplateFinanceKind.RENTAL_AGREEMENT)
                .sorted(Comparator.comparing(DocumentTemplate::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * The station's templates in use that draw finance documents, one per kind at most, for the editor to show
     * which kinds are taken.
     *
     * @param owner the station or the association
     * @return the templates in use with a finance kind, by kind
     */
    public List<FinanceTemplateInUse> financeTemplates(Owner owner) {
        return templates.findByOwner(owner, false).stream()
                .filter(template -> template.financeKind().drawsFinance())
                .map(template -> new FinanceTemplateInUse(template.financeKind(), template.id(), template.name()))
                .sorted(Comparator.comparing(FinanceTemplateInUse::kind))
                .toList();
    }

    /**
     * Refuses a template in use with a finance kind another of the owner's templates in use already draws. An
     * archived template does not count, so a replacement is put in place by archiving the old one first.
     *
     * @param owner    the station or the association
     * @param kind     the finance kind the template is to have
     * @param exceptId the template being changed, which may keep its own kind, or null for a new one
     */
    void requireFinanceKindFree(Owner owner, TemplateFinanceKind kind, @Nullable Integer exceptId) {
        if (!kind.drawsFinance()) return;
        boolean taken = templates.findByOwner(owner, false).stream()
                .anyMatch(template -> template.financeKind() == kind
                        && !Integer.valueOf(template.id()).equals(exceptId));
        if (taken) throw FinanceRefusal.FINANCE_TEMPLATE_KIND_TAKEN.raise();
    }

    /**
     * A station's template in use that draws a kind of finance document.
     *
     * @param kind       the kind of finance document
     * @param templateId the template
     * @param name       what it is called
     */
    public record FinanceTemplateInUse(TemplateFinanceKind kind, int templateId, String name) {}

    /**
     * Refuses a request that makes a template draw a finance document or makes it stop drawing one, unless its
     * author sets up the station's finances. A request that leaves the kind out keeps it. Making a template draw
     * rental agreements, or a member's document again, is left to whoever edits templates.
     */
    private static void requireFinanceKindAllowed(
            DocumentTemplateRequest request, @Nullable DocumentTemplate existing, boolean managesFinances) {
        var asked = request.financeKind();
        if (asked == null || managesFinances) return;
        var current = existing == null ? TemplateFinanceKind.NONE : existing.financeKind();
        if (asked != current && (asked.drawsFinance() || current.drawsFinance())) {
            throw FinanceRefusal.FINANCE_TEMPLATE_KIND_NOT_YOURS.raise();
        }
    }

    /**
     * Refuses a change to a template for invoices or donation receipts by somebody who does not set up the
     * station's finances. Others who edit templates see such a template but leave its text, its file and whether it
     * is in use to whoever keeps the finances in order.
     *
     * @param owner           the station or the association
     * @param templateId      the template
     * @param managesFinances whether the caller holds the permission to set up the station's finances
     */
    public void requireMayChange(Owner owner, int templateId, boolean managesFinances) {
        requireMayChange(requireOwned(owner, templateId), managesFinances);
    }

    private static void requireMayChange(DocumentTemplate template, boolean managesFinances) {
        if (template.financeKind().drawsFinance() && !managesFinances) {
            throw FinanceRefusal.FINANCE_TEMPLATE_LOCKED.raise();
        }
    }

    /**
     * Archives a template, or takes an archived one back into use, by somebody who does not set up the station's
     * finances.
     *
     * @param owner      the station or the association
     * @param templateId the template
     * @param archived   whether it is archived from now on
     * @param authorId   the account that does it
     * @return the template as it now stands
     */
    public DocumentTemplateResponse setArchived(Owner owner, int templateId, boolean archived, int authorId) {
        return setArchived(owner, templateId, archived, authorId, false);
    }

    /**
     * Archives a template, or takes an archived one back into use. A template for invoices or donation receipts is
     * archived or taken back only by whoever sets up the finances.
     *
     * @param owner           the station or the association
     * @param templateId      the template
     * @param archived        whether it is archived from now on
     * @param authorId        the account that does it
     * @param managesFinances whether the author holds the permission to set up the station's finances
     * @return the template as it now stands
     */
    public DocumentTemplateResponse setArchived(
            Owner owner, int templateId, boolean archived, int authorId, boolean managesFinances) {
        var template = requireOwned(owner, templateId);
        requireMayChange(template, managesFinances);
        if (!archived) {
            checks.requireNameFree(owner, template.name(), templateId);
            requireFinanceKindFree(owner, template.financeKind(), templateId);
            requireFitForPurpose(template);
        }
        templates.setArchived(templateId, archived, authorId);
        log.info("Document template {} {}", templateId, archived ? "archived" : "taken back into use");
        return detail(owner, templateId);
    }

    /**
     * Refuses a template of an invoice, a donation receipt or a rental agreement that does not print everything its
     * purpose asks for, before it issues a document or is taken back into use. A template of member documents has
     * no purpose and always passes.
     *
     * @param template the template
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a piece is missing (D-342)
     */
    public void requireFitForPurpose(DocumentTemplate template) {
        if (!template.financeKind().aboutNoMember()) return;
        TemplatePurpose.requireComplete(template.financeKind(), contentOf(template), template.language());
    }

    /**
     * The placeholders an owner's templates can name.
     *
     * @param owner the station or the association
     * @return the catalogue
     */
    public PlaceholderCatalogueResponse catalogue(Owner owner) {
        return new PlaceholderCatalogueResponse(
                catalogue.forOwner(owner),
                Arrays.stream(DatePreset.values()).map(DateFormatOption::of).toList(),
                Arrays.stream(DateToken.values()).map(DateTokenOption::of).toList(),
                Arrays.stream(LetterPart.values()).map(LetterPartRules::of).toList(),
                catalogue.language(owner),
                TemplatePurpose.rules());
    }

    /**
     * Refuses an audience on a template of an association, which leaves for whom it is meant to each
     * station.
     */
    private static void requireAudienceAllowed(Owner owner, DocumentTemplateRequest request) {
        var audience = request.audience();
        if (owner instanceof Owner.Association && audience != null && !audience.namesNobody()) {
            throw DocumentRefusal.DOCUMENT_ASSOCIATION_TEMPLATE_AUDIENCE.raise();
        }
    }

    private void writeContent(int templateId, TemplateContent content) {
        switch (content) {
            case LetterContent letter -> templates.writeLetter(templateId, letter);
            case PdfContent pdf -> pdfTemplates.writeLayout(templateId, pdf.layout());
        }
    }

    private void writeAudience(int templateId, @Nullable RestrictionAudience audience) {
        var chosen = Objects.requireNonNullElse(audience, RestrictionAudience.empty());
        restrictions.setRestrictions(RestrictionType.DOCUMENT_TEMPLATE, templateId, chosen.toSelection());
    }

    private DocumentTemplateResponse response(DocumentTemplate template) {
        var content = contentOf(template);
        var letter = content instanceof LetterContent written ? written : LetterContent.blank();
        var pdf = content instanceof PdfContent filled ? filled : new PdfContent(null, PdfLayout.empty());
        var audience = audienceOf(template);
        return new DocumentTemplateResponse(
                template.id(),
                template.name(),
                template.kind(),
                template.titlePattern(),
                template.fileNamePattern(),
                template.tags(),
                template.hidden(),
                template.keepOnArchive(),
                template.legal(),
                template.forAppointments(),
                template.selfService(),
                template.cooldownDays(),
                audience,
                template.language(),
                template.issuerId(),
                template.issuerFunction(),
                letter.header(),
                letter.footer(),
                letter.body(),
                letter.page(),
                pdf.original(),
                pdf.layout().fields(),
                pdf.layout().bindings(),
                template.version(),
                template.updatedAt(),
                template.archivedAt(),
                template.signing(),
                questionsOf(template),
                letter.edgeId(LetterEdgePart.HEADER),
                letter.edgeId(LetterEdgePart.FOOTER),
                template.financeKind());
    }

    /**
     * A template as a list shows it.
     *
     * @param id              the template
     * @param name            what it is called
     * @param kind            what it is made of
     * @param legal           whether it makes a legal document
     * @param forAppointments whether appointments may require it as a document to bring
     * @param selfService     whether members may generate it for themselves; for a template of the
     *                        association listed at a station, whether the station offers it to them
     * @param ofAssociation   whether the association keeps it, which a station uses but does not change
     * @param version         how often it was changed, counted from one
     * @param createdAt       when it was created
     * @param updatedAt       when it was last changed
     * @param lastUsedAt      when a document was last generated from it, or null where none ever was
     * @param archivedAt      when it was archived, or null while it is in use
     * @param financeKind     which outgoing finance document it draws, {@link TemplateFinanceKind#NONE} for member
     *                        documents
     */
    public record DocumentTemplateSummary(
            int id,
            String name,
            DocumentTemplateKind kind,
            boolean legal,
            boolean forAppointments,
            boolean selfService,
            boolean ofAssociation,
            int version,
            Instant createdAt,
            Instant updatedAt,
            @Nullable Instant lastUsedAt,
            @Nullable Instant archivedAt,
            TemplateFinanceKind financeKind) {

        static DocumentTemplateSummary of(
                DocumentTemplate template, boolean selfService, @Nullable Instant lastUsedAt) {
            return new DocumentTemplateSummary(
                    template.id(),
                    template.name(),
                    template.kind(),
                    template.legal(),
                    template.forAppointments(),
                    selfService,
                    template.ofAssociation(),
                    template.version(),
                    template.createdAt(),
                    template.updatedAt(),
                    lastUsedAt,
                    template.archivedAt(),
                    template.financeKind());
        }
    }

    /**
     * A template with everything the editor shows of it.
     *
     * @param id              the template
     * @param name            what it is called
     * @param kind            what it is made of
     * @param titlePattern    the title a generated document is filed under
     * @param fileNamePattern the file name a generated document is filed under
     * @param tags            the document tags a generated document is filed with
     * @param hidden          whether a document a manager generates is hidden from the member
     * @param keepOnArchive   whether a generated document outlasts the membership
     * @param legal           whether it makes a legal document
     * @param forAppointments whether appointments may require it as a document to bring
     * @param selfService     whether members may generate it for themselves; for an association's
     *                        template, whether it is offered to its stations for that
     * @param cooldownDays    the days between two self service documents for one member
     * @param audience        for whom it is meant, whoever generates it, always everybody for a template
     *                        of an association
     * @param language        the language its documents are written in
     * @param issuerId        the member of the station who issues its documents, or null where it names
     *                        nobody, for a template of an association, and once that member was deleted
     * @param issuerFunction  what the issuer does at the station, or null where nothing is set
     * @param header          the rows across the top of every page of a letter
     * @param footer          the rows across the bottom of every page of a letter
     * @param body            the rows of a letter
     * @param page            the margins and the size of the body text of a letter
     * @param pdf             the PDF a PDF template fills now, or null for a letter or before an upload
     * @param fields          the fields drawn on the pages of a PDF template
     * @param formBindings    what the form fields of a PDF template's PDF are filled with
     * @param version         how often it was changed, counted from one
     * @param updatedAt       when it was last changed
     * @param archivedAt      when it was archived, or null while it is in use
     * @param signing         how its documents are kept and sent once they are signed
     * @param questions       what it asks the person generating a document, in the order it asks
     * @param headerEdgeId    the shared header a letter prints, or null where {@code header} is its own;
     *                        {@code header} holds the variant's rows either way
     * @param footerEdgeId    the shared footer a letter prints, or null where {@code footer} is its own
     * @param financeKind     which outgoing finance document it draws, {@link TemplateFinanceKind#NONE} for member
     *                        documents
     */
    public record DocumentTemplateResponse(
            int id,
            String name,
            DocumentTemplateKind kind,
            String titlePattern,
            String fileNamePattern,
            List<String> tags,
            boolean hidden,
            boolean keepOnArchive,
            boolean legal,
            boolean forAppointments,
            boolean selfService,
            int cooldownDays,
            RestrictionAudience audience,
            DocumentLanguage language,
            @Nullable Integer issuerId,
            @Nullable String issuerFunction,
            List<ContentRow> header,
            List<ContentRow> footer,
            List<ContentRow> body,
            LetterPage page,
            @Nullable PdfOriginal pdf,
            List<PdfField> fields,
            List<FormBinding> formBindings,
            int version,
            Instant updatedAt,
            @Nullable Instant archivedAt,
            TemplateSigning signing,
            List<TemplateQuestion> questions,
            @Nullable Integer headerEdgeId,
            @Nullable Integer footerEdgeId,
            TemplateFinanceKind financeKind) {}

    /**
     * What a template of the owner can name.
     *
     * @param placeholders every placeholder, in the order the picker shows them
     * @param dateFormats  the ready-made formats a date can print in, in the order the picker offers them
     * @param dateTokens   the letters an own date format is written with, which the editor shows the
     *                     dates of a template by
     * @param letterParts  what each part of a letter holds, which the block editor offers
     * @param language     the language the labels are written in, which a template prints in until it
     *                     names its own
     * @param purposes     what a template of each purpose prints before it issues documents, which the editor
     *                     ticks off
     */
    public record PlaceholderCatalogueResponse(
            List<Placeholder> placeholders,
            List<DateFormatOption> dateFormats,
            List<DateTokenOption> dateTokens,
            List<LetterPartRules> letterParts,
            DocumentLanguage language,
            List<TemplatePurpose.PurposeRule> purposes) {}

    /**
     * What a part of a letter holds, as the block editor offers it and a template is checked against.
     *
     * @param part       the part
     * @param maxColumns the most columns a row holds
     * @param kinds      the kinds of block an empty cell offers
     */
    public record LetterPartRules(LetterPart part, int maxColumns, List<CellContentType> kinds) {
        static LetterPartRules of(LetterPart part) {
            return new LetterPartRules(part, part.maxColumns(), LetterChecks.offeredIn(part));
        }
    }

    /**
     * A letter of an own date format with how it prints the example day in both languages, so the editor
     * shows any date of a template on that day in the language of the template.
     *
     * @param written how it is written, such as {@code TT}
     * @param clock   whether it prints a time of day
     * @param german  the example day as it prints in a German template
     * @param english the same in an English template
     */
    public record DateTokenOption(String written, boolean clock, String german, String english) {
        static DateTokenOption of(DateToken token) {
            return new DateTokenOption(
                    token.written(),
                    token.clock(),
                    token.example(DocumentLanguage.DE),
                    token.example(DocumentLanguage.EN));
        }
    }

    /**
     * A ready-made date format as the editor offers it, with its tokens in both languages, so the editor
     * shows an example of it in the language of the template.
     *
     * @param written how a key names it after the bar
     * @param kind    what a date needs to take it: a day, or a day with a time of day
     * @param german  the format in the tokens of an own format, for a German template
     * @param english the same for an English template
     */
    public record DateFormatOption(String written, DateKind kind, String german, String english) {
        static DateFormatOption of(DatePreset preset) {
            var format = DateFormat.of(preset);
            return new DateFormatOption(
                    preset.written(),
                    format.readsClock() ? DateKind.DATE_TIME : DateKind.DATE,
                    preset.pattern(DocumentLanguage.DE),
                    preset.pattern(DocumentLanguage.EN));
        }
    }
}

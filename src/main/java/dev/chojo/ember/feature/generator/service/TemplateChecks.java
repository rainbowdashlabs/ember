/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.generator.entity.BuiltInPlaceholder;
import dev.chojo.ember.feature.generator.entity.DocumentIssuer;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateDraft;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateKind;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.PdfContent;
import dev.chojo.ember.feature.generator.entity.PdfFieldKind;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TemplateContent;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.entity.TemplateQuestion;
import dev.chojo.ember.feature.generator.entity.TemplateSigning;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.generator.repository.PdfTemplateRepository;
import dev.chojo.ember.feature.generator.service.font.FontLibrary;
import dev.chojo.ember.feature.generator.service.store.OwnerStores;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.owner.Owner;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Turns what the editor sends into a template a station or an association may keep, refusing what it may
 * not.
 *
 * <p>Every check names its own refusal, so the editor can say which part of the template is wrong.
 * Placeholders are checked against the catalogue of the owner by {@link PlaceholderCatalogue}: a
 * placeholder the catalogue does not know would only ever print as a gap. A letter's rows are checked
 * by {@link LetterChecks}, its pictures against the owner's media library, a PDF template's fields by
 * {@link PdfLayoutChecks}. A font family the template names has to be one the owner reaches
 * ({@link FontLibrary}). The issuer has to be a current member of the station ({@link DocumentIssuerService}).
 *
 * <p>A template for appointments is a legal one whatever the request defines, since its copies are handed
 * to participants to sign. It stays one for as long as an appointment or an appointment template
 * requires it.
 *
 * <p>A template with a finance kind draws invoices or donation receipts and is kept by a station only. It is
 * never offered for self service or appointments, and its file name holds the document's number unless the
 * request gives another.
 *
 * <p>Signed documents are kept for at most {@link TemplateSigning#MAX_RETENTION_MONTHS} months after the
 * member has gone. A request that leaves out how they are kept keeps what the template had, so an older
 * editor never resets it.
 */
@Singleton
public class TemplateChecks {
    /** The signing settings of a finance template, which is never signed: nothing kept past the member, no copy. */
    private static final TemplateSigning UNSIGNED = new TemplateSigning(null, false);

    /** The longest name a template may have. */
    static final int MAX_NAME = 120;

    /** The longest title or file name pattern. */
    static final int MAX_PATTERN = 240;

    /** The longest text a field on a PDF may hold. */
    static final int MAX_CELL_TEXT = 600;

    /** The most tags a template files a document with. */
    static final int MAX_TAGS = 20;

    /** The longest tag. */
    static final int MAX_TAG = 60;

    /** The wait between two self service documents a new template starts with. */
    static final int DEFAULT_COOLDOWN_DAYS = 30;

    private final DocumentTemplateRepository templates;
    private final PdfTemplateRepository pdfTemplates;
    private final LetterChecks letters;
    private final StationRepository stations;
    private final PlaceholderCatalogue catalogue;
    private final FontLibrary fonts;
    private final OwnerStores stores;
    private final DocumentIssuerService issuers;

    @Inject
    public TemplateChecks(
            DocumentTemplateRepository templates,
            PdfTemplateRepository pdfTemplates,
            LetterChecks letters,
            StationRepository stations,
            PlaceholderCatalogue catalogue,
            FontLibrary fonts,
            OwnerStores stores,
            DocumentIssuerService issuers) {
        this.templates = templates;
        this.pdfTemplates = pdfTemplates;
        this.letters = letters;
        this.stations = stations;
        this.catalogue = catalogue;
        this.fonts = fonts;
        this.stores = stores;
        this.issuers = issuers;
    }

    /**
     * Checks a template and fills in what was left out.
     *
     * @param owner    the station or the association that keeps the template
     * @param request  what the editor sent
     * @param existing the template being changed, whose own name is not taken by itself and whose kind
     *                 stays, or null for a new one
     * @param stored   the questions the template asked so far, none for a new one; a question's label is held
     *                 to being free only where it is new or renamed
     * @return the template as it is to be written
     */
    public DocumentTemplateDraft draft(
            Owner owner,
            DocumentTemplateRequest request,
            @Nullable DocumentTemplate existing,
            List<TemplateQuestion> stored) {
        Integer exceptId = existing == null ? null : existing.id();
        if (existing != null && !request.forAppointments() && templates.requiredByAppointments(existing.id())) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_REQUIRED_BY_APPOINTMENTS.raise();
        }
        var issuer = issuers.checked(
                owner, request.issuerId(), request.issuerFunction(), existing == null ? null : existing.issuerId());
        var draft = build(owner, request, requireName(owner, request.name(), exceptId), existing, issuer);
        catalogue.requireQuestionLabelsFree(owner, draft.questions(), stored);
        return draft;
    }

    /**
     * Checks a template the editor wants to look at before it is saved. Its name is not held to
     * anything, since a draft may still share it with the template it is a new version of.
     *
     * @param owner   the station or the association that keeps the template
     * @param request what the editor holds
     * @param saved   the saved template the draft is a new version of, whose PDF a PDF template fills,
     *                or null for one not saved yet
     * @return the template as it would be written
     */
    public DocumentTemplateDraft preview(
            Owner owner, DocumentTemplateRequest request, @Nullable DocumentTemplate saved) {
        String name = request.name();
        return build(
                owner,
                request,
                name == null || name.isBlank() ? "Vorschau" : name.strip(),
                saved,
                DocumentIssuerService.drafted(request.issuerId(), request.issuerFunction()));
    }

    private DocumentTemplateDraft build(
            Owner owner,
            DocumentTemplateRequest request,
            String name,
            @Nullable DocumentTemplate existing,
            DocumentIssuer issuer) {
        var financeKind = financeKind(owner, request, existing);
        String titlePattern = pattern(request.titlePattern(), name + " {{today}}");
        String fileNamePattern = pattern(request.fileNamePattern(), defaultFileName(name, financeKind));
        var content = content(owner, request, existing);
        if (financeKind.drawsFinance() && signs(content)) throw FinanceRefusal.FINANCE_TEMPLATE_SIGNING.raise();
        requireSignersFit(financeKind, content);
        if (financeKind != TemplateFinanceKind.INVOICE && lists(content, CellContentType.FINANCE_POSITIONS)) {
            throw FinanceRefusal.FINANCE_POSITIONS_OUTSIDE_INVOICE.raise();
        }
        if (financeKind != TemplateFinanceKind.RENTAL_AGREEMENT && lists(content, CellContentType.LOAN_LINES)) {
            throw FederationRefusal.LENDING_LOAN_LINES_OUTSIDE_AGREEMENT.raise();
        }
        int cooldown = Objects.requireNonNullElse(request.cooldownDays(), DEFAULT_COOLDOWN_DAYS);
        if (cooldown < 0) throw DocumentRefusal.DOCUMENT_TEMPLATE_COOLDOWN_NEGATIVE.raise();
        var audience = Objects.requireNonNullElse(request.audience(), RestrictionAudience.empty());
        boolean legal = request.legal() || request.forAppointments();
        var draft = new DocumentTemplateDraft(
                name,
                titlePattern,
                fileNamePattern,
                tags(request.tags()),
                request.hidden(),
                Objects.requireNonNullElse(request.keepOnArchive(), legal),
                legal,
                request.forAppointments(),
                request.selfService(),
                cooldown,
                audience.mode(),
                language(owner, request.language()),
                issuer.memberId(),
                issuer.function(),
                content,
                financeKind.drawsFinance() ? UNSIGNED : signing(request.signing(), existing, legal),
                QuestionChecks.checked(request.questions()),
                financeKind);
        catalogue.requireKnown(owner, draft);
        fonts.requireReachable(owner, content);
        return draft;
    }

    /**
     * The name a document of a template is filed under where the template sets none: a finance document by its
     * number, a rental agreement by its borrower and a member's document by the member, each after the template.
     */
    private static String defaultFileName(String name, TemplateFinanceKind kind) {
        if (kind.drawsFinance()) return name + " {{" + BuiltInPlaceholder.FINANCE_NUMBER.key() + "}}";
        if (kind == TemplateFinanceKind.RENTAL_AGREEMENT) {
            return name + " {{" + BuiltInPlaceholder.LOAN_BORROWER_NAME.key() + "}} {{today}}";
        }
        return name + " {{member.lastName}} {{today}}";
    }

    /**
     * The kind of a template: as asked, else as the template being changed had it, else none. A template of
     * documents about no member, a finance document or a rental agreement, is kept by a station only and is never
     * offered for self service or appointments.
     */
    private static TemplateFinanceKind financeKind(
            Owner owner, DocumentTemplateRequest request, @Nullable DocumentTemplate existing) {
        var asked = request.financeKind();
        var kind = asked != null ? asked : existing == null ? TemplateFinanceKind.NONE : existing.financeKind();
        if (!kind.aboutNoMember()) return kind;
        boolean finance = kind.drawsFinance();
        if (!(owner instanceof Owner.Station)) {
            throw (finance
                            ? FinanceRefusal.FINANCE_TEMPLATE_OF_ASSOCIATION
                            : FederationRefusal.LENDING_AGREEMENT_TEMPLATE_OF_ASSOCIATION)
                    .raise();
        }
        if (request.selfService() || request.forAppointments()) {
            throw (finance
                            ? FinanceRefusal.FINANCE_TEMPLATE_FOR_MEMBERS
                            : FederationRefusal.LENDING_AGREEMENT_TEMPLATE_FOR_MEMBERS)
                    .raise();
        }
        return kind;
    }

    /**
     * Refuses a borrower's signature outside a rental agreement, and a member's or a guardian's in one: a rental
     * agreement is about a guest, who signs as borrower beside the issuer.
     */
    private static void requireSignersFit(TemplateFinanceKind kind, TemplateContent content) {
        boolean agreement = kind == TemplateFinanceKind.RENTAL_AGREEMENT;
        boolean misfit = MemberNeutralTemplates.signers(content)
                .anyMatch(role -> agreement
                        ? role != SignatureRole.BORROWER && role != SignatureRole.ISSUER
                        : role == SignatureRole.BORROWER);
        if (misfit) throw FederationRefusal.LENDING_AGREEMENT_SIGNERS.raise();
    }

    /**
     * Whether a template's content asks for signatures: a signature line or a line signers fill in on a letter, a
     * signature field or a field signers fill in on a PDF. A finance document is issued, never signed, so a finance
     * template carries none.
     */
    private static boolean signs(TemplateContent content) {
        return switch (content) {
            case LetterContent letter ->
                Stream.of(letter.header(), letter.footer(), letter.body())
                        .flatMap(LetterContent::blocks)
                        .anyMatch(cell -> cell.contentType() == CellContentType.SIGNATURE
                                || cell.contentType() == CellContentType.FILL_IN);
            case PdfContent pdf ->
                pdf.layout().fields().stream()
                        .anyMatch(field ->
                                field.kind() == PdfFieldKind.SIGNATURE || field.kind() == PdfFieldKind.FILL_IN);
        };
    }

    /**
     * Whether a template's letter holds a block of a kind: an invoice's positions, which only an invoice has, or a
     * loan's items, which only a rental agreement has, as an invoice for a loan lists its charges as positions.
     */
    private static boolean lists(TemplateContent content, CellContentType type) {
        return content instanceof LetterContent letter
                && Stream.of(letter.header(), letter.footer(), letter.body())
                        .flatMap(LetterContent::blocks)
                        .anyMatch(cell -> cell.contentType() == type);
    }

    /**
     * How signed documents are kept and sent: as asked, else as the template being changed had it, else as
     * a new template starts.
     */
    private static TemplateSigning signing(
            @Nullable TemplateSigning asked, @Nullable DocumentTemplate existing, boolean legal) {
        if (asked == null) return existing == null ? TemplateSigning.startingWith(legal) : existing.signing();
        Integer months = asked.retentionMonths();
        if (months != null && (months < 0 || months > TemplateSigning.MAX_RETENTION_MONTHS)) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_RETENTION_OUT_OF_RANGE.raise();
        }
        return asked;
    }

    /** The language asked for, or that of the station, or of the association's home station, where none was. */
    private DocumentLanguage language(Owner owner, @Nullable DocumentLanguage asked) {
        if (asked != null) return asked;
        return DocumentLanguage.of(StationFormat.languageOf(
                stations.findById(stores.libraryOf(owner)).orElse(null)));
    }

    /**
     * What the template is made of, by the kind it has or, for a new one, the kind it asks for. A letter's
     * pictures come from its owner's media library, those of a shared header or footer from the library of
     * the variant's owner.
     */
    private TemplateContent content(Owner owner, DocumentTemplateRequest request, @Nullable DocumentTemplate existing) {
        var kind = existing != null
                ? existing.kind()
                : Objects.requireNonNullElse(request.kind(), DocumentTemplateKind.LETTER);
        return switch (kind) {
            case LETTER -> letters.letter(owner, stores.libraryOf(owner), request);
            case PDF -> {
                var original = existing == null
                        ? null
                        : pdfTemplates.findCurrentOriginal(existing.id()).orElse(null);
                yield PdfLayoutChecks.check(original, request.fields(), request.formBindings(), MAX_CELL_TEXT);
            }
        };
    }

    private String requireName(Owner owner, @Nullable String raw, @Nullable Integer exceptId) {
        String name = raw == null ? "" : raw.strip();
        if (name.isEmpty()) throw DocumentRefusal.DOCUMENT_TEMPLATE_NAME_MISSING.raise();
        requireLength(name, MAX_NAME);
        requireNameFree(owner, name, exceptId);
        return name;
    }

    /**
     * Refuses a name another template in use of the owner already carries.
     *
     * @param owner    the station or the association
     * @param name     the name
     * @param exceptId the template that carries it itself, or null
     */
    public void requireNameFree(Owner owner, String name, @Nullable Integer exceptId) {
        if (templates.nameTaken(owner, name, exceptId)) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_NAME_TAKEN.raise(RefusalDetail.text(name));
        }
    }

    /**
     * The name a copy is written under: the one asked for where no template in use of the owner carries
     * it, and otherwise that name with the first free count after it, {@code (2)}, {@code (3)} and so on.
     * A name too long for the count is shortened to make room for it.
     *
     * @param owner  the station or the association the copy is for
     * @param wanted the name the screen worded for the copy
     * @return a name no template in use of the owner carries
     */
    public String freeCopyName(Owner owner, @Nullable String wanted) {
        String base = wanted == null ? "" : wanted.strip();
        if (base.isEmpty()) throw DocumentRefusal.DOCUMENT_TEMPLATE_NAME_MISSING.raise();
        String name = fitted(base, "");
        for (int count = 2; templates.nameTaken(owner, name, null); count++) {
            name = fitted(base, " (%d)".formatted(count));
        }
        return name;
    }

    private static String fitted(String base, String suffix) {
        int room = MAX_NAME - suffix.length();
        return (base.length() > room ? base.substring(0, room).strip() : base) + suffix;
    }

    private static String pattern(@Nullable String raw, String fallback) {
        String pattern = raw == null || raw.isBlank() ? fallback : raw.strip();
        requireLength(pattern, MAX_PATTERN);
        return pattern;
    }

    private static List<String> tags(@Nullable List<String> raw) {
        if (raw == null) return List.of();
        var tags = raw.stream()
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .toList();
        if (tags.size() > MAX_TAGS) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_TEXT_TOO_LONG.raise(RefusalDetail.count(MAX_TAGS));
        }
        tags.forEach(tag -> requireLength(tag, MAX_TAG));
        return tags;
    }

    private static void requireLength(String text, int max) {
        if (text.length() > max) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_TEXT_TOO_LONG.raise(RefusalDetail.count(max));
        }
    }
}

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.content.entity.ContentRow;
import dev.chojo.ember.feature.content.route.BlockRowRequest;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.EdgeSpacing;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.LetterEdge;
import dev.chojo.ember.feature.generator.entity.LetterEdgePart;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.generator.repository.LetterEdgeRepository;
import dev.chojo.ember.feature.generator.service.font.FontLibrary;
import dev.chojo.ember.feature.generator.service.store.OwnerStores;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/**
 * The shared headers and footers of a station or an association: several named variants of each, which
 * its letter templates print instead of rows of their own.
 *
 * <p>A variant is checked like a letter's header: short texts, pictures from the owner's media library (an
 * association's from its home station's), placeholders the owner has, fonts the owner reaches. A change is
 * also checked against the templates in use that print it: the values of an appointment only where all of
 * them are meant for appointments, and the name a member is called by only where none of them is legal.
 * How many blocks a whole letter holds is checked when the template is saved. Changing a variant counts up
 * the version of every template that prints it, since their documents look different from then on;
 * documents already generated stay as they are. A variant templates in use print cannot be deleted. One
 * that only archived templates print can, and leaves its rows in them.
 *
 * <p>A station lists its own variants and those of its association, which its templates may print but
 * only the association changes. At most one variant per part is the default, which new templates of the
 * owner start with.
 */
@Singleton
public class LetterEdgeService {
    private static final Logger log = LoggerFactory.getLogger(LetterEdgeService.class);

    /** The longest name of a variant. */
    static final int MAX_NAME = 100;

    private final LetterEdgeRepository edges;
    private final DocumentTemplateRepository templates;
    private final LetterChecks letters;
    private final FontLibrary fonts;
    private final OwnerStores stores;
    private final PlaceholderCatalogue catalogue;

    @Inject
    public LetterEdgeService(
            LetterEdgeRepository edges,
            DocumentTemplateRepository templates,
            LetterChecks letters,
            FontLibrary fonts,
            OwnerStores stores,
            PlaceholderCatalogue catalogue) {
        this.edges = edges;
        this.templates = templates;
        this.letters = letters;
        this.fonts = fonts;
        this.stores = stores;
        this.catalogue = catalogue;
    }

    /**
     * The variants an owner's templates may print, headers first, each part by name and a station's own
     * before its association's.
     *
     * @param owner the station or the association
     * @return the variants, each with how many templates in use print it
     */
    public List<LetterEdgeResponse> list(Owner owner) {
        var uses = edges.useCounts(owner);
        var libraries = new HashMap<Owner, UUID>();
        return edges.findReachable(owner).stream()
                .map(edge -> LetterEdgeResponse.of(
                        edge,
                        owner,
                        uses.getOrDefault(edge.id(), 0),
                        libraries.computeIfAbsent(edge.owner(), stores::libraryUidOf)))
                .toList();
    }

    /**
     * Creates a variant.
     *
     * @param owner    the station or the association that keeps it
     * @param request  what the editor sent
     * @param authorId the account that creates it
     * @return the variant as written
     */
    public LetterEdgeResponse create(Owner owner, LetterEdgeRequest request, int authorId) {
        var part = request.part();
        if (part == null) throw DocumentRefusal.LETTER_EDGE_PART_MISSING.raise();
        var checked = checked(owner, part, request, null, List.of());
        var edge = Transactions.call(() -> {
            if (request.isDefault()) edges.clearDefault(owner, part, null);
            return edges.create(
                    owner,
                    part,
                    checked.name(),
                    checked.rows(),
                    checked.font(),
                    request.spacing(),
                    request.isDefault());
        });
        log.info("Letter {} {} created for {} by account {}", part, edge.id(), owner, authorId);
        return LetterEdgeResponse.of(edge, owner, 0, stores.libraryUidOf(owner));
    }

    /**
     * Changes a variant and counts up the version of every template that prints it.
     *
     * @param owner    the station or the association that keeps it
     * @param id       the variant
     * @param request  what the editor sent; its part is the variant's and cannot change
     * @param authorId the account that changes it
     * @return the variant as written
     */
    public LetterEdgeResponse update(Owner owner, int id, LetterEdgeRequest request, int authorId) {
        var existing = requireOwned(owner, id);
        var inUse = edges.templatesPrinting(id).stream()
                .filter(template -> !template.archived())
                .toList();
        var checked = checked(owner, existing.part(), request, id, inUse);
        var changed = Transactions.call(() -> {
            if (request.isDefault()) edges.clearDefault(owner, existing.part(), id);
            var written = edges.update(
                            id, checked.name(), checked.rows(), checked.font(), request.spacing(), request.isDefault())
                    .orElseThrow(DocumentRefusal.LETTER_EDGE_NOT_HERE::raise);
            return new Changed(written, templates.countVersionsPrinting(id, authorId));
        });
        var uses = (int) changed.templates().stream()
                .filter(template -> !template.archived())
                .count();
        log.info("Letter {} {} changed, reaching {} templates in use", existing.part(), id, uses);
        return LetterEdgeResponse.of(changed.edge(), owner, uses, stores.libraryUidOf(owner));
    }

    /**
     * Deletes a variant no template in use prints. Archived templates that print it keep its rows as their
     * own.
     *
     * @param owner the station or the association that keeps it
     * @param id    the variant
     */
    public void delete(Owner owner, int id) {
        requireOwned(owner, id);
        var inUse = edges.templatesPrinting(id).stream()
                .filter(template -> !template.archived())
                .map(DocumentTemplate::name)
                .toList();
        if (!inUse.isEmpty()) {
            throw DocumentRefusal.LETTER_EDGE_IN_USE.raise(RefusalDetail.text(String.join(", ", inUse)));
        }
        edges.delete(owner, id);
        log.info("Letter variant {} of {} deleted", id, owner);
    }

    /**
     * A variant the owner keeps, refusing any other. A station asking for one of its association is shown
     * that only the association changes it.
     */
    private LetterEdge requireOwned(Owner owner, int id) {
        var edge = edges.findReachable(owner, id).orElseThrow(DocumentRefusal.LETTER_EDGE_NOT_HERE::raise);
        if (!edge.owner().equals(owner)) throw DocumentRefusal.LETTER_EDGE_KEPT_BY_ASSOCIATION.raise();
        return edge;
    }

    /**
     * Checks a variant as it is to be written: its name, its rows as a letter's header, the placeholders in its
     * texts for its owner and for the templates in use that print it, its font, and the space it brings.
     */
    private Checked checked(
            Owner owner,
            LetterEdgePart part,
            LetterEdgeRequest request,
            @Nullable Integer exceptId,
            List<DocumentTemplate> printing) {
        String sentName = request.name();
        String name = sentName == null ? "" : sentName.strip();
        if (name.isEmpty()) throw DocumentRefusal.LETTER_EDGE_NAME_MISSING.raise();
        if (name.length() > MAX_NAME) {
            throw DocumentRefusal.LETTER_EDGE_NAME_TOO_LONG.raise(RefusalDetail.count(MAX_NAME));
        }
        if (edges.nameTaken(owner, part, name, exceptId)) throw DocumentRefusal.LETTER_EDGE_NAME_TAKEN.raise();
        if (!request.spacing().withinBounds()) throw DocumentRefusal.LETTER_EDGE_SPACING_OUT_OF_BOUNDS.raise();
        var rows = letters.edgeRows(stores.libraryOf(owner), request.rows());
        catalogue.requireKnownInEdge(owner, LetterContent.textsOf(rows), printing);
        String sentFont = request.font();
        String font = sentFont == null || sentFont.isBlank() ? null : sentFont.strip();
        fonts.requireReachable(
                owner,
                new LetterContent(
                        rows, List.of(), List.of(), LetterPage.defaults().withEdgeFont(LetterEdgePart.HEADER, font)));
        return new Checked(name, rows, font);
    }

    private record Checked(
            String name, List<ContentRow> rows, @Nullable String font) {}

    private record Changed(LetterEdge edge, List<DocumentTemplate> templates) {}

    /**
     * A variant as the editor sends it.
     *
     * @param part      where it prints, read when it is created
     * @param name      what it is called
     * @param rows      the rows it prints, placeholders written as {@code {{key}}} in its texts
     * @param font      the family it prints in, or null for the default font
     * @param outerMm   the space between it and the paper's edge in millimetres, or null for each letter's own
     * @param gapMm     the space between it and the text in millimetres, or null for each letter's own
     * @param isDefault whether new templates of the owner start with it
     */
    public record LetterEdgeRequest(
            @Nullable LetterEdgePart part,
            @Nullable String name,
            @Nullable List<BlockRowRequest> rows,
            @Nullable String font,
            @Nullable Integer outerMm,
            @Nullable Integer gapMm,
            boolean isDefault) {

        /**
         * A variant that keeps each letter's own spacing.
         *
         * @param part      where it prints, read when it is created
         * @param name      what it is called
         * @param rows      the rows it prints
         * @param font      the family it prints in, or null for the default font
         * @param isDefault whether new templates of the owner start with it
         */
        public LetterEdgeRequest(
                @Nullable LetterEdgePart part,
                @Nullable String name,
                @Nullable List<BlockRowRequest> rows,
                @Nullable String font,
                boolean isDefault) {
            this(part, name, rows, font, null, null, isDefault);
        }

        /** @return the space it brings */
        EdgeSpacing spacing() {
            return new EdgeSpacing(outerMm, gapMm);
        }
    }

    /**
     * A variant as a list and its editor show it.
     *
     * @param id            the variant
     * @param part          where it prints
     * @param name          what it is called
     * @param rows          the rows it prints
     * @param font          the family it prints in, or null for the default font
     * @param outerMm       the space between it and the paper's edge in millimetres, or null for each letter's own
     * @param gapMm         the space between it and the text in millimetres, or null for each letter's own
     * @param isDefault     whether new templates of its owner start with it
     * @param ofAssociation whether the association keeps it, which a station prints but does not change
     * @param uses          how many templates in use print it
     * @param updatedAt     when it was last changed
     * @param libraryUid    the station whose media library its pictures come from: its own station, or
     *                      the home station of its association
     */
    public record LetterEdgeResponse(
            int id,
            LetterEdgePart part,
            String name,
            List<ContentRow> rows,
            @Nullable String font,
            @Nullable Integer outerMm,
            @Nullable Integer gapMm,
            boolean isDefault,
            boolean ofAssociation,
            int uses,
            Instant updatedAt,
            UUID libraryUid) {

        static LetterEdgeResponse of(LetterEdge edge, Owner reader, int uses, UUID libraryUid) {
            return new LetterEdgeResponse(
                    edge.id(),
                    edge.part(),
                    edge.name(),
                    edge.rows(),
                    edge.font(),
                    edge.spacing().outerMm(),
                    edge.spacing().gapMm(),
                    edge.isDefault(),
                    !edge.owner().equals(reader),
                    uses,
                    edge.updatedAt(),
                    libraryUid);
        }
    }
}

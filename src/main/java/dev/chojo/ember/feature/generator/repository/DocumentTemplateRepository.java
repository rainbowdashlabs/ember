/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.content.entity.ContentRows;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateDraft;
import dev.chojo.ember.feature.generator.entity.LetterContent;
import dev.chojo.ember.feature.generator.entity.LetterEdgePart;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.owner.OwnerColumns;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static dev.chojo.ember.owner.OwnerColumns.OWNED_BY;

/**
 * The document templates of a station or an association, and the content of their letters.
 *
 * <p>Nothing here deletes a template. The generation log points at every template a document came
 * from, so a template its owner is done with is archived instead.
 *
 * <p>An owner is a station or an association; the two columns are compared with
 * {@code IS NOT DISTINCT FROM}, so one query finds the templates of either.
 */
@Singleton
public class DocumentTemplateRepository {

    /**
     * Writes a new template, without its content.
     *
     * @param owner    the station or the association that keeps it
     * @param draft    what it contains
     * @param authorId the account that creates it, or null for a template the product sets up itself
     * @return the template as written
     */
    public DocumentTemplate create(Owner owner, DocumentTemplateDraft draft, @Nullable Integer authorId) {
        return create(owner, draft, authorId, false);
    }

    /**
     * Creates a template, in use or archived from the start. A template archived from the start may draw a finance
     * kind another template in use of the owner already draws.
     *
     * @param owner    the station or the association that keeps it
     * @param draft    what it contains
     * @param authorId the account that creates it, or null for a template the product sets up itself
     * @param archived whether it is archived from the start
     * @return the template as written
     */
    public DocumentTemplate create(
            Owner owner, DocumentTemplateDraft draft, @Nullable Integer authorId, boolean archived) {
        return SqlSupport.insertReturning(
                """
                        INSERT INTO document_template(station_id, cluster_id, kind, name, title_pattern,
                                                      file_name_pattern, tags, hidden, keep_on_archive, legal,
                                                      for_appointments, self_service, self_service_cooldown_days,
                                                      restriction_mode, language, issuer_id, issuer_function,
                                                      signature_retention_months, signed_copy_attached,
                                                      finance_kind, created_by, updated_by, archived_at)
                        VALUES (:station_id, :cluster_id, :kind, :name, :title_pattern,
                                :file_name_pattern, :tags, :hidden, :keep_on_archive, :legal,
                                :for_appointments, :self_service, :cooldown_days, :restriction_mode,
                                :language, :issuer_id, :issuer_function, :retention_months, :copy_attached,
                                :finance_kind, :author, :author, CASE WHEN :archived THEN now() END)
                        RETURNING %s;""",
                bindDraft(OwnerColumns.bind(owner).bind("kind", draft.kind()), draft)
                        .bind("author", authorId)
                        .bind("archived", archived),
                DocumentTemplate.map(),
                DocumentTemplate.COLUMNS);
    }

    /**
     * Rewrites a template, without its content, counting its version up.
     *
     * @param templateId the template
     * @param draft      what it contains now
     * @param authorId   the account that changes it
     * @return the template as written, or empty where it does not exist
     */
    public Optional<DocumentTemplate> update(int templateId, DocumentTemplateDraft draft, int authorId) {
        return query("""
                        UPDATE document_template
                        SET name                       = :name,
                            title_pattern              = :title_pattern,
                            file_name_pattern          = :file_name_pattern,
                            tags                       = :tags,
                            hidden                     = :hidden,
                            keep_on_archive            = :keep_on_archive,
                            legal                      = :legal,
                            for_appointments           = :for_appointments,
                            self_service               = :self_service,
                            self_service_cooldown_days = :cooldown_days,
                            restriction_mode           = :restriction_mode,
                            language                   = :language,
                            issuer_id                  = :issuer_id,
                            issuer_function            = :issuer_function,
                            signature_retention_months = :retention_months,
                            signed_copy_attached       = :copy_attached,
                            finance_kind               = :finance_kind,
                            version                  = version + 1,
                            updated_at                 = now(),
                            updated_by                 = :author
                        WHERE id = :id
                        RETURNING %s;""", DocumentTemplate.COLUMNS)
                .single(bindDraft(call().bind("id", templateId), draft).bind("author", authorId))
                .map(DocumentTemplate.map())
                .first();
    }

    /**
     * Counts a template's version up for a change that is not written through {@link #update}, such as
     * a new upload of its PDF.
     *
     * @param templateId the template
     * @param authorId   the account that changed it
     * @return the template as it now stands, or empty where it does not exist
     */
    public Optional<DocumentTemplate> countVersion(int templateId, int authorId) {
        return query("""
                        UPDATE document_template
                        SET version    = version + 1,
                            updated_at = now(),
                            updated_by = :author
                        WHERE id = :id
                        RETURNING %s;""", DocumentTemplate.COLUMNS)
                .single(call().bind("id", templateId).bind("author", authorId))
                .map(DocumentTemplate.map())
                .first();
    }

    /**
     * Counts up the version of every template whose letter prints a shared header or footer, for a change
     * to it.
     *
     * @param edgeId   the variant
     * @param authorId the account that changed it
     * @return the templates as they now stand, archived ones included
     */
    public List<DocumentTemplate> countVersionsPrinting(int edgeId, int authorId) {
        return query("""
                        UPDATE document_template
                        SET version    = version + 1,
                            updated_at = now(),
                            updated_by = :author
                        WHERE id IN (SELECT l.template_id
                                     FROM document_template_letter l
                                     WHERE :edge IN (l.header_edge_id, l.footer_edge_id))
                        RETURNING %s;""", DocumentTemplate.COLUMNS)
                .single(call().bind("edge", edgeId).bind("author", authorId))
                .map(DocumentTemplate.map())
                .all();
    }

    private static Call bindDraft(Call call, DocumentTemplateDraft draft) {
        return call.bind("name", draft.name())
                .bind("title_pattern", draft.titlePattern())
                .bind("file_name_pattern", draft.fileNamePattern())
                .bind("tags", draft.tags(), PostgreSqlTypes.TEXT)
                .bind("hidden", draft.hidden())
                .bind("keep_on_archive", draft.keepOnArchive())
                .bind("legal", draft.legal())
                .bind("for_appointments", draft.forAppointments())
                .bind("self_service", draft.selfService())
                .bind("cooldown_days", draft.cooldownDays())
                .bind("restriction_mode", draft.restrictionMode())
                .bind("language", draft.language())
                .bind("issuer_id", draft.issuerId())
                .bind("issuer_function", draft.issuerFunction())
                .bind("finance_kind", draft.financeKind().stored())
                .bind("retention_months", draft.signing().retentionMonths())
                .bind("copy_attached", draft.signing().copyAttached());
    }

    /**
     * Writes what a letter template contains, replacing what it contained before.
     *
     * @param templateId the template
     * @param letter     the letter
     */
    public void writeLetter(int templateId, LetterContent letter) {
        query("""
                INSERT INTO document_template_letter(template_id, header, footer, body, page, header_edge_id,
                                                     footer_edge_id)
                VALUES (:template_id, :header::jsonb, :footer::jsonb, :body::jsonb, :page::jsonb, :header_edge,
                        :footer_edge)
                ON CONFLICT (template_id) DO UPDATE
                    SET header         = excluded.header,
                        footer         = excluded.footer,
                        body           = excluded.body,
                        page           = excluded.page,
                        header_edge_id = excluded.header_edge_id,
                        footer_edge_id = excluded.footer_edge_id;""")
                .single(call().bind("template_id", templateId)
                        .bind("header", ContentRows.toJson(letter.ownRows(LetterEdgePart.HEADER)))
                        .bind("footer", ContentRows.toJson(letter.ownRows(LetterEdgePart.FOOTER)))
                        .bind("body", ContentRows.toJson(letter.body()))
                        .bind("page", letter.ownPage().toJson())
                        .bind("header_edge", letter.edgeId(LetterEdgePart.HEADER))
                        .bind("footer_edge", letter.edgeId(LetterEdgePart.FOOTER)))
                .insert();
    }

    /**
     * @param templateId the template
     * @return the template, or empty where it does not exist
     */
    public Optional<DocumentTemplate> findById(int templateId) {
        return SqlSupport.findById("document_template", DocumentTemplate.COLUMNS, templateId, DocumentTemplate.map());
    }

    /**
     * The templates of an owner by name.
     *
     * @param owner    the station or the association
     * @param archived whether to list the archived ones instead of those in use
     * @return the templates
     */
    public List<DocumentTemplate> findByOwner(Owner owner, boolean archived) {
        return query("""
                SELECT %s
                FROM document_template
                WHERE %s
                  AND (archived_at IS NOT NULL) = :archived
                ORDER BY lower(name), id;""", DocumentTemplate.COLUMNS, OWNED_BY)
                .single(OwnerColumns.bind(owner).bind("archived", archived))
                .map(DocumentTemplate.map())
                .all();
    }

    /**
     * The templates in use of the association a station belongs to, by name.
     *
     * @param stationId the station
     * @return the templates, none where the station belongs to no association
     */
    public List<DocumentTemplate> findOfAssociationOf(int stationId) {
        return query("""
                SELECT %s
                FROM document_template
                WHERE archived_at IS NULL
                  AND cluster_id = (SELECT cluster_id FROM station WHERE id = :station_id)
                ORDER BY lower(name), id;""", DocumentTemplate.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(DocumentTemplate.map())
                .all();
    }

    /**
     * What a letter template's letter contains, with the shared header and footer it points at filled in as
     * they stand now.
     *
     * @param templateId the template
     * @return what its letter contains, or empty where it has none
     */
    public Optional<LetterContent> findLetter(int templateId) {
        return query("""
                SELECT coalesce(h.rows, l.header)::text AS header,
                       coalesce(f.rows, l.footer)::text AS footer,
                       l.body::text                     AS body,
                       l.page::text                     AS page,
                       h.id                             AS header_edge_id,
                       h.station_id                     AS header_edge_station_id,
                       h.cluster_id                     AS header_edge_cluster_id,
                       h.font                           AS header_edge_font,
                       h.outer_mm                       AS header_edge_outer_mm,
                       h.gap_mm                         AS header_edge_gap_mm,
                       f.id                             AS footer_edge_id,
                       f.station_id                     AS footer_edge_station_id,
                       f.cluster_id                     AS footer_edge_cluster_id,
                       f.font                           AS footer_edge_font,
                       f.outer_mm                       AS footer_edge_outer_mm,
                       f.gap_mm                         AS footer_edge_gap_mm
                FROM document_template_letter l
                    LEFT JOIN letter_edge h ON h.id = l.header_edge_id
                    LEFT JOIN letter_edge f ON f.id = l.footer_edge_id
                WHERE l.template_id = :template_id;""")
                .single(call().bind("template_id", templateId))
                .map(LetterContent.map())
                .first();
    }

    /**
     * Archives a template or takes it back into use.
     *
     * @param templateId the template
     * @param archived   whether it is archived from now on
     * @param authorId   the account that does it
     * @return whether the template exists
     */
    public boolean setArchived(int templateId, boolean archived, int authorId) {
        return query("""
                UPDATE document_template
                SET archived_at = CASE WHEN :archived THEN coalesce(archived_at, now()) END,
                    updated_at  = now(),
                    updated_by  = :author
                WHERE id = :id;""")
                .single(call().bind("id", templateId).bind("archived", archived).bind("author", authorId))
                .update()
                .changed();
    }

    /**
     * When each template was last generated from, by anybody and in any way: at the station for a
     * station, which counts the templates of its association it uses there as well, and at any of its
     * stations for an association.
     *
     * @param owner the station or the association
     * @return the newest entry of the generation log by template, leaving out the templates never used
     */
    public Map<Integer, Instant> lastUsedAt(Owner owner) {
        return switch (owner) {
            case Owner.Station station -> lastUsed("""
                        SELECT template_id, max(generated_at) AS last_used_at
                        FROM document_generation
                        WHERE station_id = :station_id
                        GROUP BY template_id;""", call().bind("station_id", station.stationId()));
            case Owner.Association association -> lastUsed("""
                        SELECT g.template_id, max(g.generated_at) AS last_used_at
                        FROM document_generation g
                        JOIN document_template t ON t.id = g.template_id
                        WHERE t.cluster_id = :cluster_id
                        GROUP BY g.template_id;""", call().bind("cluster_id", association.clusterId()));
            case Owner.Instance ignored -> Map.of();
        };
    }

    private static Map<Integer, Instant> lastUsed(String sql, Call call) {
        return query(sql)
                .single(call)
                .map(row -> Map.entry(row.getInt("template_id"), row.get("last_used_at", INSTANT_TIMESTAMP)))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * Whether an appointment or an appointment template names the template as a document to bring.
     *
     * @param templateId the template
     * @return whether anything requires it
     */
    public boolean requiredByAppointments(int templateId) {
        return SqlSupport.exists("""
                        SELECT 1
                        FROM event_document_requirement
                        WHERE template_id = :template_id
                        LIMIT 1;""", call().bind("template_id", templateId));
    }

    /**
     * Whether an owner has another template in use by this name, ignoring case.
     *
     * @param owner    the station or the association
     * @param name     the name
     * @param exceptId a template to leave out, the one being renamed, or null
     * @return whether the name is taken
     */
    public boolean nameTaken(Owner owner, String name, @Nullable Integer exceptId) {
        return SqlSupport.exists(
                """
                        SELECT 1
                        FROM document_template
                        WHERE %s
                          AND archived_at IS NULL
                          AND lower(name) = lower(:name)
                          AND id IS DISTINCT FROM :except::int
                        LIMIT 1;""", OwnerColumns.bind(owner).bind("name", name).bind("except", exceptId), OWNED_BY);
    }
}

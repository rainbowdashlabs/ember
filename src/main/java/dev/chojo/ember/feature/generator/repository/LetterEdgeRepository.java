/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.repository;

import dev.chojo.ember.feature.content.entity.ContentRow;
import dev.chojo.ember.feature.content.entity.ContentRows;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.EdgeSpacing;
import dev.chojo.ember.feature.generator.entity.LetterEdge;
import dev.chojo.ember.feature.generator.entity.LetterEdgePart;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.owner.OwnerColumns;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.owner.OwnerColumns.OWNED_BY;

/**
 * The shared headers and footers of stations and associations, and the letter templates that print them.
 *
 * <p>A station reaches its own variants and those of the association it belongs to; an association its
 * own. Deleting a variant leaves its rows in every letter that pointed at it, which the database does on
 * its own ({@code letter_edge_detach}).
 */
@Singleton
public class LetterEdgeRepository {

    /** The variants an owner reaches, binding {@code :station_id} and {@code :cluster_id}. */
    private static final String REACHED_BY = """
            (%s
             OR (:station_id::int IS NOT NULL
                 AND cluster_id = (SELECT s.cluster_id FROM station s WHERE s.id = :station_id::int)))""".formatted(OWNED_BY);

    /**
     * Writes a new variant.
     *
     * @param owner     the station or the association that keeps it
     * @param part      where it prints
     * @param name      what it is called
     * @param rows      the rows it prints
     * @param font      the family it prints in, or null for the default font
     * @param spacing   the space it brings
     * @param isDefault whether new templates start with it
     * @return the variant as written
     */
    public LetterEdge create(
            Owner owner,
            LetterEdgePart part,
            String name,
            List<ContentRow> rows,
            @Nullable String font,
            EdgeSpacing spacing,
            boolean isDefault) {
        return SqlSupport.insertReturning(
                """
                        INSERT INTO letter_edge(station_id, cluster_id, part, name, rows, font, outer_mm, gap_mm,
                                                is_default)
                        VALUES (:station_id, :cluster_id, :part, :name, :rows::jsonb, :font, :outer_mm, :gap_mm,
                                :is_default)
                        RETURNING %s;""",
                OwnerColumns.bind(owner)
                        .bind("part", part)
                        .bind("name", name)
                        .bind("rows", ContentRows.toJson(rows))
                        .bind("font", font)
                        .bind("outer_mm", spacing.outerMm())
                        .bind("gap_mm", spacing.gapMm())
                        .bind("is_default", isDefault),
                LetterEdge.map(),
                LetterEdge.COLUMNS);
    }

    /**
     * Rewrites a variant.
     *
     * @param id        the variant
     * @param name      what it is called now
     * @param rows      the rows it prints now
     * @param font      the family it prints in now, or null for the default font
     * @param spacing   the space it brings now
     * @param isDefault whether new templates start with it
     * @return the variant as written, or empty where it does not exist
     */
    public Optional<LetterEdge> update(
            int id, String name, List<ContentRow> rows, @Nullable String font, EdgeSpacing spacing, boolean isDefault) {
        return query("""
                        UPDATE letter_edge
                        SET name       = :name,
                            rows       = :rows::jsonb,
                            font       = :font,
                            outer_mm   = :outer_mm,
                            gap_mm     = :gap_mm,
                            is_default = :is_default,
                            updated_at = now()
                        WHERE id = :id
                        RETURNING %s;""", LetterEdge.COLUMNS)
                .single(call().bind("id", id)
                        .bind("name", name)
                        .bind("rows", ContentRows.toJson(rows))
                        .bind("font", font)
                        .bind("outer_mm", spacing.outerMm())
                        .bind("gap_mm", spacing.gapMm())
                        .bind("is_default", isDefault))
                .map(LetterEdge.map())
                .first();
    }

    /**
     * Takes the default mark off every variant of an owner's part but one.
     *
     * @param owner  the station or the association
     * @param part   the part
     * @param keepId the variant that keeps it, or null for none
     */
    public void clearDefault(Owner owner, LetterEdgePart part, @Nullable Integer keepId) {
        query("""
                        UPDATE letter_edge
                        SET is_default = FALSE
                        WHERE %s
                          AND part = :part
                          AND is_default
                          AND id IS DISTINCT FROM :keep::int;""", OWNED_BY)
                .single(OwnerColumns.bind(owner).bind("part", part).bind("keep", keepId))
                .update();
    }

    /**
     * Deletes a variant of an owner; the statement names the owner, so no other owner's variant goes.
     *
     * @param owner the station or the association that keeps it
     * @param id    the variant
     * @return whether it was deleted
     */
    public boolean delete(Owner owner, int id) {
        return query("""
                        DELETE FROM letter_edge
                        WHERE id = :id
                          AND %s;""", OWNED_BY)
                .single(OwnerColumns.bind(owner).bind("id", id))
                .delete()
                .changed();
    }

    /**
     * @param id the variant
     * @return the variant, whoever keeps it, or empty where it does not exist
     */
    public Optional<LetterEdge> findById(int id) {
        return SqlSupport.findById("letter_edge", LetterEdge.COLUMNS, id, LetterEdge.map());
    }

    /**
     * A variant an owner's letters may print.
     *
     * @param owner the station or the association whose template prints it
     * @param id    the variant
     * @return the variant, or empty where the owner does not reach it
     */
    public Optional<LetterEdge> findReachable(Owner owner, int id) {
        return query("""
                        SELECT %s
                        FROM letter_edge
                        WHERE id = :id
                          AND %s;""", LetterEdge.COLUMNS, REACHED_BY)
                .single(OwnerColumns.bind(owner).bind("id", id))
                .map(LetterEdge.map())
                .first();
    }

    /**
     * The variants an owner's letters may print: its own, and for a station those of its association, each
     * part by name.
     *
     * @param owner the station or the association
     * @return the variants
     */
    public List<LetterEdge> findReachable(Owner owner) {
        return query("""
                        SELECT %s
                        FROM letter_edge
                        WHERE %s
                        ORDER BY part, cluster_id NULLS FIRST, lower(name), id;""", LetterEdge.COLUMNS, REACHED_BY)
                .single(OwnerColumns.bind(owner))
                .map(LetterEdge.map())
                .all();
    }

    /**
     * Whether an owner has another variant of the part by this name, ignoring case.
     *
     * @param owner    the station or the association
     * @param part     the part
     * @param name     the name
     * @param exceptId a variant to leave out, the one being renamed, or null
     * @return whether the name is taken
     */
    public boolean nameTaken(Owner owner, LetterEdgePart part, String name, @Nullable Integer exceptId) {
        return SqlSupport.exists(
                """
                        SELECT 1
                        FROM letter_edge
                        WHERE %s
                          AND part = :part
                          AND lower(name) = lower(:name)
                          AND id IS DISTINCT FROM :except::int
                        LIMIT 1;""",
                OwnerColumns.bind(owner).bind("part", part).bind("name", name).bind("except", exceptId), OWNED_BY);
    }

    /**
     * Turns every variant of an association that a station's templates print into rows of their own, for a
     * station that leaves the association and reaches its variants no more.
     *
     * @param clusterId the association
     * @param stationId the station that leaves it
     */
    public void detachStation(int clusterId, int stationId) {
        query("""
                        SELECT letter_edge_detach_letters(id, :station_id) AS done
                        FROM letter_edge
                        WHERE cluster_id = :cluster_id;""")
                .single(call().bind("cluster_id", clusterId).bind("station_id", stationId))
                .map(row -> Boolean.TRUE)
                .all();
    }

    /**
     * The letter templates that print a variant, archived ones included, by name.
     *
     * @param id the variant
     * @return the templates
     */
    public List<DocumentTemplate> templatesPrinting(int id) {
        return query("""
                        SELECT %s
                        FROM document_template
                        WHERE id IN (SELECT l.template_id
                                     FROM document_template_letter l
                                     WHERE l.header_edge_id = :id
                                        OR l.footer_edge_id = :id)
                        ORDER BY lower(name), id;""", DocumentTemplate.COLUMNS)
                .single(call().bind("id", id))
                .map(DocumentTemplate.map())
                .all();
    }

    /**
     * How many templates in use print each variant an owner reaches.
     *
     * @param owner the station or the association
     * @return the count by variant, leaving out the variants nothing prints
     */
    public Map<Integer, Integer> useCounts(Owner owner) {
        return query("""
                        SELECT e.id, count(t.id) AS uses
                        FROM letter_edge e
                            JOIN document_template_letter l ON e.id IN (l.header_edge_id, l.footer_edge_id)
                            JOIN document_template t ON t.id = l.template_id AND t.archived_at IS NULL
                        WHERE e.id IN (SELECT id FROM letter_edge WHERE %s)
                        GROUP BY e.id;""", REACHED_BY)
                .single(OwnerColumns.bind(owner))
                .map(row -> Map.entry(row.getInt("id"), row.getInt("uses")))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}

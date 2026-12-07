/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.content.entity.ContentRow;
import dev.chojo.ember.feature.content.entity.ContentRows;
import dev.chojo.ember.owner.Owner;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A header or a footer a station or an association keeps once, in one of several named variants, which
 * its letter templates print instead of rows of their own. An association's variants are open to the
 * templates of its stations as well.
 *
 * @param id        the variant
 * @param owner     the station or the association that keeps it
 * @param part      where it prints
 * @param name      what it is called, unique per owner and part
 * @param rows      the rows it prints, shaped like a letter's header
 * @param font      the family it prints in, or null for the default font
 * @param spacing   the space it brings, which replaces a letter's own where it is set
 * @param isDefault whether new templates of the owner start with it
 * @param createdAt when it was created
 * @param updatedAt when it was last changed
 */
public record LetterEdge(
        int id,
        Owner owner,
        LetterEdgePart part,
        String name,
        List<ContentRow> rows,
        @Nullable String font,
        EdgeSpacing spacing,
        boolean isDefault,
        Instant createdAt,
        Instant updatedAt) {

    /** The columns {@link #map()} reads, in a form a query can splice in. */
    public static final String COLUMNS =
            "id, station_id, cluster_id, part, name, rows::text AS rows, font, outer_mm, gap_mm, is_default, created_at,"
                    + " updated_at";

    public LetterEdge {
        rows = List.copyOf(rows);
    }

    /** @return where a letter that prints it finds it */
    public LetterEdgeLink link() {
        return new LetterEdgeLink(id, owner, spacing);
    }

    public static RowMapping<LetterEdge> map() {
        return row -> new LetterEdge(
                row.getInt("id"),
                DocumentTemplate.ownerOf(
                        row.getObject("station_id", Integer.class), row.getObject("cluster_id", Integer.class)),
                row.getEnum("part", LetterEdgePart.class),
                row.getString("name"),
                ContentRows.read(row.getString("rows")),
                row.getString("font"),
                new EdgeSpacing(row.getObject("outer_mm", Integer.class), row.getObject("gap_mm", Integer.class)),
                row.getBoolean("is_default"),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("updated_at", INSTANT_TIMESTAMP));
    }
}

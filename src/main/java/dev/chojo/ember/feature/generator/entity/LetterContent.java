/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.mapper.wrapper.Row;
import dev.chojo.ember.feature.content.entity.CellConfig;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.content.entity.ContentCell;
import dev.chojo.ember.feature.content.entity.ContentRow;
import dev.chojo.ember.feature.content.entity.ContentRows;
import org.jspecify.annotations.Nullable;

import java.sql.SQLException;
import java.util.List;
import java.util.stream.Stream;

/**
 * What a letter template contains and how it looks: a header and a footer drawn on every page, the body,
 * and the page they are set on. All three are rows of blocks, the same rows pages are built from: a row
 * holds up to three columns, a column a text, a picture, a line, a gap, or blocks stacked in it, and the
 * body also signature lines.
 *
 * <p>The header and the footer may be a shared variant ({@link LetterEdge}) rather than rows of the
 * letter's own. Read from the database, such a letter holds the variant's rows and prints in its font,
 * so whatever reads a letter sees what prints; the link only shows where they came from and is what is
 * written back.
 *
 * @param header     the rows across the top of every page
 * @param footer     the rows across the bottom of every page
 * @param body       the rows of the letter itself
 * @param page       the margins and the size of the body text
 * @param headerEdge the shared header the letter prints, or null where the header is its own
 * @param footerEdge the shared footer the letter prints, or null where the footer is its own
 */
public record LetterContent(
        List<ContentRow> header,
        List<ContentRow> footer,
        List<ContentRow> body,
        LetterPage page,
        @Nullable LetterEdgeLink headerEdge,
        @Nullable LetterEdgeLink footerEdge)
        implements TemplateContent {

    public LetterContent {
        header = List.copyOf(header);
        footer = List.copyOf(footer);
        body = List.copyOf(body);
    }

    /** A letter whose header and footer are its own. */
    public LetterContent(List<ContentRow> header, List<ContentRow> footer, List<ContentRow> body, LetterPage page) {
        this(header, footer, body, page, null, null);
    }

    /**
     * @param part a part
     * @return the shared variant the part prints, or null where it is the letter's own
     */
    public @Nullable LetterEdgeLink edge(LetterEdgePart part) {
        return part == LetterEdgePart.HEADER ? headerEdge : footerEdge;
    }

    /**
     * @param part a part
     * @return the rows the part prints
     */
    public List<ContentRow> rows(LetterEdgePart part) {
        return part == LetterEdgePart.HEADER ? header : footer;
    }

    /**
     * @param part a part
     * @return the rows the part keeps as the letter's own: none while it prints a shared variant
     */
    public List<ContentRow> ownRows(LetterEdgePart part) {
        return edge(part) == null ? rows(part) : List.of();
    }

    /**
     * @param part a part
     * @return the id of the shared variant the part prints, or null where it is the letter's own
     */
    public @Nullable Integer edgeId(LetterEdgePart part) {
        var link = edge(part);
        return link == null ? null : link.id();
    }

    /**
     * @return the page as the letter keeps it: a part printing a shared variant keeps no font of its own,
     *         since it prints in the variant's
     */
    public LetterPage ownPage() {
        var own = page;
        for (var part : LetterEdgePart.values()) {
            if (edge(part) != null) own = own.withEdgeFont(part, null);
        }
        return own;
    }

    /**
     * @return the page as the letter prints: its own, with the space a shared header or footer brings in place of
     *         the letter's own where the variant sets it
     */
    public LetterPage printedPage() {
        var printed = page;
        if (headerEdge != null) printed = headerEdge.spacing().applyTo(printed, LetterEdgePart.HEADER);
        if (footerEdge != null) printed = footerEdge.spacing().applyTo(printed, LetterEdgePart.FOOTER);
        return printed;
    }

    /**
     * @param part the part
     * @param edge the variant it prints from now on
     * @return the letter printing the variant's rows in the variant's font there
     */
    public LetterContent printing(LetterEdgePart part, LetterEdge edge) {
        var linkedPage = page.withEdgeFont(part, edge.font());
        return part == LetterEdgePart.HEADER
                ? new LetterContent(edge.rows(), footer, body, linkedPage, edge.link(), footerEdge)
                : new LetterContent(header, edge.rows(), body, linkedPage, headerEdge, edge.link());
    }

    /**
     * @param part the part
     * @return the letter keeping what the part prints as rows of its own, no longer pointing at a variant
     */
    public LetterContent detached(LetterEdgePart part) {
        return part == LetterEdgePart.HEADER
                ? new LetterContent(header, footer, body, page, null, footerEdge)
                : new LetterContent(header, footer, body, page, headerEdge, null);
    }

    /** An empty letter on the default page. */
    public static LetterContent blank() {
        return new LetterContent(List.of(), List.of(), List.of(), LetterPage.defaults());
    }

    @Override
    public DocumentTemplateKind kind() {
        return DocumentTemplateKind.LETTER;
    }

    @Override
    public Stream<String> texts() {
        return Stream.of(header, footer, body).flatMap(LetterContent::textsOf);
    }

    /** The families of the page, then those its texts set words in ({@link FontSpans}). */
    @Override
    public Stream<String> fontFamilies() {
        return Stream.concat(page.fontFamilies(), texts().flatMap(FontSpans::familiesIn));
    }

    /**
     * Every block of some rows that is no stack of others, the blocks stacked in a column included.
     *
     * @param rows the rows
     * @return the blocks, top to bottom and left to right
     */
    public static Stream<ContentCell> blocks(List<ContentRow> rows) {
        return rows.stream().flatMap(row -> row.cells().stream()).flatMap(cell -> {
            if (cell.config() instanceof CellConfig.NestedRowsConfig nested) {
                return blocks(ContentRows.read(nested.rows()));
            }
            return Stream.of(cell);
        });
    }

    /**
     * @param rows some rows
     * @return the text of every text block in them and the short text under every signature line
     */
    public static Stream<String> textsOf(List<ContentRow> rows) {
        return blocks(rows)
                .filter(cell -> cell.contentType() == CellContentType.MARKDOWN
                        || cell.contentType() == CellContentType.SIGNATURE)
                .map(ContentCell::content);
    }

    /**
     * Reads a letter with its variants filled in: {@code header} and {@code footer} hold the variant's rows
     * where the letter points at one, and {@code header_edge_id}, {@code header_edge_station_id},
     * {@code header_edge_cluster_id}, {@code header_edge_font}, {@code header_edge_outer_mm} and
     * {@code header_edge_gap_mm} (the same for the footer) name it and the space it brings.
     */
    public static RowMapping<LetterContent> map() {
        return row -> {
            var page = LetterPage.parse(row.getString("page"));
            var headerEdge = linkOf(row, "header_edge");
            var footerEdge = linkOf(row, "footer_edge");
            if (headerEdge != null) page = page.withEdgeFont(LetterEdgePart.HEADER, row.getString("header_edge_font"));
            if (footerEdge != null) page = page.withEdgeFont(LetterEdgePart.FOOTER, row.getString("footer_edge_font"));
            return new LetterContent(
                    ContentRows.read(row.getString("header")),
                    ContentRows.read(row.getString("footer")),
                    ContentRows.read(row.getString("body")),
                    page,
                    headerEdge,
                    footerEdge);
        };
    }

    private static @Nullable LetterEdgeLink linkOf(Row row, String prefix) throws SQLException {
        Integer id = row.getObject(prefix + "_id", Integer.class);
        if (id == null) return null;
        return new LetterEdgeLink(
                id,
                DocumentTemplate.ownerOf(
                        row.getObject(prefix + "_station_id", Integer.class),
                        row.getObject(prefix + "_cluster_id", Integer.class)),
                new EdgeSpacing(
                        row.getObject(prefix + "_outer_mm", Integer.class),
                        row.getObject(prefix + "_gap_mm", Integer.class)));
    }
}

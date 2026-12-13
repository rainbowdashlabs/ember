/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.content.entity.CellConfig;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.content.entity.ContentCell;
import dev.chojo.ember.feature.content.route.BlockCellRequest;
import dev.chojo.ember.feature.content.route.BlockRowRequest;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateKind;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;

import java.util.ArrayList;
import java.util.List;

/**
 * What the letters of the template library are laid out from, as the template editor sends them: rows top to bottom,
 * each a few blocks left to right with their share of the width.
 *
 * <p>Every library letter is a German letter on the same page, under a letterhead of the station's logo on the left
 * and its name on the right, so a station that loads one sees its own logo and name at once.
 */
final class LibraryBlocks {
    /** The margins and the size of the body text of every library letter. */
    static final LetterPage PAGE = new LetterPage(15, 10, 22, 20, 10, null, null, null);

    private static final String LETTERHEAD = "**{{station.name}}**";

    private LibraryBlocks() {}

    /**
     * A block of a row with its share of the width.
     *
     * @param widthPercent how much of the row it takes
     * @param type         the kind of block
     * @param content      its text, or what its picture shows
     * @param config       its settings
     */
    record Cell(double widthPercent, CellContentType type, String content, CellConfig config) {}

    static Cell text(double widthPercent, String markdown) {
        return new Cell(widthPercent, CellContentType.MARKDOWN, markdown, CellContentType.MARKDOWN.emptyConfig());
    }

    static Cell empty(double widthPercent) {
        return new Cell(widthPercent, CellContentType.EMPTY, "", CellContentType.EMPTY.emptyConfig());
    }

    /** @return the table of an invoice's positions with what they add up to, across the whole row */
    static Cell positions() {
        return new Cell(100, CellContentType.FINANCE_POSITIONS, "", CellContentType.FINANCE_POSITIONS.emptyConfig());
    }

    /** @return the table of a loan's items with their prices, across the whole row */
    static Cell loanLines() {
        return new Cell(100, CellContentType.LOAN_LINES, "", CellContentType.LOAN_LINES.emptyConfig());
    }

    /**
     * A signature line.
     *
     * @param widthPercent how much of the row it takes
     * @param signer       who signs on it
     * @param below        what is printed under the line
     * @return the block
     */
    static Cell signature(double widthPercent, SignatureRole signer, String below) {
        return new Cell(widthPercent, CellContentType.SIGNATURE, below, new CellConfig.SignatureConfig(signer, null));
    }

    /**
     * A German letter of the library, as the editor sends it.
     *
     * @param name the name a station's copy starts with
     * @param kind which document about no member it draws
     * @param body the rows of the letter, top to bottom, each its blocks left to right
     * @return the request creating it
     */
    static DocumentTemplateRequest letter(String name, TemplateFinanceKind kind, List<List<Cell>> body) {
        return new DocumentTemplateRequest(
                DocumentTemplateKind.LETTER,
                name,
                null,
                null,
                null,
                false,
                null,
                false,
                false,
                false,
                null,
                null,
                DocumentLanguage.DE,
                null,
                null,
                rows(List.of(List.of(logo(), empty(40), text(40, LETTERHEAD)))),
                List.of(),
                rows(body),
                PAGE,
                null,
                null,
                null,
                null,
                null,
                null,
                kind);
    }

    private static Cell logo() {
        return new Cell(20, CellContentType.IMAGE, ContentCell.STATION_LOGO, CellContentType.IMAGE.emptyConfig());
    }

    private static List<BlockRowRequest> rows(List<List<Cell>> rows) {
        var placed = new ArrayList<BlockRowRequest>();
        for (int index = 0; index < rows.size(); index++) {
            placed.add(new BlockRowRequest(index, cells(rows.get(index))));
        }
        return placed;
    }

    private static List<BlockCellRequest> cells(List<Cell> cells) {
        var placed = new ArrayList<BlockCellRequest>();
        for (int index = 0; index < cells.size(); index++) {
            var cell = cells.get(index);
            placed.add(new BlockCellRequest(
                    index,
                    cell.widthPercent(),
                    cell.type().name(),
                    cell.content(),
                    CellConfig.MAPPER.valueToTree(cell.config())));
        }
        return placed;
    }
}

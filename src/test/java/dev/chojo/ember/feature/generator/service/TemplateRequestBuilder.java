/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.content.entity.GuardianCondition;
import dev.chojo.ember.feature.content.route.BlockCellRequest;
import dev.chojo.ember.feature.content.route.BlockRowRequest;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateKind;
import dev.chojo.ember.feature.generator.entity.FormBinding;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.entity.PdfField;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.entity.TemplateQuestion;
import dev.chojo.ember.feature.generator.entity.TemplateSigning;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.node.JsonNodeFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * A template as the editor sends it, built up in a test from what the test is about, everything else
 * left out.
 */
public final class TemplateRequestBuilder {
    private @Nullable DocumentTemplateKind kind;
    private final @Nullable String name;
    private @Nullable String titlePattern;
    private @Nullable String fileNamePattern;
    private @Nullable List<String> tags;
    private boolean hidden;
    private @Nullable Boolean keepOnArchive;
    private boolean legal;
    private boolean forAppointments;
    private boolean selfService;
    private @Nullable Integer cooldownDays;
    private @Nullable RestrictionAudience audience;
    private @Nullable DocumentLanguage language;
    private @Nullable Integer issuerId;
    private @Nullable String issuerFunction;
    private @Nullable List<BlockRowRequest> header;
    private @Nullable List<BlockRowRequest> footer;
    private @Nullable List<BlockRowRequest> body;
    private @Nullable LetterPage page;
    private @Nullable List<PdfField> fields;
    private @Nullable List<FormBinding> formBindings;
    private @Nullable TemplateSigning signing;
    private @Nullable List<TemplateQuestion> questions;
    private @Nullable Integer headerEdgeId;
    private @Nullable Integer footerEdgeId;
    private @Nullable TemplateFinanceKind financeKind;

    private TemplateRequestBuilder(@Nullable String name) {
        this.name = name;
    }

    /** A letter of the given name, holding nothing yet. */
    static TemplateRequestBuilder letter(@Nullable String name) {
        return new TemplateRequestBuilder(name);
    }

    /** A letter of the given name whose body is one text per row. */
    public static TemplateRequestBuilder letter(@Nullable String name, String... texts) {
        return letter(name).body(rowsOf(texts));
    }

    /** A PDF template of the given name, holding no fields yet. */
    public static TemplateRequestBuilder pdf(String name) {
        var builder = new TemplateRequestBuilder(name);
        builder.kind = DocumentTemplateKind.PDF;
        return builder;
    }

    /** Rows of one text block each. */
    static List<BlockRowRequest> rowsOf(String... texts) {
        var rows = new ArrayList<BlockRowRequest>();
        for (String text : texts) rows.add(row(text(text)));
        return rows;
    }

    /** One row of blocks side by side, sharing the width evenly. */
    public static BlockRowRequest row(BlockCellRequest... cells) {
        return new BlockRowRequest(0, placed(cells));
    }

    /** One row of blocks side by side, sharing the width evenly, with lines between them. */
    static BlockRowRequest lined(BlockCellRequest... cells) {
        return new BlockRowRequest(0, placed(cells), true);
    }

    private static List<BlockCellRequest> placed(BlockCellRequest... cells) {
        var placed = new ArrayList<BlockCellRequest>();
        for (int index = 0; index < cells.length; index++) {
            var cell = cells[index];
            placed.add(new BlockCellRequest(
                    index,
                    100.0 / cells.length,
                    cell.contentType(),
                    cell.content(),
                    cell.config(),
                    cell.restriction(),
                    cell.guardianCondition()));
        }
        return placed;
    }

    /** A text block. */
    public static BlockCellRequest text(String text) {
        return block(CellContentType.MARKDOWN, text, null);
    }

    /** A text block printed only for the given audience. */
    static BlockCellRequest text(String text, RestrictionAudience audience) {
        return block(CellContentType.MARKDOWN, text, audience);
    }

    /** A text block printed only for members whose guardians meet the condition. */
    static BlockCellRequest text(String text, GuardianCondition condition) {
        return new BlockCellRequest(
                0,
                100.0,
                CellContentType.MARKDOWN.name(),
                text,
                JsonNodeFactory.instance.objectNode(),
                null,
                condition);
    }

    /** A picture block showing a picture of the media library, or the logo. */
    static BlockCellRequest image(String content) {
        return block(CellContentType.IMAGE, content, null);
    }

    /** A signature line for the signer, with the text under it. */
    public static BlockCellRequest signature(@Nullable SignatureRole signer, String below) {
        return signature(signer, below, null);
    }

    /** A signature line for the signer, with the text under it, printed only for the given audience. */
    static BlockCellRequest signature(
            @Nullable SignatureRole signer, String below, @Nullable RestrictionAudience audience) {
        var config = JsonNodeFactory.instance.objectNode();
        if (signer != null) config.put("signer", signer.name());
        return new BlockCellRequest(0, 100.0, CellContentType.SIGNATURE.name(), below, config, audience, null);
    }

    /** A signature line for the signer, with the text under it and what the signer confirms. */
    static BlockCellRequest stated(SignatureRole signer, String below, String statement) {
        var config = JsonNodeFactory.instance.objectNode();
        config.put("signer", signer.name());
        config.put("statement", statement);
        return new BlockCellRequest(0, 100.0, CellContentType.SIGNATURE.name(), below, config, null, null);
    }

    /** A box the signer fills in at signing, with its label, whether it is required and its length. */
    static BlockCellRequest fillIn(
            @Nullable SignatureRole signer, String label, boolean required, @Nullable Integer maxLength) {
        var config = JsonNodeFactory.instance.objectNode();
        if (signer != null) config.put("signer", signer.name());
        config.put("label", label);
        config.put("required", required);
        if (maxLength != null) config.put("maxLength", maxLength);
        return new BlockCellRequest(0, 100.0, CellContentType.FILL_IN.name(), "", config, null, null);
    }

    /** A line across the column with a label. */
    static BlockCellRequest divider(String label) {
        var config = JsonNodeFactory.instance.objectNode();
        config.put("label", label);
        return new BlockCellRequest(0, 100.0, CellContentType.DIVIDER.name(), "", config);
    }

    /** A gap of the given height in pixels. */
    static BlockCellRequest spacer(int heightPx) {
        var config = JsonNodeFactory.instance.objectNode();
        config.put("heightPx", heightPx);
        return new BlockCellRequest(0, 100.0, CellContentType.SPACER.name(), "", config);
    }

    /** The table of an invoice's positions, which has no settings. */
    public static BlockCellRequest positions() {
        return block(CellContentType.FINANCE_POSITIONS, "", null);
    }

    /** The table of a loan's items, which has no settings. */
    public static BlockCellRequest loanLines() {
        return block(CellContentType.LOAN_LINES, "", null);
    }

    /** A block of any kind with no settings. */
    static BlockCellRequest block(CellContentType type, String content, @Nullable RestrictionAudience audience) {
        return new BlockCellRequest(
                0, 100.0, type.name(), content, JsonNodeFactory.instance.objectNode(), audience, null);
    }

    TemplateRequestBuilder title(@Nullable String pattern) {
        this.titlePattern = pattern;
        return this;
    }

    TemplateRequestBuilder fileName(String pattern) {
        this.fileNamePattern = pattern;
        return this;
    }

    public TemplateRequestBuilder tags(List<String> tags) {
        this.tags = tags;
        return this;
    }

    TemplateRequestBuilder hidden(boolean hidden) {
        this.hidden = hidden;
        return this;
    }

    TemplateRequestBuilder keepOnArchive(boolean keep) {
        this.keepOnArchive = keep;
        return this;
    }

    TemplateRequestBuilder legal() {
        this.legal = true;
        return this;
    }

    public TemplateRequestBuilder forAppointments(boolean forAppointments) {
        this.forAppointments = forAppointments;
        return this;
    }

    TemplateRequestBuilder selfService(boolean selfService) {
        this.selfService = selfService;
        return this;
    }

    TemplateRequestBuilder cooldown(int days) {
        this.cooldownDays = days;
        return this;
    }

    TemplateRequestBuilder audience(RestrictionAudience audience) {
        this.audience = audience;
        return this;
    }

    TemplateRequestBuilder language(DocumentLanguage language) {
        this.language = language;
        return this;
    }

    TemplateRequestBuilder issuer(int memberId, @Nullable String function) {
        this.issuerId = memberId;
        this.issuerFunction = function;
        return this;
    }

    TemplateRequestBuilder header(List<BlockRowRequest> rows) {
        this.header = rows;
        return this;
    }

    /** Prints the shared header in place of rows of the letter's own. */
    TemplateRequestBuilder headerEdge(@Nullable Integer edgeId) {
        this.headerEdgeId = edgeId;
        return this;
    }

    /** Prints the shared footer in place of rows of the letter's own. */
    TemplateRequestBuilder footerEdge(@Nullable Integer edgeId) {
        this.footerEdgeId = edgeId;
        return this;
    }

    TemplateRequestBuilder footer(List<BlockRowRequest> rows) {
        this.footer = rows;
        return this;
    }

    public TemplateRequestBuilder body(List<BlockRowRequest> rows) {
        this.body = rows;
        return this;
    }

    TemplateRequestBuilder page(LetterPage page) {
        this.page = page;
        return this;
    }

    TemplateRequestBuilder fields(List<PdfField> fields) {
        this.fields = fields;
        return this;
    }

    TemplateRequestBuilder formBindings(List<FormBinding> bindings) {
        this.formBindings = bindings;
        return this;
    }

    TemplateRequestBuilder signing(TemplateSigning signing) {
        this.signing = signing;
        return this;
    }

    TemplateRequestBuilder questions(TemplateQuestion... questions) {
        this.questions = List.of(questions);
        return this;
    }

    /** Makes the template draw a finance document, or takes that away with {@link TemplateFinanceKind#NONE}. */
    public TemplateRequestBuilder financeKind(TemplateFinanceKind kind) {
        this.financeKind = kind;
        return this;
    }

    public DocumentTemplateRequest build() {
        return new DocumentTemplateRequest(
                kind,
                name,
                titlePattern,
                fileNamePattern,
                tags,
                hidden,
                keepOnArchive,
                legal,
                forAppointments,
                selfService,
                cooldownDays,
                audience,
                language,
                issuerId,
                issuerFunction,
                header,
                footer,
                body,
                page,
                fields,
                formBindings,
                signing,
                questions,
                headerEdgeId,
                footerEdgeId,
                financeKind);
    }
}

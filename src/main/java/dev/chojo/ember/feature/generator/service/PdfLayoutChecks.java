/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.generator.entity.FieldRect;
import dev.chojo.ember.feature.generator.entity.FontStyle;
import dev.chojo.ember.feature.generator.entity.FormBinding;
import dev.chojo.ember.feature.generator.entity.FormField;
import dev.chojo.ember.feature.generator.entity.FormFieldKind;
import dev.chojo.ember.feature.generator.entity.PdfContent;
import dev.chojo.ember.feature.generator.entity.PdfField;
import dev.chojo.ember.feature.generator.entity.PdfFieldKind;
import dev.chojo.ember.feature.generator.entity.PdfLayout;
import dev.chojo.ember.feature.generator.entity.PdfOriginal;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TemplateFormula;
import dev.chojo.ember.feature.generator.entity.TextAlign;
import dev.chojo.ember.util.formula.FormulaException;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

/**
 * Checks what the editor lays over the PDF of a PDF template against the pages and form fields of that
 * PDF.
 *
 * <p>Every field lies on a page the PDF has, inside the part of it that is shown. A text or check
 * field has a text, a text field a size it can be read at, and a signature field a signer, so that no
 * member's document asks one person to sign in two fields. A field to fill in at signing has a label and
 * a signer with a signature field of their own ({@link FillInChecks}). Only a text field keeps a font; whether the
 * station reaches it is checked with the template. A form field is filled only where the PDF has one
 * of that name that can be filled. A binding
 * with an empty text is no binding: the form field keeps what it shows.
 *
 * <p>Only a check field and the binding of a check box keep a value to compare their filled text with;
 * any other field or binding drops one it was sent, since nothing would read it.
 *
 * <p>A template without a PDF can have no fields yet, since there are no pages to hold them.
 */
final class PdfLayoutChecks {
    /** The most fields and filled form fields a template holds together. */
    static final int MAX_FIELDS = 200;

    /** The smallest text size a field may ask for. */
    static final double MIN_FONT_SIZE = 4;

    /** The largest text size a field may ask for. */
    static final double MAX_FONT_SIZE = 72;

    /** The text size a field without one starts at. */
    static final double DEFAULT_FONT_SIZE = 10;

    /** The longest condition a check may have. */
    static final int MAX_CHECK_CONDITION = 1_000;

    private PdfLayoutChecks() {}

    /**
     * @param original the PDF the template fills now, or null where none was uploaded
     * @param fields   the fields as the editor sent them
     * @param bindings the form fields' values as the editor sent them
     * @param maxText  the longest text a field may hold
     * @return the content as it is to be written
     */
    static PdfContent check(
            @Nullable PdfOriginal original,
            @Nullable List<PdfField> fields,
            @Nullable List<FormBinding> bindings,
            int maxText) {
        var sentFields = Objects.requireNonNullElse(fields, List.<PdfField>of());
        var sentBindings = Objects.requireNonNullElse(bindings, List.<FormBinding>of());
        if (sentFields.size() + sentBindings.size() > MAX_FIELDS) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_TOO_MANY_FIELDS.raise();
        }
        if (original == null) {
            if (!sentFields.isEmpty() || !sentBindings.isEmpty()) {
                throw DocumentRefusal.DOCUMENT_TEMPLATE_PDF_MISSING.raise();
            }
            return new PdfContent(null, PdfLayout.empty());
        }
        var checked = sentFields.stream()
                .map(field -> field(original, field, maxText))
                .toList();
        requireEachSignerOnce(checked);
        FillInChecks.requireSigners(roles(checked, PdfFieldKind.SIGNATURE), roles(checked, PdfFieldKind.FILL_IN));
        return new PdfContent(original, new PdfLayout(checked, bindings(original, sentBindings, maxText)));
    }

    private static PdfField field(PdfOriginal original, @Nullable PdfField field, int maxText) {
        if (field == null || field.kind() == null || field.rect() == null) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_INCOMPLETE.raise();
        }
        var rect = requireOnPage(original, field.rect());
        if (field.kind() == PdfFieldKind.SIGNATURE) return signature(field, rect, maxText);
        if (field.kind() == PdfFieldKind.FILL_IN) return fillIn(field, rect);
        String text = Objects.requireNonNullElse(field.text(), "").strip();
        String condition = field.kind() == PdfFieldKind.CHECK ? checkedCondition(field.checkCondition()) : null;
        if (text.isEmpty() && condition == null) throw DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_INCOMPLETE.raise();
        requireFits(text, maxText);
        double size = checkedSize(field);
        var align = Objects.requireNonNullElse(field.align(), TextAlign.LEFT);
        if (field.kind() == PdfFieldKind.CHECK) return check(rect, text, size, align, condition);
        return new PdfField(
                PdfFieldKind.TEXT,
                rect,
                text,
                size,
                align,
                field.wrap(),
                null,
                familyOf(field.fontFamily()),
                Objects.requireNonNullElse(field.fontStyle(), FontStyle.REGULAR),
                false,
                false,
                null,
                false,
                null,
                field.keepSize() && !field.wrap());
    }

    /**
     * A check field as it is kept: its condition decides where it has one, its text otherwise. The text is
     * kept either way, so taking the condition away brings it back.
     */
    private static PdfField check(
            FieldRect rect, String text, double size, TextAlign align, @Nullable String condition) {
        return new PdfField(
                PdfFieldKind.CHECK,
                rect,
                text,
                size,
                align,
                false,
                null,
                null,
                FontStyle.REGULAR,
                false,
                false,
                null,
                false,
                null,
                false,
                condition);
    }

    /**
     * Reads the condition of a check as a formula, so a condition that cannot be read is refused when the
     * template is saved rather than ticking nothing later. Whether its keys exist is checked with the other
     * placeholders of the template.
     *
     * @param raw the condition as the editor sent it
     * @return the condition without surrounding blanks, or null where it is empty
     */
    static @Nullable String checkedCondition(@Nullable String raw) {
        if (raw == null || raw.isBlank()) return null;
        String condition = raw.strip();
        if (condition.length() > MAX_CHECK_CONDITION) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_TEXT_TOO_LONG.raise(RefusalDetail.count(MAX_CHECK_CONDITION));
        }
        try {
            TemplateFormula.parse(condition);
        } catch (FormulaException e) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_CONDITION_NOT_READ.raise(RefusalDetail.text(condition));
        }
        return condition;
    }

    /**
     * A signature field as it is kept: its signer, whether it draws its line, its text, which may be
     * empty and is kept even while it does not print, so switching the printing on brings it back, and what
     * its signer confirms, empty for the default statement.
     */
    private static PdfField signature(PdfField field, FieldRect rect, int maxText) {
        var role = field.role();
        if (role == null) throw DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_INCOMPLETE.raise();
        String text = Objects.requireNonNullElse(field.text(), "").strip();
        requireFits(text, maxText);
        return new PdfField(
                PdfFieldKind.SIGNATURE,
                rect,
                text.isEmpty() ? null : text,
                checkedSize(field),
                Objects.requireNonNullElse(field.align(), TextAlign.LEFT),
                false,
                role,
                null,
                FontStyle.REGULAR,
                field.withoutLine(),
                field.printText(),
                SignatureStatementChecks.checked(field.statement()));
    }

    /** A field to fill in as it is kept: its signer, its label, whether it is required and its length. */
    private static PdfField fillIn(PdfField field, FieldRect rect) {
        var checked = FillInChecks.checked(field.role(), field.text(), field.maxLength());
        return new PdfField(
                PdfFieldKind.FILL_IN,
                rect,
                checked.label(),
                checkedSize(field),
                TextAlign.LEFT,
                false,
                checked.signer(),
                null,
                FontStyle.REGULAR,
                false,
                false,
                null,
                field.required(),
                checked.maxLength());
    }

    private static List<SignatureRole> roles(List<PdfField> fields, PdfFieldKind kind) {
        return fields.stream()
                .filter(field -> field.kind() == kind)
                .map(PdfField::role)
                .filter(Objects::nonNull)
                .toList();
    }

    private static void requireFits(String text, int maxText) {
        if (text.length() > maxText) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_TEXT_TOO_LONG.raise(RefusalDetail.count(maxText));
        }
    }

    private static double checkedSize(PdfField field) {
        double size = field.fontSize() > 0 ? field.fontSize() : DEFAULT_FONT_SIZE;
        if (size < MIN_FONT_SIZE || size > MAX_FONT_SIZE) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_SIZE_OUT_OF_BOUNDS.raise();
        }
        return size;
    }

    /** The family a text field names, or null for the default font where it names none. */
    private static @Nullable String familyOf(@Nullable String family) {
        return family == null || family.isBlank() ? null : family.strip();
    }

    private static FieldRect requireOnPage(PdfOriginal original, FieldRect rect) {
        boolean onPage = rect.width() > 0
                && rect.height() > 0
                && original.inspection()
                        .page(rect.page())
                        .map(page -> page.holds(rect))
                        .orElse(false);
        if (!onPage) throw DocumentRefusal.DOCUMENT_TEMPLATE_FIELD_OFF_PAGE.raise();
        return rect;
    }

    private static void requireEachSignerOnce(List<PdfField> fields) {
        if (!SignatureRole.distinctForEveryMember(roles(fields, PdfFieldKind.SIGNATURE))) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_SIGNER_TWICE.raise();
        }
    }

    private static List<FormBinding> bindings(PdfOriginal original, List<FormBinding> sent, int maxText) {
        var byName = new LinkedHashMap<String, FormBinding>();
        for (var binding : sent) {
            if (binding == null) continue;
            String name = binding.fieldName();
            String text = Objects.requireNonNullElse(binding.text(), "").strip();
            boolean conditioned = binding.checkCondition() != null
                    && !binding.checkCondition().isBlank();
            if (name == null || (text.isEmpty() && !conditioned)) continue;
            if (text.length() > maxText) {
                throw DocumentRefusal.DOCUMENT_TEMPLATE_TEXT_TOO_LONG.raise(RefusalDetail.count(maxText));
            }
            var kind = original.inspection()
                    .formField(name)
                    .map(FormField::kind)
                    .filter(FormFieldKind::fillable)
                    .orElseThrow(
                            () -> DocumentRefusal.DOCUMENT_TEMPLATE_FORM_FIELD_UNKNOWN.raise(RefusalDetail.text(name)));
            String condition = kind == FormFieldKind.CHECK ? checkedCondition(binding.checkCondition()) : null;
            if (text.isEmpty() && condition == null) continue;
            byName.put(name, new FormBinding(name, text, condition));
        }
        return List.copyOf(byName.values());
    }
}

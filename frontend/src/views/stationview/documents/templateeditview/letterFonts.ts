/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {DocumentTemplateKind, PdfFieldKind} from '@/api/generated/schema'
import {familiesIn} from '@/components/input/markdowneditor/textFont'
import type {TemplateDraft} from './templateDraft'

/** Every text a value holds, however deep its rows, columns and stacked blocks nest it. */
function textsIn(value: unknown): string[] {
    if (typeof value === 'string') return [value]
    if (Array.isArray(value)) return value.flatMap(textsIn)
    if (value && typeof value === 'object') return Object.values(value).flatMap(textsIn)
    return []
}

/**
 * The families a letter shows its text in: the fonts of its body, header and footer, null where one is
 * the default font, and those words of its blocks are set in. A PDF template names none of them.
 */
export function letterFamilies(draft: TemplateDraft): (string | null)[] {
    if (draft.kind !== DocumentTemplateKind.LETTER) return []
    const {bodyFont, headerFont, footerFont} = draft.page
    const words = textsIn([draft.header, draft.body, draft.footer]).flatMap(familiesIn)
    return [bodyFont ?? null, headerFont ?? null, footerFont ?? null, ...new Set(words)]
}

/** Which of a letter's header and footer print a shared variant, which brings its own font. */
export interface LinkedFonts {
    headerFont?: boolean
    footerFont?: boolean
}

/**
 * The families a shared header or footer shows its text in: its own, null for the default font, and those
 * its texts set words in.
 *
 * @param font the family the variant prints in, or null for the default font
 * @param rows its rows, as saved or as the editor holds them
 */
export function edgeFamilies(font: string | null | undefined, rows: unknown): (string | null)[] {
    return [font ?? null, ...new Set(textsIn(rows).flatMap(familiesIn))]
}

/**
 * The families a template shows its text in, which the editor loads to show it in them: a letter's,
 * or the fonts of a PDF template's text fields, null where a field keeps the default font.
 */
export function templateFamilies(draft: TemplateDraft): (string | null)[] {
    if (draft.kind === DocumentTemplateKind.PDF) {
        return [...new Set(draft.fields.filter(field => field.kind === PdfFieldKind.TEXT)
            .map(field => field.fontFamily ?? null))]
    }
    return letterFamilies(draft)
}

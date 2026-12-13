/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {CellContentType, DocumentTemplateKind, type PurposePiece, type PurposeRule} from '@/api/generated/schema'
import type {RowEditData} from '@/components/content/blockeditor/EditorRow.vue'
import type {TemplateDraft} from './templateDraft'
import {baseKeysIn, textsIn} from './templateQuestions'

/** One piece a template's purpose asks for, and whether the template prints it. */
export interface PurposeCheck {
    piece: PurposePiece
    printed: boolean
}

/** Every block of the rows, the blocks of rows nested in a cell among them. */
function blockTypes(rows: readonly RowEditData[]): CellContentType[] {
    return rows.flatMap(row => row.cells.flatMap(cell => cell.contentType === CellContentType.NESTED_ROWS
        ? blockTypes(Array.isArray(cell.config.rows) ? cell.config.rows as RowEditData[] : [])
        : [cell.contentType]))
}

/**
 * What the purpose of a template asks it to print and whether it does, the way the server checks it: a piece is
 * printed where the template holds one of its blocks or names one of its placeholders anywhere in the letter or on the
 * PDF, inside a function too. The title and the file name do not count.
 *
 * @param draft the template in the editor
 * @param rules what each purpose asks for, as the catalogue sends it
 * @returns the pieces in the order the purpose lists them, none for a template of member documents
 */
export function purposeChecks(draft: TemplateDraft, rules: readonly PurposeRule[]): PurposeCheck[] {
    const rule = rules.find(candidate => candidate.kind === draft.financeKind)
    if (!rule) return []
    const pdf = draft.kind === DocumentTemplateKind.PDF
    const content = pdf ? [draft.fields, draft.formBindings] : [draft.header, draft.body, draft.footer]
    const keys = new Set(textsIn(content).flatMap(baseKeysIn))
    const blocks = new Set(pdf ? [] : blockTypes([...draft.header, ...draft.body, ...draft.footer]))
    return rule.pieces.map(piece => ({
        piece: piece.piece,
        printed: piece.blocks.some(block => blocks.has(block)) || piece.placeholders.some(key => keys.has(key)),
    }))
}

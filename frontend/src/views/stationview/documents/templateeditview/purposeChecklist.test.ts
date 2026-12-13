/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {CellContentType, DocumentTemplateKind, TemplateFinanceKind, type PurposeRule} from '@/api/generated/schema'
import type {RowEditData} from '@/components/content/blockeditor/EditorRow.vue'
import {emptyDraft} from './templateDraft'
import {purposeChecks} from './purposeChecklist'

const RULES: PurposeRule[] = [
    {
        kind: TemplateFinanceKind.RENTAL_AGREEMENT,
        pieces: [
            {piece: 'BORROWER', blocks: [], placeholders: ['loan.borrowerName', 'loan.billingAddress']},
            {piece: 'LOAN_ITEMS', blocks: [CellContentType.LOAN_LINES], placeholders: ['loan.lines']},
            {piece: 'LOAN_PERIOD', blocks: [], placeholders: ['loan.period']},
        ],
    },
]

function row(id: number, contentType: CellContentType, content: string, config: Record<string, unknown> = {}): RowEditData {
    return {id, sortOrder: id, cells: [{id, sortOrder: 0, widthPercent: 100, contentType, content, config}]}
}

describe('purposeChecks', () => {
    it('ticks off a piece printed by a block, a function or a nested row, and leaves the rest open', () => {
        const draft = {
            ...emptyDraft(DocumentTemplateKind.LETTER),
            financeKind: TemplateFinanceKind.RENTAL_AGREEMENT,
            titlePattern: 'Vertrag {{loan.period}}',
            body: [
                row(1, CellContentType.MARKDOWN, 'Mieter: {{coalesce(loan.billingAddress, loan.borrowerName)}}'),
                row(2, CellContentType.NESTED_ROWS, '', {rows: [row(3, CellContentType.LOAN_LINES, '')]}),
            ],
        }

        expect(purposeChecks(draft, RULES)).toEqual([
            {piece: 'BORROWER', printed: true},
            {piece: 'LOAN_ITEMS', printed: true},
            {piece: 'LOAN_PERIOD', printed: false},
        ])
    })

    it('asks nothing of a template for members', () => {
        expect(purposeChecks(emptyDraft(DocumentTemplateKind.LETTER), RULES)).toEqual([])
    })
})

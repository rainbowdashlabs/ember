/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {DocumentTemplateKind, PdfFieldKind} from '@/api/generated/schema'
import {newField} from './pdfFields'
import type {PageGeometry} from './pdfViewport'
import {emptyDraft} from './templateDraft'
import PdfPanel from './PdfPanel.vue'
import PdfFieldCanvas from './PdfFieldCanvas.vue'
import TemplateFormulaInput from './placeholderpicker/TemplateFormulaInput.vue'

const UPRIGHT: PageGeometry = {transform: [2, 0, 0, -2, 0, 1684], width: 1190, height: 1684}

/** The settings beside the page follow the field picked on it. */
describe('PdfPanel', () => {
    it('shows "Angekreuzt, wenn" as each check field has it when the selection moves between them', async () => {
        const byText = {...newField(PdfFieldKind.CHECK, 1, UPRIGHT, []), text: '{{profile.16}}', checkCondition: null}
        const byCondition = {...newField(PdfFieldKind.CHECK, 1, UPRIGHT, []), text: '', checkCondition: 'profile.16 == "divers"'}
        const panel = await mountSuspended(PdfPanel, {
            props: {
                modelValue: {...emptyDraft(DocumentTemplateKind.PDF), fields: [byText, byCondition]},
                saved: null,
                source: new Blob(),
                placeholders: [],
                labels: new Map(),
                fonts: [],
                defaultFamily: 'Berlin Type',
            },
            global: {stubs: {PdfFieldCanvas: {template: '<div/>', emits: ['select']}, PdfFieldToolbar: true, PdfUploadField: true}},
        })
        const canvas = panel.getComponent(PdfFieldCanvas)

        canvas.vm.$emit('select', 1)
        await panel.vm.$nextTick()
        expect(panel.getComponent(TemplateFormulaInput).props('modelValue')).toBe('profile.16 == "divers"')

        canvas.vm.$emit('select', 0)
        await panel.vm.$nextTick()
        expect(panel.findComponent(TemplateFormulaInput).exists()).toBe(false)
        expect((panel.get('[data-testid="check-rule"]').element as HTMLSelectElement).value).toBe('text')

        canvas.vm.$emit('select', 1)
        await panel.vm.$nextTick()
        expect(panel.getComponent(TemplateFormulaInput).props('modelValue')).toBe('profile.16 == "divers"')
    })
})

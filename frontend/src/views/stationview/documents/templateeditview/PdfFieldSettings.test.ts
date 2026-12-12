/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {PdfFieldKind, PlaceholderCategory, type PdfField} from '@/api/generated/schema'
import {placeholderOf} from './placeholderpicker/fixtures'
import {newField} from './pdfFields'
import type {PageGeometry} from './pdfViewport'
import PdfFieldSettings from './PdfFieldSettings.vue'
import TemplateFormulaInput from './placeholderpicker/TemplateFormulaInput.vue'

const GENDER = placeholderOf('profile.16', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil', 'Geschlecht'],
    {values: ['weiblich', 'männlich', 'divers']})

const UPRIGHT: PageGeometry = {transform: [2, 0, 0, -2, 0, 1684], width: 1190, height: 1684}

function fieldOf(kind: PdfFieldKind, text: string): PdfField {
    return {...newField(kind, 1, UPRIGHT, []), text}
}

async function mountSettings(field: PdfField) {
    return mountSuspended(PdfFieldSettings, {
        props: {modelValue: field, placeholders: [GENDER], legal: false, signers: [], fonts: [], defaultFamily: 'Berlin Type'},
    })
}

/** A check field can have a condition; a text field has none. */
describe('PdfFieldSettings', () => {
    it('sets the condition a check field ticks on and keeps its text', async () => {
        const settings = await mountSettings(fieldOf(PdfFieldKind.CHECK, '{{profile.16}}'))

        await settings.get('[data-testid="check-rule"]').setValue('condition')
        settings.getComponent(TemplateFormulaInput).vm.$emit('update:modelValue', 'profile.16 == "divers"')
        await settings.vm.$nextTick()

        const [sent] = settings.emitted('update:modelValue')!.at(-1) as [PdfField]
        expect(sent.checkCondition).toBe('profile.16 == "divers"')
        expect(sent.text).toBe('{{profile.16}}')
    })

    it('asks a text field for no condition', async () => {
        const settings = await mountSettings(fieldOf(PdfFieldKind.TEXT, '{{profile.16}}'))

        expect(settings.find('[data-testid="check-rule"]').exists()).toBe(false)
    })
})

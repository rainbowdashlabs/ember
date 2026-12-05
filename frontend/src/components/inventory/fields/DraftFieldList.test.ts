/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {FieldType} from '@/api/generated/schema'
import DraftFieldList from './DraftFieldList.vue'
import type {DraftField} from './types'

function mountList(fields: DraftField[] = []) {
    const wrapper = mount(DraftFieldList, {
        props: {
            modelValue: fields,
            'onUpdate:modelValue': (value: DraftField[]) => wrapper.setProps({modelValue: value}),
        },
    })
    return wrapper
}

const current = (wrapper: ReturnType<typeof mountList>) => wrapper.props('modelValue') as DraftField[]

/** Fields written before the inventory exists, with the editor of the fields panel. */
describe('DraftFieldList', () => {
    it('adds a common field with one click, and offers it no more once there', async () => {
        const wrapper = mountList()

        await wrapper.get(`[data-testid="draft-field-preset-${FieldType.DATE}"]`).trigger('click')

        expect(current(wrapper)).toEqual([expect.objectContaining({label: 'Prüfdatum', key: 'pruefdatum', fieldType: FieldType.DATE, sortOrder: 0})])
        expect(wrapper.find(`[data-testid="draft-field-preset-${FieldType.DATE}"]`).exists()).toBe(false)
    })

    it('keeps a written field only with a label and a key nobody else has', async () => {
        const wrapper = mountList()
        await wrapper.get(`[data-testid="draft-field-preset-${FieldType.TEXT}"]`).trigger('click')

        await wrapper.get('[data-testid="draft-field-add"]').trigger('click')
        const save = () => wrapper.get('[data-testid="field-save"]')
        expect(save().attributes('disabled')).toBeDefined()

        const inputs = wrapper.findAll('input[type="text"]')
        await inputs.at(0)?.setValue('Seriennummer')
        expect(save().attributes('disabled')).toBeDefined()

        await inputs.at(0)?.setValue('Hersteller')
        expect(save().attributes('disabled')).toBeUndefined()
        await save().trigger('click')

        expect(current(wrapper).map(field => field.label)).toEqual(['Seriennummer', 'Hersteller'])
    })

    it('changes and removes a field, numbering the rest again', async () => {
        const wrapper = mountList()
        await wrapper.get(`[data-testid="draft-field-preset-${FieldType.TEXT}"]`).trigger('click')
        await wrapper.get(`[data-testid="draft-field-preset-${FieldType.DATE}"]`).trigger('click')

        await wrapper.findAll('button[aria-label="Bearbeiten"]').at(1)?.trigger('click')
        await wrapper.findAll('input[type="text"]').at(0)?.setValue('Nächste Prüfung')
        await wrapper.get('[data-testid="field-save"]').trigger('click')
        expect(current(wrapper).map(field => field.label)).toEqual(['Seriennummer', 'Nächste Prüfung'])

        await wrapper.findAll('button[aria-label="Löschen"]').at(0)?.trigger('click')

        expect(current(wrapper)).toEqual([expect.objectContaining({label: 'Nächste Prüfung', sortOrder: 0})])
    })

    it('leaves the list as it was when writing is cancelled', async () => {
        const wrapper = mountList()
        await wrapper.get('[data-testid="draft-field-add"]').trigger('click')

        await wrapper.findAll('button').find(button => button.text() === 'Abbrechen')?.trigger('click')

        expect(current(wrapper)).toEqual([])
        expect(wrapper.find('[data-testid="field-save"]').exists()).toBe(false)
    })
})

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import SuggestFieldModal from './SuggestFieldModal.vue'
import type {LaidOutField} from '@/components/profilefields/ProfileFieldsLayout.vue'

const suggest = vi.fn()

vi.mock('@/api', () => ({
    fieldSuggestions: {
        suggest: (memberId: number, fieldId: number, request: unknown) => suggest(memberId, fieldId, request),
    },
}))

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    missingWarn: false,
    fallbackWarn: false,
    messages: {'de-DE': {}, en: {}},
})

const FileInputStub = {name: 'FileInput', emits: ['select'], template: '<div data-testid="file-stub"/>'}

function mountModal(config: LaidOutField['config']) {
    const field: LaidOutField = {id: 7, name: 'Führerschein', fieldType: 'TEXT', config, readonly: true}
    return mount(SuggestFieldModal, {
        props: {modelValue: true, memberId: 40, field},
        global: {
            plugins: [i18n],
            stubs: {Modal: {template: '<div><slot/></div>'}, FileInput: FileInputStub},
        },
    })
}

describe('SuggestFieldModal', () => {
    beforeEach(() => suggest.mockReset())

    it('sends the answer as the form sends one, with the note', async () => {
        suggest.mockResolvedValue(undefined)
        const wrapper = mountModal({})

        await wrapper.get('[data-testid="suggest-field-value"]').setValue('B, BE')
        await wrapper.get('[data-testid="suggest-field-note"]').setValue('neue Klasse')
        await wrapper.get('form').trigger('submit')
        await flushPromises()

        expect(suggest).toHaveBeenCalledWith(40, 7, {value: '"B, BE"', note: 'neue Klasse', file: null})
        expect(wrapper.emitted('sent')).toHaveLength(1)
    })

    it('holds a suggestion back until the required document is there, and shows which one', async () => {
        suggest.mockResolvedValue(undefined)
        const wrapper = mountModal({
            suggestable: true, suggestionDocumentRequired: true, suggestionDocumentHint: 'Vorder- und Rückseite',
        })

        expect(wrapper.get('[data-testid="suggest-field-hint"]').text()).toBe('Vorder- und Rückseite')
        expect(wrapper.get('[data-testid="suggest-field-send"]').attributes('disabled')).toBeDefined()

        const scan = new File(['scan'], 'karte.pdf', {type: 'application/pdf'})
        wrapper.findComponent(FileInputStub).vm.$emit('select', scan)
        await flushPromises()
        await wrapper.get('form').trigger('submit')
        await flushPromises()

        expect(suggest).toHaveBeenCalledWith(40, 7, expect.objectContaining({file: scan}))
    })
})

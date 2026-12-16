/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import FieldSuggestionControl from './FieldSuggestionControl.vue'
import type {FieldSuggestionView} from '@/api/generated/schema'
import type {LaidOutField} from '@/components/profilefields/ProfileFieldsLayout.vue'

const withdraw = vi.fn()

vi.mock('@/api', () => ({
    fieldSuggestions: {
        withdraw: (memberId: number, fieldId: number) => withdraw(memberId, fieldId),
        downloadDocument: vi.fn(),
    },
}))

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    missingWarn: false,
    fallbackWarn: false,
    messages: {'de-DE': {}, en: {}},
})

const juleica: LaidOutField = {id: 7, name: 'Juleica', fieldType: 'DATE', config: {}, readonly: true}

const waiting = {
    id: 3, fieldId: 7, value: '"2027-01-01"', note: null, suggestedAt: '2026-12-16T10:00:00Z',
    fileName: 'karte.pdf', fileType: 'application/pdf', decidable: false,
} as unknown as FieldSuggestionView

function mountControl(props: {suggestable: boolean; open?: FieldSuggestionView; onChanged?: () => void}) {
    return mount(FieldSuggestionControl, {
        props: {memberId: 40, field: juleica, ...props},
        global: {
            plugins: [i18n],
            stubs: {AppIcon: true, QuestionValueDisplay: {props: ['value'], template: '<span>{{ value }}</span>'}},
        },
    })
}

describe('FieldSuggestionControl', () => {
    beforeEach(() => withdraw.mockReset())

    it('offers a suggestion only where the question takes one', () => {
        expect(mountControl({suggestable: true}).find('[data-testid="field-suggestion-offer"]').exists()).toBe(true)
        expect(mountControl({suggestable: false}).html()).not.toContain('field-suggestion')
    })

    it('shows the waiting suggestion with its value and document', () => {
        const wrapper = mountControl({suggestable: true, open: waiting})

        expect(wrapper.get('[data-testid="field-suggestion-open"]').text()).toContain('2027-01-01')
        expect(wrapper.find('[data-testid="field-suggestion-document"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="field-suggestion-offer"]').exists()).toBe(false)
    })

    it('takes a waiting suggestion back and has the form read them again', async () => {
        withdraw.mockResolvedValue(undefined)
        const onChanged = vi.fn()
        const wrapper = mountControl({suggestable: true, open: waiting, onChanged})

        await wrapper.get('[data-testid="field-suggestion-withdraw"]').trigger('click')
        await flushPromises()

        expect(withdraw).toHaveBeenCalledWith(40, 7)
        expect(onChanged).toHaveBeenCalled()
    })
})

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import FillBlankConfigEditor from './FillBlankConfigEditor.vue'

function mounted(text: string, valid = true) {
    return mount(FillBlankConfigEditor, {props: {config: {text, distractors: [], useDropdown: false}, valid}})
}

/** The gap editor previews the sentence with numbered gaps, lists the answers and holds back an unusable text. */
describe('FillBlankConfigEditor', () => {
    it('previews the gaps numbered and lists the answers read from the brackets', () => {
        const wrapper = mounted('Ein C-Schlauch ist [15 Meter] lang und [52 mm] breit.', false)

        expect(wrapper.findAll('[data-testid="gap-blank"]').map(gap => gap.text())).toEqual(['1', '2'])
        expect(wrapper.find('[data-testid="gap-text-preview"]').text()).not.toContain('15 Meter lang')
        expect(wrapper.findAll('[data-testid="gap-answers"] li').map(item => item.text())).toEqual(['15 Meter', '52 mm'])
        expect(wrapper.emitted('update:valid')?.at(-1)).toEqual([true])
    })

    it('holds back a text without a bracketed answer and shows why', () => {
        const wrapper = mounted('Ein C-Schlauch ist 15 Meter lang.')

        expect(wrapper.find('[data-testid="gap-text-problem"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="gap-text-preview"]').exists()).toBe(false)
        expect(wrapper.emitted('update:valid')?.at(-1)).toEqual([false])
    })

    it('holds back a gap that still waits for its word after the move to brackets', () => {
        const wrapper = mounted('Ein C-Schlauch ist [?] lang.')

        expect(wrapper.find('[data-testid="gap-text-problem"]').text()).toContain('[?]')
        expect(wrapper.emitted('update:valid')?.at(-1)).toEqual([false])
    })

    it('writes the typed text into the configuration', async () => {
        const wrapper = mounted('')
        await wrapper.find('textarea').setValue('Wasser ist [nass].')

        expect(wrapper.emitted('update:config')?.at(-1)?.[0]).toMatchObject({text: 'Wasser ist [nass].'})
    })
})

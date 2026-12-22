/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import PracticalNoteCallout from './PracticalNoteCallout.vue'

const api = vi.hoisted(() => ({getPracticalNote: vi.fn()}))
vi.mock('@/api', () => ({quiz: api}))

/** After handing in, the practical part shows where to report and whether it is done; without one, nothing shows. */
describe('PracticalNoteCallout', () => {
    beforeEach(() => vi.resetAllMocks())

    it('shows the run, the examiners of each station and that it is still open', async () => {
        api.getPracticalNote.mockResolvedValue({
            run: 'Frühjahr', date: '2026-04-11', complete: false,
            stops: [{section: 'Knoten', examiners: ['Anna Weber', 'Jonas Becker']}, {section: 'Erste Hilfe', examiners: []}],
        })
        const wrapper = mount(PracticalNoteCallout, {props: {testId: 3, memberId: 50}})
        await flushPromises()

        expect(api.getPracticalNote).toHaveBeenCalledOnce()
        expect(api.getPracticalNote).toHaveBeenCalledWith(3, 50)
        const text = wrapper.find('[data-testid="practical-note"]').text()
        expect(text).toContain('Frühjahr')
        expect(text).toContain('11.04.2026')
        expect(text).toContain('Anna Weber, Jonas Becker')
        expect(text).toContain('Erste Hilfe')
    })

    it('shows nothing for a test without a practical part', async () => {
        api.getPracticalNote.mockResolvedValue(null)
        const wrapper = mount(PracticalNoteCallout, {props: {testId: 3}})
        await flushPromises()

        expect(wrapper.find('[data-testid="practical-note"]').exists()).toBe(false)
    })
})

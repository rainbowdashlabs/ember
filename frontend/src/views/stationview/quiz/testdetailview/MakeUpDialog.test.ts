/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import type {MakeUpCandidate} from '@/api/generated/schema'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MakeUpDialog from './MakeUpDialog.vue'

const api = vi.hoisted(() => ({listMakeUpCandidates: vi.fn(), admitMakeUp: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string, values?: Record<string, unknown>) => `${key}${values ? JSON.stringify(values) : ''}`})}))
vi.mock('@/api', () => ({quiz: api}))

const DateTimeInputStub = {
    props: ['modelValue', 'min'],
    emits: ['update:modelValue'],
    template: '<input data-testid="closes-at" :value="modelValue" @input="$emit(\'update:modelValue\', $event.target.value)"/>',
}

const notGranted: MakeUpCandidate = {memberId: 40, name: 'Lena Maier', granted: false, closesAt: null}
const grantedUntil: MakeUpCandidate = {memberId: 41, name: 'Tom Weber', granted: true, closesAt: '2099-12-30T18:00:00Z'}

async function dialog(offersWithoutPractical = false) {
    const wrapper = mount(MakeUpDialog, {
        props: {modelValue: true, testId: 3, offersWithoutPractical},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}, DateTimeInput: DateTimeInputStub}},
    })
    await flushPromises()
    return wrapper
}

/** The dialog lists who would be let in, with the grant they hold, and lets them all in at once. */
describe('MakeUpDialog', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        api.listMakeUpCandidates.mockResolvedValue([notGranted, grantedUntil])
        api.admitMakeUp.mockResolvedValue({added: 1, moved: 1})
    })

    it('lists the make-up writers by name with the grant each holds and needs a closing time or none', async () => {
        const wrapper = await dialog()

        const rows = wrapper.findAll('[data-testid="make-up-candidate"]')
        expect(rows[0]!.text()).toContain('Lena Maier')
        expect(rows[0]!.text()).toContain('quiz.makeUp.notGranted')
        expect(rows[1]!.text()).toContain('quiz.makeUp.grantedUntil')
        expect(wrapper.find('[data-testid="make-up-at-least"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="make-up-confirm"]').attributes('disabled')).toBeDefined()

        await wrapper.get('[data-testid="make-up-without-end"] input').setValue(true)
        await wrapper.get('[data-testid="make-up-confirm"]').trigger('click')
        await flushPromises()

        expect(api.admitMakeUp).toHaveBeenCalledWith(3, null, false)
        expect(wrapper.get('[data-testid="make-up-result"]').text()).toContain('"added":1,"moved":1')
    })

    it('hands the closing time on as an instant', async () => {
        const wrapper = await dialog()

        await wrapper.get('[data-testid="closes-at"]').setValue('2099-12-31T18:00')
        await wrapper.get('[data-testid="make-up-confirm"]').trigger('click')
        await flushPromises()

        expect(api.admitMakeUp).toHaveBeenCalledWith(3, new Date('2099-12-31T18:00').toISOString(), false)
    })

    it('offers only no closing time where somebody holds a grant without one', async () => {
        api.listMakeUpCandidates.mockResolvedValue([notGranted, {...grantedUntil, closesAt: null}])
        const wrapper = await dialog()

        expect(wrapper.find('[data-testid="make-up-open-ended"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="closes-at"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="make-up-confirm"]').attributes('disabled')).toBeUndefined()
    })

    it('waives the practical part for all of them where that is offered and ticked', async () => {
        const wrapper = await dialog(true)

        await wrapper.get('[data-testid="make-up-without-end"] input').setValue(true)
        await wrapper.get('[data-testid="make-up-without-practical"] input').setValue(true)
        await wrapper.get('[data-testid="make-up-confirm"]').trigger('click')
        await flushPromises()

        expect(api.admitMakeUp).toHaveBeenCalledWith(3, null, true)
    })

    it('shows a refusal and no earlier success', async () => {
        api.admitMakeUp.mockRejectedValue(new Error('refused'))
        const wrapper = await dialog()

        await wrapper.get('[data-testid="make-up-without-end"] input').setValue(true)
        await wrapper.get('[data-testid="make-up-confirm"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="make-up-result"]').exists()).toBe(false)
        expect(wrapper.findComponent(FailureAlert).props('failure')).not.toBeNull()
    })

    it('shows that nobody is left and lets nobody in', async () => {
        api.listMakeUpCandidates.mockResolvedValue([])
        const wrapper = await dialog()

        expect(wrapper.find('[data-testid="make-up-none"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="make-up-confirm"]').attributes('disabled')).toBeDefined()
    })
})

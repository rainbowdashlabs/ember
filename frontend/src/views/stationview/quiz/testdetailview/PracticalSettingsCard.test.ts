/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {PracticalSettings} from '@/api/generated/schema'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import PracticalSettingsCard from './PracticalSettingsCard.vue'
import PracticalSettingsForm from './practicalsettings/PracticalSettingsForm.vue'

const api = vi.hoisted(() => ({getPractical: vi.fn(), setPractical: vi.fn(), listPracticalRuns: vi.fn()}))
const granted = vi.hoisted(() => ({permissions: [] as string[]}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({hasPermission: (permission: string) => granted.permissions.includes(permission)}),
}))

const RUN = {id: 4, name: 'Frühjahr', protocol: 'Leistungsabzeichen', date: '2026-04-11', open: true}

function settings(linkedAttempts: number): PracticalSettings {
    return {runId: 4, run: RUN, passThreshold: 60, linkedAttempts}
}

async function mounted() {
    const wrapper = shallowMount(PracticalSettingsCard, {props: {testId: 3}, global: {renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** The practical part is saved at once, unless naming another run would let counted attempts go. */
describe('PracticalSettingsCard', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        granted.permissions = ['TEST_CONFIGURE']
        api.listPracticalRuns.mockResolvedValue([RUN])
        api.setPractical.mockResolvedValue(settings(0))
    })

    it('is not there for whoever does not configure the test', async () => {
        granted.permissions = []
        const wrapper = await mounted()

        expect(wrapper.find('[data-testid="practical-settings"]').exists()).toBe(false)
        expect(api.getPractical).not.toHaveBeenCalled()
    })

    it('saves a new threshold at once and reads the settings again', async () => {
        api.getPractical.mockResolvedValue(settings(2))
        const wrapper = await mounted()

        wrapper.findComponent(PracticalSettingsForm).vm.$emit('save', {runId: 4, passThreshold: 75})
        await flushPromises()

        expect(api.setPractical).toHaveBeenCalledWith(3, {runId: 4, passThreshold: 75})
        expect(api.getPractical).toHaveBeenCalledTimes(2)
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(false)
    })

    it('asks first when another run would let counted attempts go', async () => {
        api.getPractical.mockResolvedValue(settings(2))
        const wrapper = await mounted()

        wrapper.findComponent(PracticalSettingsForm).vm.$emit('save', {runId: null, passThreshold: null})
        await flushPromises()
        expect(api.setPractical).not.toHaveBeenCalled()
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(true)

        wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()
        expect(api.setPractical).toHaveBeenCalledWith(3, {runId: null, passThreshold: null})
    })

    it('changes the run without asking when no attempt counts an entry', async () => {
        api.getPractical.mockResolvedValue(settings(0))
        const wrapper = await mounted()

        wrapper.findComponent(PracticalSettingsForm).vm.$emit('save', {runId: 9, passThreshold: null})
        await flushPromises()

        expect(api.setPractical).toHaveBeenCalledWith(3, {runId: 9, passThreshold: null})
    })
})

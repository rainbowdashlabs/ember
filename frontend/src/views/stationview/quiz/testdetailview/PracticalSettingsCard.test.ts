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

const api = vi.hoisted(() => ({getPractical: vi.fn(), setPractical: vi.fn(), listPracticalTemplates: vi.fn()}))
const granted = vi.hoisted(() => ({permissions: [] as string[]}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({hasPermission: (permission: string) => granted.permissions.includes(permission)}),
}))

const RUN = {id: 4, name: 'Frühjahr', protocol: 'Leistungsabzeichen', date: '2026-04-11', open: true, protocolId: 2}

function settings(linkedAttempts: number): PracticalSettings {
    return {runId: 4, run: RUN, passThreshold: 60, linkedAttempts}
}

async function mounted() {
    const wrapper = shallowMount(PracticalSettingsCard, {props: {testId: 3}, global: {renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** The practical part is saved at once, unless choosing another protocol would let counted attempts go. */
describe('PracticalSettingsCard', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        granted.permissions = ['TEST_CONFIGURE']
        api.listPracticalTemplates.mockResolvedValue([{id: 2, name: 'Leistungsabzeichen'}])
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

        wrapper.findComponent(PracticalSettingsForm).vm.$emit('save', {protocolId: 2, passThreshold: 75})
        await flushPromises()

        expect(api.setPractical).toHaveBeenCalledWith(3, {protocolId: 2, passThreshold: 75})
        expect(api.getPractical).toHaveBeenCalledTimes(2)
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(false)
    })

    it('hands the settings up after the first read and after every save', async () => {
        api.getPractical.mockResolvedValueOnce(settings(0)).mockResolvedValueOnce({...settings(0), runId: null, run: null})
        const wrapper = await mounted()
        expect(wrapper.emitted('loaded')).toEqual([[settings(0)]])

        wrapper.findComponent(PracticalSettingsForm).vm.$emit('save', {protocolId: null, passThreshold: null})
        await flushPromises()

        expect(wrapper.emitted('loaded')?.[1]?.[0]).toMatchObject({runId: null})
    })

    it('asks first when another protocol would let counted attempts go', async () => {
        api.getPractical.mockResolvedValue(settings(2))
        const wrapper = await mounted()

        wrapper.findComponent(PracticalSettingsForm).vm.$emit('save', {protocolId: null, passThreshold: null})
        await flushPromises()
        expect(api.setPractical).not.toHaveBeenCalled()
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(true)

        wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()
        expect(api.setPractical).toHaveBeenCalledWith(3, {protocolId: null, passThreshold: null})
    })

    it('changes the protocol without asking when no attempt counts an entry', async () => {
        api.getPractical.mockResolvedValue(settings(0))
        const wrapper = await mounted()

        wrapper.findComponent(PracticalSettingsForm).vm.$emit('save', {protocolId: 9, passThreshold: null})
        await flushPromises()

        expect(api.setPractical).toHaveBeenCalledWith(3, {protocolId: 9, passThreshold: null})
    })
})

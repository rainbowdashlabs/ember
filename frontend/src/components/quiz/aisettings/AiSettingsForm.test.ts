/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {afterEach, beforeAll, beforeEach, describe, expect, it, vi} from 'vitest'
import ErrorButton from '@/components/button/ErrorButton.vue'
import {followModifierKeys} from '@/util/modifierKeys'
import AiSettingsForm from './AiSettingsForm.vue'

const deleteAiCredential = vi.fn()
const permissions = vi.hoisted(() => ({editsCatalogs: false}))
vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: () => permissions.editsCatalogs, isModuleEnabled: () => true}),
}))
vi.mock('@/api', () => ({
    ai: {
        getAiCredential: async () => ({provider: 'OPENAI', model: null, usable: true}),
        getSettings: async () => ({providers: []}),
        deleteAiCredential: () => deleteAiCredential(),
    },
}))

async function panelOpened() {
    const wrapper = shallowMount(AiSettingsForm, {global: {renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

function holdShift(held: boolean) {
    window.dispatchEvent(new KeyboardEvent(held ? 'keydown' : 'keyup', {key: 'Shift'}))
}

/** Removing the stored key asks first, and shift skips the question. */
describe('AiSettingsForm', () => {
    beforeAll(() => followModifierKeys())
    beforeEach(() => {
        deleteAiCredential.mockReset().mockResolvedValue(undefined)
    })
    afterEach(() => holdShift(false))

    it('asks before removing the stored key', async () => {
        const wrapper = await panelOpened()

        wrapper.findComponent(ErrorButton).vm.$emit('click')
        await wrapper.vm.$nextTick()

        expect(wrapper.findComponent({name: 'ConfirmDeleteModal'}).props('modelValue')).toBe(true)
        expect(deleteAiCredential).not.toHaveBeenCalled()

        wrapper.findComponent({name: 'ConfirmDeleteModal'}).vm.$emit('confirm')
        await vi.waitFor(() => expect(deleteAiCredential).toHaveBeenCalledOnce())
    })

    it('removes the key at once while shift is held', async () => {
        const wrapper = await panelOpened()

        holdShift(true)
        wrapper.findComponent(ErrorButton).vm.$emit('click')

        await vi.waitFor(() => expect(deleteAiCredential).toHaveBeenCalledOnce())
        expect(wrapper.findComponent({name: 'ConfirmDeleteModal'}).props('modelValue')).toBe(false)
    })

    it('shows the agent usage only to whoever edits catalogs', async () => {
        permissions.editsCatalogs = false
        expect((await panelOpened()).findComponent({name: 'AgentUsageSummary'}).exists()).toBe(false)

        permissions.editsCatalogs = true
        expect((await panelOpened()).findComponent({name: 'AgentUsageSummary'}).exists()).toBe(true)
        permissions.editsCatalogs = false
    })
})

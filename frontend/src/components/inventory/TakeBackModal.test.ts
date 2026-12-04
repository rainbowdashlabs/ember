/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import TakeBackModal from './TakeBackModal.vue'

const getContainerPath = vi.hoisted(() => vi.fn())

vi.mock('@/api', () => ({
    inventoryContainers: {getContainerPath: (id: number) => getContainerPath(id)},
}))

function modal(lastContainerId: number | null) {
    return mount(TakeBackModal, {
        props: {modelValue: true, piece: {id: 8, name: 'Funkgerät', lastContainerId}},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
}

/** Taking back a piece that remembers its box offers that box, preselected. */
describe('TakeBackModal', () => {
    beforeEach(() => {
        getContainerPath.mockReset().mockResolvedValue({display: 'Lager / Fach 4', ids: [], segments: []})
    })

    it('offers the remembered box ticked and sends that answer', async () => {
        const wrapper = modal(30)
        await flushPromises()

        const choice = wrapper.find('[data-testid="last-box-choice"]')
        expect(choice.text()).toBe('Zurück in Lager / Fach 4')
        expect((choice.find('input').element as HTMLInputElement).checked).toBe(true)

        await wrapper.find('[data-confirm]').trigger('click')
        expect(wrapper.emitted('confirm')).toEqual([[true]])
    })

    it('forgets the box once it is unticked', async () => {
        const wrapper = modal(30)
        await flushPromises()

        await wrapper.find('[data-testid="last-box-choice"] input').setValue(false)
        await wrapper.find('[data-confirm]').trigger('click')

        expect(wrapper.emitted('confirm')).toEqual([[false]])
    })

    it('offers nothing and answers nothing where the path cannot be read', async () => {
        getContainerPath.mockRejectedValue(new Error('gone'))
        const wrapper = modal(30)
        await flushPromises()

        expect(wrapper.find('[data-testid="last-box-choice"]').exists()).toBe(false)
        await wrapper.find('[data-confirm]').trigger('click')
        expect(wrapper.emitted('confirm')).toEqual([[null]])
    })
})

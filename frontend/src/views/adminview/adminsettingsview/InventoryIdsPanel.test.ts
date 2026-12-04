/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import InventoryIdsPanel from './InventoryIdsPanel.vue'
import SaveButton from '@/components/button/SaveButton.vue'

const api = vi.hoisted(() => ({getIdSetting: vi.fn(), setIdSetting: vi.fn()}))

vi.mock('@/api', () => ({inventory: api}))
vi.mock('vue-i18n', () => ({
    useI18n: () => ({t: (key: string, args?: {count?: number}) => (args?.count === undefined ? key : `${key}:${args.count}`)}),
}))

function mounted() {
    return mount(InventoryIdsPanel, {global: {stubs: {SaveButton: true, ToggleInput: true}}})
}

/** The instance setting on ids, with the duplicates it would leave in place shown before it is turned on. */
describe('InventoryIdsPanel', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        api.getIdSetting.mockResolvedValue({uniqueAcrossInstance: false, idsTakenTwice: 4})
        api.setIdSetting.mockResolvedValue({uniqueAcrossInstance: true, idsTakenTwice: 4})
    })

    it('shows how many ids are taken twice already', async () => {
        const panel = mounted()
        await flushPromises()

        expect(panel.find('[data-testid="inventory-ids-taken-twice"]').text())
            .toBe('adminSettings.inventoryIds.takenTwice:4')
    })

    it('saves the switch as it stands', async () => {
        const panel = mounted()
        await flushPromises()
        await panel.findComponent({name: 'ToggleInput'}).vm.$emit('update:modelValue', true)

        await (panel.findComponent(SaveButton).props('action') as () => Promise<void>)()

        expect(api.setIdSetting).toHaveBeenCalledWith(true)
    })
})

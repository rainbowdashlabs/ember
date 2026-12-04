/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import ItemMetadataDisplay from './ItemMetadataDisplay.vue'
import type {InventoryItem} from '@/api/generated/schema'

const getContainerPath = vi.hoisted(() => vi.fn())

vi.mock('@/api', () => ({
    inventoryContainers: {getContainerPath: (id: number) => getContainerPath(id)},
}))

function display(item: Partial<InventoryItem>) {
    return mount(ItemMetadataDisplay, {
        props: {
            item: {id: 4, name: 'Funkgerät', custody: 'WITH_MEMBER', ownerKind: 'STATION', ...item} as InventoryItem,
            sizes: [],
            location: null,
            assignedMemberIdentity: null,
        },
        global: {stubs: {'router-link': {template: '<a><slot/></a>'}, MemberName: true}},
    })
}

/** A piece handed out of a box shows that box on its own page while it has no place of its own. */
describe('ItemMetadataDisplay last box', () => {
    beforeEach(() => {
        getContainerPath.mockReset().mockResolvedValue({display: 'Lager / Regal 2 / Fach 4', ids: [], segments: []})
    })

    it('shows the box a handed out piece lay in', async () => {
        const wrapper = display({assignedTo: 9, lastContainerId: 30})
        await flushPromises()

        expect(getContainerPath).toHaveBeenCalledWith(30)
        expect(wrapper.find('[data-testid="item-last-box"]').text()).toBe('Zuletzt in Lager / Regal 2 / Fach 4')
    })

    it('shows the box a piece back without a place belongs in', async () => {
        const wrapper = display({assignedTo: null, containerId: null, lastContainerId: 30})
        await flushPromises()

        expect(wrapper.find('[data-testid="item-last-box"]').text()).toBe('Zuletzt in Lager / Regal 2 / Fach 4')
    })

    it('shows no last box while the piece lies in a box', async () => {
        const wrapper = display({assignedTo: null, containerId: 31, lastContainerId: 30})
        await flushPromises()

        expect(getContainerPath).not.toHaveBeenCalled()
        expect(wrapper.find('[data-testid="item-last-box"]').exists()).toBe(false)
    })
})

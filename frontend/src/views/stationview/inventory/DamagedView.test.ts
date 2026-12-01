/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {describe, expect, it, vi} from 'vitest'
import type {DamagedPiece} from '@/api/generated/schema'
import DamagedView from './DamagedView.vue'

const listDamaged = vi.fn()
const listInventories = vi.fn()
const listOpen = vi.fn()
vi.mock('@/api', () => ({
    inventory: {listDamaged: () => listDamaged(), listInventories: () => listInventories(), listSizes: vi.fn(async () => [])},
    procurement: {listOpen: () => listOpen(), createProcurement: vi.fn()},
    stationMembers: {listMembers: vi.fn(async () => [])},
}))

const session = vi.hoisted(() => ({procures: false}))
vi.mock('@/composables/useSession', async (original) => ({
    ...(await original<typeof import('@/composables/useSession')>()),
    useSession: () => ({hasPermission: () => session.procures, isModuleEnabled: () => session.procures}),
}))

const PIECE = {
    item: {id: 7, name: 'Einsatzjacke', internalId: 'J-7', defectAt: '2026-11-12T08:00:00Z', defectNote: 'Reißverschluss gerissen'},
    inventoryName: 'Schutzkleidung',
    holderName: 'Lena Berger',
    markedByName: 'Jonas Weber',
} as unknown as DamagedPiece

/** The station's damaged pieces stand in one list, each leading to its piece. */
describe('DamagedView', () => {
    it('offers a replacement for a piece of an inventory of copies and shows how far an order has come', async () => {
        session.procures = true
        listInventories.mockResolvedValue([{id: 3, homogeneous: true}, {id: 4, homogeneous: false}])
        listOpen.mockResolvedValue([])
        listDamaged.mockResolvedValue([
            {...PIECE, item: {...PIECE.item, id: 7, inventoryId: 3}, replacement: null, replacementId: null, movementId: null},
            {...PIECE, item: {...PIECE.item, id: 8, inventoryId: 3}, replacement: 'ORDERED', replacementId: 4, movementId: null},
            {...PIECE, item: {...PIECE.item, id: 9, inventoryId: 4}, replacement: null, replacementId: null, movementId: null},
        ])
        const view = await mountSuspended(DamagedView)
        await flushPromises()

        expect(view.findAll('[data-testid="replacement-procure"]')).toHaveLength(1)
        expect(view.find('[data-testid="replacement-stage"]').text()).toBe('Ersatz bestellt')
        session.procures = false
    })

    it('lists each damaged piece with its inventory, holder, note and who marked it', async () => {
        listDamaged.mockResolvedValue([PIECE])
        const view = await mountSuspended(DamagedView)
        await flushPromises()

        const text = view.text()
        for (const expected of ['Einsatzjacke', 'J-7', 'Schutzkleidung', 'Lena Berger', 'Reißverschluss gerissen', 'Jonas Weber']) {
            expect(text).toContain(expected)
        }
        expect(view.find('a[href$="/station/inventory/item/7"]').exists()).toBe(true)
    })
})

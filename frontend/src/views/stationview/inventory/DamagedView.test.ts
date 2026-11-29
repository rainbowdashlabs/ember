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
vi.mock('@/api', () => ({inventory: {listDamaged: () => listDamaged()}}))

const PIECE = {
    item: {id: 7, name: 'Einsatzjacke', internalId: 'J-7', defectAt: '2026-11-12T08:00:00Z', defectNote: 'Reißverschluss gerissen'},
    inventoryName: 'Schutzkleidung',
    holderName: 'Lena Berger',
    markedByName: 'Jonas Weber',
} as unknown as DamagedPiece

/** The station's damaged pieces stand in one list, each leading to its piece. */
describe('DamagedView', () => {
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

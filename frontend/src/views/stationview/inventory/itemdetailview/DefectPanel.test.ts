/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {InventoryItem} from '@/api/generated/schema'
import ErrorButton from '@/components/button/ErrorButton.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import DefectPanel from './DefectPanel.vue'

const markDamaged = vi.fn()
const markRepaired = vi.fn()
vi.mock('@/api', () => ({inventory: {
    markDamaged: (...args: unknown[]) => markDamaged(...args),
    markRepaired: (...args: unknown[]) => markRepaired(...args),
}}))

function piece(values: Partial<InventoryItem> = {}): InventoryItem {
    return {
        id: 7, inventoryId: 1, internalId: 'J-1', name: 'Jacke', sizeId: 3, artId: null, metadata: {fields: {}},
        assignedTo: 4, lostAt: null, lostNote: null, lostNoteBy: null, ownerKind: 'STATION', ownerClusterId: null,
        ownerStationId: null, loanRequestItemId: null, custody: 'WITH_MEMBER', custodyStationId: 1,
        custodyPartnerStationId: null, custodyMovementId: null, containerId: null, description: '', pictureKey: null,
        defectAt: null, defectNote: null, defectBy: null, ...values,
    } as InventoryItem
}

function panel(item: InventoryItem) {
    return mount(DefectPanel, {props: {item, members: [{id: 9, name: 'Jonas Weber'}], mayGiveUp: true, onMovement: false}})
}

/** A piece is marked damaged with a note, the swap it starts is pointed out, and it is marked repaired. */
describe('DefectPanel', () => {
    beforeEach(() => {
        markDamaged.mockReset()
        markRepaired.mockReset().mockResolvedValue(piece())
    })

    it('marks a piece damaged with the note written and points out the swap it started', async () => {
        markDamaged.mockResolvedValue({item: piece({defectAt: '2026-11-29T10:00:00Z'}), movementId: 12})
        const view = panel(piece())

        await view.get('[data-testid="item-defect-mark"]').trigger('click')
        await view.findComponent(TextAreaInput).vm.$emit('update:modelValue', 'Riss am Ärmel')
        await view.findAllComponents(ErrorButton).at(-1)!.trigger('click')
        await flushPromises()

        expect(markDamaged).toHaveBeenCalledWith(7, 'Riss am Ärmel')
        expect(view.emitted('changed')).toHaveLength(1)
        expect(view.find('[data-testid="item-defect-swap"]').exists()).toBe(true)
    })

    it('shows a damaged piece with its note and who marked it, and marks it repaired or beyond repair', async () => {
        const view = panel(piece({defectAt: '2026-11-20T10:00:00Z', defectNote: 'Reißverschluss', defectBy: 9}))

        expect(view.find('[data-testid="item-defect-badge"]').exists()).toBe(true)
        expect(view.get('[data-testid="item-defect-note"]').text()).toBe('Reißverschluss')
        expect(view.text()).toContain('Jonas Weber')

        await view.get('[data-testid="item-defect-repaired"]').trigger('click')
        await flushPromises()
        expect(markRepaired).toHaveBeenCalledWith(7)

        await view.get('[data-testid="item-defect-beyond"]').trigger('click')
        expect(view.emitted('beyondRepair')).toHaveLength(1)
    })

    it('leaves giving up to the movement that carries the piece', () => {
        const view = mount(DefectPanel, {props: {
            item: piece({defectAt: '2026-11-20T10:00:00Z'}), members: [], mayGiveUp: false, onMovement: true,
        }})

        expect(view.find('[data-testid="item-defect-beyond"]').exists()).toBe(false)
        expect(view.find('[data-testid="item-defect-on-movement"]').exists()).toBe(true)
    })

    it('does nothing in preview, as the help centre shows it', async () => {
        const view = mount(DefectPanel, {props: {
            item: piece({defectAt: '2026-11-20T10:00:00Z'}), members: [], mayGiveUp: true, onMovement: false, preview: true,
        }})

        await view.get('[data-testid="item-defect-repaired"]').trigger('click')
        await view.get('[data-testid="item-defect-beyond"]').trigger('click')
        await flushPromises()

        expect(markRepaired).not.toHaveBeenCalled()
        expect(view.emitted('beyondRepair')).toBeUndefined()
    })
})

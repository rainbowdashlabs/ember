/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {InventoryFieldDefinition} from './generated/schema'
import {fieldBooleanLabels, listItemFieldsForKind, listNewPieceFields} from './inventoryFields'

const client = vi.hoisted(() => ({
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
}))

vi.mock('./client', () => ({default: client}))

function field(key: string, level: {artId?: number; itemId?: number} = {}): InventoryFieldDefinition {
    return {
        id: key.length,
        inventoryId: 1,
        artId: level.artId ?? null,
        itemId: level.itemId ?? null,
        key,
        label: key,
        fieldType: 'TEXT',
        required: false,
        sortOrder: 0,
        config: {kind: 'TEXT', multiline: false, maxLength: 200},
        sharedInLending: false,
    } as InventoryFieldDefinition
}

const PIECE = {id: 5, inventoryId: 1, artId: 3}

/** The fields a form lays out for the kind chosen in it, for a piece that exists and for a new one. */
describe('fields for a chosen kind', () => {
    beforeEach(() => client.get.mockReset())

    it('reads the piece as it is under its own kind', async () => {
        client.get.mockResolvedValue({data: [field('note')]})

        await listItemFieldsForKind(PIECE, 3)

        expect(client.get).toHaveBeenCalledWith('/inventory-items/5/fields')
    })

    it('asks for the piece laid out under another kind', async () => {
        client.get.mockResolvedValue({data: [field('band', {artId: 4})]})

        const fields = await listItemFieldsForKind(PIECE, 4)

        expect(client.get).toHaveBeenCalledWith('/inventory-items/5/fields', {params: {artId: 4}})
        expect(fields.map(f => f.key)).toEqual(['band'])
    })

    it('asks for the piece laid out without a kind', async () => {
        client.get.mockResolvedValue({data: [field('note'), field('plate', {itemId: 5})]})

        const fields = await listItemFieldsForKind(PIECE, null)

        expect(client.get).toHaveBeenCalledWith('/inventory-items/5/fields', {params: {noKind: true}})
        expect(fields.map(f => f.key)).toEqual(['note', 'plate'])
    })

    it('reads a piece without a kind as it is when no kind is chosen', async () => {
        client.get.mockResolvedValue({data: []})

        await listItemFieldsForKind({id: 6, inventoryId: 1, artId: null}, null)

        expect(client.get).toHaveBeenCalledWith('/inventory-items/6/fields')
    })

    it('asks for the fields of a new piece with and without a kind', async () => {
        client.get.mockResolvedValue({data: []})

        await listNewPieceFields(1, 4)
        await listNewPieceFields(1, null)

        expect(client.get).toHaveBeenNthCalledWith(1, '/inventories/1/fields/resolved', {params: {artId: 4}})
        expect(client.get).toHaveBeenNthCalledWith(2, '/inventories/1/fields/resolved', {params: {}})
    })
})

/** What a yes/no field calls a yes and a no. */
describe('fieldBooleanLabels', () => {
    const t = (key: string) => (key === 'common.yes' ? 'Ja' : 'Nein')

    it('takes the station words where the field keeps the starting ones or none', () => {
        expect(fieldBooleanLabels({kind: 'BOOLEAN', trueLabel: 'Yes', falseLabel: 'No'}, t)).toEqual({yes: 'Ja', no: 'Nein'})
        expect(fieldBooleanLabels({kind: 'BOOLEAN', trueLabel: ' ', falseLabel: ''}, t)).toEqual({yes: 'Ja', no: 'Nein'})
    })

    it('keeps the words a field defines for itself', () => {
        expect(fieldBooleanLabels({kind: 'BOOLEAN', trueLabel: 'drin', falseLabel: 'draußen'}, t))
            .toEqual({yes: 'drin', no: 'draußen'})
    })
})

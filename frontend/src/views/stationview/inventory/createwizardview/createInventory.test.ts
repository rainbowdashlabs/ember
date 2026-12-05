/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {FieldType} from '@/api/generated/schema'
import {newFieldDraft} from '@/components/inventory/fields/drafts'
import {createInventoryFromAnswers} from './createInventory'
import {applyExample, initialInventoryAnswers, InventoryExamples} from './inventoryWizard'

const client = vi.hoisted(() => ({get: vi.fn(), post: vi.fn(), put: vi.fn(), patch: vi.fn(), delete: vi.fn()}))
vi.mock('@/api/client', () => ({default: client}))

const field = (label: string) => ({...newFieldDraft({artId: null, itemId: null}, 0), key: label.toLowerCase(), label, fieldType: FieldType.TEXT})

/** What was posted where, in order. */
function posted(): [string, unknown][] {
    return client.post.mock.calls.map(([path, body]) => [path as string, body])
}

function postedTo(path: string): unknown[] {
    return posted().filter(([at]) => at === path).map(([, body]) => body)
}

/** A new inventory is created first and its parts after it, with a failing part returned rather than thrown. */
describe('createInventoryFromAnswers', () => {
    beforeEach(() => {
        client.post.mockReset()
        client.post.mockImplementation((path: string, body: {position?: number}) => {
            if (path === '/inventories') return Promise.resolve({data: {id: 7}})
            if (path === '/inventories/7/arts') return Promise.resolve({data: {id: 100 + (body.position ?? 0) / 10}})
            return Promise.resolve({data: {}})
        })
    })

    it('creates clothing with its sizes, fields and requirements, in that order', async () => {
        const answers = {
            ...applyExample(initialInventoryAnswers(), InventoryExamples.CLOTHING),
            name: ' Jacken ',
            sizes: ['M', 'L'],
            fields: [field('Seriennummer')],
            requirements: [{targetType: 'userType' as const, userType: 'MEMBER', groupId: '', stationGroupId: '', quantity: 2}],
        }

        const result = await createInventoryFromAnswers(answers)

        expect(result).toEqual({inventoryId: 7, failedPart: null, error: null})
        expect(posted().map(([path]) => path)).toEqual([
            '/inventories', '/inventories/7/sizes', '/inventories/7/sizes', '/inventories/7/fields', '/inventory-requirements',
        ])
        expect(postedTo('/inventories')).toEqual([expect.objectContaining({name: 'Jacken', hasSizes: true, homogeneous: true})])
        expect(postedTo('/inventories/7/sizes')).toEqual([{label: 'M', position: 0, note: ''}, {label: 'L', position: 1, note: ''}])
        expect(postedTo('/inventories/7/fields')).toEqual([expect.objectContaining({artId: null, key: 'seriennummer'})])
        expect(postedTo('/inventory-requirements')).toEqual([expect.objectContaining({inventoryId: 7, quantity: 2, userType: 'MEMBER'})])
    })

    it('creates the kinds of a collection with their own fields, and no sizes or requirements', async () => {
        const answers = {
            ...applyExample(initialInventoryAnswers(), InventoryExamples.SET),
            name: 'Funk',
            sizes: ['M'],
            arts: [
                {name: ' Funkgerät ', note: '', icon: 'radio', color: null, fields: [field('Kennung')]},
                {name: 'Ladestation', note: 'grau', icon: null, color: null, fields: []},
            ],
            requirements: [{targetType: 'userType' as const, userType: 'MEMBER', groupId: '', stationGroupId: '', quantity: 1}],
        }

        await createInventoryFromAnswers(answers)

        expect(postedTo('/inventories')).toEqual([expect.objectContaining({hasSizes: false, homogeneous: false})])
        expect(postedTo('/inventories/7/arts')).toEqual([
            {name: 'Funkgerät', note: '', icon: 'radio', color: null, position: 0},
            {name: 'Ladestation', note: 'grau', icon: null, color: null, position: 10},
        ])
        expect(postedTo('/inventories/7/fields')).toEqual([expect.objectContaining({artId: 100, key: 'kennung'})])
        expect(postedTo('/inventories/7/sizes')).toEqual([])
        expect(postedTo('/inventory-requirements')).toEqual([])
    })

    it('stops at the part that fails and returns it once the inventory exists', async () => {
        const refused = new Error('refused')
        client.post.mockImplementation((path: string) => {
            if (path === '/inventories') return Promise.resolve({data: {id: 7}})
            if (path === '/inventories/7/sizes') return Promise.reject(refused)
            return Promise.resolve({data: {}})
        })
        const answers = {
            ...applyExample(initialInventoryAnswers(), InventoryExamples.CLOTHING),
            name: 'Jacken',
            sizes: ['M'],
            fields: [field('Seriennummer')],
        }

        const result = await createInventoryFromAnswers(answers)

        expect(result).toEqual({inventoryId: 7, failedPart: 'sizes', error: refused})
        expect(postedTo('/inventories/7/fields')).toEqual([])
    })

    it('throws where the inventory itself could not be created', async () => {
        client.post.mockRejectedValue(new Error('down'))

        await expect(createInventoryFromAnswers({...initialInventoryAnswers(), name: 'Jacken'})).rejects.toThrow('down')
        expect(posted()).toHaveLength(1)
    })
})

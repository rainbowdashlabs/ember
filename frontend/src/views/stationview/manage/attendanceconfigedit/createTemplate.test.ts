/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {FieldType, StationUserType} from '@/api/generated/schema'
import {createTemplateWithParts} from './createTemplate'

const client = vi.hoisted(() => ({get: vi.fn(), post: vi.fn(), put: vi.fn(), patch: vi.fn(), delete: vi.fn()}))
vi.mock('@/api/client', () => ({default: client}))

const field = {name: 'Thema', fieldType: FieldType.TEXT, config: {required: false, autoAttend: false, defaultValue: null, groupId: null, options: null, width: null}, position: 0}
const rule = {label: 'Ausbilder', preparationMinutes: 30, followUpMinutes: 0, audience: {userTypes: [], groupIds: [3], tagIds: [], memberIds: [], mode: 'OR' as const}}

/** A template is created first and its parts after it, with a failing part returned rather than thrown. */
describe('createTemplateWithParts', () => {
    beforeEach(() => {
        Object.values(client).forEach(call => call.mockReset())
        client.post.mockImplementation((path: string) => Promise.resolve({data: path === '/attendance/templates' ? {id: 5} : []}))
        client.put.mockResolvedValue({data: []})
    })

    it('writes the template, then its member types, groups, fields and time rules', async () => {
        const result = await createTemplateWithParts({
            name: ' Übungsdienst ',
            userTypes: [StationUserType.MEMBER],
            groups: [{groupId: 3, position: 0}],
            fields: [field],
            timeRules: [rule],
        })

        expect(result).toEqual({templateId: 5, failedPart: null, error: null})
        expect(client.post).toHaveBeenNthCalledWith(1, '/attendance/templates', {name: 'Übungsdienst'})
        expect(client.post).toHaveBeenCalledWith('/attendance/templates/5/fields', field)
        expect(client.put.mock.calls.map(([path]) => path)).toEqual([
            '/attendance/templates/5/user-types', '/attendance/templates/5/groups', '/attendance/templates/5/time-rules',
        ])
    })

    it('writes nothing for parts that are empty', async () => {
        await createTemplateWithParts({name: 'Leer', userTypes: [], groups: [], fields: [], timeRules: []})

        expect(client.post).toHaveBeenCalledTimes(1)
        expect(client.put).not.toHaveBeenCalled()
    })

    it('stops at the part that fails and returns it once the template exists', async () => {
        const refused = new Error('refused')
        client.put.mockImplementation((path: string) => (path.endsWith('/groups') ? Promise.reject(refused) : Promise.resolve({data: []})))

        const result = await createTemplateWithParts({
            name: 'Dienst', userTypes: [StationUserType.MEMBER], groups: [{groupId: 3, position: 0}], fields: [field], timeRules: [],
        })

        expect(result).toEqual({templateId: 5, failedPart: 'groups', error: refused})
        expect(client.post).toHaveBeenCalledTimes(1)
    })

    it('throws where the template itself could not be created', async () => {
        client.post.mockRejectedValue(new Error('down'))

        await expect(createTemplateWithParts({name: 'Dienst', userTypes: [], groups: [], fields: [], timeRules: []})).rejects.toThrow('down')
    })
})

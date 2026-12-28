/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Page} from '@playwright/test'
import {expect, freshStepUpProof} from './auth'
import {unique} from './unique'

const EVERY_KIND = ['MEMBER', 'TEAM', 'GUARDIAN', 'MANAGER']

/** A read-only text field asked of every kind of member. */
export async function askReadonlyField(page: Page, headers: Record<string, string>, name: string): Promise<number> {
    const created = await page.request.post('/api/v1/profile-fields', {
        headers,
        data: {name, fieldType: 'TEXT', readonly: true, config: {}},
    })
    expect(created.ok(), `the station asked "${name}" (${await created.text()})`).toBeTruthy()
    const fieldId = (await created.json()).id as number
    for (const role of EVERY_KIND) {
        const assigned = await page.request.put(`/api/v1/profile-fields/${fieldId}/assignments`, {
            headers,
            data: {role, position: 0},
        })
        expect(assigned.ok(), `and put it to ${role} (${await assigned.text()})`).toBeTruthy()
    }
    return fieldId
}

/** A group of the story's own holding one member right, with the caretaker in it, looking after the field with editing. */
export async function caringGroup(
    page: Page, headers: Record<string, string>, right: string, caretakerId: number, fieldId: number,
): Promise<number> {
    const group = await page.request.post('/api/v1/groups', {headers, data: {name: unique('Betreuung')}})
    expect(group.ok(), `the story keeps a group of its own (${await group.text()})`).toBeTruthy()
    const groupId = (await group.json()).id as number

    const joined = await page.request.put(`/api/v1/groups/${groupId}/members`, {
        headers,
        data: {memberIds: [caretakerId], move: false},
    })
    expect(joined.ok(), `the caretaker joins it (${await joined.text()})`).toBeTruthy()

    const permissions = await page.request.get('/api/v1/permissions', {headers}).then(r => r.json()) as
        {id: number; permission: string}[]
    const granted = permissions.find(entry => entry.permission === right)
    expect(granted, `the station offers ${right}`).toBeTruthy()
    await freshStepUpProof(page)
    const given = await page.request.put(`/api/v1/groups/${groupId}/permissions`, {
        headers,
        data: {permissionIds: [granted!.id]},
    })
    expect(given.ok(), `the group may ${right} (${await given.text()})`).toBeTruthy()

    const cared = await page.request.put(`/api/v1/profile-fields/${fieldId}/caretakers`, {
        headers,
        data: {caretakers: [{groupId, access: 'EDIT'}]},
    })
    expect(cared.ok(), `the group looks after the field with editing (${await cared.text()})`).toBeTruthy()
    return groupId
}

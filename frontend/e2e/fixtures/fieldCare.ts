/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Page} from '@playwright/test'
import {expect} from './auth'
import {groupHolding} from './groupHolding'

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
    const groupId = await groupHolding(page, headers, right, caretakerId)
    const cared = await page.request.put(`/api/v1/profile-fields/${fieldId}/caretakers`, {
        headers,
        data: {caretakers: [{groupId, access: 'EDIT'}]},
    })
    expect(cared.ok(), `the group looks after the field with editing (${await cared.text()})`).toBeTruthy()
    return groupId
}

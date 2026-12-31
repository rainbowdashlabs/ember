/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Page} from '@playwright/test'
import {expect, freshStepUpProof} from './auth'
import {unique} from './unique'

/**
 * A group of the story's own holding one right, with one member in it, which is how a story gives somebody exactly
 * that right and nobody another story acts as.
 *
 * @param page     a page signed in as somebody who may manage groups and holds the right
 * @param headers  that page's headers
 * @param right    the station permission the group grants
 * @param memberId who joins the group
 * @returns the group's id, for the story to remove it
 */
export async function groupHolding(
    page: Page, headers: Record<string, string>, right: string, memberId: number,
): Promise<number> {
    const group = await page.request.post('/api/v1/groups', {headers, data: {name: unique('Betreuung')}})
    expect(group.ok(), `the story keeps a group of its own (${await group.text()})`).toBeTruthy()
    const groupId = (await group.json()).id as number

    const joined = await page.request.put(`/api/v1/groups/${groupId}/members`, {
        headers,
        data: {memberIds: [memberId], move: false},
    })
    expect(joined.ok(), `the member joins it (${await joined.text()})`).toBeTruthy()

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
    return groupId
}

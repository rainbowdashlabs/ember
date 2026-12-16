/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Page} from '@playwright/test'
import {test, expect, apiHeaders, freshStepUpProof, pageAsThrowaway, stationOf} from './fixtures/auth'
import {ownMember} from './fixtures/ownMember'
import {unique} from './fixtures/unique'

/**
 * Somebody whose group looks after a read-only field reads it on the member's page and changes it through the
 * edit button, which opens nothing but that field.
 *
 * <p>The caretaker is a member of the story's own, so the group and the right it hands out reach nobody another
 * story is acting as. Once with the right to list members and once with the right to read them, since the two
 * show the member's page differently.
 */

const EVERY_KIND = ['MEMBER', 'TEAM', 'GUARDIAN', 'MANAGER']

/** A read-only text field asked of every kind of member. */
async function askReadonlyField(page: Page, headers: Record<string, string>, name: string): Promise<number> {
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
async function caringGroup(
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

test.describe('Caretakers edit their fields through the edit button', () => {
    for (const right of ['MEMBER_LIST', 'MEMBER_READ']) {
        test(`with ${right}, the member's page stays read-only and the edit view opens only the cared field`,
            async ({browser, request, managerPage}) => {
                const headers = await apiHeaders(managerPage)
                const name = unique('Leistungsspange')
                const fieldId = await askReadonlyField(managerPage, headers, name)
                const caretaker = await ownMember(managerPage, 'Betreuerin')
                const member = await ownMember(managerPage, 'Betreut')
                const groupId = await caringGroup(managerPage, headers, right, caretaker.memberId, fieldId)
                await managerPage.goto('/org/members/list')
                const stationId = await stationOf(managerPage) ?? undefined
                const page = await pageAsThrowaway(browser, request, [], {email: caretaker.email, stationId})

                try {
                    await page.goto(`/org/members/detail/${member.memberId}`)
                    await expect(page.getByTestId('member-edit')).toBeVisible({timeout: 15000})
                    const shown = page.locator(`[data-field="${name}"]`)
                    await expect(shown).toBeVisible()
                    await expect(shown.locator('input')).toHaveCount(0)

                    await page.getByTestId('member-edit').click()
                    await expect(page).toHaveURL(new RegExp(`/org/members/edit/${member.memberId}`))
                    const edit = page.getByTestId('cared-edit')
                    await expect(edit.locator('[data-field]')).toHaveCount(1, {timeout: 15000})
                    await edit.locator(`[data-field="${name}"] input`).fill('Bronze 2026')
                    const saved = page.waitForResponse(response => response.request().method() === 'PUT'
                        && response.url().endsWith(`/station-members/${member.memberId}/profile`))
                    await page.getByTestId('cared-save').click()
                    expect((await saved).ok(), 'the answer is saved').toBeTruthy()

                    await page.goto(`/org/members/detail/${member.memberId}`)
                    await expect(shown).toContainText('Bronze 2026', {timeout: 15000})
                } finally {
                    await page.context().close()
                    await managerPage.request.delete(`/api/v1/groups/${groupId}`, {headers})
                    await managerPage.request.delete(`/api/v1/profile-fields/${fieldId}`, {headers})
                }
            })
    }
})

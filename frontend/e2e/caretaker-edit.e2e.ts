/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders, pageAsThrowaway, stationOf} from './fixtures/auth'
import {askReadonlyField, caringGroup} from './fixtures/fieldCare'
import {ownMember} from './fixtures/ownMember'
import {unique} from './fixtures/unique'

/**
 * Somebody whose group looks after a read-only field reads it on the member's page and changes it through the
 * edit button, which opens that field for writing and shows the others they may read locked.
 *
 * <p>The caretaker is a member of the story's own, so the group and the right it hands out reach nobody another
 * story is acting as. Once with the right to list members and once with the right to read them, since the two
 * show the member's page differently.
 */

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
                    await page.goto('/org/members/list')
                    const editLinkOf = (memberId: number) => page.getByTestId('member-table')
                        .locator(`a[href*="/org/members/edit/${memberId}"]`)
                    await expect(editLinkOf(member.memberId)).toBeVisible({timeout: 15000})
                    await expect(editLinkOf(caretaker.memberId)).toHaveCount(0)

                    await page.goto(`/org/members/detail/${member.memberId}`)
                    await expect(page.getByTestId('member-edit')).toBeVisible({timeout: 15000})
                    const shown = page.locator(`[data-field="${name}"]`)
                    await expect(shown).toBeVisible()
                    await expect(shown.locator('input')).toHaveCount(0)

                    await page.getByTestId('member-edit').click()
                    await expect(page).toHaveURL(new RegExp(`/org/members/edit/${member.memberId}`))
                    const edit = page.getByTestId('cared-edit')
                    const cared = edit.locator(`[data-field="${name}"] input`)
                    await expect(cared).toBeEnabled({timeout: 15000})
                    if (right === 'MEMBER_LIST') {
                        await expect(edit.locator('[data-field]')).toHaveCount(1)
                    } else {
                        await expect(edit.locator('[data-field]').nth(1)).toBeVisible()
                        await expect(edit.locator('[data-field] input:enabled')).toHaveCount(1)
                    }
                    await cared.fill('Bronze 2026')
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

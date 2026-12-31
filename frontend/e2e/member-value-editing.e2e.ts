/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Locator, Page} from '@playwright/test'
import {test, expect, apiHeaders, pageAsThrowaway, stationOf} from './fixtures/auth'
import {askReadonlyField, caringGroup} from './fixtures/fieldCare'
import {ownMember, type OwnMember} from './fixtures/ownMember'
import {unique} from './fixtures/unique'

/**
 * Editing the answers of many members in the member list.
 *
 * <p>Every story asks a field of its own and fills it for members of its own, so no answer another story reads
 * changes. The search narrows the list to them, by the word their names share.
 */

/** The box of one member's answer while the list is edited. */
function boxOf(page: Page, field: string, member: OwnMember): Locator {
    return page.getByLabel(new RegExp(`^${field} von .*${member.surname}`))
}

async function save(page: Page) {
    const saved = page.waitForResponse(response => response.request().method() === 'PUT'
        && response.url().endsWith('/api/v1/member-profiles'))
    await page.getByTestId('value-edit-save').click()
    expect((await saved).ok(), 'the values are saved').toBeTruthy()
}

async function searchList(page: Page, search: string) {
    await page.getByPlaceholder('Suchen...').first().fill(search)
}

async function openEditing(page: Page, search: string) {
    await page.goto('/org/members/list')
    await searchList(page, search)
    await page.getByTestId('value-edit-start').click({timeout: 15000})
    await expect(page.getByTestId('value-edit-bar')).toBeVisible()
}

test.describe('Editing the values of many members', () => {
    test('a caretaker sets one value for several members and reaches only the cared field',
        async ({browser, request, managerPage}, testInfo) => {
            test.skip(testInfo.project.name === 'mobile', 'Rows are ticked in the table only')
            const headers = await apiHeaders(managerPage)
            const field = unique('Leistungsspange')
            const label = unique('Gruppe')
            const fieldId = await askReadonlyField(managerPage, headers, field)
            const caretaker = await ownMember(managerPage, 'Betreuerin')
            const first = await ownMember(managerPage, label)
            const second = await ownMember(managerPage, label)
            const groupId = await caringGroup(managerPage, headers, 'MEMBER_LIST', caretaker.memberId, fieldId)
            await managerPage.goto('/org/members/list')
            const stationId = await stationOf(managerPage) ?? undefined
            const page = await pageAsThrowaway(browser, request, [], {email: caretaker.email, stationId})

            try {
                await openEditing(page, label)
                await expect(page.getByTestId('member-row')).toHaveCount(2)
                await page.getByTestId('member-select-all').check()
                await page.getByTestId('value-set-open').click()
                await expect(page.getByTestId('value-set-field').locator('option')).toHaveText([field])
                await page.getByTestId('value-set-value').fill('Bronze')
                await page.getByTestId('value-set-submit').click()
                await expect(boxOf(page, field, first)).toHaveValue('Bronze')
                await expect(boxOf(page, field, second)).toHaveValue('Bronze')

                await save(page)
                await page.getByTestId('value-edit-done').click()

                await expect(page.getByTestId('member-row').filter({hasText: 'Bronze'})).toHaveCount(2)
                await page.reload()
                await searchList(page, label)
                await expect(page.getByTestId('member-row').filter({hasText: 'Bronze'})).toHaveCount(2)
            } finally {
                await page.context().close()
                await managerPage.request.delete(`/api/v1/groups/${groupId}`, {headers})
                await managerPage.request.delete(`/api/v1/profile-fields/${fieldId}`, {headers})
            }
        })

    test('the management types down a column, and a value changed meanwhile is a conflict', async ({managerPage: page}, testInfo) => {
        test.skip(testInfo.project.name === 'mobile', 'Columns are typed down in the table only')
        const headers = await apiHeaders(page)
        const field = unique('Schuhgröße')
        const label = unique('Gruppe')
        const fieldId = await askReadonlyField(page, headers, field)
        const first = await ownMember(page, label)
        const second = await ownMember(page, label)

        try {
            await openEditing(page, label)
            await page.getByRole('button', {name: 'Spalten', exact: true}).click()
            await page.getByRole('checkbox', {name: field}).check()
            await page.keyboard.press('Escape')

            const boxes = page.getByLabel(new RegExp(`^${field} von `))
            await expect(boxes).toHaveCount(2)
            await expect(page.getByTestId('member-table').getByRole('columnheader', {name: 'E-Mail'}),
                'columns nobody writes into make room').toHaveCount(0)
            await boxes.first().fill('38')
            await boxes.first().press('Enter')
            await expect(boxes.nth(1), 'enter leads to the next person').toBeFocused()
            await page.keyboard.type('39')
            await expect(page.getByTestId('value-edit-count')).toContainText('2')

            const topIsFirst = await boxOf(page, field, first).inputValue() === '38'
            const [top, bottom] = topIsFirst ? [first, second] : [second, first]
            const meanwhile = await page.request.put('/api/v1/member-profiles', {
                headers,
                data: {values: [{memberId: top.memberId, fieldId, before: null, value: JSON.stringify('44')}]},
            })
            expect(meanwhile.ok(), `somebody else answers meanwhile (${await meanwhile.text()})`).toBeTruthy()

            await save(page)
            await expect(page.getByTestId('value-problem')).toContainText('44')
            await expect(page.getByTestId('value-edit-problems')).toContainText(top.surname)
            await expect(boxOf(page, field, top), 'what was typed stays').toHaveValue('38')
            await expect(boxOf(page, field, bottom)).toHaveValue('39')

            await save(page)
            await expect(page.getByTestId('value-problem')).toHaveCount(0)
            await expect(page.getByTestId('value-edit-done')).toBeVisible()
        } finally {
            await page.request.delete(`/api/v1/profile-fields/${fieldId}`, {headers})
        }
    })

    test('a phone fills one field in for a list of names, and leaving with changes asks first', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const field = unique('Schwimmabzeichen')
        const label = unique('Gruppe')
        const fieldId = await askReadonlyField(page, headers, field)
        const member = await ownMember(page, label)
        await page.setViewportSize({width: 390, height: 844})

        try {
            await openEditing(page, label)
            await page.getByTestId('value-field').selectOption({label: field})
            await expect(page.getByTestId('value-field-member')).toHaveCount(1)
            await boxOf(page, field, member).fill('Silber')

            await page.getByRole('button', {name: 'Menü öffnen'}).click()
            await page.getByRole('link', {name: 'Gruppen'}).first().click()
            await expect(page.getByText('Die Liste hat ungespeicherte Werte')).toBeVisible()
            await page.keyboard.press('Escape')
            await expect(boxOf(page, field, member), 'staying keeps what was typed').toHaveValue('Silber')

            await save(page)
            await page.getByTestId('value-edit-done').click()
            await expect(page.getByTestId('value-field-list')).toHaveCount(0)
        } finally {
            await page.request.delete(`/api/v1/profile-fields/${fieldId}`, {headers})
        }
    })
})

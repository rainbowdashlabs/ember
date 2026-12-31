/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Page} from '@playwright/test'
import {test, expect, apiHeaders, pageAsThrowaway, stationOf} from './fixtures/auth'
import {askReadonlyField, caringGroup} from './fixtures/fieldCare'
import {ownMember, type OwnMember} from './fixtures/ownMember'
import {unique} from './fixtures/unique'

/**
 * A list that names members only by name fills an answer of theirs, and creates nobody.
 *
 * <p>The name is written the way a spreadsheet often holds it, surname first with a comma, so the row is matched
 * by the parts of the name rather than by an exact spelling. A second row names nobody of the station and is
 * left out, since the import of values never creates a member.
 */
test.describe('Values are read into members the station already has', () => {
    test('the member management fills a field from a list of names', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const field = unique('Groesse')
        const fieldId = await askReadonlyField(page, headers, field)
        const member = await ownMember(page, 'Werteliste')
        const value = unique('XL')

        try {
            await page.goto('/org/members/import')
            await expect(page.getByTestId('mode-values')).toBeVisible()
            await page.goto('/org/members/list')
            await page.getByTestId('value-import-link').click()
            await expect(page).toHaveURL(/\/org\/members\/import-update/)
            await readValues(page, member, field, value, true)

            await expect(page.getByTestId('done-updated')).toContainText('1')
            await expect(page.getByTestId('done-skipped')).toContainText('1')
            await page.goto(`/org/members/detail/${member.memberId}`)
            await expect(page.locator(`[data-field="${field}"]`)).toContainText(value, {timeout: 15000})
        } finally {
            await page.request.delete(`/api/v1/profile-fields/${fieldId}`, {headers})
        }
    })

    test('a caretaker reaches the import from the member list and fills only their field', async ({
        browser, request, managerPage,
    }) => {
        const headers = await apiHeaders(managerPage)
        const field = unique('Abzeichen')
        const fieldId = await askReadonlyField(managerPage, headers, field)
        const caretaker = await ownMember(managerPage, 'Betreuer')
        const member = await ownMember(managerPage, 'Abzeichen')
        const groupId = await caringGroup(managerPage, headers, 'MEMBER_LIST', caretaker.memberId, fieldId)
        await managerPage.goto('/org/members/list')
        const stationId = await stationOf(managerPage) ?? undefined
        const page = await pageAsThrowaway(browser, request, [], {email: caretaker.email, stationId})
        const value = unique('Gold')

        try {
            await page.goto('/org/members/list')
            await page.getByTestId('value-import-link').click()
            await expect(page).toHaveURL(/\/org\/members\/import-update/)
            await readValues(page, member, field, value, false)

            await expect(page.getByTestId('done-updated')).toContainText('1')
            await managerPage.goto(`/org/members/detail/${member.memberId}`)
            await expect(managerPage.locator(`[data-field="${field}"]`)).toContainText(value, {timeout: 15000})
        } finally {
            await page.context().close()
            await managerPage.request.delete(`/api/v1/groups/${groupId}`, {headers})
            await managerPage.request.delete(`/api/v1/profile-fields/${fieldId}`, {headers})
        }
    })

    /**
     * Uploads a list naming the member surname first, plus a row naming nobody, maps the name and the field and
     * runs the import from the preview. Only whoever edits members is offered the join date.
     */
    async function readValues(page: Page, member: OwnMember, field: string, value: string, editsMembers: boolean) {
        const csv = `Name;${field}\n${member.lastName}, ${member.firstName};${value}\n${unique('Niemand')};${value}\n`
        await page.setInputFiles('input[type="file"]',
            {name: 'werte.csv', mimeType: 'text/csv', buffer: Buffer.from(csv, 'utf-8')})
        await page.getByRole('button', {name: 'Weiter'}).click()
        const nameRow = page.locator('[data-testid="mapping-row"][data-column="Name"]').first()
        await expect(nameRow.locator('select').first()).toHaveValue('matchName')
        await expect(nameRow.locator('option', {hasText: 'Beigetreten am'})).toHaveCount(editsMembers ? 1 : 0)
        await page.locator(`[data-testid="mapping-row"][data-column="${field}"]`).first()
            .locator('select').first().selectOption({label: `${field} (Text)`})
        await page.getByRole('button', {name: 'Vorschau'}).click()

        const rows = page.getByTestId('preview-row')
        await expect(rows.first().getByTestId('row-state')).toHaveAttribute('data-state', 'PRESENT')
        await expect(rows.nth(1).getByTestId('row-state')).toHaveAttribute('data-state', 'NEW')
        await page.getByTestId('commit-import').click()
        await expect(page.getByText('Import abgeschlossen')).toBeVisible()
    }
})

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Page} from '@playwright/test'
import {test, expect, apiHeaders} from './fixtures/auth'

/**
 * A member suggests a new answer to a field they may only read, and whoever may change the field decides.
 *
 * <p>The story walks the whole way once: the station switches suggestions on for a read-only field and asks
 * for a document, the member sends a suggestion with the document from their profile, the manager approves it
 * on the changes page, and the member finds it as their answer.
 */

const EVERY_KIND = ['MEMBER', 'TEAM', 'GUARDIAN', 'MANAGER']

/** A read-only text field asked of every kind of member, taking suggestions that need a document. */
async function askSuggestableField(page: Page, name: string): Promise<number> {
    const headers = await apiHeaders(page)
    const created = await page.request.post('/api/v1/profile-fields', {
        headers,
        data: {
            name,
            fieldType: 'TEXT',
            readonly: true,
            config: {
                suggestable: true,
                suggestionDocumentRequired: true,
                suggestionDocumentHint: 'Kopie des neuen Führerscheins',
            },
        },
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

test.describe('Suggested changes to read-only fields', () => {
    test('a member suggests a new answer with a document and the manager approves it', async ({managerPage, memberPage}) => {
        const name = `Führerscheinklassen ${test.info().workerIndex}-${Date.now()}`
        const fieldId = await askSuggestableField(managerPage, name)

        try {
            await memberPage.goto('/org/profile')
            const field = memberPage.locator(`[data-field="${name}"]`)
            await field.getByTestId('field-suggestion-offer').click({timeout: 15000})

            const dialog = memberPage.getByTestId('suggest-field-modal')
            await expect(dialog.getByTestId('suggest-field-hint')).toHaveText('Kopie des neuen Führerscheins')
            await dialog.getByTestId('suggest-field-value').fill('B, BE, C1')
            await expect(dialog.getByTestId('suggest-field-send'), 'the document is still missing').toBeDisabled()
            await dialog.locator('input[type="file"]').setInputFiles({
                name: 'fuehrerschein.pdf',
                mimeType: 'application/pdf',
                buffer: Buffer.from('%PDF-1.4\n%%EOF\n'),
            })
            await dialog.getByTestId('suggest-field-send').click()

            await expect(field.getByTestId('field-suggestion-open')).toContainText('B, BE, C1', {timeout: 15000})

            await managerPage.goto('/org/members/changes')
            const row = managerPage.getByTestId('field-suggestion-row').filter({hasText: name})
            await expect(row).toContainText('B, BE, C1', {timeout: 15000})
            await row.getByTestId('approve-suggestion').click()
            await expect(row).toHaveCount(0, {timeout: 15000})

            await memberPage.reload()
            await expect(field.locator('input')).toHaveValue('B, BE, C1', {timeout: 15000})
            await expect(field.getByTestId('field-suggestion-open')).toHaveCount(0)
        } finally {
            await managerPage.request.delete(`/api/v1/profile-fields/${fieldId}`, {headers: await apiHeaders(managerPage)})
        }
    })
})

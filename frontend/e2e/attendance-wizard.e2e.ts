/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders} from './fixtures/auth'

/** One attendance template with everything the editor reads of it. */
interface TemplateDetail {
    id: number
    name: string
    userTypes: string[]
    fields: {name: string, fieldType: string, config: {autoAttend: boolean}}[]
}

test.describe('Creating an attendance template with the wizard', () => {
    /**
     * A template whose sheets list the members, record a topic and who led the session, and credit a group
     * with preparation time: all of it asked step by step and created at the end, after which the
     * template's editor opens.
     */
    test('a template is created with its member types, two fields and a time rule', async ({managerPage: page}) => {
        const name = `Wizarddienst ${Date.now()}`
        await page.goto('/station/attendance/config')
        await page.getByTestId('attendance-template-wizard').click()
        await expect(page).toHaveURL(/\/station\/attendance\/config\/wizard/)

        const next = () => page.getByTestId('wizard-next').click()
        const title = page.getByTestId('wizard-step-title')

        await page.getByTestId('attendance-template-name').fill(name)
        await next()
        await expect(title).toHaveText('Wer steht auf der Liste?')
        await page.getByTestId('attendance-template-type-MEMBER').check()
        await next()

        await page.getByTestId('attendance-field-preset-TEXT').click()
        await page.getByTestId('attendance-field-preset-MEMBER').click()
        await next()

        await expect(title).toHaveText('Wer bekommt Zeit für Vor- und Nachbereitung?')
        await page.getByTestId('time-rule-add').click()
        const rule = page.getByTestId('time-rule')
        await rule.getByRole('textbox').first().fill('Ausbilder')
        await rule.locator('input[type="number"]').first().fill('30')
        await rule.getByTestId('restriction-groups').getByRole('button').first().click()
        await page.getByRole('option').first().click()
        await page.keyboard.press('Escape')
        await next()

        await expect(title).toHaveText('Alles richtig?')
        await expect(page.getByTestId('wizard-summary-fields')).toContainText('Thema, Leitung')
        await page.getByTestId('wizard-finish').click()

        await expect(page).toHaveURL(/\/station\/attendance\/config\/edit\/\d+/)
        await expect(page.getByTestId('wizard-created-notice')).toBeVisible()
        await expect(page).not.toHaveURL(/created=1/)

        const id = Number(/edit\/(\d+)/.exec(page.url())?.[1])
        const headers = await apiHeaders(page)
        const detail: TemplateDetail = await page.request.get(`/api/v1/attendance/templates/${id}`, {headers}).then(r => r.json())
        expect(detail.name).toBe(name)
        expect(detail.userTypes).toEqual(['MEMBER'])
        expect(detail.fields.map(field => [field.name, field.fieldType, field.config.autoAttend]))
            .toEqual([['Thema', 'TEXT', false], ['Leitung', 'MEMBER', true]])

        const rules: {label: string, preparationMinutes: number, audience: {groupIds: number[]}}[] = await page.request
            .get(`/api/v1/attendance/templates/${id}/time-rules`, {headers}).then(r => r.json())
        expect(rules.map(entry => [entry.label, entry.preparationMinutes, entry.audience.groupIds.length]))
            .toEqual([['Ausbilder', 30, 1]])

        await page.request.delete(`/api/v1/attendance/templates/${id}`, {headers})
    })
})

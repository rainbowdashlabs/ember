/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders} from './fixtures/auth'
import {unique} from './fixtures/unique'

test.describe('Creating a form with the wizard', () => {
    /**
     * A form for members asked step by step: its title and one text question. It is created at the end
     * with that question, and the builder opens with the note that everything can be changed there.
     */
    test('a members\' form is created with its question and the builder opens', async ({managerPage: page}) => {
        const title = unique('Wizardabfrage')
        await page.goto('/station/forms')
        await page.getByTestId('form-wizard-open').click()
        await expect(page).toHaveURL(/\/station\/forms\/wizard/)

        const next = () => page.getByTestId('wizard-next').click()
        const stepTitle = page.getByTestId('wizard-step-title')

        await expect(stepTitle).toHaveText('Wofür ist das Formular?')
        await page.getByTestId('form-wizard-purpose-INTERNAL').click()
        await next()
        await page.getByPlaceholder('Titel', {exact: true}).fill(title)
        await next()

        await expect(stepTitle).toHaveText('Was wird gefragt?')
        await page.getByTestId('add-question').click()
        await page.locator('button', {hasText: /^\s*Text\s*$/}).first().click()
        await page.getByTestId('question-tile').locator('input[type="text"]').first().fill('Welche Größe trägst du?')
        await next()
        await next()

        await expect(stepTitle).toHaveText('Alles richtig?')
        await page.getByTestId('wizard-finish').click()

        await expect(page).toHaveURL(/\/station\/forms\/\d+\/edit/)
        await expect(page.getByTestId('wizard-created-notice')).toBeVisible()

        const id = Number(/forms\/(\d+)\/edit/.exec(page.url())?.[1])
        const headers = await apiHeaders(page)
        const form = await page.request.get(`/api/v1/forms/${id}`, {headers}).then(r => r.json())
        expect(form.title).toBe(title)
        const questions: {title: string}[] = await page.request.get(`/api/v1/forms/${id}/questions`, {headers}).then(r => r.json())
        expect(questions.map(question => question.title)).toEqual(['Welche Größe trägst du?'])

        await page.request.delete(`/api/v1/forms/${id}`, {headers})
    })
})

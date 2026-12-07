/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders} from './fixtures/auth'
import {fillMoment, momentFields} from './fixtures/moment'
import {stationDayAhead} from './fixtures/stationDay'
import {unique} from './fixtures/unique'

test.describe('Creating an appointment with the wizard', () => {
    /**
     * A single appointment asked step by step: what and when, where people meet with the place filled
     * in, and a sign-up with places. It is created at the end with its meeting point and sign-up, and its editor opens.
     */
    test('an appointment is created with a meeting point and a sign-up with places', async ({managerPage: page}) => {
        const name = unique('Wizardübung')
        await page.goto('/station/events')
        await page.getByTestId('events-create').click()
        await page.getByTestId('create-option-event').click()
        await page.getByTestId('create-way-wizard').click()
        await expect(page).toHaveURL(/\/station\/events\/wizard/)

        const next = () => page.getByTestId('wizard-next').click()
        const title = page.getByTestId('wizard-step-title')

        await expect(title).toBeVisible()
        if (await title.textContent() === 'Womit beginnen?') {
            await page.getByTestId('event-wizard-template-none').click()
            await next()
        }

        await expect(title).toHaveText('Was findet wann statt?')
        await page.getByTestId('event-name').fill(name)
        const day = stationDayAhead(9)
        const times = momentFields(page)
        await fillMoment(times.first(), `${day}T19:00`)
        await fillMoment(times.nth(1), `${day}T21:00`)
        await next()

        await expect(title).toHaveText('Wie wird die Anwesenheit erfasst?')
        await next()

        await expect(title).toHaveText('Wo findet der Termin statt?')
        await page.getByTestId('event-place-fields').getByRole('button', {name: /Treffpunkt/}).click()
        const places = page.getByTestId('event-place-fields')
        await places.getByTestId('event-field-row-value').locator('xpath=self::input | .//input').first().fill('Gerätehaus Nord')
        await expect(places.getByTestId('event-field-row-place'), 'a filled place offers its pin on the map').toBeVisible()
        await next()
        await next()

        await expect(title).toHaveText('Melden sich Mitglieder an?')
        await page.getByTestId('event-requires-registration').click()
        await page.getByTestId('event-registration-limit').fill('12')
        await next()
        await next()
        while (await title.textContent() !== 'Alles richtig?') await next()

        await expect(page.getByTestId('wizard-summary-what')).toContainText(name)
        await page.getByTestId('wizard-finish').click()

        await expect(page).toHaveURL(/\/station\/events\/\d+\/edit/)
        await expect(page.getByTestId('wizard-created-notice')).toBeVisible()

        const id = Number(/events\/(\d+)\/edit/.exec(page.url())?.[1])
        const headers = await apiHeaders(page)
        const event = await page.request.get(`/api/v1/events/${id}`, {headers}).then(r => r.json())
        expect(event.name).toBe(name)
        expect(event.requiresRegistration).toBe(true)
        expect(event.registrationLimit).toBe(12)
        const fields: {name: string, fieldType: string, value: string}[] = await page.request.get(`/api/v1/events/${id}/fields`, {headers}).then(r => r.json())
        expect(fields.map(field => [field.name, field.fieldType, field.value])).toEqual([['Treffpunkt', 'LOCATION', 'Gerätehaus Nord']])

        await page.request.delete(`/api/v1/events/${id}`, {headers})
    })
})

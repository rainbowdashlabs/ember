/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders} from './fixtures/auth'
import {fillMoment} from './fixtures/moment'
import {stationDayAhead} from './fixtures/stationDay'
import {unique} from './fixtures/unique'

/** One appointment of an event group, as the event group lists it. */
interface Part {
    eventId: number
    setId: number
    required: boolean
}

test.describe('Creating an event group with the wizard', () => {
    /**
     * An event group asked step by step, its two appointments written along the way and the second marked
     * as required. The group and both appointments are created at the end, in the one block, and the
     * group's editor opens.
     */
    test('an event group is created with two appointments, one of them required', async ({managerPage: page}) => {
        const name = unique('Wizardlehrgang')
        await page.goto('/station/events')
        await page.getByTestId('events-create').click()
        await page.getByTestId('create-option-event-group').click()
        await page.getByTestId('create-way-wizard').click()
        await expect(page).toHaveURL(/\/station\/events\/groups\/wizard/)

        const next = () => page.getByTestId('wizard-next').click()
        const title = page.getByTestId('wizard-step-title')

        await expect(title).toBeVisible()
        if (await title.textContent() === 'Mit einer Vorlage beginnen?') await next()

        await expect(title).toHaveText('Wie heißt die Terminreihe?')
        await page.getByTestId('event-group-name').fill(name)
        await next()
        await expect(title).toHaveText('Wie wird aus den Terminen gewählt?')
        await next()

        await expect(title).toHaveText('Welche Termine gehören dazu?')
        for (const [index, days] of [9, 10].entries()) {
            await page.getByTestId('event-group-wizard-add-part').click()
            const row = page.getByTestId(`event-group-wizard-part-${index}`)
            await row.getByTestId('event-group-part-name').fill(`${name} Tag ${index + 1}`)
            const day = stationDayAhead(days)
            const moments = row.locator('[data-moment]')
            await fillMoment(moments.first(), `${day}T08:00`)
            await fillMoment(moments.nth(1), `${day}T16:00`)
        }
        await page.getByTestId('event-group-wizard-part-1').getByRole('switch').click()
        while (await title.textContent() !== 'Alles richtig?') await next()

        await expect(page.getByTestId('wizard-summary-appointments')).toContainText(`${name} Tag 2`)
        await page.getByTestId('wizard-finish').click()

        await expect(page).toHaveURL(/\/station\/events\/groups\/\d+\/edit/)
        await expect(page.getByTestId('wizard-created-notice')).toBeVisible()

        const id = Number(/groups\/(\d+)\/edit/.exec(page.url())?.[1])
        const headers = await apiHeaders(page)
        const group: {eventGroup: {details: {name: string}}, sets: {id: number}[], parts: Part[]} = await page.request
            .get(`/api/v1/events/groups/${id}`, {headers}).then(r => r.json())
        expect(group.eventGroup.details.name).toBe(name)
        expect(group.parts).toHaveLength(2)
        expect(group.parts.every(part => part.setId === group.sets[0]?.id)).toBe(true)
        expect(group.parts.filter(part => part.required)).toHaveLength(1)

        await page.request.delete(`/api/v1/events/groups/${id}`, {headers})
        for (const part of group.parts) await page.request.delete(`/api/v1/events/${part.eventId}`, {headers})
    })
})

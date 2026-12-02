/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders, type Page} from './fixtures/auth'
import {STATION_TIMEZONE, stationMoment, stationDayAhead} from './fixtures/stationDay'
import {fillMoment, momentFields} from './fixtures/moment'

async function makeAppointment(page: Page, headers: Record<string, string>, name: string, start: Date) {
    const created = await page.request.post('/api/v1/events', {
        headers,
        data: {
            name,
            eventType: 'ONE_TIME',
            startTime: start.toISOString(),
            endTime: new Date(start.getTime() + 90 * 60000).toISOString(),
        },
    })
    expect(created.ok(), `the organiser made an appointment (${await created.text()})`).toBeTruthy()
    return (await created.json()).id as number
}

/**
 * When an appointment is, wherever it is read.
 *
 * <p>The list of what is coming up and the page of the single appointment take their times from the
 * same stored moment by two different routes, and a reader who is shown one time on the list and
 * another on the page has no way of knowing which of them to turn up at.
 */
test.describe('The time of an appointment', () => {
    test('reads the same on the list of what is coming up and on the appointment itself',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const start = stationMoment(9, 19, 30)
            const name = `Uhrzeitprobe ${test.info().workerIndex}-${Date.now()}`
            const eventId = await makeAppointment(page, headers, name, start)

            await page.goto('/station/events/upcoming')
            await page.getByPlaceholder('Titel, Beschreibung oder Feldinhalt...').fill(name)
            const row = page.locator(`[data-testid="upcoming-event"][data-event="${eventId}"]`).first()
            await expect(row).toBeVisible()
            const onTheList = await row.getByTestId('upcoming-event-when').innerText()

            await page.goto(`/station/events/${eventId}`)
            const onThePage = await page.getByTestId('event-start').innerText()

            expect(onTheList, 'the list says the time it was given').toContain('19:30')
            expect(onThePage, 'and so does the appointment itself').toContain('19:30')
            expect(await page.getByTestId('event-end').innerText(), 'the end too').toContain('21:00')

            await page.request.delete(`/api/v1/events/${eventId}`, {headers})
        })

    /**
     * An appointment half an hour after midnight has already turned over in London, and the page
     * used to take its day from there while taking its clock from the reader. It then wrote the
     * evening before over half past midnight, which is a day out.
     */
    test('names the day it falls on even when that day has not started in London yet',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const start = stationMoment(9, 0, 30)
            const name = `Mitternachtsprobe ${test.info().workerIndex}-${Date.now()}`
            const eventId = await makeAppointment(page, headers, name, start)

            await page.goto(`/station/events/${eventId}`)
            const shown = await page.getByTestId('event-start').innerText()

            const expected = start.toLocaleDateString('de-DE',
                {day: '2-digit', month: '2-digit', year: 'numeric', timeZone: STATION_TIMEZONE})
            expect(shown, 'the day and the clock are read off one and the same moment').toContain(expected)
            expect(shown).toContain('00:30')

            await page.request.delete(`/api/v1/events/${eventId}`, {headers})
        })

    /**
     * An appointment may run past midnight and over several days, so only the one order that cannot
     * happen is refused. It reaches further than the appointment: an attendance sheet takes its
     * times from here, and a sheet running backwards counts everybody on it for nothing.
     */
    test('cannot end before it begins', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const start = stationMoment(9, 19, 30)

        const refused = await page.request.post('/api/v1/events', {
            headers,
            data: {
                name: `Rückwärtsprobe ${test.info().workerIndex}-${Date.now()}`,
                eventType: 'ONE_TIME',
                startTime: start.toISOString(),
                endTime: new Date(start.getTime() - 3600000).toISOString(),
            },
        })
        expect(refused.status(), await refused.text()).toBe(400)

        await page.goto('/station/events/new')
        const times = momentFields(page)
        const day = stationDayAhead(7)
        await fillMoment(times.first(), `${day}T18:00`)
        await fillMoment(times.nth(1), `${day}T16:00`)

        await expect(page.getByTestId('event-end-before-start'), 'the editor says so before anything is sent').toBeVisible()
    })
})

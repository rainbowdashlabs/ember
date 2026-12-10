/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders} from './fixtures/auth'
import type {APIRequestContext, Page} from '@playwright/test'
import {stationDay} from './fixtures/stationDay'

/**
 * Picks a kind by typing part of its name, which is the only way in: a station with hundreds of
 * kinds has no list worth scrolling, so the dialogue offers a search.
 */
async function pickArt(page: Page, term: string, inventory: string): Promise<void> {
    const picker = page.getByTestId('line-target-art')
    await picker.getByRole('searchbox').click()
    await picker.getByRole('searchbox').fill(term)
    const row = picker.getByRole('button').filter({hasText: inventory})
    await expect(row, 'a row says how many pieces there are before it is chosen').toContainText('Stück')
    await row.click()
}

/** A day far enough out that nothing the demo data seeded is planned on it. */
function inDays(days: number): string {
    return new Date(Date.now() + days * 86400000).toISOString()
}

function dayOf(iso: string): string {
    return stationDay(new Date(iso))
}

/** The seeded radio drawer, which holds six blue ones and a case nobody gave a kind to. */
async function blueRadios(request: APIRequestContext, headers: Record<string, string>): Promise<number> {
    const inventories = await request.get('/api/v1/inventories', {headers})
    const drawer = (await inventories.json()).find((entry: {name: string}) => entry.name === 'Handfunkgeräte')
    const arts = await request.get(`/api/v1/inventories/${drawer.id}/arts`, {headers})
    return (await arts.json()).find((art: {name: string}) => art.name === 'Funkgerät blau').id
}

async function appointment(
    request: APIRequestContext,
    headers: Record<string, string>,
    name: string,
    start: string,
): Promise<number> {
    const created = await request.post('/api/v1/events', {
        headers,
        data: {
            name,
            description: 'Was der Termin braucht',
            eventType: 'ONE_TIME',
            startTime: start,
            endTime: new Date(new Date(start).getTime() + 3 * 3600000).toISOString(),
            requiresRegistration: false,
        },
    })
    expect(created.ok(), `the organiser made an appointment (${await created.text()})`).toBeTruthy()
    return (await created.json()).id
}

test.describe('Appointment equipment', () => {
    /**
     * The whole idea in one walk: an appointment shows what it needs, and the panel answers for the
     * date rather than in general, naming where the pieces would come from.
     */
    test('an appointment says what it needs and the panel answers for that date',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const start = inDays(21)
            const eventId = await appointment(page.request, headers, `Ausrüstung ${Date.now()}`, start)

            await page.goto(`/station/events/${eventId}/${dayOf(start)}`)
            await expect(page.getByTestId('app-shell')).toBeVisible()
            await page.getByRole('tab', {name: 'Ausrüstung'}).click()

            await expect(page.getByTestId('equipment-empty')).toBeVisible()

            await page.getByTestId('equipment-add').click()
            await page.getByTestId('equipment-line-kind').selectOption('art')
            await pickArt(page, 'blau', 'Handfunkgeräte')
            await page.getByTestId('line-target-art-quantity').fill('4')
            await expect(page.getByTestId('line-target-stock'), 'the reader is told how many there are')
                .toHaveText('Vorhanden: 6 Stück')
            await page.getByTestId('equipment-line-submit').click()

            await expect(page.getByTestId('equipment-need')).toHaveCount(1)
            await expect(page.getByTestId('equipment-need-split'), 'the origin is part of the answer')
                .toContainText('Eigene:')

            await page.reload()
            await page.getByRole('tab', {name: 'Ausrüstung'}).click()
            await expect(page.getByTestId('equipment-need'), 'the line survives a reload').toHaveCount(1)

            await page.request.delete(`/api/v1/events/${eventId}`, {headers})
        })

    /**
     * The number beside the kind is what makes the count something other than a guess, and asking for
     * more than there is shows that on the spot and is written down all the same.
     */
    test('the dialogue says how many there are and reports asking for more without refusing it',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const start = inDays(63)
            const eventId = await appointment(page.request, headers, `Zuviel ${Date.now()}`, start)

            await page.goto(`/station/events/${eventId}/${dayOf(start)}`)
            await expect(page.getByTestId('app-shell')).toBeVisible()
            await page.getByRole('tab', {name: 'Ausrüstung'}).click()

            await page.getByTestId('equipment-add').click()
            await page.getByTestId('equipment-line-kind').selectOption('art')
            await pickArt(page, 'blau', 'Handfunkgeräte')

            await expect(page.getByTestId('line-target-short'), 'four of six is not short').toHaveCount(0)

            await page.getByTestId('line-target-art-quantity').fill('9')
            await expect(page.getByTestId('line-target-short'), 'the shortfall is named where it is typed')
                .toContainText('9')

            await page.getByTestId('equipment-line-submit').click()
            await expect(page.getByTestId('equipment-need'), 'it is reported, not refused').toHaveCount(1)
            await expect(page.getByTestId('equipment-need-missing')).toBeVisible()

            await page.request.delete(`/api/v1/events/${eventId}`, {headers})
        })

    /**
     * Two appointments over the same date may both write down the same six radios. The second one
     * is not refused: the panel reports the over-claim and names the appointment it collides with,
     * which is what makes the conflict something anybody can act on before the day.
     */
    test('two appointments needing the same pieces report the conflict rather than refusing it',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const start = inDays(35)
            const stamp = `${test.info().workerIndex}-${Date.now()}`
            const artId = await blueRadios(page.request, headers)

            const ids: number[] = []
            for (const suffix of ['A', 'B']) {
                ids.push(await appointment(page.request, headers, `Doppelt ${suffix} ${stamp}`, start))
            }

            for (const eventId of ids) {
                const line = await page.request.post(`/api/v1/events/${eventId}/equipment`, {
                    headers,
                    data: {artId, quantity: 6, leadMinutes: 0, trailMinutes: 0},
                })
                expect(line.ok(), `the second appointment is not refused (${await line.text()})`).toBeTruthy()
            }

            await page.goto(`/station/events/${ids[0]}/${dayOf(start)}`)
            await expect(page.getByTestId('app-shell')).toBeVisible()
            await page.getByRole('tab', {name: 'Ausrüstung'}).click()
            await expect(page.getByTestId('equipment-need-overclaim'), 'the other appointment is named')
                .toContainText(`Doppelt B ${stamp}`)

            for (const eventId of ids) await page.request.delete(`/api/v1/events/${eventId}`, {headers})
        })

    /**
     * What is missing leads to the partner stations, and the collecting screen knows what it is
     * collecting for rather than being a bare search.
     */
    test('what is missing leads to the collecting screen', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const start = inDays(49)
        const artId = await blueRadios(page.request, headers)
        const eventId = await appointment(page.request, headers, `Leihen ${Date.now()}`, start)

        await page.request.post(`/api/v1/events/${eventId}/equipment`, {
            headers,
            data: {artId, quantity: 20, leadMinutes: 0, trailMinutes: 0},
        })

        await page.goto(`/station/events/${eventId}/${dayOf(start)}`)
        await expect(page.getByTestId('app-shell')).toBeVisible()
        await page.getByRole('tab', {name: 'Ausrüstung'}).click()
        await expect(page.getByTestId('equipment-need-missing')).toBeVisible()

        await page.getByTestId('equipment-borrow').click()
        await expect(page.getByTestId('collect-occasion'), 'the screen knows what it is collecting for')
            .toBeVisible()
        await expect(page.getByTestId('partner-offers')).toBeVisible()
        await expect(page.getByTestId('collected-empty')).toBeVisible()

        await page.request.delete(`/api/v1/events/${eventId}`, {headers})
    })

    /**
     * The station's own gear comes first on the collecting screen and is reserved at once for the line that
     * asks for it: the blue radios free on that day, which the line counts, are set aside for it, the line
     * reads them as reserved, and giving them back frees them again.
     */
    test('own gear is reserved for the line on the collecting screen and given back from the list',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const start = inDays(56)
            const artId = await blueRadios(page.request, headers)
            const eventId = await appointment(page.request, headers, `Eigenes ${Date.now()}`, start)
            await page.request.post(`/api/v1/events/${eventId}/equipment`, {
                headers,
                data: {artId, quantity: 8, leadMinutes: 0, trailMinutes: 0},
            })

            await page.goto(`/station/events/${eventId}/${dayOf(start)}`)
            await expect(page.getByTestId('app-shell')).toBeVisible()
            await page.getByRole('tab', {name: 'Ausrüstung'}).click()
            await page.getByTestId('equipment-borrow').click()

            const own = page.getByTestId('own-stock-offers')
            await expect(own, 'the own gear comes before the partners').toBeVisible()
            const blue = own.getByTestId('partner-offer').filter({hasText: 'Funkgerät blau'})
            await expect(blue, 'what the line counts is offered to it').toContainText(' frei')
            const free = Number((await blue.textContent())?.match(/(\d+) frei/)?.[1])
            expect(free, 'some blue radios are free on that day').toBeGreaterThan(0)
            const reserved = Math.min(free, 8)
            await blue.getByTestId('offer-add').click()

            const reservation = page.getByTestId('collected-reservation')
            await expect(reservation, 'as many as the line takes are set aside at once, without a request')
                .toContainText(`${reserved}x Funkgerät blau`)
            await expect(page.getByTestId('collected-send'), 'nothing is asked of a partner').toHaveCount(0)

            await page.goto(`/station/events/${eventId}/${dayOf(start)}`)
            await page.getByRole('tab', {name: 'Ausrüstung'}).click()
            await expect(page.getByText(`reserviert: ${reserved}`), 'the line counts what is reserved for it').toBeVisible()

            await page.getByTestId('equipment-borrow').click()
            await page.getByTestId('collected-release').click()
            await expect(page.getByTestId('collected-reservation'), 'the reservation is given back').toHaveCount(0)
            await expect(page.getByTestId('own-stock-offers').getByTestId('partner-offer').filter({hasText: 'Funkgerät blau'}))
                .toContainText(`${free} frei`)

            await page.request.delete(`/api/v1/events/${eventId}`, {headers})
        })

    /**
     * The collecting screen is reached from an appointment, and that is what fixes the occurrence the
     * request is for. Opened without one it used to offer a button that could never do anything and
     * showed nothing about why.
     */
    test('collecting without an occurrence says so rather than offering a button that cannot act',
        async ({managerPage: page}) => {
            await page.goto('/station/inventory/lending/collect')
            await expect(page.getByTestId('app-shell')).toBeVisible()

            await expect(page.getByTestId('collect-no-date'), 'the reader is told what is missing')
                .toBeVisible()
        })
})

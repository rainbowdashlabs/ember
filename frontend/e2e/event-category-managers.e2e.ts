/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders, pageAsThrowaway, type Page} from './fixtures/auth'
import {cast} from './fixtures/cast'
import {ownMember} from './fixtures/ownMember'
import {unique} from './fixtures/unique'
import {fillMoment, momentFields} from './fixtures/moment'
import {stationDayAhead, stationMoment} from './fixtures/stationDay'

/**
 * The managers of an event category run its appointments without the right to edit every appointment:
 * they create, change and call off the appointments of their category, decide who comes, and find no
 * way to change an appointment of another category.
 *
 * <p>The story makes its categories, names the manager itself and makes the appointments it works on,
 * so nothing seeded is changed and no other story running at the same time is touched. The manager is the
 * plain member of the cast, who holds no right over appointments of their own; naming them manager of a
 * category of the story's own reaches nothing any other story works on.
 */

/** A category of the story's own, made by whoever keeps the categories. */
async function ownCategory(page: Page, headers: Record<string, string>, label: string): Promise<{id: number, name: string}> {
    const name = unique(label)
    const created = await page.request.post('/api/v1/events/categories', {
        headers,
        data: {name, position: 99, maxShownEvents: null, isPublic: false, color: null},
    })
    expect(created.ok(), `the keeper made a category (${await created.text()})`).toBeTruthy()
    return {id: (await created.json()).id, name}
}

/** An appointment some days ahead in a category, made by whoever runs the station. */
async function appointmentIn(page: Page, headers: Record<string, string>, categoryId: number): Promise<number> {
    const start = stationMoment(14, 18)
    const created = await page.request.post('/api/v1/events', {
        headers,
        data: {
            name: unique('Fremder Termin'),
            eventType: 'ONE_TIME',
            startTime: start.toISOString(),
            endTime: new Date(start.getTime() + 2 * 3600000).toISOString(),
            requiresRegistration: false,
            categoryId,
        },
    })
    expect(created.ok(), `the organiser made an appointment (${await created.text()})`).toBeTruthy()
    return (await created.json()).id
}

test.describe('Kategorie-Verwalter', () => {
    test('a manager of a category creates, changes and calls off an appointment of it and confirms a sign-up, but leaves another category alone',
        async ({browser, request, managerPage: keeper}) => {
            const leaderPart = (await cast()).plainMember
            const leader = await pageAsThrowaway(browser, request, [], leaderPart)
            const keeperHeaders = await apiHeaders(keeper)
            const leaderHeaders = await apiHeaders(leader)

            const session = await (await leader.request.get('/api/v1/session', {headers: leaderHeaders})).json()
            expect(session.permissions, 'the manager does not edit every appointment').not.toContain('EVENT_EDIT')

            const own = await ownCategory(keeper, keeperHeaders, 'Jugend')
            const other = await ownCategory(keeper, keeperHeaders, 'Übungen')
            const named = await keeper.request.put(`/api/v1/events/categories/${own.id}/managers`, {
                headers: keeperHeaders,
                data: {userTypes: [], groupIds: [], tagIds: [], memberIds: [leaderPart.memberId], mode: 'OR'},
            })
            expect(named.ok(), `the keeper named the manager (${await named.text()})`).toBeTruthy()
            const foreign = await appointmentIn(keeper, keeperHeaders, other.id)
            const participant = await ownMember(keeper, 'Teilnehmer')
            let created: number | null = null

            try {
                const name = unique('Jugendabend')
                await leader.goto('/station/events/new')
                await leader.getByPlaceholder('Name des Termins').fill(name)
                const times = momentFields(leader)
                const day = stationDayAhead(10)
                await fillMoment(times.first(), `${day}T18:00`)
                if (await times.count() > 1) await fillMoment(times.nth(1), `${day}T20:00`)

                const category = leader.getByTestId('event-category-select')
                await expect(category.locator('option'), 'only the managed category is offered').toHaveText([own.name])
                await expect(category).toHaveValue(String(own.id))

                await leader.getByRole('switch', {name: 'Anmeldung erforderlich'}).click()
                await leader.getByRole('switch', {name: 'Anmeldung muss bestätigt werden'}).click()
                await leader.getByRole('button', {name: /Speichern|Erstellen/}).last().click()

                await leader.waitForURL(/\/station\/events(\?[^#]*)?$/)
                await leader.goto(`/station/events?search=${encodeURIComponent(name)}`)
                await leader.getByTestId('event-entry').filter({hasText: name}).first().click()
                await leader.waitForURL(/\/station\/events\/\d+/)
                created = Number(leader.url().match(/events\/(\d+)/)?.[1])

                const renamed = `${name} geändert`
                await leader.getByTestId('event-edit').click()
                await leader.getByPlaceholder('Name des Termins').fill(renamed)
                await leader.getByRole('button', {name: /Speichern|Erstellen/}).last().click()
                await leader.getByRole('dialog').filter({hasText: 'Änderung speichern'}).getByRole('button', {name: 'Speichern'}).click()
                await expect.poll(async () => (await (await leader.request.get(`/api/v1/events/${created}`,
                    {headers: leaderHeaders})).json()).name, {message: 'the change was saved', timeout: 15000})
                    .toBe(renamed)

                const signedUp = await leader.request.post(`/api/v1/events/${created}/register`,
                    {headers: leaderHeaders, data: {memberId: participant.memberId}})
                expect(signedUp.ok(), `the manager signed somebody up (${await signedUp.text()})`).toBeTruthy()
                const registration = await signedUp.json() as {id: number, status: string}
                expect(registration.status, 'the sign-up waits for a decision').toBe('PENDING')

                await leader.goto(`/station/events/${created}`)
                await leader.getByRole('tab', {name: 'Anmeldungen'}).click()
                await leader.getByRole('button', {name: 'Bestätigen'}).first().click()
                await expect.poll(async () => {
                    const listed = await leader.request.get(`/api/v1/events/${created}/registrations`, {headers: leaderHeaders})
                    return (await listed.json() as {id: number, status: string}[])
                        .find(entry => entry.id === registration.id)?.status
                }, {message: 'the sign-up is confirmed', timeout: 15000}).toBe('ACCEPTED')

                await leader.getByTestId('event-actions-trigger').click()
                await leader.getByTestId('event-cancel-date').click()
                await leader.getByTestId('event-cancel-confirm').click()
                await expect.poll(async () => {
                    const off = await leader.request.get(`/api/v1/events/${created}/cancellations`, {headers: leaderHeaders})
                    return (await off.json() as unknown[]).length
                }, {message: 'the date is called off', timeout: 15000}).toBe(1)

                await leader.goto(`/station/events/${foreign}`)
                await expect(leader.getByTestId('event-type')).toBeVisible({timeout: 15000})
                await expect(leader.getByTestId('event-edit'), 'no edit button on another category').toHaveCount(0)
            } finally {
                if (created !== null) await keeper.request.delete(`/api/v1/events/${created}`, {headers: keeperHeaders})
                await keeper.request.delete(`/api/v1/events/${foreign}`, {headers: keeperHeaders})
                await keeper.request.delete(`/api/v1/events/categories/${own.id}`, {headers: keeperHeaders})
                await keeper.request.delete(`/api/v1/events/categories/${other.id}`, {headers: keeperHeaders})
                await leader.context().close()
            }
        })
})

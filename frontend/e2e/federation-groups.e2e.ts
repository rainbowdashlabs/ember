/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {expect, homeBaseUrl, instanceRequestAs, stationManagerOf, test} from './fixtures/peer'
import {apiHeaders, freshStepUpProof, pageAsThrowaway} from './fixtures/auth'
import {openFormSection} from './fixtures/formSection'
import {stationMoment} from './fixtures/stationDay'
import {unique} from './fixtures/unique'
import type {APIRequestContext, Page} from '@playwright/test'

/**
 * Federation groups between two organisations of the same instance.
 *
 * <p>Both organisations are made by the story, since the seeded organisations of the two instances share
 * their identities and already carry pairs of their own. One person runs both, each in a browser of its
 * own, which is enough for a group: what the group joins are organisations, not people.
 *
 * <p>Every change to a group asks for a fresh proof. The proof is given right before each one, since the
 * prompt's automatic answer only comes with the next action on the page, and the person's other browser
 * signing in takes the freshness with it.
 */
test.describe('Federation groups', () => {
    /**
     * The whole way of a member through a group. One organisation creates a group meant for appointments,
     * the other asks to join by its code and is accepted. An appointment the first shares with the group
     * then reaches the new member, marked with the group and found under the group's filter. Once the
     * member leaves, the appointment is gone again, because the pair only the group held went with it.
     */
    test('an organisation joins a group, receives what is shared with it and loses it on leaving', async ({
        homeAdminApi,
        browser,
        request,
    }) => {
        test.slow()
        const manager = await stationManagerOf(homeBaseUrl())
        const hostStation = await newStation(homeAdminApi, unique('E2E-Gruppenwache'), manager.email)
        const joiningStation = await newStation(homeAdminApi, unique('E2E-Beitrittswache'), manager.email)
        const host = await pageAsThrowaway(browser, request, [], {email: manager.email, stationId: hostStation})
        const joining = await pageAsThrowaway(browser, request, [], {email: manager.email, stationId: joiningStation})
        try {
            const groupName = unique('E2E-Gruppe')
            const group = await test.step('the first organisation creates a group meant for appointments',
                () => createdGroup(host, groupName))

            await test.step('the second organisation asks to join by the group code', () => askToJoin(joining, group.code))

            await test.step('the managing organisation accepts the request', async () => {
                await acceptTheOnlyRequest(host, group.uid)
                await expect(async () => {
                    await joining.goto('/station/federate/groups')
                    await expect(joining.getByTestId(`group-${group.uid}`)).toBeVisible({timeout: 2_000})
                }, 'the new member lists the group').toPass({timeout: 30_000})
            })

            const title = unique('Gruppenabend')
            await test.step('the first organisation shares an appointment with the group', async () => {
                const eventId = await appointmentOf(host, title)
                await shareWithGroup(host, eventId, group.uid)
            })

            await test.step('the member sees the appointment with the group badge and under the group filter', async () => {
                const tile = joining.getByTestId('federated-event').filter({hasText: title})
                await expect(async () => {
                    await joining.goto('/station/events/upcoming')
                    await expect(tile).toBeVisible({timeout: 5_000})
                }, 'the shared appointment reaches the new member').toPass({timeout: 45_000})
                await expect(tile.getByTestId('via-group-badges')).toContainText(groupName)

                const filter = joining.getByTestId(`group-filter-${group.uid}`)
                await filter.click()
                await expect(filter).toHaveAttribute('aria-pressed', 'true')
                await expect(tile).toBeVisible()
            })

            await test.step('the member leaves the group and the appointment is gone', async () => {
                await leaveGroup(joining, group.uid)
                await expect.poll(async () => sharedTitles(joining), {
                    message: 'the appointment no longer reaches the former member',
                    timeout: 30_000,
                }).not.toContain(title)
                await joining.goto('/station/events/upcoming')
                await expect(joining.getByTestId('app-shell')).toBeVisible()
                await expect(joining.getByTestId('federated-event').filter({hasText: title})).toHaveCount(0)
            })
        } finally {
            await host.context().close()
            await joining.context().close()
        }
    })
})

/**
 * Creates an organisation run by the named person, past its first setup so its pages open rather than the
 * setup assistant, and answers its id. Finishing the setup needs an address, so it gets one.
 */
async function newStation(admin: APIRequestContext, name: string, managerEmail: string): Promise<string> {
    const created = await admin.post('/api/v1/stations', {data: {name, managerEmail}})
    expect(created.status(), await created.text()).toBe(201)
    const stationId = (await created.json()).id as string

    const manager = await instanceRequestAs(homeBaseUrl(), {email: managerEmail, stationId})
    try {
        const located = await manager.put('/api/v1/station/location', {
            data: {
                addressLine: 'Musterstraße 1', postalCode: '12345', city: 'Musterstadt',
                country: 'DE', latitude: 52.52, longitude: 13.405,
            },
        })
        expect(located.ok(), await located.text()).toBe(true)
        const finished = await manager.post('/api/v1/station/setup/complete')
        expect(finished.ok(), await finished.text()).toBe(true)
    } finally {
        await manager.dispose()
    }
    return stationId
}

/**
 * Creates a group with the given name through the groups page, meant for appointments so the pairs it
 * makes carry them, and answers its uid and its group code as the group page shows them.
 */
async function createdGroup(page: Page, name: string): Promise<{uid: string; code: string}> {
    await page.goto('/station/federate/groups')
    await freshStepUpProof(page)
    await page.getByTestId('group-create').click()
    await page.getByTestId('group-name').fill(name)
    await page.getByTestId('group-capability-EVENT_SHARE').check()
    await page.getByTestId('group-create-submit').click()

    await page.waitForURL(url => /^\/station\/federate\/groups\/[^/]+$/.test(url.pathname))
    const uid = decodeURIComponent(new URL(page.url()).pathname.split('/').pop() ?? '')
    const code = (await page.getByTestId('group-code-value').innerText()).trim()
    expect(uid, 'the group page carries the group in its address').not.toBe('')
    expect(code, 'the group page shows the group code').not.toBe('')
    return {uid, code}
}

/** Asks to join the group with the code through the groups page, and waits until the request is listed. */
async function askToJoin(page: Page, code: string): Promise<void> {
    await page.goto('/station/federate/groups')
    await freshStepUpProof(page)
    await page.getByTestId('group-join').click()
    await page.getByTestId('group-code').fill(code)
    await page.getByTestId('group-join-submit').click()
    await expect(page.getByTestId('group-waiting')).toBeVisible()
}

/** Accepts the one join request the group holds, on its group page. */
async function acceptTheOnlyRequest(page: Page, uid: string): Promise<void> {
    const accept = page.locator('[data-testid^="request-accept-"]')
    await expect(async () => {
        await page.goto(`/station/federate/groups/${encodeURIComponent(uid)}`)
        await expect(accept).toHaveCount(1, {timeout: 2_000})
    }, 'the request reaches the managing organisation').toPass({timeout: 30_000})
    await freshStepUpProof(page)
    await accept.click()
    await expect(accept).toHaveCount(0)
}

/** A one-time appointment of the page's organisation three days ahead, shared with nobody yet. */
async function appointmentOf(page: Page, name: string): Promise<number> {
    const start = stationMoment(3, 18)
    const created = await page.request.post('/api/v1/events', {
        headers: await apiHeaders(page),
        data: {
            name,
            description: '',
            eventType: 'ONE_TIME',
            startTime: start.toISOString(),
            endTime: new Date(start.getTime() + 2 * 3_600_000).toISOString(),
        },
    })
    expect(created.status(), await created.text()).toBe(201)
    return (await created.json()).id as number
}

/**
 * Shares the appointment with the group alone through the sharing section of its editor, confirming the save
 * dialog with its choice of notification.
 */
async function shareWithGroup(page: Page, eventId: number, uid: string): Promise<void> {
    await page.goto(`/station/events/${eventId}/edit`)
    await openFormSection(page, 'sharing')
    await freshStepUpProof(page)
    const sharing = page.getByTestId('form-section-sharing')
    await sharing.getByTestId('federation-share-toggle').getByRole('switch').click()
    await sharing.getByRole('combobox').first().selectOption('SPECIFIC')
    await sharing.getByTestId(`group-target-${uid}`).getByRole('checkbox').check()

    const saving = page.waitForResponse(response =>
        response.url().endsWith(`/events/${eventId}/federation`) && response.request().method() === 'PUT')
    await page.getByTestId('event-form-actions').getByRole('button', {name: 'Speichern'}).click()
    await page.getByRole('dialog').filter({hasText: 'Änderung speichern'}).getByRole('button', {name: 'Speichern'}).click()
    const saved = await saving
    expect(saved.ok(), await saved.text()).toBe(true)
}

/** Leaves the group through the group menu on its page and confirms. */
async function leaveGroup(page: Page, uid: string): Promise<void> {
    await page.goto(`/station/federate/groups/${encodeURIComponent(uid)}`)
    await freshStepUpProof(page)
    await page.getByTestId('group-menu-trigger').click()
    await page.getByRole('button', {name: 'Gruppe verlassen'}).first().click()
    const [left] = await Promise.all([
        page.waitForResponse(response =>
            response.url().endsWith(`/${encodeURIComponent(uid)}/leave`) && response.request().method() === 'POST'),
        page.getByTestId('group-leave-confirm').click(),
    ])
    expect(left.ok(), await left.text()).toBe(true)
}

/** The names of the partner appointments the page's organisation receives. */
async function sharedTitles(page: Page): Promise<string[]> {
    const listed = await page.request.get('/api/v1/federated/events', {headers: await apiHeaders(page)})
    expect(listed.ok(), await listed.text()).toBe(true)
    return ((await listed.json()) as {event: {name: string}}[]).map(item => item.event.name)
}

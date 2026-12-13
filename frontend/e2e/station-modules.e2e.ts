/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Page} from '@playwright/test'
import {test, expect, apiHeaders} from './fixtures/auth'
import {allSections, sidebar, sidebarEntry} from './fixtures/sidebar'
import {stationDay} from './fixtures/stationDay'

/**
 * What switching a module off actually does to the person using the station: the part of the
 * sidebar it owns goes away, and comes back when the module does. A station with a module off has
 * to stop offering it, or the reader is sent to a page that refuses them.
 *
 * Two things make these stories safe to run beside the rest of the suite. They act on a *second*
 * station - the seeded partner - because a station missing its inventory for a second is a station
 * every other story would trip over. And they run one after another within this file: the setting
 * is one list of disabled modules, so two stories toggling at once would each overwrite what the
 * other just wrote.
 */
test.describe.configure({mode: 'serial'})

/** A module, and the entry it owns in the sidebar. */
interface ModuleEntry {
    /** The key the station sends to the server. */
    key: string
    /** What the module is called on the settings page, for readable story names. */
    name: string
    /** The sidebar entries the module owns, as they read to whoever looks at the sidebar. */
    entries: string[]
    /**
     * Where the sidebar shows those entries. Top-level entries show in the full list, read from the
     * overview; a subpoint shows while its section is open, and a section opens on the routes it holds.
     */
    at: string
}

/** Goes to where a module's entries show, leaving the overview's section for the full list. */
async function visit(page: Page, mod: ModuleEntry): Promise<void> {
    await page.goto(mod.at)
    if (mod.at === OVERVIEW) await allSections(page)
}

const OVERVIEW = '/org/dashboard/overview'

const MODULES: ModuleEntry[] = [
    {key: 'INVENTORY', name: 'inventory', entries: ['Inventar'], at: OVERVIEW},
    {key: 'NEWS', name: 'news', entries: ['Neuigkeiten'], at: OVERVIEW},
    {key: 'EVENTS', name: 'events', entries: ['Termine'], at: OVERVIEW},
    {key: 'ATTENDANCE', name: 'attendance', entries: ['Anwesenheit'], at: OVERVIEW},
    {key: 'FORMS', name: 'forms', entries: ['Umfragen'], at: OVERVIEW},
    {key: 'LOST_AND_FOUND', name: 'lost and found', entries: ['Fundbüro'], at: OVERVIEW},
    {key: 'KNOWLEDGE_BASE', name: 'knowledge base', entries: ['Wiki'], at: OVERVIEW},
    {key: 'BOARDS', name: 'boards', entries: ['Boards'], at: OVERVIEW},
    {key: 'PROCEDURES', name: 'procedures', entries: ['Abläufe'], at: OVERVIEW},
    {key: 'FINANCE', name: 'finance', entries: ['Finanzen'], at: OVERVIEW},
    {key: 'WAITING_LIST', name: 'waiting lists', entries: ['Wartelisten'], at: '/org/members/list'},
    {
        key: 'QUIZ',
        name: 'quiz',
        entries: ['Fragenkataloge', 'Tests', 'Training'],
        at: '/org/quiz/tests',
    },
    {
        key: 'TEST_PROTOCOL',
        name: 'test protocols',
        entries: ['Prüfungsbögen', 'Prüfungsläufe'],
        at: '/org/protocols',
    },
]

/**
 * Flips one module and waits for the setting to have been written, which the switch reports itself:
 * it is bound to what came back from the server, not to what was clicked.
 */
async function setModule(page: Page, key: string, enabled: boolean): Promise<void> {
    await page.goto('/org/manage/modules')

    const row = page.locator(`[data-testid="module-toggle"][data-module="${key}"]`)
    const toggle = row.getByRole('switch')
    await expect(toggle).toHaveAttribute('aria-checked', String(!enabled))

    await toggle.click()
    await expect(toggle).toHaveAttribute('aria-checked', String(enabled))
}

test.describe('Station modules', () => {
    for (const mod of MODULES) {
        test(`switching the ${mod.name} module off removes it from the sidebar`, async ({partnerManagerPage: page}) => {
            const entries = mod.entries.map(entry => sidebarEntry(page, entry))

            await visit(page, mod)
            for (const entry of entries) await expect(entry).toBeVisible()

            await setModule(page, mod.key, false)

            await visit(page, mod)
            await expect(sidebar(page)).toBeVisible()
            for (const entry of entries) await expect(entry).toHaveCount(0)

            await setModule(page, mod.key, true)

            await visit(page, mod)
            for (const entry of entries) await expect(entry).toBeVisible()
        })
    }

    /**
     * Quiz and tests share one group, so the group is named after whichever of them the station
     * still runs. A station doing tests and no quiz reading "Quiz" in its sidebar would be naming
     * something it switched off.
     */
    test('the shared quiz group is named after the modules the station keeps', async ({partnerManagerPage: page}) => {
        await page.goto('/org/quiz/tests')
        await allSections(page)
        await expect(sidebarEntry(page, 'Quiz & Prüfungen')).toBeVisible()

        await setModule(page, 'TEST_PROTOCOL', false)
        await page.goto('/org/quiz/tests')
        await allSections(page)
        await expect(sidebarEntry(page, 'Quiz')).toBeVisible()
        await expect(sidebarEntry(page, 'Quiz & Prüfungen')).toHaveCount(0)

        await setModule(page, 'TEST_PROTOCOL', true)
        await setModule(page, 'QUIZ', false)
        await page.goto('/org/protocols')
        await allSections(page)
        await expect(sidebarEntry(page, 'Prüfungen')).toBeVisible()

        await setModule(page, 'QUIZ', true)
        await page.goto('/org/quiz/tests')
        await allSections(page)
        await expect(sidebarEntry(page, 'Quiz & Prüfungen')).toBeVisible()
    })

    /**
     * An appointment's equipment reads the inventory. A station that has switched the inventory off
     * has nothing to read there, and the tab would only ever answer with a refusal, which the screen
     * has no way of distinguishing from an appointment that needs nothing.
     */
    test('an appointment keeps its equipment tab only while the inventory is on',
        async ({partnerManagerPage: page}) => {
            const headers = await apiHeaders(page)
            const start = new Date(Date.now() + 28 * 86400000).toISOString()
            const created = await page.request.post('/api/v1/events', {
                headers,
                data: {
                    name: `Modulabend ${Date.now()}`,
                    eventType: 'ONE_TIME',
                    startTime: start,
                    endTime: new Date(new Date(start).getTime() + 3 * 3600000).toISOString(),
                    requiresRegistration: false,
                },
            })
            expect(created.ok(), `the manager made an appointment (${await created.text()})`).toBeTruthy()
            const eventId = (await created.json()).id
            const detail = `/org/events/${eventId}/${stationDay(new Date(start))}`

            await page.goto(detail)
            await expect(page.getByRole('tab', {name: 'Ausrüstung'})).toBeVisible()

            await setModule(page, 'INVENTORY', false)
            await page.goto(detail)
            await expect(page.getByTestId('app-shell')).toBeVisible()
            await expect(page.getByRole('tab', {name: 'Ausrüstung'}), 'the tab is gone with the module')
                .toHaveCount(0)

            await setModule(page, 'INVENTORY', true)
            await page.request.delete(`/api/v1/events/${eventId}`, {headers})
        })

    /**
     * The seeded partner keeps its finances, switched on as if before. While finance is on, its row links to the
     * finance setup, which opens with the checklist of what is still to do, or one line once all is done; switched off, the link goes with it.
     */
    test('finance links to its setup and checklist while it is on', async ({partnerManagerPage: page}) => {
        await page.goto('/org/manage/modules')
        const link = page.getByTestId('module-finance-setup')
        await expect(link).toBeVisible()

        await link.click()
        await expect(page).toHaveURL(/\/org\/finance\/setup/)
        await expect(page.getByTestId('finance-setup-checklist').or(page.getByTestId('finance-setup-done'))).toBeVisible()

        await setModule(page, 'FINANCE', false)
        await expect(page.getByTestId('module-finance-setup')).toHaveCount(0)
        await setModule(page, 'FINANCE', true)
        await expect(page.getByTestId('module-finance-setup')).toBeVisible()
    })
})

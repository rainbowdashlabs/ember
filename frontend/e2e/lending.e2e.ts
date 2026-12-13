/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {expect, test, apiHeaders, pageAsThrowaway} from './fixtures/auth'
import type {DemoAccount} from './fixtures/auth'
import {unique} from './fixtures/unique'
import type {APIRequestContext, Page} from '@playwright/test'
import {must} from './fixtures/must'
import {demoSignIn, sessionHeaders} from './fixtures/session'
import {stationDay} from './fixtures/stationDay'

/** A small red PNG, a real picture for a set's photo. */
const SET_PICTURE = 'iVBORw0KGgoAAAANSUhEUgAAAPAAAAB4CAIAAABD1OhwAAABW0lEQVR4nO3SQQkAMAzAwAqrfyZrJgaDcHAC8'
    + 'sicXciY7wXwkKFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxNiq'
    + 'FJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQ'
    + 'YmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxN'
    + 'iqFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk2JoUgxNiqFJMTQphibF0'
    + 'KQYmhRDk2JoUgxNiqFJMTQphibF0KQYmhRDk3IBEKuoNezOBt0AAAAASUVORK5CYII='

interface OfferedEntry {
    inventoryId: number
    inventoryName: string
    stationName: string
    availableCount: number
}

interface StationGroup {
    stationId: string
    stationName: string
    accounts: { email: string; permissions: string[] }[]
}

/**
 * What one station offers another, seen from both ends at once.
 *
 * <p>Sharing is opt-in, and an opt-in can only be shown by two stations together: one shows what it
 * offers and the other looks and finds it, or does not. Driven from one side it proves nothing,
 * because the side that decides is not the side that looks.
 */
test.describe('Lending offer', () => {

    /** The partner stations' row of the lending box on an inventory or piece page. */
    function partnerLevel(page: Page) {
        return page.getByTestId('lending-share-level-PARTNERS')
    }

    /** What the partners have free per kind today, as whoever holds these headers. */
    async function browse(
        request: APIRequestContext,
        headers: Record<string, string>,
    ): Promise<OfferedEntry[] | null> {
        const response = await request.get('/api/v1/federated/lending/kinds', {headers})
        if (!response.ok()) return null
        return (await response.json()).offers
    }

    /**
     * A station that is really a lending partner of the given one, found by asking rather than
     * assumed: "some other station" is not the same as "a station this one is federated with", and
     * the seeder is free to arrange the partnerships however it likes.
     *
     * @param managing whether only somebody who runs the partner station will do, for a story that has
     * the partner plan an appointment rather than only look
     * @param setUp whether the partner station has to be set up, for a story that opens its pages in the
     * browser: a station still in its first setup sends every page to the setup assistant
     */
    async function partnerOf(
        request: APIRequestContext, stationId: string, managing = false, setUp = false,
    ): Promise<DemoAccount> {
        const listing = await request.get('/api/v1/demo/accounts')
        const groups: StationGroup[] = (await listing.json()).stationGroups
        const ownerName = groups.find(group => group.stationId === stationId)?.stationName
        if (!ownerName) throw new Error('The acting station is not among the demo stations')

        for (const group of groups) {
            if (group.stationId === stationId) continue
            for (const candidate of group.accounts) {
                if (!candidate.email) continue
                if (managing && !runsAStation(candidate.permissions)) continue
                const session = await demoSignIn(request, candidate.email).catch(() => null)
                if (!session) continue
                const headers = sessionHeaders(session, group.stationId)
                if (setUp && !(await isSetUp(request, headers))) continue
                const entries = await browse(request, headers)
                if (entries?.some(entry => entry.stationName === ownerName)) {
                    return {...candidate, stationId: group.stationId} as DemoAccount
                }
            }
        }
        throw new Error('No station borrows from this one, so there is no offer to show')
    }

    /** Whether the station these headers act for has finished its first setup. */
    async function isSetUp(request: APIRequestContext, headers: Record<string, string>): Promise<boolean> {
        const status = await request.get('/api/v1/station/setup/status', {headers})
        if (!status.ok()) return true
        return (await status.json()).completedAt !== null
    }

    /**
     * A drawer of two pieces on the acting station, one of them of a kind of its own, made for one
     * story and named after it. It is a drawer of different things rather than a shelf of one thing,
     * because that is the only kind of inventory that may have kinds at all.
     */
    /**
     * How many pieces of one inventory a partner is offered, over every row it comes back in. The
     * answer is a row per kind of thing rather than one per drawer, so a drawer holding a kind and a
     * piece without one answers in two rows that mean one number.
     */
    function offeredCount(offered: {inventoryName: string; availableCount: number}[] | null | undefined, name: string): number {
        return (offered ?? [])
            .filter(entry => entry.inventoryName === name)
            .reduce((sum, entry) => sum + entry.availableCount, 0)
    }

    /** Whether an account with these permissions runs its station. */
    function runsAStation(permissions: string[]): boolean {
        return permissions.includes('STATION_ADMINISTRATOR') || permissions.includes('STATION_MANAGER')
    }

    async function stockedInventory(page: Page, name: string): Promise<{ inventoryId: number; artId: number; pieceId: number }> {
        const headers = await apiHeaders(page)
        const created = await page.request.post('/api/v1/inventories', {
            headers,
            data: {name, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
        })
        if (!created.ok()) throw new Error(`Creating the inventory answered ${created.status()}`)
        const inventory = await created.json()

        const madeArt = await page.request.post(`/api/v1/inventories/${inventory.id}/arts`, {
            headers,
            data: {name: `${name} gut`, note: ''},
        })
        if (!madeArt.ok()) throw new Error(`Creating the kind answered ${madeArt.status()}`)
        const art = await madeArt.json()

        let pieceId = 0
        for (const label of ['A', 'B']) {
            const item = await page.request.post(`/api/v1/inventories/${inventory.id}/items`, {
                headers,
                data: {internalId: `${name}-${label}`, name: `${name} ${label}`},
            })
            const body = await item.json()
            if (label === 'A') {
                await page.request.put(`/api/v1/inventories/${inventory.id}/item-arts`, {
                    headers,
                    data: {artId: art.id, itemIds: [body.id]},
                })
            } else {
                pieceId = body.id
            }
        }
        return {inventoryId: inventory.id, artId: art.id, pieceId}
    }

    /** Offers the whole inventory to every partner of the acting station. */
    async function offerToEveryPartner(page: Page, inventoryId: number): Promise<void> {
        const offered = await page.request.put(`/api/v1/lending/shares/inventory/${inventoryId}`, {
            headers: await apiHeaders(page),
            data: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []},
        })
        expect(offered.ok(), await offered.text()).toBe(true)
    }

    /**
     * A tent package of the acting station: a drawer of different things holding four benches of one
     * kind and a lamp of none, offered to every partner, and a set of all five pieces.
     */
    async function tentPackage(page: Page, name: string): Promise<{benches: string; lamp: string; setName: string}> {
        const headers = await apiHeaders(page)
        const created = await page.request.post('/api/v1/inventories', {
            headers,
            data: {name, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
        })
        expect(created.ok(), await created.text()).toBe(true)
        const inventoryId: number = (await created.json()).id

        const benches = `${name} Bierbank`
        const madeArt = await page.request.post(`/api/v1/inventories/${inventoryId}/arts`, {
            headers,
            data: {name: benches, note: ''},
        })
        expect(madeArt.ok(), await madeArt.text()).toBe(true)
        const artId: number = (await madeArt.json()).id

        const benchIds: number[] = []
        for (const label of ['1', '2', '3', '4']) {
            const bench = await page.request.post(`/api/v1/inventories/${inventoryId}/items`, {
                headers,
                data: {internalId: `${name}-B${label}`, name: `${benches} ${label}`},
            })
            expect(bench.ok(), await bench.text()).toBe(true)
            benchIds.push((await bench.json()).id)
        }
        const kinded = await page.request.put(`/api/v1/inventories/${inventoryId}/item-arts`, {
            headers,
            data: {artId, itemIds: benchIds},
        })
        expect(kinded.ok(), await kinded.text()).toBe(true)

        const lamp = `${name} Lampe`
        const madeLamp = await page.request.post(`/api/v1/inventories/${inventoryId}/items`, {
            headers,
            data: {internalId: `${name}-L`, name: lamp},
        })
        expect(madeLamp.ok(), await madeLamp.text()).toBe(true)
        const lampId: number = (await madeLamp.json()).id

        await offerToEveryPartner(page, inventoryId)

        const setName = `${name} Zeltpaket`
        const made = await page.request.post(`/api/v1/inventories/${inventoryId}/sets`, {
            headers,
            data: {
                name: setName,
                description: '',
                position: 0,
                parts: [{artId, itemId: null, quantity: 4}, {artId: null, itemId: lampId, quantity: 1}],
            },
        })
        expect(made.ok(), await made.text()).toBe(true)
        return {benches, lamp, setName}
    }

    /**
     * The whole of the opt-in, and the narrowest row deciding. Nothing reaches the partner until the
     * owner offers the inventory; holding one kind back out of it takes that kind and no more; and
     * holding the inventory back takes the rest.
     */
    test('a partner finds gear only once the owning station offers it', async ({managerPage, browser, request}) => {
        const ownerHeaders = await apiHeaders(managerPage)
        const ownerStationId = must(ownerHeaders['X-Station-Id'], 'the station the owner is acting for')
        const borrower = await partnerOf(request, ownerStationId)
        const borrowerPage = await pageAsThrowaway(browser, request, [], borrower)
        const borrowerHeaders = await apiHeaders(borrowerPage)

        const name = unique('Ausleihregal')
        const {inventoryId} = await stockedInventory(managerPage, name)

        const before = await browse(borrowerPage.request, borrowerHeaders)
        expect(before?.some(entry => entry.inventoryName === name)).toBe(false)

        await managerPage.goto(`/org/inventory/detail/${inventoryId}`)
        await expect(managerPage.getByTestId('app-shell')).toBeVisible()
        await expect(partnerLevel(managerPage).getByTestId('lending-share-state')).toHaveText('Nicht angeboten')

        await partnerLevel(managerPage).getByTestId('lending-share-edit').click()
        await expect(managerPage.getByTestId('lending-share-modal')).toBeVisible()
        await managerPage.getByTestId('lending-share-grant').selectOption('GRANT')
        await managerPage.getByTestId('lending-share-scope').selectOption('ALL_PARTNERS')
        await managerPage.getByTestId('lending-share-save').click()
        await expect(partnerLevel(managerPage).getByTestId('lending-share-state')).toHaveText('Allen Partnerorganisationen angeboten')

        await expect(async () => {
            const offered = await browse(borrowerPage.request, borrowerHeaders)
            expect(offeredCount(offered, name), 'the drawer is offered whole').toBe(2)
        }).toPass()

        await managerPage.goto('/org/inventory/lending/shares')
        await expect(managerPage.getByTestId('app-shell')).toBeVisible()
        await expect(managerPage.getByTestId('lending-shares-offered').getByText(name)).toBeVisible()

        await managerPage.goto(`/org/inventory/edit/${inventoryId}`)
        await expect(managerPage.getByTestId('inventory-arts')).toBeVisible()
        await managerPage.getByTestId('lending-share-button').first().click()
        await expect(managerPage.getByTestId('lending-share-modal')).toBeVisible()
        await managerPage.getByTestId('lending-share-grant').selectOption('WITHHOLD')
        await managerPage.getByTestId('lending-share-save').click()

        await expect(async () => {
            const offered = await browse(borrowerPage.request, borrowerHeaders)
            expect(offeredCount(offered, name), 'the withheld kind is gone and the rest stays').toBe(1)
        }).toPass()

        await managerPage.goto(`/org/inventory/detail/${inventoryId}`)
        await partnerLevel(managerPage).getByTestId('lending-share-edit').click()
        await managerPage.getByTestId('lending-share-grant').selectOption('WITHHOLD')
        await managerPage.getByTestId('lending-share-save').click()
        await expect(partnerLevel(managerPage).getByTestId('lending-share-state')).toHaveText('Zurückgehalten')

        await expect(async () => {
            const offered = await browse(borrowerPage.request, borrowerHeaders)
            expect(offered?.some(entry => entry.inventoryName === name)).toBe(false)
        }).toPass()

        await borrowerPage.context().close()
    })

    /**
     * The three sharing levels are independent: what the station offers its members and the public reaches no
     * partner station, and the inventory page shows each level's state on its own row.
     */
    test('a rule for members or the public leaves partner stations without an offer', async ({managerPage, browser, request}) => {
        const ownerHeaders = await apiHeaders(managerPage)
        const ownerStationId = must(ownerHeaders['X-Station-Id'], 'the station the owner is acting for')
        const borrower = await partnerOf(request, ownerStationId)
        const borrowerPage = await pageAsThrowaway(browser, request, [], borrower)
        const borrowerHeaders = await apiHeaders(borrowerPage)

        const name = unique('Mitgliederzelte')
        const {inventoryId} = await stockedInventory(managerPage, name)
        for (const audience of ['MEMBERS', 'PUBLIC']) {
            const answer = await managerPage.request.put(
                `/api/v1/lending/shares/inventory/${inventoryId}?audience=${audience}`,
                {headers: ownerHeaders, data: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []}},
            )
            expect(answer.ok(), `the ${audience} rule is written`).toBe(true)
        }

        const offered = await browse(borrowerPage.request, borrowerHeaders)
        expect(offered?.some(entry => entry.inventoryName === name), 'no partner sees it').toBe(false)

        await managerPage.goto(`/org/inventory/detail/${inventoryId}`)
        await expect(managerPage.getByTestId('app-shell')).toBeVisible()
        await expect(partnerLevel(managerPage).getByTestId('lending-share-state')).toHaveText('Nicht angeboten')
        await expect(managerPage.getByTestId('lending-share-level-MEMBERS').getByTestId('lending-share-state'))
            .toHaveText('Den Mitgliedern angeboten')
        await expect(managerPage.getByTestId('lending-share-level-PUBLIC').getByTestId('lending-share-state'))
            .toHaveText('Öffentlich angeboten')

        const named = await managerPage.request.put(
            `/api/v1/lending/shares/inventory/${inventoryId}?audience=PUBLIC`,
            {headers: ownerHeaders, data: {grant: 'GRANT', scope: 'SPECIFIC', partnerIds: [1]}},
        )
        expect(named.status(), 'only partner stations are named one by one').toBe(400)

        await borrowerPage.context().close()
    })

    /**
     * The switch where the inventories are, which is where somebody looking for it looks first.
     *
     * <p>The list carries the decision as a label and the control beside it, so turning an offer on
     * and off again never means opening the inventory, and what every drawer is offered as is read
     * off one screen.
     */
    test('the offer is switched on and off again from the list of inventories', async ({managerPage: page}) => {
        const name = unique('Listenregal')
        await stockedInventory(page, name)

        await page.goto('/org/inventory/manage')
        await expect(page.getByTestId('app-shell')).toBeVisible()
        const card = page.getByTestId('inventory-card').filter({has: page.getByText(name, {exact: true})})
        await expect(card.getByTestId('inventory-badge-share')).toHaveText('Nicht angeboten')

        await card.getByTestId('lending-share-button').click()
        await expect(page.getByTestId('lending-share-modal')).toBeVisible()
        await page.getByTestId('lending-share-grant').selectOption('GRANT')
        await page.getByTestId('lending-share-scope').selectOption('ALL_PARTNERS')
        await page.getByTestId('lending-share-save').click()
        await expect(card.getByTestId('inventory-badge-share')).toHaveText('Allen Partnerorganisationen angeboten')

        await card.getByTestId('lending-share-button').click()
        await expect(page.getByTestId('lending-share-modal')).toBeVisible()
        await page.getByTestId('lending-share-clear').click()
        await expect(card.getByTestId('inventory-badge-share')).toHaveText('Nicht angeboten')
    })

    /**
     * An inventory of the body above the station is not the station's to lend, so the list offers no
     * decision about it at all rather than one that would be refused on save.
     */
    test('an inventory of the body above the station offers no decision', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const name = unique('Kreisregal')
        const created = await page.request.post('/api/v1/inventories', {
            headers,
            data: {name, inventoryType: 'EXTERNAL', hasSizes: false, homogeneous: false},
        })
        if (!created.ok()) throw new Error(`Creating the inventory answered ${created.status()}`)
        const inventory = await created.json()

        await page.goto('/org/inventory/manage')
        await expect(page.getByTestId('app-shell')).toBeVisible()
        const card = page.getByTestId('inventory-card').filter({has: page.getByText(name, {exact: true})})
        await expect(card).toBeVisible()
        await expect(card.getByTestId('inventory-badge-share')).toHaveCount(0)
        await expect(card.getByTestId('lending-share-button')).toHaveCount(0)

        await page.goto(`/org/inventory/detail/${inventory.id}`)
        await expect(page.getByTestId('app-shell')).toBeVisible()
        await expect(page.getByTestId('lending-share-panel')).toHaveCount(0)

        const refused = await page.request.put(`/api/v1/lending/shares/inventory/${inventory.id}`, {
            headers,
            data: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []},
        })
        expect(refused.status(), 'and the backend refuses it rather than writing it down').toBe(400)
    })

    /**
     * The screen the owning station reads its own offer off, which is the only place the two
     * decisions stand side by side.
     */
    test('the offer screen separates what is given from what is held back', async ({managerPage: page}) => {
        await page.goto('/org/inventory/lending/shares')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        await expect(page.getByTestId('lending-shares-offered')).toBeVisible()
        await expect(page.getByTestId('lending-shares-withheld')).toBeVisible()
    })

    /**
     * The way into the offer screen, which the sidebar shows only somebody who may manage lending, among the setup
     * pages of lending.
     */
    test('the lending screen leads to what the station offers', async ({managerPage: page}) => {
        await page.goto('/org/inventory/lending')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        const navigation = page.getByRole('navigation')
        await navigation.getByText('Einrichtung', {exact: true}).click()
        await navigation.getByRole('link', {name: 'Angebot', exact: true}).click()
        await page.waitForURL(/\/org\/inventory\/lending\/offer/)
        await expect(page.getByTestId('lending-offer-card').first()).toBeVisible()
        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    /**
     * The calendar draws the requests for the station's gear across its days. The demo lends a radio
     * to a partner from three days ago until four days ahead, so its bar is in the first four weeks.
     */
    test('the lending calendar shows a loan of the station as a bar', async ({managerPage: page}) => {
        await page.goto('/org/inventory/lending/calendar')

        await expect(page.getByTestId('lending-calendar')).toBeVisible()
        await expect(page.getByTestId('lending-calendar-bar').first()).toBeVisible()
    })

    /**
     * A set is made where its gear is kept: on the inventory page, from a number of one kind and a
     * single piece. The list beside the kinds shows what it holds, and the offer page shows it under its
     * product, offered whole because every part of it is.
     */
    test('a set made on the inventory page is listed with its contents and offered under its product',
        async ({managerPage: page}) => {
            const name = unique('Setregal')
            const {inventoryId, artId, pieceId} = await stockedInventory(page, name)
            await offerToEveryPartner(page, inventoryId)
            const setName = `${name} Paket`

            await page.goto(`/org/inventory/edit/${inventoryId}`)
            const sets = page.getByTestId('inventory-sets')
            await expect(sets).toBeVisible()
            await sets.getByTestId('add-set').click()

            const editor = page.getByTestId('set-editor')
            await expect(editor).toBeVisible()
            await editor.getByTestId('set-name').fill(setName)
            const count = editor.getByTestId(`set-kind-${artId}`).locator('input')
            await count.fill('1')
            await count.blur()
            await editor.getByTestId(`set-piece-${pieceId}`).getByRole('switch').click()
            await editor.getByTestId('set-save').click()
            await expect(editor.getByText('Ein Foto lässt sich vergeben, sobald das Set angelegt ist.'),
                'the saved set can be given a photo').toHaveCount(0)
            await editor.getByRole('button', {name: 'Abbrechen'}).click()
            await expect(editor).toHaveCount(0)

            const row = sets.getByTestId(`set-row-${setName}`)
            await expect(row).toContainText(`1× ${name} gut`)
            await expect(row).toContainText(`${name} B`)

            await page.goto('/org/inventory/lending/offer')
            const card = page.getByTestId('lending-offer-card').filter({hasText: name})
            const offered = card.getByTestId(`set-row-${setName}`)
            await expect(offered).toContainText(`1× ${name} gut`)
            await expect(offered).toContainText('Als Ganzes angeboten')
            await expect(offered).not.toContainText('Nicht als Ganzes angeboten')
        })

    /**
     * A set's photo is given in the set's dialog on the inventory page, and the dialog shows it at once,
     * and again when the set is opened anew.
     */
    test('a photo given to a set shows in its dialog right after the upload', async ({managerPage: page}) => {
        const name = unique('Setfoto')
        const {inventoryId, artId} = await stockedInventory(page, name)
        await offerToEveryPartner(page, inventoryId)
        const setName = `${name} Paket`
        const made = await page.request.post(`/api/v1/inventories/${inventoryId}/sets`, {
            headers: await apiHeaders(page),
            data: {name: setName, description: '', position: 10, parts: [{artId, itemId: null, quantity: 1}]},
        })
        expect(made.ok(), await made.text()).toBe(true)

        await page.goto(`/org/inventory/edit/${inventoryId}`)
        const sets = page.getByTestId('inventory-sets')
        await sets.getByTestId(`set-row-${setName}`).getByRole('button', {name: `Set „${setName}“ bearbeiten`}).click()
        const field = page.getByTestId('set-editor').getByTestId('inventory-picture-field')
        await expect(field.locator('img')).toHaveCount(0)

        await field.locator('input[type="file"]').setInputFiles({
            name: 'set.png',
            mimeType: 'image/png',
            buffer: Buffer.from(SET_PICTURE, 'base64'),
        })

        const shown = field.locator('img')
        await expect(shown).toBeVisible()
        await expect.poll(() => shown.evaluate(image => (image as HTMLImageElement).naturalWidth)).toBeGreaterThan(0)

        await page.getByTestId('set-editor').getByRole('button', {name: 'Abbrechen'}).click()
        await sets.getByTestId(`set-row-${setName}`).getByRole('button', {name: `Set „${setName}“ bearbeiten`}).click()
        await expect(page.getByTestId('set-editor').getByTestId('inventory-picture-field').locator('img')).toBeVisible()
    })

    /**
     * A station gathering gear for an appointment finds a partner's set beside the kinds on the gear page.
     * Picking it puts its parts on the list, a number of the kind and the single piece, and the request the
     * list sends carries those parts and names the set in its first message.
     */
    test('a partner\'s set picked for an appointment becomes its parts and is named in the request',
        async ({managerPage: page, browser, request}) => {
            const headers = await apiHeaders(page)
            const ownStation = must(headers['X-Station-Id'], 'the station the borrower acts for')
            const lender = await pageAsThrowaway(browser, request, [], await partnerOf(request, ownStation, true))
            const lenderHeaders = await apiHeaders(lender)
            const camp = unique('Zeltlager')
            const {benches, lamp, setName} = await tentPackage(lender, camp)

            const shelf = await page.request.post('/api/v1/inventories', {
                headers,
                data: {name: unique('Festregal'), inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
            })
            expect(shelf.ok(), await shelf.text()).toBe(true)
            const ownKind = await page.request.post(`/api/v1/inventories/${(await shelf.json()).id}/arts`, {
                headers,
                data: {name: benches, note: ''},
            })
            expect(ownKind.ok(), await ownKind.text()).toBe(true)

            const start = new Date(Date.now() + 84 * 86_400_000).toISOString()
            const created = await page.request.post('/api/v1/events', {
                headers,
                data: {
                    name: unique('Sommerfest'),
                    description: '',
                    eventType: 'ONE_TIME',
                    startTime: start,
                    endTime: new Date(new Date(start).getTime() + 3 * 3_600_000).toISOString(),
                    requiresRegistration: false,
                },
            })
            expect(created.ok(), await created.text()).toBe(true)
            const eventId: number = (await created.json()).id
            const need = await page.request.post(`/api/v1/events/${eventId}/equipment`, {
                headers,
                data: {artId: (await ownKind.json()).id, quantity: 4, leadMinutes: 0, trailMinutes: 0},
            })
            expect(need.ok(), await need.text()).toBe(true)

            await page.goto(`/org/events/${eventId}/${stationDay(new Date(start))}`)
            await expect(page.getByTestId('app-shell')).toBeVisible()
            await page.getByRole('tab', {name: 'Ausrüstung'}).click()
            await page.getByTestId('equipment-borrow').click()
            await expect(page.getByTestId('collect-occasion')).toBeVisible()

            const offer = page.getByTestId('partner-set-offer').filter({hasText: setName})
            await expect(offer).toContainText('1 Set frei')
            await offer.getByTestId('set-offer-add').click()

            const lines = page.getByTestId('collected-line')
            await expect(lines.filter({hasText: `4x ${benches}`})).toHaveCount(1)
            await expect(lines.filter({hasText: `1x ${lamp}`})).toHaveCount(1)
            await expect(offer.getByTestId('set-offer-add'), 'the one free set is picked').toBeDisabled()

            await page.getByTestId('collected-send').click()
            await expect(page.getByTestId('collected-sent')).toBeVisible()
            await expect(page.getByTestId('collected-messages-missing')).toHaveCount(0)

            const listed = await lender.request.get('/api/v1/lending/requests', {headers: lenderHeaders})
            expect(listed.ok(), await listed.text()).toBe(true)
            const requests = (await listed.json()) as {request: {id: number}; itemSummary: string}[]
            const arrived = must(requests.find(entry => entry.itemSummary.includes(camp)), 'the request for the set arrived')

            const detail = await lender.request.get(`/api/v1/lending/requests/${arrived.request.id}`, {headers: lenderHeaders})
            expect(detail.ok(), await detail.text()).toBe(true)
            const items = ((await detail.json()).items as {item: {label: string; quantity: number}}[])
                .map(entry => `${entry.item.quantity}x ${entry.item.label}`)
            expect(items).toEqual(expect.arrayContaining([`4x ${benches}`, `1x ${lamp}`]))
            expect(items).toHaveLength(2)

            const thread = await lender.request.get(`/api/v1/lending/requests/${arrived.request.id}/messages`, {headers: lenderHeaders})
            expect(thread.ok(), await thread.text()).toBe(true)
            const said = ((await thread.json()) as {message: {message: string; isSystem: boolean}}[])
                .filter(entry => !entry.message.isSystem)
                .map(entry => entry.message.message)
            expect(said[0], 'the first message names the set').toBe(`1x ${setName}`)

            await lender.context().close()
            await page.request.delete(`/api/v1/events/${eventId}`, {headers})
        })

    /**
     * A lending station holds back one kind, a number of another, three of four games and four of eight
     * benches for the same day. The block page lists each of them, and a partner looking at that day still
     * finds the other kind's rest, the fourth game and four benches.
     */
    test('blocks of a kind, a number and chosen pieces leave the rest lendable', async ({managerPage: lender, request}) => {
        const lenderHeaders = await apiHeaders(lender)
        const lenderStation = must(lenderHeaders['X-Station-Id'], 'the lending station')
        const borrower = await partnerOf(request, lenderStation)
        const borrowerHeaders = sessionHeaders(await demoSignIn(request, must(borrower.email, 'the borrower signs in')), borrower.stationId)
        const shelf = unique('Spieleschrank')

        const created = await lender.request.post('/api/v1/inventories', {
            headers: lenderHeaders,
            data: {name: shelf, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
        })
        expect(created.ok(), await created.text()).toBe(true)
        const inventoryId: number = (await created.json()).id

        async function piece(name: string): Promise<number> {
            const made = await lender.request.post(`/api/v1/inventories/${inventoryId}/items`, {
                headers: lenderHeaders,
                data: {internalId: `${shelf}-${name}`, name},
            })
            expect(made.ok(), await made.text()).toBe(true)
            return (await made.json()).id
        }

        async function kind(name: string, count: number): Promise<number> {
            const made = await lender.request.post(`/api/v1/inventories/${inventoryId}/arts`, {headers: lenderHeaders, data: {name, note: ''}})
            expect(made.ok(), await made.text()).toBe(true)
            const artId: number = (await made.json()).id
            const itemIds: number[] = []
            for (let index = 1; index <= count; index++) itemIds.push(await piece(`${name} ${index}`))
            const kinded = await lender.request.put(`/api/v1/inventories/${inventoryId}/item-arts`, {headers: lenderHeaders, data: {artId, itemIds}})
            expect(kinded.ok(), await kinded.text()).toBe(true)
            return artId
        }

        const cards = await kind(`${shelf} Karten`, 2)
        const boards = await kind(`${shelf} Brettspiel`, 4)
        const games = [await piece('Catan'), await piece('Uno'), await piece('Twister'), await piece('Memory')]
        await offerToEveryPartner(lender, inventoryId)

        const day = stationDay(new Date(Date.now() + 50 * 86_400_000))
        const blocks = [
            {inventoryId, artId: cards, itemIds: [], quantity: null},
            {inventoryId, artId: boards, itemIds: [], quantity: 3},
            {inventoryId, artId: null, itemIds: games.slice(0, 3), quantity: null},
        ]
        for (const target of blocks) {
            const blocked = await lender.request.post('/api/v1/lending/blocks', {
                headers: lenderHeaders,
                data: {...target, blockFrom: day, blockTo: day, reason: 'Zeltlager'},
            })
            expect(blocked.ok(), await blocked.text()).toBe(true)
        }

        const benches = await lender.request.post('/api/v1/inventories', {
            headers: lenderHeaders,
            data: {name: `${shelf} Bierbänke`, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: true},
        })
        expect(benches.ok(), await benches.text()).toBe(true)
        const benchesId: number = (await benches.json()).id
        for (let index = 1; index <= 8; index++) {
            const bench = await lender.request.post(`/api/v1/inventories/${benchesId}/items`, {
                headers: lenderHeaders,
                data: {internalId: `${shelf}-BB${index}`, name: 'Bierbank'},
            })
            expect(bench.ok(), await bench.text()).toBe(true)
        }
        await offerToEveryPartner(lender, benchesId)
        const half = await lender.request.post('/api/v1/lending/blocks', {
            headers: lenderHeaders,
            data: {inventoryId: benchesId, artId: null, itemIds: [], quantity: 4, blockFrom: day, blockTo: day, reason: 'Zeltlager'},
        })
        expect(half.ok(), await half.text()).toBe(true)

        await lender.goto('/org/inventory/lending/blocks')
        const lines = lender.getByTestId('lending-block-line').filter({hasText: shelf})
        await expect(lines).toHaveCount(4)
        await expect(lines.filter({hasText: `${shelf} Karten`})).toHaveCount(1)
        await expect(lines.filter({hasText: '3 Stück'})).toContainText(`${shelf} Brettspiel`)
        await expect(lines.filter({hasText: 'Catan'})).toContainText(`Twister (${shelf}-Twister)`)

        const seen = await request.get(`/api/v1/federated/lending/products/${lenderStation}/${inventoryId}`, {
            headers: borrowerHeaders,
            params: {from: day, to: day},
        })
        expect(seen.ok(), await seen.text()).toBe(true)
        const product = (await seen.json()).product as {kinds: {artId: number | null; free: number}[]; pieces: {itemId: number; free: boolean}[]}
        expect(product.kinds.find(entry => entry.artId === cards)?.free ?? 0, 'the blocked kind').toBe(0)
        expect(product.kinds.find(entry => entry.artId === boards)?.free, 'one board game is left').toBe(1)
        expect(product.pieces.filter(entry => games.includes(entry.itemId) && entry.free).map(entry => entry.itemId), 'only the fourth game is left')
            .toEqual([games[3]])

        const seenBenches = await request.get(`/api/v1/federated/lending/products/${lenderStation}/${benchesId}`, {
            headers: borrowerHeaders,
            params: {from: day, to: day},
        })
        expect(seenBenches.ok(), await seenBenches.text()).toBe(true)
        const benchKinds = ((await seenBenches.json()).product as {kinds: {free: number}[]}).kinds
        expect(benchKinds.reduce((sum, entry) => sum + entry.free, 0), 'four of eight benches are left').toBe(4)
    })

    /**
     * A field of a kind marked to show in lending is filled in where the piece is edited: choosing the kind
     * in the edit dialog brings up its field at once. The value shows on the piece's page and in the
     * kind's column of the item list, and a partner reads it under the kind on the product page. A second
     * piece of the kind with another value makes the product page list both pieces under the kind, each
     * to be asked for on its own.
     */
    test('a shared kind field set while editing shows on the piece, in the list and at a partner',
        async ({managerPage: lender, browser, request}) => {
            const lenderHeaders = await apiHeaders(lender)
            const lenderStation = must(lenderHeaders['X-Station-Id'], 'the lending station')
            const borrower = await partnerOf(request, lenderStation, false, true)
            const shelf = unique('Leiterregal')
            const kindName = `${shelf} Steckleiter`

            const created = await lender.request.post('/api/v1/inventories', {
                headers: lenderHeaders,
                data: {name: shelf, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
            })
            expect(created.ok(), await created.text()).toBe(true)
            const inventoryId: number = (await created.json()).id
            const madeKind = await lender.request.post(`/api/v1/inventories/${inventoryId}/arts`,
                {headers: lenderHeaders, data: {name: kindName, note: ''}})
            expect(madeKind.ok(), await madeKind.text()).toBe(true)
            const artId: number = (await madeKind.json()).id
            const field = await lender.request.post(`/api/v1/inventories/${inventoryId}/fields`, {
                headers: lenderHeaders,
                data: {artId, itemId: null, key: 'laenge', label: 'Länge', fieldType: 'TEXT', required: false,
                    sortOrder: 0, config: {kind: 'TEXT', multiline: false, maxLength: 200}, sharedInLending: true},
            })
            expect(field.ok(), await field.text()).toBe(true)
            const edited = await lender.request.post(`/api/v1/inventories/${inventoryId}/items`, {
                headers: lenderHeaders,
                data: {internalId: `${shelf}-1`, name: 'Leiter eins'},
            })
            expect(edited.ok(), await edited.text()).toBe(true)
            const editedId: number = (await edited.json()).id
            const other = await lender.request.post(`/api/v1/inventories/${inventoryId}/items`, {
                headers: lenderHeaders,
                data: {internalId: `${shelf}-2`, name: 'Leiter zwei', artId,
                    metadata: {fields: {laenge: {kind: 'TEXT', value: '3 m'}}}},
            })
            expect(other.ok(), await other.text()).toBe(true)
            await offerToEveryPartner(lender, inventoryId)

            await lender.goto(`/org/inventory/detail/${inventoryId}`)
            await expect(lender.getByText(kindName).first(), 'the list is grouped by kind').toBeVisible()
            const editedRow = lender.getByRole('row').filter({hasText: 'Leiter eins'})
            const edit = lender.getByTestId('actions-menu').getByText('Bearbeiten')
            await expect(async () => {
                if (!(await edit.isVisible())) await editedRow.getByTestId('actions-menu-trigger').click()
                await expect(edit).toBeVisible({timeout: 2_000})
            }, 'the row menu opens once the list has settled').toPass()
            await edit.click()
            const dialog = lender.getByTestId('modal')
            await expect(dialog.getByText('Länge', {exact: true}), 'a piece of no kind has no kind field').toHaveCount(0)
            await dialog.getByTestId('label-select').first().click()
            await lender.getByRole('option', {name: kindName}).click()
            const lengthLabel = dialog.getByText('Länge', {exact: true})
            await expect(lengthLabel, 'the field of the kind shows as soon as the kind is chosen').toBeVisible()
            await lengthLabel.locator('xpath=..').locator('input').fill('2 m')
            await dialog.getByRole('button', {name: 'Speichern'}).click()
            await expect(dialog).toHaveCount(0)

            await lender.goto(`/org/inventory/item/${editedId}`)
            const values = lender.getByTestId('item-field-values')
            await expect(values, 'the piece page shows the value').toContainText('Länge')
            await expect(values).toContainText('2 m')

            await lender.goto(`/org/inventory/detail/${inventoryId}`)
            await lender.getByTestId('column-picker-trigger').click()
            await lender.getByTestId('column-picker-list').getByLabel(`Länge (${kindName})`).check()
            await lender.keyboard.press('Escape')
            await expect(lender.getByRole('row').filter({hasText: 'Leiter eins'}), 'the column of the kind shows the value')
                .toContainText('2 m')

            const borrowerPage = await pageAsThrowaway(browser, request, [], borrower)
            await borrowerPage.goto(`/org/inventory/lending/product/${lenderStation}/${inventoryId}`)
            const kindRow = borrowerPage.getByTestId('lending-product-kinds').locator('li').filter({hasText: kindName}).first()
            const kindValues = kindRow.getByTestId('lending-shared-values').first()
            await expect(kindValues, 'the partner reads the shared values under the kind').toContainText('Länge:')
            await expect(kindValues).toContainText('2 m')
            const pieces = kindRow.getByTestId('lending-kind-pieces').getByTestId('lending-product-pieces').locator('li')
            await expect(pieces, 'pieces that differ are listed under the kind').toHaveCount(2)
            await expect(pieces.filter({hasText: '2 m'})).toHaveCount(1)
            await expect(pieces.filter({hasText: '3 m'})).toHaveCount(1)
            await expect(kindRow.getByRole('button', {name: /in die Anfrageliste$/}), 'each piece is asked for on its own')
                .toHaveCount(2)
            await borrowerPage.context().close()
        })
})

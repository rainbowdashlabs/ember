/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders, clusterGearManagerPage, enterCluster} from './fixtures/auth'
import type {Page} from '@playwright/test'

/** One requirement as the requirements list returns it. */
interface Requirement {
    id: number
    inventoryId: number
    userType: string | null
    quantity: number
}

/** The inventory with its sizes, read the way its settings read it. */
async function inventoryNamed(page: Page, name: string): Promise<{id: number, hasSizes: boolean, homogeneous: boolean, sizes: {label: string}[]}> {
    const headers = await apiHeaders(page)
    const summaries: {id: number, name: string}[] = await page.request.get('/api/v1/inventories/summary', {headers}).then(r => r.json())
    const found = summaries.find(entry => entry.name === name)
    expect(found, 'the wizard created the inventory').toBeTruthy()
    return page.request.get(`/api/v1/inventories/${found!.id}`, {headers}).then(r => r.json())
}

test.describe('Creating an inventory with the wizard', () => {
    /**
     * Clothing members wear: the example answers what it holds, sizes and a field are written along the
     * way and a requirement sets who gets how many. Everything is created at the end, and the settings of
     * the new inventory open with taking stock offered.
     */
    test('clothing is created with its sizes, a field and a requirement, then taking stock is offered',
        async ({managerPage: page}) => {
            const name = `Wetterjacken ${Date.now()}`
            await page.goto('/station/inventory/manage')
            await page.getByTestId('create-inventory-wizard').click()
            await expect(page).toHaveURL(/\/station\/inventory\/new/)

            const next = () => page.getByTestId('wizard-next').click()
            const title = page.getByTestId('wizard-step-title')

            await page.getByTestId('inventory-example-CLOTHING').click()
            await next()
            await page.getByTestId('inventory-name').fill(name)
            await next()
            await expect(page.getByTestId('holds-proposal'), 'the example already answered what it holds')
                .toContainText('einheitliches Inventar')
            await next()
            await expect(title).toHaveText('Wem gehören die Stücke?')
            await page.getByTestId('inventory-owner').selectOption('EXTERNAL')
            await next()

            await expect(title).toHaveText('Welche Größen gibt es?')
            for (const size of ['M', 'L']) {
                await page.getByTestId('size-label').fill(size)
                await page.getByTestId('size-add').click()
            }
            await next()

            await expect(title).toHaveText('Was wird zu jedem Stück festgehalten?')
            await page.getByTestId('draft-field-preset-TEXT').click()
            await next()

            await expect(title).toHaveText('Wer soll wie viele davon haben?')
            await page.getByTestId('draft-requirement-add').click()
            const requirement = page.getByTestId('draft-requirement-0')
            await requirement.locator('select').last().selectOption('MEMBER')
            await next()

            await expect(title).toHaveText('Alles richtig?')
            await expect(page.getByTestId('wizard-summary-sizes')).toContainText('M, L')
            await expect(page.getByTestId('wizard-summary-owner')).toContainText('Extern')
            await page.getByTestId('wizard-finish').click()

            await expect(page.getByTestId('inventory-created-notice')).toBeVisible()
            await expect(page).toHaveURL(/\/station\/inventory\/edit\/\d+/)
            await expect(page, 'the mark is taken off the address, so a reload shows the notice no more')
                .not.toHaveURL(/created=1/)
            await expect(page.getByTestId('inventory-created-intake'), 'taking stock is the next thing offered')
                .toBeVisible()

            const created = await inventoryNamed(page, name)
            expect(created.homogeneous).toBe(true)
            expect(created.hasSizes).toBe(true)
            expect(created.sizes.map(size => size.label)).toEqual(['M', 'L'])

            const headers = await apiHeaders(page)
            const fields: {key: string, artId: number | null}[] = await page.request
                .get(`/api/v1/inventories/${created.id}/fields`, {headers}).then(r => r.json())
            expect(fields.map(field => [field.key, field.artId])).toEqual([['seriennummer', null]])

            const requirements: Requirement[] = await page.request.get('/api/v1/inventory-requirements', {headers}).then(r => r.json())
            const own = requirements.filter(entry => entry.inventoryId === created.id)
            expect(own.map(entry => [entry.userType, entry.quantity])).toEqual([['MEMBER', 1]])
            for (const entry of own) await page.request.delete(`/api/v1/inventory-requirements/${entry.id}`, {headers})

            await page.getByTestId('inventory-created-intake').click()
            await expect(page).toHaveURL(new RegExp(`/station/inventory/intake/${created.id}`))
        })

    /** A wizard left halfway is offered again in the same browser, and starting over forgets it. */
    test('a wizard left halfway is offered again and continues where it was left', async ({managerPage: page}) => {
        const name = `Halb angelegt ${Date.now()}`
        await page.goto('/station/inventory/new')
        await page.getByTestId('inventory-example-SET').click()
        await page.getByTestId('wizard-next').click()
        await page.getByTestId('inventory-name').fill(name)
        await expect.poll(() => page.evaluate(() => window.localStorage.getItem('creation_wizard_drafts') ?? ''),
            'the answers are kept once the typing pauses').toContain(name)

        await page.reload()
        await expect(page.getByTestId('wizard-draft')).toBeVisible()
        await page.getByTestId('wizard-draft-resume').click()
        await expect(page.getByTestId('wizard-step-title')).toHaveText('Wie heißt das Inventar?')
        await expect(page.getByTestId('inventory-name')).toHaveValue(name)

        await page.reload()
        await page.getByTestId('wizard-draft-restart').click()
        await expect(page.getByTestId('wizard-step-title')).toHaveText('Womit beginnen?')
        await page.reload()
        await expect(page.getByTestId('wizard-step-title')).toHaveText('Womit beginnen?')
        await expect(page.getByTestId('wizard-draft'), 'and a draft started over is not offered again').toHaveCount(0)
    })

    /**
     * An association creates its collections with the same wizard, through its own pages: the collection
     * gets its kind, and the settings open on the association's side, without taking stock, which the
     * association does not do.
     */
    test('an association creates a collection with a kind', async ({browser, request}) => {
        const page = await clusterGearManagerPage(browser, request)
        await enterCluster(page)
        const name = `Verbandskiste ${Date.now()}`

        await page.goto('/cluster/inventory')
        await page.getByTestId('create-inventory-wizard').click()
        await expect(page).toHaveURL(/\/cluster\/inventory\/new/)

        const next = () => page.getByTestId('wizard-next').click()
        await page.getByTestId('inventory-example-SET').click()
        await next()
        await page.getByTestId('inventory-name').fill(name)
        await next()
        await next()
        await next()
        await expect(page.getByTestId('wizard-step-title')).toHaveText('Welche Dinge liegen in der Sammlung?')
        await page.getByTestId('draft-art-add').click()
        await page.getByTestId('art-name').fill('Verbandtasche')
        await next()
        await next()
        await expect(page.getByTestId('wizard-summary-arts')).toContainText('Verbandtasche')
        await page.getByTestId('wizard-finish').click()

        await expect(page).toHaveURL(/\/cluster\/inventory\/edit\/\d+/)
        await expect(page.getByTestId('inventory-created-notice')).toBeVisible()
        await expect(page.getByTestId('inventory-created-intake')).toHaveCount(0)
        await page.context().close()
    })
})

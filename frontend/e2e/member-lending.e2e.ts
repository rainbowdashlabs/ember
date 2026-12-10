/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Page} from '@playwright/test'
import {apiHeaders, expect, freshStepUpProof, test} from './fixtures/auth'
import {displayedDay, stationDayAhead} from './fixtures/stationDay'
import {unique} from './fixtures/unique'

/** A tent of the station's own, offered to its members. */
async function tentForMembers(page: Page, headers: Record<string, string>): Promise<{inventoryId: number; name: string}> {
    const label = unique('Zelte')
    const made = await page.request.post('/api/v1/inventories', {
        headers,
        data: {name: label, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: true},
    })
    expect(made.ok(), `the station keeps an inventory of tents (${await made.text()})`).toBeTruthy()
    const inventoryId = (await made.json()).id
    const name = `Zelt ${label}`
    const item = await page.request.post(`/api/v1/inventories/${inventoryId}/items`, {
        headers,
        data: {internalId: `${label}-1`, name},
    })
    expect(item.ok(), `a tent is recorded (${await item.text()})`).toBeTruthy()
    const offered = await page.request.put(`/api/v1/lending/shares/inventory/${inventoryId}?audience=MEMBERS`, {
        headers,
        data: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []},
    })
    expect(offered.ok(), `the tents are offered to the members (${await offered.text()})`).toBeTruthy()
    return {inventoryId, name}
}

/** The member the page is signed in as, at the station it works in. */
async function signedInMember(page: Page): Promise<number> {
    const session = await page.request.get('/api/v1/session', {headers: await apiHeaders(page)})
    const memberId = (await session.json()).member?.id
    expect(memberId, 'the member page is signed in as a member of a station').toBeTruthy()
    return memberId
}

interface HeldPermission {
    id: number
    permission: string
}

/**
 * Gives a member the right to borrow from the own station, beside what they hold directly, and hands back what takes
 * it away again. Changing somebody's rights asks for a fresh proof, so the manager gives one each time.
 */
async function grantBorrowing(manager: Page, headers: Record<string, string>, memberId: number): Promise<() => Promise<void>> {
    const all: HeldPermission[] = await (await manager.request.get('/api/v1/permissions', {headers})).json()
    const borrowing = all.find(entry => entry.permission === 'INVENTORY_LENDING_MEMBER')
    expect(borrowing, 'the station knows the right to borrow').toBeTruthy()
    const held: HeldPermission[] = await (await manager.request.get(`/api/v1/station-members/${memberId}/permissions`, {headers})).json()
    const before = held.map(entry => entry.id)

    async function holdOnly(permissionIds: number[]): Promise<void> {
        await freshStepUpProof(manager)
        const set = await manager.request.put(`/api/v1/station-members/${memberId}/permissions`, {headers, data: {permissionIds}})
        expect(set.ok(), `the member's rights are set (${await set.text()})`).toBeTruthy()
    }

    await holdOnly([...new Set([...before, borrowing!.id])])
    return () => holdOnly(before)
}

/**
 * A member borrows from their own station: the lending manager lends a tent to them, hands it out, and the member
 * finds it among their own gear until it comes back. A loan whose last day has passed shows as overdue on both sides.
 */
test.describe('Lending to members', () => {
    test('a tent lent to a member shows in their gear, overdue after its last day, and leaves it when it comes back',
        async ({managerPage: manager, memberPage: member}) => {
            const headers = await apiHeaders(manager)
            const memberHeaders = await apiHeaders(member)
            expect(memberHeaders['X-Station-Id'], 'the member belongs to the manager\'s station')
                .toBe(headers['X-Station-Id'])
            const memberId = await signedInMember(member)
            const tent = await tentForMembers(manager, headers)
            const lastDay = stationDayAhead(-1)

            const lent = await manager.request.post('/api/v1/lending/member-loans', {
                headers,
                data: {
                    memberId,
                    dateFrom: stationDayAhead(-3),
                    dateTo: lastDay,
                    occasion: 'Zeltlager',
                    lines: [{inventoryId: tent.inventoryId, quantity: 1}],
                },
            })
            expect(lent.ok(), `the manager lends the tent to the member (${await lent.text()})`).toBeTruthy()
            const loanId = (await lent.json()).request.id

            await manager.goto(`/station/inventory/lending/request/${loanId}`)
            await manager.getByRole('button', {name: 'Ausgeben'}).click()
            await expect(manager.getByTestId('lending-start-return-check'), 'the tent is out').toBeVisible()
            await expect(manager.getByText('Überfällig').first(), 'past its last day the loan reads as overdue').toBeVisible()

            await member.goto('/station/profile/inventory')
            const borrowed = member.getByTestId('borrowed-gear')
            await expect(borrowed, 'the member finds the tent among their gear').toContainText(tent.name)
            await expect(borrowed).toContainText(`Ausgeliehen bis ${displayedDay(lastDay)}`)
            await expect(borrowed.getByTestId('borrowed-overdue'), 'and sees that it is overdue').toHaveText('Überfällig')

            await manager.getByTestId('lending-start-return-check').click()
            await manager.getByTestId('lending-return-OK').first().click()
            await manager.getByTestId('lending-return-submit').click()
            await expect(manager.getByTestId('lending-start-return-check'), 'the tent is back').toHaveCount(0)

            await member.reload()
            await expect(member.getByTestId('borrowed-gear'), 'the member holds it no longer').toHaveCount(0)
        })

    /**
     * A member's own way in: the catalog of the own station, an own list sent as a loan request, and the loans
     * under "Meine Ausleihen". The member is given the right to borrow for the story and loses it again after it;
     * the manager only approves.
     */
    test('a list sent from the own catalog becomes a loan the member follows until it is approved',
        async ({managerPage: manager, memberPage: member}) => {
            const headers = await apiHeaders(manager)
            const memberId = await signedInMember(member)
            const tent = await tentForMembers(manager, headers)
            const day = stationDayAhead(75)
            const takeBack = await grantBorrowing(manager, headers, memberId)
            try {
                await member.goto(`/station/inventory/lending/own/product/${tent.inventoryId}`)
                await member.getByTestId('lending-cart-add').first().click()
                await expect(member.getByTestId('lending-row-in-cart').first(), 'the tent is on the own list').toBeVisible()

                await member.goto('/station/inventory/lending/own/cart')
                await expect(member.getByTestId('lending-cart-line').filter({hasText: tent.name.replace('Zelt ', '')}))
                    .toBeVisible()
                await member.getByTestId('lending-cart-from').fill(day)
                await member.getByTestId('lending-cart-from').blur()
                await member.getByTestId('lending-cart-occasion').fill('Zeltlager')
                await member.getByTestId('lending-cart-occasion').blur()
                const send = member.getByTestId('lending-cart-send')
                await expect(send).toBeEnabled()
                await send.click()

                const sent = member.getByTestId('lending-cart-own-loans').getByRole('link').first()
                await expect(sent, 'the list became an own loan').toBeVisible()
                const loanId = Number((await sent.getAttribute('href'))?.match(/\/own\/loans\/(\d+)/)?.[1])
                expect(loanId, 'the outcome links the loan').toBeGreaterThan(0)

                await member.goto('/station/inventory/lending/own/loans')
                const row = member.locator(`[data-testid="own-loan-row"][data-loan-id="${loanId}"]`)
                await expect(row, 'the loan waits under Meine Ausleihen').toContainText('Angefragt')
                await expect(row).toContainText(displayedDay(day))

                await manager.goto(`/station/inventory/lending/request/${loanId}`)
                await manager.getByRole('button', {name: 'Genehmigen'}).click()
                await expect(manager.getByText('Genehmigt').first(), 'the station approves it').toBeVisible()

                await member.reload()
                await expect(row, 'and the member reads it as approved').toContainText('Genehmigt')
            } finally {
                await takeBack()
            }
        })
})

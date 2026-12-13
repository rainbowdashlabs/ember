/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {draftCatalogCart} from './draftCart'
import {memberLoanLines, memberLoanSource, MEMBER_LOAN_KEY} from './memberLoanSource'

/** The list a manager puts together for a member, which lives only in the dialog. */
describe('draftCatalogCart', () => {
    it('collects lines, adding to a row it already holds', async () => {
        const cart = draftCatalogCart('own')
        await cart.add({lendingStationUid: 'own', inventoryId: 1, artId: 3, quantity: 2, inventoryName: 'Zelt', lineName: 'Groß'})
        await cart.add({lendingStationUid: 'own', inventoryId: 1, artId: 3, quantity: 1})
        const view = await cart.add({lendingStationUid: 'own', inventoryId: 1, itemId: 9, quantity: 1})

        expect(view.lines.map(line => [line.inventoryId, line.artId, line.itemId, line.quantity, line.stationId])).toEqual([
            [1, 3, null, 3, 'own'],
            [1, null, 9, 1, 'own'],
        ])
        expect(view.lines[0]?.inventoryName).toBe('Zelt')
    })

    it('changes and drops lines and keeps its days', async () => {
        const cart = draftCatalogCart('own')
        const added = await cart.add({lendingStationUid: 'own', inventoryId: 1, quantity: 1})
        const lineId = added.lines[0]!.id

        expect((await cart.setQuantity(lineId, 4)).lines[0]?.quantity).toBe(4)
        expect((await cart.setDetails({dateFrom: '2030-06-12', dateTo: '2030-06-13', occasion: 'Zeltlager'})).occasion).toBe('Zeltlager')
        expect((await cart.remove(lineId)).lines).toEqual([])
        expect((await cart.read()).dateFrom).toBe('2030-06-12')
        await expect(cart.checkout()).rejects.toThrow()
    })

    it('starts from a kept list and hands every change on', async () => {
        const kept: number[] = []
        const cart = draftCatalogCart('own', {
            initial: {dateFrom: '2030-06-12', dateTo: null, occasion: '', note: '', estimateCents: null, longestDays: null, depositCents: null, lines: [
                {id: 4, stationId: 'own', stationName: '', inventoryId: 1, inventoryName: '', artId: null, itemId: null, setId: null,
                    lineName: '', pictureKey: null, quantity: 1, price: null, cover: null},
            ]},
            saved: list => kept.push(list.lines.length),
        })

        const added = await cart.add({lendingStationUid: 'own', inventoryId: 2, quantity: 1})
        expect(added.lines.map(line => line.id)).toEqual([4, 5])
        expect(added.dateFrom).toBe('2030-06-12')
        await cart.remove(4)
        expect(kept).toEqual([2, 1])
    })

    it('starts empty for every dialog', async () => {
        const first = memberLoanSource('own')
        await first.cart.add({lendingStationUid: 'own', inventoryId: 1, quantity: 1})

        expect(first.key).toBe(MEMBER_LOAN_KEY)
        expect(first.labels.list.add).toBe('lendToMember.add')
        expect((await memberLoanSource('own').cart.read()).lines).toEqual([])
    })
})

describe('memberLoanLines', () => {
    it('turns the list into the lines of the loan', async () => {
        const cart = draftCatalogCart('own')
        const view = await cart.add({lendingStationUid: 'own', inventoryId: 1, artId: 3, quantity: 2})

        expect(memberLoanLines(view.lines)).toEqual([{inventoryId: 1, artId: 3, itemId: null, quantity: 2}])
    })
})

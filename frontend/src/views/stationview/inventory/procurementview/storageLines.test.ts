/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {MAX_QUANTITY, newStorageLine, storageLinesToRequest, storageLineValid, storagePieceCount, type StorageLineDraft} from './storageLines'

function line(overrides: Partial<StorageLineDraft>): StorageLineDraft {
    return {...newStorageLine(), ...overrides}
}

/** Lines of pieces for storage: when one can be sent, how many pieces they make, and how the server gets them. */
describe('storageLines', () => {
    it('starts a line at one piece without size or price', () => {
        expect(line({})).toMatchObject({sizeId: '', quantity: 1, priceCents: null, priceInvalid: false})
        const first = newStorageLine()
        expect(newStorageLine([first]).key).not.toBe(first.key)
    })

    it('takes a whole number of pieces within the limit and a price that is an amount or none', () => {
        expect(storageLineValid(line({quantity: 1}))).toBe(true)
        expect(storageLineValid(line({quantity: MAX_QUANTITY, priceCents: 0}))).toBe(true)
        expect(storageLineValid(line({quantity: 0}))).toBe(false)
        expect(storageLineValid(line({quantity: MAX_QUANTITY + 1}))).toBe(false)
        expect(storageLineValid(line({quantity: 1.5}))).toBe(false)
        expect(storageLineValid(line({quantity: undefined}))).toBe(false)
        expect(storageLineValid(line({priceInvalid: true}))).toBe(false)
        expect(storageLineValid(line({priceCents: -1}))).toBe(false)
    })

    it('counts the pieces of the lines that can be sent', () => {
        expect(storagePieceCount([line({quantity: 2}), line({quantity: 1}), line({quantity: 0})])).toBe(3)
    })

    it('sends sizes as numbers and leaves out what is empty', () => {
        expect(storageLinesToRequest([line({sizeId: '8', quantity: 2, priceCents: 4500}), line({})]))
            .toEqual([{sizeId: 8, quantity: 2, priceCents: 4500}, {sizeId: undefined, quantity: 1, priceCents: undefined}])
    })
})

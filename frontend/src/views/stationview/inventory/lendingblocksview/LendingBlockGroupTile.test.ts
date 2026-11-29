/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import LendingBlockGroupTile from './LendingBlockGroupTile.vue'
import type {BlockLine, GroupedBlock} from './types'

const i18n = createI18n({
    legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false,
    messages: {
        'de-DE': {
            lending: {
                blockItemAll: 'Alle Gegenstände',
                blockMorePieces: '{pieces} und {count} weitere',
                blockAmount: '{count} Stück',
                blockTakesAll: 'nimmt alle {count}',
            },
        },
        en: {},
    },
})

function line(extra: Partial<BlockLine>): BlockLine {
    return {blockId: 1, inventoryName: 'Spiele', kindName: null, pieces: [], quantity: null, stock: null, ...extra}
}

function tile(lines: BlockLine[]) {
    const group: GroupedBlock = {key: 'k', blockFrom: '2030-06-01', blockTo: '2030-06-02', reason: '', isFullBlock: false, lines, blockIds: [1]}
    return mount(LendingBlockGroupTile, {props: {group}, global: {plugins: [i18n]}})
}

/** A block line shows what it holds back, cuts long piece lists and points out a number above the stock. */
describe('LendingBlockGroupTile', () => {
    it('cuts the pieces after three and shows no amount for them', () => {
        const text = tile([line({pieces: ['Catan', 'Uno', 'Twister', 'Memory', 'Skat']})]).text()
        expect(text).toContain('Catan, Uno, Twister und 2 weitere')
        expect(text).not.toContain('Stück')
    })

    it('shows a whole inventory without an amount and a number with its amount', () => {
        const rows = tile([line({}), line({blockId: 2, kindName: 'Brettspiele', quantity: 4, stock: 6})])
            .findAll('[data-testid="lending-block-line"]')
        expect(rows[0]!.text()).toContain('Alle Gegenstände')
        expect(rows[0]!.text()).not.toContain('Stück')
        expect(rows[1]!.text()).toContain('Brettspiele')
        expect(rows[1]!.text()).toContain('4 Stück')
    })

    it('points out a number above what is there now', () => {
        const wrapper = tile([line({quantity: 4, stock: 3}), line({blockId: 2, quantity: 4, stock: 4})])
        const hints = wrapper.findAll('[data-testid="lending-block-shortfall"]')
        expect(hints).toHaveLength(1)
        expect(hints[0]!.text()).toContain('nimmt alle 3')
    })
})

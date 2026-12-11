/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import BankTransferLines from './BankTransferLines.vue'

/** Payee, IBAN and purpose for a transfer by hand, each on a line to copy. */
describe('BankTransferLines', () => {
    it('shows each detail on its own line and copies it, the IBAN without spaces', async () => {
        const writeText = vi.fn().mockResolvedValue(undefined)
        Object.defineProperty(navigator, 'clipboard', {value: {writeText}, configurable: true})
        const lines = await mountSuspended(BankTransferLines, {
            props: {payee: 'Förderverein', iban: 'DE89 3704 0044 0532 0130 00', purpose: 'BFBUDHS Beitrag 2026', testId: 'transfer'},
        })

        expect(lines.findAll('dd').map(line => line.text())).toEqual(['Förderverein', 'DE89 3704 0044 0532 0130 00', 'BFBUDHS Beitrag 2026'])
        await lines.get('[data-testid="transfer-copy-iban"]').trigger('click')
        await lines.get('[data-testid="transfer-copy-purpose"]').trigger('click')
        await flushPromises()

        expect(writeText.mock.calls).toEqual([['DE89370400440532013000'], ['BFBUDHS Beitrag 2026']])
    })
})

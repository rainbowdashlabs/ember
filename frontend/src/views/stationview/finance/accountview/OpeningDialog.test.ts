/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import OpeningDialog from './OpeningDialog.vue'

const ledger = vi.hoisted(() => ({
    setOpening: vi.fn(),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function dialog(severalFunds: boolean, openingOn: string | null = '2026-01-01', openingCents: number | null = 12345): Promise<VueWrapper> {
    view = await mountFinancePage(OpeningDialog, {
        props: {modelValue: true, accountId: 4, openingOn, openingCents, severalFunds, onSaved: vi.fn()},
    })
    return view
}

async function submit(wrapper: VueWrapper) {
    await wrapper.get('[data-testid="finance-opening-submit"]').trigger('click')
    await flushPromises()
}

/** The day an account's books start and what it held then, on an account with one fund or several. */
describe('OpeningDialog', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        ledger.setOpening.mockResolvedValue({openingOn: '2026-02-01', balanceCents: 12345})
    })

    it('shows the amount with several funds, with the hint that the first fund takes the rest', async () => {
        const wrapper = await dialog(true)

        expect((wrapper.get('[data-testid="finance-opening-amount"]').element as HTMLInputElement).value).toBe('123,45')
        expect(wrapper.get('[data-testid="finance-opening-funds"]').text()).toContain('Der erste Topf bekommt')
    })

    it('sends no amount when only the day changes', async () => {
        const wrapper = await dialog(true)

        await wrapper.get('[data-testid="finance-opening-day"]').setValue('2026-02-01')
        await submit(wrapper)

        expect(ledger.setOpening).toHaveBeenCalledWith(4, {openingOn: '2026-02-01', openingBalanceCents: null})
    })

    it('sets only the day on an account with several funds and no day yet', async () => {
        const wrapper = await dialog(true, null, null)

        await wrapper.get('[data-testid="finance-opening-day"]').setValue('2026-03-01')
        await submit(wrapper)

        expect(ledger.setOpening).toHaveBeenCalledWith(4, {openingOn: '2026-03-01', openingBalanceCents: null})
    })

    it('sends a changed amount', async () => {
        const wrapper = await dialog(false)

        await wrapper.get('[data-testid="finance-opening-amount"]').setValue('200,00')
        await submit(wrapper)

        expect(ledger.setOpening).toHaveBeenCalledWith(4, {openingOn: '2026-01-01', openingBalanceCents: 20000})
        expect(wrapper.find('[data-testid="finance-opening-funds"]').exists()).toBe(false)
    })
})

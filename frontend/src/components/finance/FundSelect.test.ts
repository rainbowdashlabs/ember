/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountFinancePage} from '@/test/finance'
import {AccountAccess} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceFund} from '@/test/mocks/factories'
import type {FinanceSource} from './financeSource'
import FundSelect from './FundSelect.vue'
import {NO_REACH} from './reach'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({}))
vi.mock('@/api/finance', () => api)

const FIRST = createFinanceFund({id: 31, name: 'Förderverein'})
const YOUTH = createFinanceFund({id: 32, name: 'Jugend'})
const OTHER_FIRST = createFinanceFund({id: 41, name: 'Verein'})
const OTHER_SECOND = createFinanceFund({id: 42, name: 'Kasse'})
const SOURCE = {
    partner: null,
    funds: vi.fn(async (accountId: number) => accountId === 4 ? [FIRST, YOUTH] : [OTHER_FIRST, OTHER_SECOND]),
} as unknown as FinanceSource

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function select(modelValue: number | null, more: Record<string, unknown> = {}): Promise<VueWrapper> {
    view = await mountFinancePage(FundSelect, {
        props: {
            modelValue,
            reach: NO_REACH,
            accountId: 4,
            source: SOURCE,
            ...more,
        },
    })
    await flushPromises()
    return view
}

/** The fund picker falls back to the first fund for a value that is empty or no longer among its choices. */
describe('FundSelect', () => {
    it('replaces a fund that is not among the account\'s funds with the first one', async () => {
        const wrapper = await select(99)

        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([FIRST.id])
    })

    it('takes the first fund again once a reset empties the value on the same account', async () => {
        const wrapper = await select(YOUTH.id)
        expect(wrapper.emitted('update:modelValue')).toBeUndefined()

        await wrapper.setProps({modelValue: null})
        await flushPromises()

        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([FIRST.id])
    })

    it('keeps a fund chosen together with a new account', async () => {
        const wrapper = await select(YOUTH.id)

        await wrapper.setProps({accountId: 5, modelValue: OTHER_SECOND.id})
        await flushPromises()

        expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    })

    it('offers only the funds whose books the view\'s reach keeps, where the fund is booked on', async () => {
        const reach = {accounts: [], funds: [{account: createFinanceAccount({id: 4}), fund: YOUTH, access: AccountAccess.BOOKKEEPER}]}
        const wrapper = await select(null, {reach, keptOnly: true})

        expect(wrapper.findAll('option').map(option => option.text())).toEqual([YOUTH.name])
        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([YOUTH.id])
    })
})

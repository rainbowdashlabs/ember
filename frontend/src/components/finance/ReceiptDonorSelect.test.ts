/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import type {FinanceReceiptDonor} from '@/api/generated/schema'
import ReceiptDonorSelect from './ReceiptDonorSelect.vue'

const api = vi.hoisted(() => ({
    listReceiptGuardians: vi.fn(async (): Promise<FinanceReceiptDonor[]> => []),
}))

vi.mock('@/api/finance', () => api)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function select(guardians: FinanceReceiptDonor[]) {
    api.listReceiptGuardians.mockResolvedValue(guardians)
    const picked = vi.fn()
    view = await mountSuspended(ReceiptDonorSelect, {
        props: {modelValue: null, memberId: 7, memberName: 'Mia Becker', 'onUpdate:modelValue': picked},
    })
    await flushPromises()
    return {wrapper: view, picked}
}

/** Who a donation receipt names as donor: the member, or one of their guardians. */
describe('ReceiptDonorSelect', () => {
    it('offers the member and their guardians and hands on the guardian picked', async () => {
        const {wrapper, picked} = await select([{memberId: 3, name: 'Paul Becker'}])

        expect(api.listReceiptGuardians).toHaveBeenCalledWith(7)
        const options = wrapper.get('[data-testid="finance-document-donor"]').findAll('option').map(option => option.text())
        expect(options).toEqual(['Mia Becker', 'Paul Becker'])
        await wrapper.get('[data-testid="finance-document-donor"]').setValue('3')
        expect(picked).toHaveBeenLastCalledWith(3)
    })

    it('shows nothing for a member nobody looks after', async () => {
        const {wrapper} = await select([])

        expect(wrapper.find('[data-testid="finance-document-donor"]').exists()).toBe(false)
    })
})

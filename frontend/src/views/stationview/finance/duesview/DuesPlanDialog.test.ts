/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {createFinanceAccount, createFinanceCategory, createFinanceDuesPlan} from '@/test/mocks/factories'
import DuesPlanDialog from './DuesPlanDialog.vue'

const api = vi.hoisted(() => ({
    listFunds: vi.fn(async () => []),
    createDuesPlan: vi.fn(),
    updateDuesPlan: vi.fn(async (_id: number, change: unknown) => change),
}))

vi.mock('@/api/finance', () => api)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

/** The dues plan dialog lets members set their own dues through its switch. */
describe('DuesPlanDialog', () => {
    it('saves the switch that lets members pay more', async () => {
        const plan = createFinanceDuesPlan({accountId: 1, categoryId: 1})
        view = await mountSuspended(DuesPlanDialog, {
            props: {
                modelValue: true,
                plan,
                accounts: [createFinanceAccount({id: 1})],
                categories: [createFinanceCategory({id: 1})],
                choices: {groups: [], tags: [], members: []},
                today: '2026-01-15',
                onSaved: () => {},
            },
            global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
        })

        await view.get('[data-testid="finance-dues-plan-members-raise"] button[role="switch"]').trigger('click')
        await view.get('[data-testid="finance-dues-plan-save"]').trigger('click')
        await flushPromises()

        expect(api.updateDuesPlan).toHaveBeenCalledWith(plan.id, expect.objectContaining({membersRaise: true}))
    })
})

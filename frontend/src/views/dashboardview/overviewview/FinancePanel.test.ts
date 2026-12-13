/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import {ref} from 'vue'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import FinancePanel from './FinancePanel.vue'

const counted = vi.hoisted(() => ({value: {financeInvoices: 0, financeReimbursements: 0, financeOwn: 0}}))
vi.mock('@/composables/useSidebarCounts', () => ({useSidebarCounts: () => ({counts: ref(counted.value)})}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({stationTimezone: ref('Europe/Berlin')})}))

/** A card that reports at once whether it shows anything, as the real ones do once they have loaded. */
function card(testId: string, shown: boolean) {
    return {emits: ['shown'], template: `<div data-testid="${testId}"/>`, mounted(this: {$emit: (event: string, value: boolean) => void}) {
        this.$emit('shown', shown)
    }}
}

function hidden(wrapper: ReturnType<typeof panel>): boolean {
    return (wrapper.get('[data-testid="dashboard-finance"]').attributes('style') ?? '').includes('display: none')
}

function panel(dues = true, reimbursements = true) {
    return mount(FinancePanel, {
        global: {
            plugins: [createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})],
            stubs: {
                OwnDuesCard: card('own-dues', dues),
                OwnReimbursementsCard: card('own-reimbursements', reimbursements),
                RowLink: {template: '<a><slot/></a>'},
            },
        },
    })
}

/** The finances on the dashboard: the reader's own dues and what waits in the bookkeeping, each with its count. */
describe('the finance panel of the dashboard', () => {
    it('shows the own dues and the invoices and reimbursements that wait', () => {
        counted.value = {financeInvoices: 2, financeReimbursements: 3, financeOwn: 1}
        const wrapper = panel()

        expect(wrapper.find('[data-testid="own-dues"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="own-reimbursements"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="dashboard-finance-invoices"]').text()).toContain('2')
        expect(wrapper.get('[data-testid="dashboard-finance-reimbursements"]').text()).toContain('3')
    })

    it('leaves out what has nothing waiting', () => {
        counted.value = {financeInvoices: 0, financeReimbursements: 0, financeOwn: 0}
        const wrapper = panel()

        expect(wrapper.find('[data-testid="dashboard-finance-invoices"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="dashboard-finance-reimbursements"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="own-dues"]').exists()).toBe(true)
    })

    it('leaves itself out while it holds nothing, and shows as soon as one card has something', async () => {
        counted.value = {financeInvoices: 0, financeReimbursements: 0, financeOwn: 0}
        const empty = panel(false, false)
        await empty.vm.$nextTick()
        expect(hidden(empty)).toBe(true)

        const withDues = panel(true, false)
        await withDues.vm.$nextTick()
        expect(hidden(withDues)).toBe(false)

        counted.value = {financeInvoices: 1, financeReimbursements: 0, financeOwn: 0}
        const withTask = panel(false, false)
        await withTask.vm.$nextTick()
        expect(hidden(withTask)).toBe(false)
    })
})

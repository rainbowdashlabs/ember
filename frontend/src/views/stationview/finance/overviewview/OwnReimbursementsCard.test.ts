/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import {ReimbursementAction, ReimbursementStatus, StationPermission, type FinanceReimbursement} from '@/api/generated/schema'
import {createFinanceReimbursement} from '@/test/mocks/factories'
import OwnReimbursementsCard from './OwnReimbursementsCard.vue'

const api = vi.hoisted(() => ({
    listOwnReimbursements: vi.fn(async (): Promise<FinanceReimbursement[]> => []),
    submitReimbursement: vi.fn(async () => ({})),
    updateReimbursement: vi.fn(async () => ({})),
    withdrawReimbursement: vi.fn(async () => {}),
    getReimbursementReceipt: vi.fn(),
    searchReimbursementEvents: vi.fn(async () => []),
}))

vi.mock('@/api/finance', () => api)

const held = vi.hoisted(() => ({permissions: [] as string[]}))

vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: (permission: string) => held.permissions.includes(permission), isModuleEnabled: () => true}),
}))

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

async function card() {
    const wrapper = mount(OwnReimbursementsCard, {global: {plugins: [i18n()], stubs: {Modal: {template: '<div><slot/></div>'}}}})
    await flushPromises()
    return wrapper
}

beforeEach(() => {
    vi.clearAllMocks()
    held.permissions = [StationPermission.FINANCE_REIMBURSE]
})

describe('the reimbursements of a member', () => {
    it('shows where each stands, the reason of a rejected one, one kept by a former partner, and changes only until approved', async () => {
        api.listOwnReimbursements.mockResolvedValue([
            createFinanceReimbursement({id: 1, actions: [ReimbursementAction.EDIT, ReimbursementAction.WITHDRAW]}),
            createFinanceReimbursement({id: 6, status: ReimbursementStatus.ASSIGNED, accountId: 2, fundId: 3, actions: [ReimbursementAction.EDIT, ReimbursementAction.WITHDRAW]}),
            createFinanceReimbursement({id: 7, status: ReimbursementStatus.APPROVED, accountId: 2, fundId: 3}),
            createFinanceReimbursement({id: 8, status: ReimbursementStatus.APPROVED, remoteState: ReimbursementStatus.APPROVED, formerPartner: true}),
            createFinanceReimbursement({id: 2, status: ReimbursementStatus.REJECTED, rejectReason: 'Doppelt', invoiceId: null}),
            createFinanceReimbursement({id: 3, status: ReimbursementStatus.PAID, paidOn: '2026-06-10'}),
        ])
        const wrapper = await card()

        expect(wrapper.get('[data-testid="finance-reimbursement-reason-2"]').text()).toBe('Abgelehnt: Doppelt')
        expect(wrapper.get('[data-testid="finance-reimbursement-3"]').text()).toContain('Ausgezahlt am 10.06.2026')
        expect(wrapper.find('[data-testid="finance-reimbursement-edit-1"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-withdraw-6"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="finance-reimbursement-6"]').text()).toContain('Zugeordnet')
        expect(wrapper.find('[data-testid="finance-reimbursement-edit-7"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-reimbursement-former-partner-8"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-former-partner-7"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-reimbursement-edit-3"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-reimbursement-receipt-2"]').exists()).toBe(false)
    })

    it('shows the open rest of a reimbursement paid out in part', async () => {
        api.listOwnReimbursements.mockResolvedValue([
            createFinanceReimbursement({id: 4, status: ReimbursementStatus.APPROVED, amountCents: 5000, paidCents: 2000}),
            createFinanceReimbursement({id: 5, status: ReimbursementStatus.APPROVED, amountCents: 5000}),
        ])
        const wrapper = await card()

        expect(wrapper.get('[data-testid="finance-reimbursement-sum-4"]').text()).toContain('(offen 30,00')
        expect(wrapper.get('[data-testid="finance-reimbursement-sum-5"]').text()).not.toContain('offen')
    })

    it('files a reimbursement with the organisation, with its receipt and its amount in cents', async () => {
        const wrapper = await card()
        await wrapper.get('[data-testid="finance-reimbursement-create"]').trigger('click')
        await wrapper.get('[data-testid="finance-reimbursement-description"]').setValue(' Getränke ')
        await wrapper.get('[data-testid="finance-reimbursement-amount"]').setValue('45,90')
        expect(wrapper.find('[data-testid="finance-reimbursement-account"]').exists()).toBe(false)

        expect(wrapper.get('[data-testid="finance-reimbursement-submit"]').attributes('disabled')).toBeDefined()
        const file = new File(['png'], 'beleg.png', {type: 'image/png'})
        wrapper.findComponent(FileUploadField).vm.$emit('select', file)
        await flushPromises()
        await wrapper.get('[data-testid="finance-reimbursement-submit"]').trigger('click')
        await flushPromises()

        expect(api.submitReimbursement).toHaveBeenCalledWith({file, description: 'Getränke', amountCents: 4590, eventId: null})
        expect(api.listOwnReimbursements).toHaveBeenCalledTimes(2)
    })

    it('withdraws a submitted reimbursement only after asking', async () => {
        api.listOwnReimbursements.mockResolvedValue([createFinanceReimbursement({id: 1, actions: [ReimbursementAction.EDIT, ReimbursementAction.WITHDRAW]})])
        const wrapper = await card()
        await wrapper.get('[data-testid="finance-reimbursement-withdraw-1"]').trigger('click')

        expect(api.withdrawReimbursement).not.toHaveBeenCalled()
        expect(wrapper.findComponent(ConfirmDeleteModal).props('message')).toContain('Der Beleg wird gelöscht')
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(api.withdrawReimbursement).toHaveBeenCalledWith(1)
    })

    it('keeps the filed reimbursements of a member who may no longer file one, without the button', async () => {
        held.permissions = []
        api.listOwnReimbursements.mockResolvedValue([createFinanceReimbursement({id: 4, status: ReimbursementStatus.SUBMITTED, actions: [ReimbursementAction.EDIT, ReimbursementAction.WITHDRAW]})])

        const wrapper = await card()

        expect(wrapper.find('[data-testid="finance-own-reimbursements"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-create"]').exists()).toBe(false)
    })

    it('is left out for a member who may not file one and filed none', async () => {
        held.permissions = []
        api.listOwnReimbursements.mockResolvedValue([])

        const wrapper = await card()

        expect(wrapper.find('[data-testid="finance-own-reimbursements"]').exists()).toBe(false)
    })
})

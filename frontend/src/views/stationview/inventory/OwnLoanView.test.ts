/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {enableAutoUnmount, flushPromises, mount, shallowMount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import type {BorrowerInvoice, OwnLoanDetail, OwnLoanView as OwnLoan} from '@/api/generated/schema'
import BorrowerInvoiceCard from '@/components/lending/BorrowerInvoiceCard.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import RemoteAttachmentsCard from '@/components/attachments/RemoteAttachmentsCard.vue'
import type {RemoteAttachmentReader} from '@/components/attachments/attachment'
import OwnLoanLines from './ownloanview/OwnLoanLines.vue'
import OwnLoanMessages from './ownloanview/OwnLoanMessages.vue'
import LendingStatusBadge from './lendingrequestview/LendingStatusBadge.vue'
import OwnLoanSummary from './ownloanview/OwnLoanSummary.vue'
import OwnLoanView from './OwnLoanView.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    getOwnLoan: vi.fn(),
    withdrawOwnLoan: vi.fn(),
    listOwnLoanDocuments: vi.fn(),
    ownLoanDocumentUrl: (loanId: number, documentId: number) => `/lending/own/loans/${loanId}/documents/${documentId}/file`,
    getOwnLoanInvoice: vi.fn(),
    ownLoanInvoiceFileUrl: (loanId: number) => `/lending/own/loans/${loanId}/invoice/file`,
    ownLoanPaymentCodeUrl: (loanId: number) => `/lending/own/loans/${loanId}/invoice/payment-code`,
}))
vi.mock('@/api/lendingOwn', () => api)

vi.mock('vue-router', async original => ({
    ...(await original<typeof import('vue-router')>()),
    useRoute: () => ({params: {id: '9'}}),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function loan(overrides: Partial<OwnLoan> = {}): OwnLoan {
    return {
        id: 9, status: 'REQUESTED', dateFrom: '2030-06-12', dateTo: '2030-06-13', occasion: 'Zeltlager', borrowerMemberId: 11,
        borrowerName: 'Mia', estimateCents: 500, createdAt: '2030-06-01T00:00:00Z', canWithdraw: true, overdue: false, deposit: null, ...overrides,
    }
}

function detail(overrides: Partial<OwnLoan> = {}): OwnLoanDetail {
    return {loan: loan(overrides), lines: [{label: 'Zelt', quantity: 2, price: {dayCents: 250, weekendCents: null, weekCents: null, rentalCents: null, note: null}, cover: null}]}
}

async function page() {
    const wrapper = shallowMount(OwnLoanView, {global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** One of the member's own loans. */
describe('OwnLoanView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    it('shows the loan with its lines and messages, and no documents before it is handed over', async () => {
        api.getOwnLoan.mockResolvedValue(detail())
        const wrapper = await page()

        expect(api.getOwnLoan).toHaveBeenCalledWith(9)
        expect(wrapper.findComponent(OwnLoanLines).props('lines')).toHaveLength(1)
        expect(wrapper.findComponent(OwnLoanMessages).props('loanId')).toBe(9)
        expect(wrapper.findComponent(RemoteAttachmentsCard).exists()).toBe(false)
    })

    it('shows the invoice of the loan, its payment code read with the session', async () => {
        const invoice: BorrowerInvoice = {reference: 'RE-2030-0001', amountCents: 5000, openCents: 5000, state: 'OPEN', payable: true}
        api.getOwnLoan.mockResolvedValue(detail({status: 'LENT', canWithdraw: false}))
        api.getOwnLoanInvoice.mockResolvedValue(invoice)
        const wrapper = await page()
        const card = wrapper.findComponent(BorrowerInvoiceCard)

        expect(await card.props('load')()).toEqual(invoice)
        expect(api.getOwnLoanInvoice).toHaveBeenCalledWith(9)
        expect(card.props('fileUrl')).toBe('/lending/own/loans/9/invoice/file')
        expect(card.props('codeUrl')).toBe('/lending/own/loans/9/invoice/payment-code')
        expect(card.props('codeAuthed')).toBe(true)
    })

    it('reads the gear\'s documents of a loan that is handed over', async () => {
        api.getOwnLoan.mockResolvedValue(detail({status: 'LENT', canWithdraw: false}))
        const wrapper = await page()
        const card = wrapper.findComponent(RemoteAttachmentsCard).props() as unknown as {reader: RemoteAttachmentReader}

        expect(card.reader.fileUrl(4)).toBe('/lending/own/loans/9/documents/4/file')
        expect(wrapper.find('[data-testid="own-loan-withdraw"]').exists()).toBe(false)
    })

    it('withdraws an unanswered loan after asking, and reads it again', async () => {
        api.getOwnLoan.mockResolvedValueOnce(detail()).mockResolvedValueOnce(detail({status: 'CLOSED', canWithdraw: false}))
        api.withdrawOwnLoan.mockResolvedValue(loan({status: 'CLOSED'}))
        const wrapper = await page()

        await wrapper.findComponent(ErrorButton).vm.$emit('click')
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(true)
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(api.withdrawOwnLoan).toHaveBeenCalledWith(9)
        expect(api.getOwnLoan).toHaveBeenCalledTimes(2)
        expect(wrapper.find('[data-testid="own-loan-withdraw"]').exists()).toBe(false)
    })

    it('marks the loan as overdue once its gear is out past its last day', () => {
        const summary = mount(OwnLoanSummary, {props: {loan: loan({status: 'LENT', overdue: true, deposit: null})}, global: {plugins: [i18n]}})

        expect(summary.findComponent(LendingStatusBadge).props('overdue')).toBe(true)
    })
})

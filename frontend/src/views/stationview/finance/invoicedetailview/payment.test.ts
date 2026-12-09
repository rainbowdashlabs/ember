/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {nextTick} from 'vue'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {ClaimAction, InvoiceStatus} from '@/api/generated/schema'
import {createFinanceInvoice, createInvoiceView} from '@/test/mocks/factories'
import InvoicePayment from './InvoicePayment.vue'
import InvoicePreview from './InvoicePreview.vue'
import PayClaimDialog from '@/components/finance/PayClaimDialog.vue'

const api = vi.hoisted(() => ({
    getPaymentCode: vi.fn(async (): Promise<Blob> => new Blob(['png'])),
}))
const shown = vi.hoisted(() => ({paths: [] as (string | null | undefined)[]}))

const ledger = vi.hoisted(() => ({
    payClaim: vi.fn(async () => ({})),
    undoClaimPayment: vi.fn(async () => {}),
    invoiceFile: vi.fn(),
    invoiceFilePath: (id: number, original = false) => original ? `/finance/invoices/${id}/file?original=true` : `/finance/invoices/${id}/file`,
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)
vi.mock('@/composables/useAuthImage', async () => {
    const {ref, watch} = await import('vue')
    return {
        useAuthImage: (path: () => string | null | undefined) => {
            watch(path, value => { shown.paths.push(value) }, {immediate: true})
            return {src: ref('blob:file'), loading: ref(false), failed: ref(false)}
        },
    }
})

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})
const stubs = {Modal: {template: '<div><slot/></div>'}}
const PAID = createFinanceInvoice({id: 7, status: InvoiceStatus.PAID, accountId: 5, amountCents: 5000, paidCents: 5000, bookingId: 31, paidOn: '2026-04-28', paidCopy: true})
const PAYMENTS = [
    {bookingId: 30, bookedOn: '2026-04-02', amountCents: 2000, year: 2026, number: 6, reference: '2026/27-0006', confirmed: false, actions: [] as ClaimAction[]},
    {bookingId: 31, bookedOn: '2026-04-28', amountCents: 3000, year: 2026, number: 7, reference: '2026/27-0007', confirmed: false, actions: [] as ClaimAction[]},
]

beforeEach(() => {
    vi.clearAllMocks()
    shown.paths = []
})

describe('paying an invoice', () => {
    it('pays on the day, the amount and with the purpose given, starting from today, the open rest and the invoice number', async () => {
        const onPaid = vi.fn()
        const wrapper = mount(PayClaimDialog, {
            props: {modelValue: true, accountId: 5, claimId: 70, openCents: 3000, partlyPaid: true, purpose: 'R-17', today: '2026-06-15', onPaid},
            global: {plugins: [i18n()], stubs},
        })

        expect((wrapper.get('[data-testid="finance-payment-purpose"]').element as HTMLInputElement).value).toBe('R-17')
        await wrapper.get('[data-testid="finance-payment-day"]').setValue('2026-06-12')
        await wrapper.get('[data-testid="finance-payment-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.payClaim).toHaveBeenCalledWith(5, 70, {paidOn: '2026-06-12', amountCents: 3000, purpose: 'R-17'})
        expect(onPaid).toHaveBeenCalled()
    })

    it('takes a part payment below the open rest', async () => {
        const wrapper = mount(PayClaimDialog, {
            props: {modelValue: true, accountId: 5, claimId: 70, openCents: 5000, purpose: 'R-17', today: '2026-06-15', onPaid: vi.fn()},
            global: {plugins: [i18n()], stubs},
        })

        await wrapper.get('[data-testid="finance-payment-amount"]').setValue('12,50')
        await wrapper.get('[data-testid="finance-payment-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.payClaim).toHaveBeenCalledWith(5, 70, {paidOn: '2026-06-15', amountCents: 1250, purpose: 'R-17'})
    })
})

describe('the payment code of an invoice', () => {
    it('shows the code over the invoice number where a path is given, and none without', async () => {
        URL.createObjectURL = vi.fn(() => 'blob:code')
        URL.revokeObjectURL = vi.fn()
        const props = {modelValue: true, accountId: 5, claimId: 70, openCents: 5000, purpose: 'R-17', today: '2026-06-15', onPaid: vi.fn(),
            codePath: '/finance/invoices/7/payment-code'}
        const withCode = mount(PayClaimDialog, {
            props,
            global: {plugins: [i18n()], stubs},
        })
        await flushPromises()

        expect(api.getPaymentCode).toHaveBeenCalledWith('/finance/invoices/7/payment-code', {amountCents: null, text: 'R-17'})
        expect(withCode.find('[data-testid="finance-payment-code"]').exists()).toBe(true)

        api.getPaymentCode.mockRejectedValueOnce(new Error('no IBAN'))
        const unknown = mount(PayClaimDialog, {
            props,
            global: {plugins: [i18n()], stubs},
        })
        await flushPromises()
        expect(unknown.find('[data-testid="finance-payment-code"]').exists()).toBe(false)
    })
})

describe('a paid invoice', () => {
    function payment(undoable = true, onUndone = vi.fn()) {
        const payments = PAYMENTS.map(paid => ({...paid, actions: undoable ? [ClaimAction.UNDO] : []}))
        const view = createInvoiceView({...PAID}, {bookingYear: 2026, bookingNumber: 7, bookingReference: '2026/27-0007', payments})
        return mount(InvoicePayment, {props: {view, accountName: 'Girokonto', onUndone}, global: {plugins: [i18n()], stubs}})
    }

    it('shows the day, the account and the booking that paid it', async () => {
        const wrapper = payment()
        await flushPromises()

        expect(wrapper.text()).toContain('Bezahlt am 28.04.2026')
        expect(wrapper.get('[data-testid="finance-invoice-paid-account"]').text()).toBe('Girokonto')
        expect(wrapper.get('[data-testid="finance-invoice-paid-booking"]').text()).toBe('(Buchung 2026/27-0007)')
        expect(wrapper.text()).toContain('von Girokonto')
    })

    it('lists every booking that paid on it', async () => {
        const wrapper = payment()
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-invoice-payment-30"]').text()).toContain('20,00')
        expect(wrapper.get('[data-testid="finance-invoice-payment-31"]').text()).toContain('2026/27-0007')
    })

    it('shows what is paid and what is open while partly paid', async () => {
        const view = createInvoiceView({...PAID, status: InvoiceStatus.OPEN, paidCents: 2000, paidOn: null}, {payments: PAYMENTS.slice(0, 1)})
        const wrapper = mount(InvoicePayment, {props: {view, accountName: 'Girokonto', onUndone: vi.fn()}, global: {plugins: [i18n()], stubs}})
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-invoice-part-paid"]').text()).toContain('offen 30,00')
        expect(wrapper.find('[data-testid="finance-invoice-paid-line"]').exists()).toBe(false)
    })

    it('takes one payment back only after a question that the booking is deleted', async () => {
        const onUndone = vi.fn()
        const wrapper = payment(true, onUndone)
        await flushPromises()
        await wrapper.get('[data-testid="finance-payment-undo-31"]').trigger('click')

        expect(ledger.undoClaimPayment).not.toHaveBeenCalled()
        expect(wrapper.findComponent(ConfirmDeleteModal).props('message')).toContain('Die Buchung wird gelöscht')
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(ledger.undoClaimPayment).toHaveBeenCalledWith(5, PAID.claimId, 31)
        expect(onUndone).toHaveBeenCalled()
    })

    it('shows why a payment in a closed year stays', async () => {
        ledger.undoClaimPayment.mockRejectedValueOnce({response: {status: 409, data: {code: 'FI-049'}}})
        const wrapper = payment()
        await flushPromises()
        await wrapper.get('[data-testid="finance-payment-undo-31"]').trigger('click')
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(wrapper.text()).toContain('Dieses Geschäftsjahr oder ein späteres ist abgeschlossen')
    })

    it('offers no undo where the server marks none', async () => {
        const wrapper = payment(false)
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-payment-undo-31"]').exists()).toBe(false)
    })

    it('shows the stamped copy, and the original once asked for', async () => {
        const wrapper = mount(InvoicePreview, {props: {view: createInvoiceView({...PAID})}, global: {plugins: [i18n()]}})

        expect(shown.paths.at(-1)).toBe('/finance/invoices/7/file')
        expect(wrapper.text()).toContain('Gestempelte Kopie')
        await wrapper.get('[data-testid="finance-invoice-original"] [role="switch"]').trigger('click')
        await nextTick()

        expect(shown.paths.at(-1)).toBe('/finance/invoices/7/file?original=true')
    })
})

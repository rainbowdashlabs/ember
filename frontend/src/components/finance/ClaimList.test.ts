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
import {ClaimAction, ClaimDirection, ClaimKind, ClaimState, type ClaimView} from '@/api/generated/schema'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import ClaimList from './ClaimList.vue'

const ledger = vi.hoisted(() => ({
    payClaim: vi.fn(async () => ({})),
    undoClaimPayment: vi.fn(async () => {}),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))

const session = vi.hoisted(() => ({finance: {keepsBooks: true, keepsFundBooks: false, sortsInbox: false} as Record<string, boolean> | null}))
vi.mock('@/composables/useSession', async () => {
    const {ref} = await import('vue')
    return {useSession: () => ({sessionInfo: ref({finance: session.finance})})}
})

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})
const stubs = {Modal: {template: '<div><slot/></div>'}}

function claim(claimId: number, kind: ClaimKind, parts: Partial<ClaimView> = {}): ClaimView {
    return {
        claimId, kind, invoiceId: kind === ClaimKind.INVOICE ? 40 + claimId : null, duesEntryId: kind === ClaimKind.DUES ? 50 + claimId : null,
        duesPlanId: kind === ClaimKind.DUES ? 3 : null, direction: ClaimDirection.RECEIVABLE, accountId: 1, fundId: 1, label: 'Beitrag 2026',
        partyName: 'Paul Becker', memberId: null, counterpartyId: null, reference: 'B7K3F9Q', purpose: 'B7K3F9Q Beitrag 2026 Paul Becker', amountCents: 6000, paidCents: 0,
        dueOn: '2026-03-31', state: ClaimState.OPEN, payments: [], actions: [ClaimAction.PAY], ...parts,
    }
}

function list(claims: ClaimView[], onChanged = vi.fn()) {
    return mount(ClaimList, {props: {claims, today: '2026-06-15', onChanged}, global: {plugins: [i18n()], stubs}})
}

beforeEach(() => {
    vi.clearAllMocks()
})

describe('the open items of an account', () => {
    it('shows each item with its kind, the open rest while paid in part, and a link to its owner', async () => {
        const wrapper = list([
            claim(1, ClaimKind.DUES, {paidCents: 2000}),
            claim(2, ClaimKind.INVOICE, {direction: ClaimDirection.PAYABLE, partyName: 'Ausstatter', label: 'RE-1'}),
            claim(3, ClaimKind.PARTNER, {partyName: 'Partnerwache Nord'}),
        ])
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-claim-kind-1"]').text()).toBe('Beitrag')
        expect(wrapper.get('[data-testid="finance-claim-open-1"]').text()).toContain('(offen 40,00')
        expect(wrapper.get('[data-testid="finance-claim-kind-2"]').text()).toBe('Rechnung')
        expect(wrapper.get('[data-testid="finance-claim-open-2"]').classes()).toContain('text-error')
        expect(wrapper.get('[data-testid="finance-claim-kind-3"]').text()).toBe('Partnerorganisation')
        expect(wrapper.get('[data-testid="finance-claim-1"]').html()).toContain('/station/finance/dues/3')
    })

    it('leads from the name of a member or an address book entry to their finances, and from the label to the owner', async () => {
        const wrapper = list([
            claim(1, ClaimKind.DUES, {memberId: 7}),
            claim(2, ClaimKind.INVOICE, {partyName: 'Ausstatter', counterpartyId: 9, label: 'RE-1'}),
        ])
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-claim-party-1"]').attributes('href')).toBe('/station/finance/members/7')
        expect(wrapper.get('[data-testid="finance-claim-party-2"]').attributes('href')).toBe('/station/finance/address-book/9')
        expect(wrapper.get('[data-testid="finance-claim-1"]').html()).toContain('/station/finance/dues/3')
    })

    it('leaves the names as text for a reader who only reads accounts', async () => {
        session.finance = {keepsBooks: false, keepsFundBooks: false, sortsInbox: false}
        const wrapper = list([claim(1, ClaimKind.DUES, {memberId: 7})])
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-claim-party-1"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="finance-claim-1"]').html()).toContain('/station/finance/dues/3')
        session.finance = {keepsBooks: true, keepsFundBooks: false, sortsInbox: false}
    })

    it('pays an item through its claim, starting from the open rest and its purpose', async () => {
        const onChanged = vi.fn()
        const wrapper = list([claim(1, ClaimKind.DUES, {paidCents: 2000})], onChanged)
        await wrapper.get('[data-testid="finance-claim-pay-1"]').trigger('click')
        await flushPromises()

        expect((wrapper.get('[data-testid="finance-payment-purpose"]').element as HTMLInputElement).value).toBe('B7K3F9Q Beitrag 2026 Paul Becker')
        await wrapper.get('[data-testid="finance-payment-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.payClaim).toHaveBeenCalledWith(1, 1, {paidOn: '2026-06-15', amountCents: 4000, purpose: 'B7K3F9Q Beitrag 2026 Paul Becker'})
        expect(onChanged).toHaveBeenCalled()
    })

    it('takes one payment back from the payments beside the item, after a question', async () => {
        const onChanged = vi.fn()
        const payments = [{bookingId: 31, bookedOn: '2026-04-02', amountCents: 2000, year: 2026, number: 6, reference: '2026-0006', confirmed: false, actions: [ClaimAction.UNDO]}]
        const wrapper = mount(ClaimList, {
            props: {claims: [claim(2, ClaimKind.INVOICE, {paidCents: 2000, payments})], today: '2026-06-15', onChanged},
            global: {plugins: [i18n()], stubs},
            attachTo: document.body,
        })
        expect(wrapper.get('[data-testid="finance-claim-2"]').html()).toContain('/station/finance/invoices/42')

        await wrapper.get('[data-testid="finance-claim-payments-2"]').trigger('click')
        await flushPromises()
        ;(document.querySelector('[data-testid="finance-claim-undo-31"]') as HTMLElement).click()
        await flushPromises()
        expect(ledger.undoClaimPayment).not.toHaveBeenCalled()
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(ledger.undoClaimPayment).toHaveBeenCalledWith(1, 2, 31)
        expect(onChanged).toHaveBeenCalled()
        wrapper.unmount()
    })

    it('offers no paying where the server marks none', async () => {
        const wrapper = list([claim(1, ClaimKind.DUES, {actions: []})])
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-claim-pay-1"]').exists()).toBe(false)
    })
})

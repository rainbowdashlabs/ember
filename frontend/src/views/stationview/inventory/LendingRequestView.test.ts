/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {ref} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {BorrowerKind, type LendingRequestDetail, type LendingStatus} from '@/api/generated/schema'
import Spinner from '@/components/feedback/Spinner.vue'
import LendingActionsBar from './lendingrequestview/LendingActionsBar.vue'
import LendingRequestHeader from './lendingrequestview/LendingRequestHeader.vue'
import LoanChargesPanel from './lendingrequestview/LoanChargesPanel.vue'
import LoanInvoiceCard from './lendingrequestview/LoanInvoiceCard.vue'
import LendingRequestView from './LendingRequestView.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    getRequest: vi.fn(),
    getMessages: vi.fn(),
    getAvailableItems: vi.fn(),
    approveRequest: vi.fn(),
}))
vi.mock('@/api/lending', () => api)

vi.mock('vue-router', async original => ({
    ...(await original<typeof import('vue-router')>()),
    useRoute: () => ({params: {id: '7'}}),
    useRouter: () => ({push: vi.fn()}),
}))

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({loaded: ref(true), hasPermission: () => true, isModuleEnabled: () => true}),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

/** A loan of the station to a member, as the lending manager reads it. */
function loan(status: LendingStatus): LendingRequestDetail {
    return {
        guest: null,
        items: [],
        request: {
            allowedSteps: status === 'REQUESTED' ? ['APPROVED', 'DECLINED'] : [],
            agreement: null,
            deposit: null,
            isOwner: true, overdue: false, itemSummary: '', owningStationName: 'Nord', requestingStationName: 'Mia',
            request: {
                id: 7, status, requestedDateFrom: '2030-06-12', requestedDateTo: '2030-06-13', createdAt: '2030-06-01T00:00:00Z',
                updatedAt: '2030-06-01T00:00:00Z', createdBy: null, eventDate: null, eventId: null, occasion: '', owningStationUid: 'a',
                requestingStationUid: null, uid: '7', borrowerKind: BorrowerKind.MEMBER, borrowerMemberId: 11, borrowerGuestId: null,
                borrowerName: 'Mia', estimateCents: 500,
            },
        },
    }
}

async function page() {
    const wrapper = shallowMount(LendingRequestView, {global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** The page of one loan keeps itself on screen while it reads the loan again after an answer. */
describe('LendingRequestView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.getMessages.mockResolvedValue([])
        api.getAvailableItems.mockResolvedValue([])
        api.approveRequest.mockResolvedValue({})
    })

    it('shows the spinner only while the loan is read the first time', async () => {
        let answer: (detail: LendingRequestDetail) => void = () => undefined
        api.getRequest.mockReturnValueOnce(new Promise(resolve => { answer = resolve }))
        const wrapper = shallowMount(LendingRequestView, {global: {plugins: [i18n], renderStubDefaultSlot: true}})
        await flushPromises()
        expect(wrapper.findComponent(Spinner).exists()).toBe(true)

        answer(loan('REQUESTED'))
        await flushPromises()
        expect(wrapper.findComponent(Spinner).exists()).toBe(false)
        expect(wrapper.findComponent(LendingRequestHeader).exists()).toBe(true)
    })

    it('stays on screen while it reads the loan again after approving, and mounts the charges and the invoice afresh', async () => {
        api.getRequest.mockResolvedValueOnce(loan('REQUESTED'))
        const wrapper = await page()
        const chargesBefore = wrapper.findComponent(LoanChargesPanel).vm.$.uid
        const invoiceBefore = wrapper.findComponent(LoanInvoiceCard).vm.$.uid

        let answer: (detail: LendingRequestDetail) => void = () => undefined
        api.getRequest.mockReturnValueOnce(new Promise(resolve => { answer = resolve }))
        wrapper.findComponent(LendingActionsBar).vm.$emit('approve')
        await flushPromises()

        expect(api.approveRequest).toHaveBeenCalledWith(7)
        expect(api.getRequest).toHaveBeenCalledTimes(2)
        expect(wrapper.findComponent(Spinner).exists()).toBe(false)
        expect(wrapper.findComponent(LendingRequestHeader).exists()).toBe(true)

        answer(loan('APPROVED'))
        await flushPromises()
        expect(wrapper.findComponent(LoanChargesPanel).vm.$.uid).not.toBe(chargesBefore)
        expect(wrapper.findComponent(LoanInvoiceCard).vm.$.uid).not.toBe(invoiceBefore)
    })
})

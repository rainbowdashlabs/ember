/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import LoanMessageThread from '@/components/lending/LoanMessageThread.vue'
import RemoteAttachmentsCard from '@/components/attachments/RemoteAttachmentsCard.vue'
import type {GuestRentalView} from '@/api/publicRentalManage'
import BorrowerInvoiceCard from '@/components/lending/BorrowerInvoiceCard.vue'
import OwnLoanLines from '@/views/stationview/inventory/ownloanview/OwnLoanLines.vue'
import RentalManageAgreement from './RentalManageAgreement.vue'
import RentalManageChange from './RentalManageChange.vue'
import RentalManageView from './RentalManageView.vue'

enableAutoUnmount(afterEach)

const manage = vi.hoisted(() => ({
    getGuestRental: vi.fn(),
    changeGuestRental: vi.fn(),
    withdrawGuestRental: vi.fn(),
    listGuestRentalMessages: vi.fn(),
    sendGuestRentalMessage: vi.fn(),
    listGuestRentalDocuments: vi.fn(),
    guestRentalDocumentUrl: (token: string, id: number) => `/public/rental/${token}/documents/${id}/file`,
    deleteGuestData: vi.fn(),
    getGuestRentalInvoice: vi.fn(),
    guestRentalInvoiceFileUrl: (token: string) => `/public/rental/${token}/invoice/file`,
    guestRentalPaymentCodeUrl: (token: string) => `/api/v1/public/rental/${token}/invoice/payment-code`,
}))
vi.mock('@/api/publicRentalManage', () => manage)
const rental = vi.hoisted(() => ({confirmRentalRequest: vi.fn()}))
vi.mock('@/api/publicRental', async original => ({...(await original<typeof import('@/api/publicRental')>()), ...rental}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function view(overrides: Partial<GuestRentalView> = {}): GuestRentalView {
    return {
        state: 'REQUESTED', stationUid: 'uid-1', stationSlug: 'ff-nord', stationName: 'FF Nord', guestName: 'Mia',
        dateFrom: '2030-06-12', dateTo: '2030-06-14', occasion: 'Fest', billingAddress: null, estimateCents: 15000,
        lines: [{target: 'art-4', name: 'Bänke', quantity: 20, price: {dayCents: 250, weekendCents: null, weekCents: null, rentalCents: null, note: null}, cover: null}],
        canConfirm: false, canChange: true, canWithdraw: true, hasDocuments: false, canDeleteData: false, deposit: null, ...overrides,
    }
}

async function page() {
    const wrapper = shallowMount(RentalManageView, {props: {token: 'tok-1'}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

function button(wrapper: Awaited<ReturnType<typeof page>>, id: string) {
    return wrapper.find(`[data-testid="${id}"]`)
}

/** A guest's request as the mailed link opens it. */
describe('RentalManageView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        manage.getGuestRental.mockResolvedValue(view())
    })

    it('shows the request with its lines and the thread with the station, and offers what the guest may do', async () => {
        const wrapper = await page()

        expect(manage.getGuestRental).toHaveBeenCalledWith('tok-1')
        expect(wrapper.findComponent(OwnLoanLines).props('lines')).toEqual([{label: 'Bänke', quantity: 20, price: {dayCents: 250, weekendCents: null, weekCents: null, rentalCents: null, note: null}, cover: null}])
        expect(wrapper.findComponent(LoanMessageThread).exists()).toBe(true)
        expect(button(wrapper, 'rental-manage-withdraw').exists()).toBe(true)
        expect(button(wrapper, 'rental-manage-delete').exists()).toBe(false)
        expect(button(wrapper, 'rental-confirm').exists()).toBe(false)
        expect(wrapper.findComponent(RemoteAttachmentsCard).exists()).toBe(false)
        expect(wrapper.findComponent(RentalManageAgreement).props('token')).toBe('tok-1')
        const invoice = wrapper.findComponent(BorrowerInvoiceCard)
        expect(invoice.props('fileUrl')).toBe('/public/rental/tok-1/invoice/file')
        expect(invoice.props('codeUrl')).toBe('/api/v1/public/rental/tok-1/invoice/payment-code')
        expect(invoice.props('codeAuthed')).toBeFalsy()
    })

    it('confirms a waiting request only by its button and reads it again, with no thread before', async () => {
        manage.getGuestRental.mockResolvedValueOnce(view({state: 'WAITING', canConfirm: true, canChange: false}))
        const wrapper = await page()
        expect(rental.confirmRentalRequest).not.toHaveBeenCalled()
        expect(wrapper.findComponent(LoanMessageThread).exists()).toBe(false)
        expect(wrapper.findComponent(RentalManageAgreement).exists()).toBe(false)

        await button(wrapper, 'rental-confirm').trigger('click')
        await flushPromises()
        expect(rental.confirmRentalRequest).toHaveBeenCalledWith('tok-1')
        expect(manage.getGuestRental).toHaveBeenCalledTimes(2)
    })

    it('reads messages from the station as the station\'s and sends the guest\'s', async () => {
        manage.listGuestRentalMessages.mockResolvedValue([{fromGuest: false, text: 'Abholung ab 9 Uhr', system: false, createdAt: '2030-06-01T09:00:00Z'}])
        const wrapper = await page()
        const channel = wrapper.findComponent(LoanMessageThread).props('channel')

        expect(await channel.list()).toEqual([{key: '2030-06-01T09:00:00Z-0', mine: false, text: 'Abholung ab 9 Uhr', system: false, createdAt: '2030-06-01T09:00:00Z'}])
        await channel.send('Danke')
        expect(manage.sendGuestRentalMessage).toHaveBeenCalledWith('tok-1', 'Danke')
    })

    it('opens the change only on request and reads the request again once changed', async () => {
        const wrapper = await page()
        expect(wrapper.findComponent(RentalManageChange).exists()).toBe(false)

        await button(wrapper, 'rental-manage-change-open').trigger('click')
        wrapper.findComponent(RentalManageChange).vm.$emit('changed')
        await flushPromises()
        expect(wrapper.findComponent(RentalManageChange).exists()).toBe(false)
        expect(manage.getGuestRental).toHaveBeenCalledTimes(2)
    })

    it('withdraws after asking', async () => {
        manage.withdrawGuestRental.mockResolvedValue(undefined)
        const wrapper = await page()

        await button(wrapper, 'rental-manage-withdraw').trigger('click')
        expect(manage.withdrawGuestRental).not.toHaveBeenCalled()
        wrapper.findAllComponents(ConfirmDeleteModal)[0]!.vm.$emit('confirm')
        await flushPromises()
        expect(manage.withdrawGuestRental).toHaveBeenCalledWith('tok-1')
    })

    it('deletes the guest\'s data after asking and ends in a final state without reading the link again', async () => {
        manage.getGuestRental.mockResolvedValue(view({state: 'CLOSED', canChange: false, canWithdraw: false, canDeleteData: true, deposit: null}))
        manage.deleteGuestData.mockResolvedValue(undefined)
        const wrapper = await page()

        await button(wrapper, 'rental-manage-delete').trigger('click')
        wrapper.findAllComponents(ConfirmDeleteModal)[1]!.vm.$emit('confirm')
        await flushPromises()
        expect(manage.deleteGuestData).toHaveBeenCalledWith('tok-1')
        expect(button(wrapper, 'rental-manage-deleted').exists()).toBe(true)
        expect(manage.getGuestRental).toHaveBeenCalledTimes(1)
    })

    it('reads the gear\'s documents through the link while the guest has the gear', async () => {
        manage.getGuestRental.mockResolvedValue(view({state: 'LENT', hasDocuments: true}))
        const wrapper = await page()
        const card = wrapper.findComponent(RemoteAttachmentsCard).props() as unknown as {reader: {fileUrl(id: number): string}}

        expect(card.reader.fileUrl(3)).toBe('/public/rental/tok-1/documents/3/file')
    })
})

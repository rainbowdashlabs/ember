/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {AgreementSigningWay, LendingStatus, StationPermission, type LoanAgreementView} from '@/api/generated/schema'
import LendingAgreementCard from './LendingAgreementCard.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    getLoanAgreement: vi.fn(),
    redrawLoanAgreement: vi.fn(),
    loanPaperworkFileUrl: (id: number, documentId: number) => `/lending/requests/${id}/paperwork/${documentId}/file`,
}))
vi.mock('@/api/lending', () => api)
const download = vi.hoisted(() => ({downloadAuthed: vi.fn()}))
vi.mock('@/util/downloadAuthed', () => download)

const push = vi.hoisted(() => vi.fn())
vi.mock('vue-router', async original => ({...(await original<typeof import('vue-router')>()), useRouter: () => ({push})}))
const granted = vi.hoisted(() => ({permissions: new Set<string>()}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({hasPermission: (permission: string) => granted.permissions.has(permission)}),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function agreement(overrides: Partial<LoanAgreementView> = {}): LoanAgreementView {
    return {
        documentId: 12, title: 'Mietvertrag Bänke', filedAt: '2030-06-01T10:00:00Z', statement: 'Ich stimme zu.',
        signature: null, requiredForHand: true, canDraw: true, ...overrides,
    }
}

async function card(status: LendingStatus = LendingStatus.APPROVED) {
    const wrapper = mount(LendingAgreementCard, {props: {requestId: 7, status}, global: {plugins: [i18n]}})
    await flushPromises()
    return wrapper
}

/** The rental agreement of a guest loan beside the guest, as the station manages it. */
describe('LendingAgreementCard', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        granted.permissions = new Set([StationPermission.INVENTORY_LENDING_MANAGER])
        api.getLoanAgreement.mockResolvedValue(agreement())
        api.redrawLoanAgreement.mockResolvedValue({documentId: 13})
    })

    it('shows nothing for a loan without an agreement', async () => {
        api.getLoanAgreement.mockResolvedValue(null)
        const wrapper = await card()

        expect(wrapper.find('[data-testid="lending-agreement-card"]').exists()).toBe(false)
    })

    it('marks an unsigned agreement the handout waits for and draws it again', async () => {
        const wrapper = await card()
        expect(wrapper.find('[data-testid="lending-agreement-required"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="lending-agreement-not-drawn"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="lending-agreement-redraw"]').text()).toContain('lendingGuest.agreement.redraw')

        await wrapper.get('[data-testid="lending-agreement-redraw"]').trigger('click')
        await flushPromises()

        expect(api.redrawLoanAgreement).toHaveBeenCalledWith(7)
        expect(api.getLoanAgreement).toHaveBeenCalledTimes(2)
    })

    it('marks an agreement not drawn yet, offers no download and draws it', async () => {
        api.getLoanAgreement.mockResolvedValue(agreement({documentId: null, title: null, filedAt: null, statement: null}))
        const wrapper = await card()

        expect(wrapper.find('[data-testid="lending-agreement-not-drawn"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="lending-agreement-required"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="lending-agreement-download"]').exists()).toBe(false)
        const draw = wrapper.get('[data-testid="lending-agreement-redraw"]')
        expect(draw.text()).toContain('lendingGuest.agreement.draw')

        await draw.trigger('click')
        await flushPromises()
        expect(api.redrawLoanAgreement).toHaveBeenCalledWith(7)
    })

    it('offers no draw where the server allows none', async () => {
        api.getLoanAgreement.mockResolvedValue(agreement({canDraw: false}))
        const wrapper = await card()

        expect(wrapper.find('[data-testid="lending-agreement-redraw"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="lending-agreement-download"]').exists()).toBe(true)
    })

    it('shows how a signed agreement was signed, downloads it and offers no new draw', async () => {
        api.getLoanAgreement.mockResolvedValue(agreement({
            signature: {
                loanId: 7, documentId: 12, way: AgreementSigningWay.WITNESSED, signedAt: '2030-06-02T10:00:00Z',
                signerName: 'Mia Gast', statement: 'Ich stimme zu.', mail: null, witnessMemberId: 3, sealedSha256: 'abc',
            },
            canDraw: false,
        }))
        const wrapper = await card()

        expect(wrapper.find('[data-testid="lending-agreement-signed"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="lending-agreement-way"]').attributes('data-way')).toBe(AgreementSigningWay.WITNESSED)
        expect(wrapper.find('[data-testid="lending-agreement-redraw"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="lending-agreement-sign-on-site"]').exists()).toBe(false)

        await wrapper.get('[data-testid="lending-agreement-download"]').trigger('click')
        expect(download.downloadAuthed).toHaveBeenCalledWith('/lending/requests/7/paperwork/12/file')
    })

    it('leads to signing on site while an agreed or lent loan waits for the signature', async () => {
        const wrapper = await card(LendingStatus.LENT)

        await wrapper.get('[data-testid="lending-agreement-sign-on-site"]').trigger('click')
        expect(push).toHaveBeenCalledWith({name: 'station-signing-witness-loan', params: {loanId: 7}})
    })

    it('offers signing on site to whoever signs for others as well', async () => {
        granted.permissions = new Set([StationPermission.DOCUMENT_SIGN_OTHERS])
        const wrapper = await card()

        expect(wrapper.find('[data-testid="lending-agreement-sign-on-site"]').exists()).toBe(true)
    })

    it('offers no signing on site before drawing, on a requested loan or without the right', async () => {
        api.getLoanAgreement.mockResolvedValue(agreement({documentId: null, title: null, filedAt: null, statement: null}))
        expect((await card()).find('[data-testid="lending-agreement-sign-on-site"]').exists()).toBe(false)

        api.getLoanAgreement.mockResolvedValue(agreement())
        expect((await card(LendingStatus.REQUESTED)).find('[data-testid="lending-agreement-sign-on-site"]').exists()).toBe(false)

        granted.permissions = new Set()
        expect((await card()).find('[data-testid="lending-agreement-sign-on-site"]').exists()).toBe(false)
    })
})

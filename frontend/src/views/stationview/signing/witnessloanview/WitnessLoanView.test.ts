/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {DOMWrapper, flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AgreementSigningWay, type AgreementSignature, type WitnessedAgreement, type WitnessedLoan} from '@/api/generated/schema'
import WitnessLoanView from './WitnessLoanView.vue'

const getWitnessedLoan = vi.hoisted(() => vi.fn())
const getWitnessedLoanAgreement = vi.hoisted(() => vi.fn())
const signWitnessedLoan = vi.hoisted(() => vi.fn())
const route = vi.hoisted(() => ({params: {loanId: '7'} as Record<string, string>, query: {} as Record<string, string>}))

vi.mock('@/api/witnessSigning', () => ({getWitnessedLoan, getWitnessedLoanAgreement, signWitnessedLoan}))

vi.mock('vue-router', async (importOriginal) => ({
    ...(await importOriginal<typeof import('vue-router')>()),
    useRoute: () => route,
}))

const STUBS = {DocumentPdfFrame: true, SignaturePad: true}
const DRAWN = {dataUrl: 'data:image/png;base64,VElN', source: 'DRAWN' as const}

function agreement(overrides: Partial<WitnessedAgreement> = {}): WitnessedAgreement {
    return {documentId: 21, title: 'Mietvertrag Bänke', statement: 'Ich stimme dem Mietvertrag zu.', signedAt: null, signerName: null, ...overrides}
}

function loan(overrides: Partial<WitnessedLoan> = {}): WitnessedLoan {
    return {loanId: 7, borrowerName: 'Mia Gast', dateFrom: '2030-06-12', dateTo: '2030-06-14', agreement: agreement(), canSign: true, ...overrides}
}

const SIGNED: AgreementSignature = {
    loanId: 7, documentId: 21, way: AgreementSigningWay.WITNESSED, signedAt: '2030-06-12T10:00:00Z', signerName: 'Mia Gast',
    statement: 'Ich stimme dem Mietvertrag zu.', mail: null, witnessMemberId: 3, sealedSha256: 'abc',
}

async function open() {
    const view = await mountSuspended(WitnessLoanView, {global: {stubs: STUBS}, attachTo: document.body})
    await flushPromises()
    return view
}

type View = Awaited<ReturnType<typeof open>>

async function click(view: View, testId: string) {
    await view.get(`[data-testid="${testId}"]`).trigger('click')
    await flushPromises()
}

/** A control on the screens the guest holds the device for. */
function handedOver(testId: string): DOMWrapper<Element> {
    const element = document.body.querySelector(`[data-testid="witness-handed-over-screen"] [data-testid="${testId}"]`)
    if (!element) throw new Error(`${testId} is not on the handed over screen`)
    return new DOMWrapper(element)
}

async function clickHandedOver(testId: string) {
    await handedOver(testId).trigger('click')
    await flushPromises()
}

/** The guest takes the device up, ticks the statement, draws and hands it back. */
async function signAsTheGuest(view: View) {
    await click(view, 'witness-loan-hand-over')
    await clickHandedOver('witness-handed-over')
    await handedOver('witness-loan-confirm').setValue(true)
    await clickHandedOver('signing-next')
    view.findComponent({name: 'SignaturePad'}).vm.$emit('update:modelValue', DRAWN)
    await flushPromises()
    await clickHandedOver('signing-next')
    await clickHandedOver('witness-taken-back')
}

/** A guest signs the rental agreement of their loan in front of the witness, who confirms on the same device. */
describe('WitnessLoanView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        URL.createObjectURL = vi.fn(() => 'blob:agreement')
        URL.revokeObjectURL = vi.fn()
        getWitnessedLoan.mockResolvedValue(loan())
        getWitnessedLoanAgreement.mockResolvedValue(new Blob(['%PDF-1.7'], {type: 'application/pdf'}))
        signWitnessedLoan.mockResolvedValue(SIGNED)
    })

    afterEach(() => {
        document.body.innerHTML = ''
    })

    it('shows the guest, the days and the agreement before the device is handed over', async () => {
        const view = await open()

        expect(getWitnessedLoan).toHaveBeenCalledWith(7)
        expect(view.get('[data-testid="witness-loan-title"]').text()).toBe('Mietvertrag Bänke')
        expect(view.find('[data-testid="witness-loan-days"]').exists()).toBe(true)
        expect(view.find('[data-testid="witness-loan-hand-over"]').exists()).toBe(true)
        expect(view.find('[data-testid="witness-loan-open"]').exists()).toBe(true)
    })

    it('signs the agreement read with the name and the drawn picture, and shows it done', async () => {
        const view = await open()
        await signAsTheGuest(view)

        await click(view, 'witness-loan-sign')

        expect(signWitnessedLoan).toHaveBeenCalledWith(7, {documentId: 21, signerName: 'Mia Gast', confirmed: true, picture: 'VElN'})
        expect(view.find('[data-testid="witness-loan-done"]').exists()).toBe(true)
    })

    it('reads the agreement again and asks for the statement afresh where it was drawn again meanwhile', async () => {
        const view = await open()
        await signAsTheGuest(view)
        signWitnessedLoan.mockRejectedValue({response: {status: 409, data: {code: 'X-225', message: 'X-225'}}})
        getWitnessedLoan.mockResolvedValue(loan({agreement: agreement({documentId: 22})}))

        await click(view, 'witness-loan-sign')

        expect(getWitnessedLoan).toHaveBeenCalledTimes(2)
        expect(view.find('[data-testid="witness-loan-hand-over"]').exists()).toBe(true)
        expect(view.find('[role="alert"]').exists()).toBe(true)
        await click(view, 'witness-loan-hand-over')
        await clickHandedOver('witness-handed-over')
        expect((handedOver('witness-loan-confirm').element as HTMLInputElement).checked).toBe(false)
    })

    it('shows a signed agreement with its signer and offers no hand over', async () => {
        getWitnessedLoan.mockResolvedValue(loan({agreement: agreement({signedAt: '2030-06-12T10:00:00Z', signerName: 'Mia Gast'}), canSign: false}))
        const view = await open()

        expect(view.find('[data-testid="witness-loan-signed"]').exists()).toBe(true)
        expect(view.find('[data-testid="witness-loan-signed-by"]').exists()).toBe(true)
        expect(view.find('[data-testid="witness-loan-hand-over"]').exists()).toBe(false)
    })
})

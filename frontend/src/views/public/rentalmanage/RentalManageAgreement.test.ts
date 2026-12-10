/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {SignatureImageSource, type GuestAgreementView} from '@/api/generated/schema'
import RentalManageAgreement from './RentalManageAgreement.vue'

enableAutoUnmount(afterEach)

const manage = vi.hoisted(() => ({
    getGuestAgreement: vi.fn(),
    signGuestAgreement: vi.fn(),
    guestAgreementFileUrl: (token: string) => `/public/rental/${token}/agreement/file`,
}))
vi.mock('@/api/publicRentalManage', () => manage)
const download = vi.hoisted(() => ({downloadAuthed: vi.fn()}))
vi.mock('@/util/downloadAuthed', () => download)

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const DRAWN = {dataUrl: 'data:image/png;base64,QUJD', source: SignatureImageSource.DRAWN}

function agreement(overrides: Partial<GuestAgreementView> = {}): GuestAgreementView {
    return {
        documentId: 21, title: 'Mietvertrag Bänke', statement: 'Ich habe diesen Mietvertrag gelesen und stimme seinem Inhalt zu.',
        signedAt: null, signerName: null, canSign: true, required: true, ...overrides,
    }
}

async function section() {
    const wrapper = mount(RentalManageAgreement, {
        props: {token: 'tok-1'},
        global: {plugins: [i18n], stubs: {SignaturePad: true}},
    })
    await flushPromises()
    return wrapper
}

function refusal(code: string) {
    return {response: {status: 409, data: {code, message: code}}}
}

function find(wrapper: Awaited<ReturnType<typeof section>>, id: string) {
    return wrapper.find(`[data-testid="${id}"]`)
}

/** The rental agreement of a guest's loan, signed by the guest through the mailed link. */
describe('RentalManageAgreement', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        manage.getGuestAgreement.mockResolvedValue(agreement())
        manage.signGuestAgreement.mockResolvedValue(undefined)
    })

    it('shows nothing for a loan without an agreement', async () => {
        manage.getGuestAgreement.mockResolvedValue(null)
        const wrapper = await section()

        expect(manage.getGuestAgreement).toHaveBeenCalledWith('tok-1')
        expect(find(wrapper, 'rental-manage-agreement').exists()).toBe(false)
    })

    it('signs once the statement is ticked, a name is given and a signature drawn, and reads the agreement again', async () => {
        const wrapper = await section()
        expect(find(wrapper, 'rental-agreement-required').exists()).toBe(true)
        const signButton = find(wrapper, 'rental-agreement-sign')
        expect(signButton.attributes('disabled')).toBeDefined()

        await find(wrapper, 'rental-agreement-confirm').setValue(true)
        await wrapper.get('[data-testid="rental-agreement-name"]').setValue('  Mia Gast ')
        wrapper.findComponent({name: 'SignaturePad'}).vm.$emit('update:modelValue', DRAWN)
        await flushPromises()
        expect(signButton.attributes('disabled')).toBeUndefined()

        manage.getGuestAgreement.mockResolvedValue(agreement({signedAt: '2030-06-12T10:00:00Z', signerName: 'Mia Gast', canSign: false}))
        await signButton.trigger('click')
        await flushPromises()

        expect(manage.signGuestAgreement).toHaveBeenCalledWith('tok-1', {documentId: 21, signerName: 'Mia Gast', confirmed: true, picture: 'QUJD'})
        expect(manage.getGuestAgreement).toHaveBeenCalledTimes(2)
        expect(find(wrapper, 'rental-agreement-signed').exists()).toBe(true)
        expect(find(wrapper, 'rental-agreement-signing').exists()).toBe(false)
    })

    it('shows the refusal and reads the new agreement where it was drawn again meanwhile', async () => {
        const wrapper = await section()
        await find(wrapper, 'rental-agreement-confirm').setValue(true)
        await wrapper.get('[data-testid="rental-agreement-name"]').setValue('Mia Gast')
        wrapper.findComponent({name: 'SignaturePad'}).vm.$emit('update:modelValue', DRAWN)
        await flushPromises()
        manage.signGuestAgreement.mockRejectedValue(refusal('X-225'))
        manage.getGuestAgreement.mockResolvedValue(agreement({documentId: 22}))

        await find(wrapper, 'rental-agreement-sign').trigger('click')
        await flushPromises()

        expect(manage.getGuestAgreement).toHaveBeenCalledTimes(2)
        expect(wrapper.find('[role="alert"]').exists()).toBe(true)
        expect((find(wrapper, 'rental-agreement-confirm').element as HTMLInputElement).checked).toBe(false)
    })

    it('shows who signed a signed agreement and offers its file, with nothing left to sign', async () => {
        manage.getGuestAgreement.mockResolvedValue(agreement({signedAt: '2030-06-12T10:00:00Z', signerName: 'Mia Gast', canSign: false}))
        const wrapper = await section()

        expect(find(wrapper, 'rental-agreement-signed').exists()).toBe(true)
        expect(find(wrapper, 'rental-agreement-required').exists()).toBe(false)
        expect(find(wrapper, 'rental-agreement-signed-by').text()).toContain('publicRentalManage.agreement.signedBy')
        expect(find(wrapper, 'rental-agreement-signing').exists()).toBe(false)

        await find(wrapper, 'rental-agreement-download').trigger('click')
        expect(download.downloadAuthed).toHaveBeenCalledWith('/public/rental/tok-1/agreement/file')
    })
})

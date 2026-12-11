/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {defineComponent, nextTick, ref} from 'vue'
import {mount} from '@vue/test-utils'
import {usePaymentCodePicture} from './usePaymentCodePicture'

const api = vi.hoisted(() => ({getPaymentCode: vi.fn(async () => new Blob(['png'], {type: 'image/png'}))}))

vi.mock('@/api/finance', () => api)

let made = 0
const create = vi.fn(() => `blob:code-${++made}`)
const revoke = vi.fn()

beforeEach(() => {
    vi.clearAllMocks()
    made = 0
    URL.createObjectURL = create
    URL.revokeObjectURL = revoke
})

function host() {
    const open = ref(true)
    let picture!: ReturnType<typeof usePaymentCodePicture>
    const wrapper = mount(defineComponent({
        setup() {
            picture = usePaymentCodePicture(open)
            return () => null
        },
    }))
    return {open, wrapper, picture}
}

const QUERY = {amountCents: 1250, text: 'R-17'}

describe('usePaymentCodePicture', () => {
    it('shows the code drawn and gives the one before back when it is replaced', async () => {
        const {picture} = host()

        await picture.draw('/finance/invoices/7/payment-code', QUERY)
        await picture.draw('/finance/invoices/7/payment-code', QUERY)

        expect(api.getPaymentCode).toHaveBeenCalledWith('/finance/invoices/7/payment-code', QUERY)
        expect(picture.picture.value).toBe('blob:code-2')
        expect(revoke).toHaveBeenCalledWith('blob:code-1')
    })

    it('rejects with the refusal and keeps the picture before', async () => {
        const {picture} = host()
        await picture.draw('/path', QUERY)
        const refusal = new Error('refused')
        api.getPaymentCode.mockRejectedValueOnce(refusal)

        await expect(picture.draw('/path', QUERY)).rejects.toBe(refusal)
        expect(picture.picture.value).toBe('blob:code-1')
    })

    it('gives the picture back when the dialog closes and when it goes away', async () => {
        const {open, wrapper, picture} = host()
        await picture.draw('/path', QUERY)
        open.value = false
        await nextTick()

        expect(revoke).toHaveBeenCalledWith('blob:code-1')
        expect(picture.picture.value).toBeNull()

        open.value = true
        await nextTick()
        await picture.draw('/path', QUERY)
        wrapper.unmount()
        expect(revoke).toHaveBeenCalledWith('blob:code-2')
    })

    it('gives a code back at once that arrives after the dialog closed', async () => {
        let deliver: (code: Blob) => void = () => {}
        api.getPaymentCode.mockReturnValueOnce(new Promise(resolve => { deliver = resolve }))
        const {open, picture} = host()
        const drawing = picture.draw('/path', QUERY)
        open.value = false
        deliver(new Blob(['png'], {type: 'image/png'}))
        await drawing

        expect(revoke).toHaveBeenCalledWith('blob:code-1')
        expect(picture.picture.value).toBeNull()
    })
})

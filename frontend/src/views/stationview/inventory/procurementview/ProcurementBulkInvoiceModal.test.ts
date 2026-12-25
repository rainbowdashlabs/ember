/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {createI18n} from 'vue-i18n'
import type {InvoiceView} from '@/api/generated/schema'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import ProcurementBulkInvoiceModal from './ProcurementBulkInvoiceModal.vue'

const linkInvoiceToAll = vi.fn()
const handInInvoiceForAll = vi.fn()
vi.mock('@/api', () => ({
    procurement: {
        linkInvoiceToAll: (ids: number[], invoiceId: number) => linkInvoiceToAll(ids, invoiceId),
        handInInvoiceForAll: (ids: number[], file: File) => handInInvoiceForAll(ids, file),
    },
}))
vi.mock('./invoiceCandidates', () => ({
    loadInvoiceCandidates: async () => [{title: 'Rechnung', invoice: {id: 21, counterpartyName: 'Händler'}} as InvoiceView],
    candidateLabel: (view: InvoiceView) => view.invoice.counterpartyName,
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

const BUTTON = {
    props: ['disabled'],
    emits: ['click'],
    template: '<button :disabled="disabled" @click="$emit(\'click\')"><slot/></button>',
}

async function dialog() {
    const wrapper = shallowMount(ProcurementBulkInvoiceModal, {
        props: {modelValue: true, procurementIds: [3, 4, 5]},
        global: {
            plugins: [i18n],
            stubs: {
                Modal: {template: '<div><slot/></div>'},
                LabelledField: {template: '<div><slot/></div>'},
                ButtonRow: {template: '<div><slot/></div>'},
                PrimaryButton: BUTTON,
                SecondaryButton: BUTTON,
            },
        },
    })
    await flushPromises()
    return wrapper
}

/** One invoice for every chosen order: picked from the finances or handed in once. */
describe('ProcurementBulkInvoiceModal', () => {
    beforeEach(() => {
        linkInvoiceToAll.mockReset().mockResolvedValue([])
        handInInvoiceForAll.mockReset().mockResolvedValue([])
    })

    it('names the picked invoice for every chosen order', async () => {
        const wrapper = await dialog()
        const link = wrapper.find('[data-testid="procurement-bulk-invoice-link"]')
        expect(link.attributes('disabled')).toBeDefined()

        wrapper.findComponent(SelectInput).vm.$emit('update:modelValue', '21')
        await flushPromises()
        await link.trigger('click')
        await flushPromises()

        expect(linkInvoiceToAll).toHaveBeenCalledWith([3, 4, 5], 21)
        expect(wrapper.emitted('changed')).toHaveLength(1)
        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([false])
    })

    it('hands one file in for every chosen order', async () => {
        const wrapper = await dialog()
        const file = new File(['%PDF'], 'rechnung.pdf', {type: 'application/pdf'})

        wrapper.findComponent(FileUploadField).vm.$emit('select', file)
        await flushPromises()

        expect(handInInvoiceForAll).toHaveBeenCalledWith([3, 4, 5], file)
        expect(wrapper.emitted('changed')).toHaveLength(1)
    })
})

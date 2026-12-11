/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import FieldModal from './FieldModal.vue'
import {FieldCareAccess, FieldType} from '@/api/generated/schema'
import type {EditableField} from '@/api/profileFields'

const calls = vi.hoisted(() => ({getCaretakers: vi.fn()}))
vi.mock('@/api/profileFields', async (original) => ({
    ...await original<typeof import('@/api/profileFields')>(),
    getCaretakers: calls.getCaretakers,
}))
vi.mock('./fieldmodal/genderPronouns', async (original) => ({
    ...await original<typeof import('./fieldmodal/genderPronouns')>(),
    loadPronounOffer: () => Promise.reject(new Error('offline')),
}))

const CaretakersStub = {
    name: 'FieldCaretakers',
    props: ['modelValue', 'given'],
    emits: ['update:modelValue'],
    template: '<div data-testid="caretakers-stub"/>',
}

const juleica = {id: 5, name: 'Juleica', fieldType: FieldType.DATE, config: {}} as unknown as EditableField

async function openOn(field: EditableField | null, caretakersOffered = true) {
    const wrapper = await mountSuspended(FieldModal, {
        props: {
            modelValue: false, field, dateFields: [], conditionFields: [], sets: [],
            birthDateField: null, genderField: null, dependents: [], caretakersOffered,
        },
        global: {stubs: {Modal: {template: '<div><slot/></div>'}, FieldCaretakers: CaretakersStub}},
    })
    await wrapper.setProps({modelValue: true})
    await flushPromises()
    return wrapper
}

async function save(wrapper: Awaited<ReturnType<typeof openOn>>) {
    await wrapper.get('[data-testid="field-save"]').trigger('click')
    return wrapper.emitted('save')!.at(-1)!
}

/** The groups looking after a question are saved only where they were read and changed, so a save never erases them. */
describe('FieldModal caretakers', () => {
    beforeEach(() => vi.clearAllMocks())

    it('leaves the caretakers alone when they were not changed', async () => {
        calls.getCaretakers.mockResolvedValue([{fieldId: 5, groupId: 4, access: FieldCareAccess.READ}])
        const wrapper = await openOn(juleica)

        expect((await save(wrapper))[1]).toBeUndefined()
    })

    it('saves the caretakers as they were changed', async () => {
        calls.getCaretakers.mockResolvedValue([{fieldId: 5, groupId: 4, access: FieldCareAccess.READ}])
        const wrapper = await openOn(juleica)

        wrapper.findComponent(CaretakersStub).vm.$emit('update:modelValue', [])
        expect((await save(wrapper))[1]).toEqual([])
    })

    it('shows when they could not be read and leaves them out of the save', async () => {
        calls.getCaretakers.mockRejectedValue(new Error('offline'))
        const wrapper = await openOn(juleica)

        expect(wrapper.find('[data-testid="field-caretakers-unreadable"]').exists()).toBe(true)
        expect(wrapper.findComponent(CaretakersStub).exists()).toBe(false)
        expect((await save(wrapper))[1]).toBeUndefined()
    })

    it('offers no caretakers where the owner has no groups for them', async () => {
        const wrapper = await openOn(juleica, false)

        expect(calls.getCaretakers).not.toHaveBeenCalled()
        expect(wrapper.findComponent(CaretakersStub).exists()).toBe(false)
        expect((await save(wrapper))[1]).toBeUndefined()
    })
})

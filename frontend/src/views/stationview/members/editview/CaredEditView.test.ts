/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import CaredEditView from './CaredEditView.vue'
import {FieldType} from '@/api/generated/schema'

const calls = vi.hoisted(() => ({
    getMemberFields: vi.fn(),
    getValues: vi.fn(),
    setValues: vi.fn(),
    listOpenOf: vi.fn(),
}))
vi.mock('@/api', async (original) => ({
    ...await original<typeof import('@/api')>(),
    profileFields: {getMemberFields: calls.getMemberFields, getValues: calls.getValues, setValues: calls.setValues},
    fieldSuggestions: {listOpenOf: calls.listOpenOf},
}))

function question(id: number, name: string, readonly: boolean) {
    return {
        id, name, fieldType: FieldType.TEXT, config: {}, required: false, position: id, width: null, readonly,
        role: null, origin: 'STATION', readonlyAtStation: false, shownIfFieldId: null, fieldSet: null,
    }
}

/** Somebody whose groups look after some of a member's answers changes those and sees nothing else of the member. */
describe('CaredEditView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        calls.getMemberFields.mockResolvedValue([question(21, 'Leistungsspange', false), question(22, 'Geburtstag', true)])
        calls.getValues.mockResolvedValue([
            {fieldId: 21, value: '"2027-01-01"', origin: 'STATION'},
            {fieldId: 22, value: '"2000-05-05"', origin: 'STATION'},
        ])
        calls.setValues.mockResolvedValue([])
        calls.listOpenOf.mockResolvedValue([])
    })

    it('offers only the questions left open and saves only those', async () => {
        const wrapper = await mountSuspended(CaredEditView, {props: {memberId: 7}})
        await flushPromises()

        expect(wrapper.text()).toContain('Leistungsspange')
        expect(wrapper.text()).not.toContain('Geburtstag')
        await wrapper.get('[data-testid="cared-save"]').trigger('click')
        await flushPromises()

        expect(calls.setValues).toHaveBeenCalledWith(7, {values: [{fieldId: 21, value: '"2027-01-01"', origin: 'STATION'}]})
        expect(calls.getMemberFields).toHaveBeenCalledTimes(2)
    })

    it('shows that nothing of this member is theirs to change, without a save and without the answers', async () => {
        calls.getMemberFields.mockResolvedValue([])
        const wrapper = await mountSuspended(CaredEditView, {props: {memberId: 7}})
        await flushPromises()

        expect(wrapper.find('[data-testid="cared-edit-empty"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="cared-save"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="cared-edit-hint"]').exists()).toBe(false)
        expect(calls.getValues).not.toHaveBeenCalled()
        expect(calls.listOpenOf).not.toHaveBeenCalled()
    })

    it('reports a form it could not read instead of an empty one', async () => {
        calls.getMemberFields.mockRejectedValue(new Error('offline'))
        const wrapper = await mountSuspended(CaredEditView, {props: {memberId: 7}})
        await flushPromises()

        expect(wrapper.find('[data-testid="cared-edit-empty"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="cared-edit-hint"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="cared-save"]').exists()).toBe(false)
        expect(wrapper.find('[role="alert"]').exists()).toBe(true)
        expect(calls.listOpenOf).not.toHaveBeenCalled()
    })
})

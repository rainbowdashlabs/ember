/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import CaredProfileTab from './CaredProfileTab.vue'
import {FieldType} from '@/api/generated/schema'
import {createGroup, createTag} from '@/test/mocks/factories'

const calls = vi.hoisted(() => ({
    getMemberFields: vi.fn(),
    getValues: vi.fn(),
    setValues: vi.fn(),
    getMemberGroups: vi.fn(),
    getMemberTags: vi.fn(),
}))
vi.mock('@/api', async (original) => ({
    ...await original<typeof import('@/api')>(),
    profileFields: {getMemberFields: calls.getMemberFields, getValues: calls.getValues, setValues: calls.setValues},
    memberGroups: {getMemberGroups: calls.getMemberGroups},
    userTags: {getMemberTags: calls.getMemberTags},
}))

function question(id: number, name: string, readonly: boolean) {
    return {
        id, name, fieldType: FieldType.TEXT, config: {}, required: false, position: id, width: null, readonly,
        role: null, origin: 'STATION', readonlyAtStation: false, shownIfFieldId: null, fieldSet: null,
    }
}

/** A caretaker writes the questions their groups may change and only those, and reads the others locked. */
describe('CaredProfileTab', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        calls.getMemberFields.mockResolvedValue([question(21, 'Juleica', false), question(22, 'Erste Hilfe', true)])
        calls.getValues.mockResolvedValue([
            {fieldId: 21, value: '"2027-01-01"', origin: 'STATION'},
            {fieldId: 22, value: '"2026-05-05"', origin: 'STATION'},
        ])
        calls.setValues.mockResolvedValue([])
        calls.getMemberGroups.mockResolvedValue([createGroup({id: 4, name: 'Jugend'})])
        calls.getMemberTags.mockResolvedValue([createTag({id: 5, name: 'Atemschutz'})])
    })

    it('saves only the questions left open to the caretaker', async () => {
        const wrapper = await mountSuspended(CaredProfileTab, {props: {memberId: 7, kind: 'profile', actsFor: false}})
        await flushPromises()

        expect(wrapper.get('[data-testid="cared-membership"]').text()).toContain('Jugend')
        expect(wrapper.get('[data-testid="cared-membership"]').text()).toContain('Atemschutz')
        await wrapper.get('[data-testid="cared-save"]').trigger('click')
        await flushPromises()

        expect(calls.setValues).toHaveBeenCalledWith(7, {values: [{fieldId: 21, value: '"2027-01-01"', origin: 'STATION'}]})
    })

    it('shows that nothing of this member is looked after without asking for the answers', async () => {
        calls.getMemberFields.mockResolvedValue([])
        const wrapper = await mountSuspended(CaredProfileTab, {props: {memberId: 7, kind: 'profile', actsFor: false}})
        await flushPromises()

        expect(wrapper.text()).toContain('Keine deiner Gruppen betreut ein Feld')
        expect(wrapper.find('[data-testid="cared-save"]').exists()).toBe(false)
        expect(calls.getValues).not.toHaveBeenCalled()
    })

    it('shows a register reader only the questions they write, beside the profile tab', async () => {
        const wrapper = await mountSuspended(CaredProfileTab, {props: {memberId: 7, kind: 'cared', actsFor: false}})
        await flushPromises()

        expect(wrapper.text()).toContain('Juleica')
        expect(wrapper.text()).not.toContain('Erste Hilfe')
        expect(wrapper.find('[data-testid="cared-membership"]').exists()).toBe(false)
        expect(calls.getMemberGroups).not.toHaveBeenCalled()
        await wrapper.get('[data-testid="cared-save"]').trigger('click')
        await flushPromises()
        expect(wrapper.emitted('saved')).toHaveLength(1)
    })

    it('reports a failure to read the answers instead of an empty profile', async () => {
        calls.getValues.mockRejectedValue(new Error('offline'))
        const wrapper = await mountSuspended(CaredProfileTab, {props: {memberId: 7, kind: 'profile', actsFor: true}})
        await flushPromises()

        expect(wrapper.find('[data-testid="cared-hint"]').exists()).toBe(false)
        expect(wrapper.text()).not.toContain('Keine deiner Gruppen betreut ein Feld')
    })
})

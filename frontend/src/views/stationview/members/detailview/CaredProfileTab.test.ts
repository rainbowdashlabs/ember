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
    getMemberGroups: vi.fn(),
    getMemberTags: vi.fn(),
}))
vi.mock('@/api', async (original) => ({
    ...await original<typeof import('@/api')>(),
    profileFields: {getMemberFields: calls.getMemberFields, getValues: calls.getValues},
    memberGroups: {getMemberGroups: calls.getMemberGroups},
    userTags: {getMemberTags: calls.getMemberTags},
}))

function question(id: number, name: string, readonly: boolean, fieldType: string = FieldType.TEXT, config = {}) {
    return {
        id, name, fieldType, config, required: false, position: id, width: null, readonly,
        role: null, origin: 'STATION', readonlyAtStation: false, shownIfFieldId: null, fieldSet: null,
    }
}

/** Somebody who may only list members reads the questions their groups look after, and writes none of them here. */
describe('CaredProfileTab', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        calls.getMemberFields.mockResolvedValue([question(21, 'Juleica', false), question(22, 'Erste Hilfe', true)])
        calls.getValues.mockResolvedValue([
            {fieldId: 21, value: '"2027-01-01"', origin: 'STATION'},
            {fieldId: 22, value: '"2026-05-05"', origin: 'STATION'},
        ])
        calls.getMemberGroups.mockResolvedValue([createGroup({id: 4, name: 'Jugend'})])
        calls.getMemberTags.mockResolvedValue([createTag({id: 5, name: 'Atemschutz'})])
    })

    it('shows the membership and every looked-after question without a way to write them', async () => {
        const wrapper = await mountSuspended(CaredProfileTab, {props: {memberId: 7, actsFor: false}})
        await flushPromises()

        expect(wrapper.get('[data-testid="cared-membership"]').text()).toContain('Jugend')
        expect(wrapper.get('[data-testid="cared-membership"]').text()).toContain('Atemschutz')
        expect(wrapper.text()).toContain('Juleica')
        expect(wrapper.text()).toContain('Erste Hilfe')
        expect(wrapper.find('input').exists()).toBe(false)
        expect(wrapper.find('[data-testid="cared-save"]').exists()).toBe(false)
    })

    it('works an age out from the date it is counted from rather than showing nothing', async () => {
        calls.getMemberFields.mockResolvedValue([
            question(10, 'Geburtsdatum', true, FieldType.BIRTH_DATE),
            question(12, 'Alter', true, FieldType.AGE, {sourceFieldId: 10, ageMode: 'now'}),
        ])
        calls.getValues.mockResolvedValue([{fieldId: 10, value: '"2000-01-01"', origin: 'STATION'}])
        const wrapper = await mountSuspended(CaredProfileTab, {props: {memberId: 7, actsFor: false}})
        await flushPromises()

        expect(wrapper.text()).toMatch(/Alter:\s*\d{2}/)
    })

    it('shows that nothing of this member is looked after without asking for the answers', async () => {
        calls.getMemberFields.mockResolvedValue([])
        const wrapper = await mountSuspended(CaredProfileTab, {props: {memberId: 7, actsFor: false}})
        await flushPromises()

        expect(wrapper.text()).toContain('Keine deiner Gruppen betreut ein Feld')
        expect(calls.getValues).not.toHaveBeenCalled()
    })

    it('reports a failure to read the answers instead of an empty profile', async () => {
        calls.getValues.mockRejectedValue(new Error('offline'))
        const wrapper = await mountSuspended(CaredProfileTab, {props: {memberId: 7, actsFor: true}})
        await flushPromises()

        expect(wrapper.find('[data-testid="cared-hint"]').exists()).toBe(false)
        expect(wrapper.text()).not.toContain('Keine deiner Gruppen betreut ein Feld')
    })
})

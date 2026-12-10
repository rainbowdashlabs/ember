/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import ReportView from './ReportView.vue'
import ReportFilters from './reportview/ReportFilters.vue'
import ReportPresetList from './reportview/ReportPresetList.vue'

const YOUTH = {id: 4, name: 'Jugend'}
const ACTIVE = {id: 5, name: 'Aktive'}
const DELETED_GROUP_ID = 99

/** A preset saved last year, before one of its groups was deleted. */
const BOTH = {
    id: 1,
    stationId: 'station',
    name: 'Beide',
    userTypes: ['MEMBER', 'TEAM'],
    groupIds: [YOUTH.id, ACTIVE.id, DELETED_GROUP_ID],
    period: 'quarter',
    rounding: 'round',
}

const listPresets = vi.fn()
const createPreset = vi.fn()
const reportPreview = vi.fn()

vi.mock('@/api', () => ({
    attendance: {
        listPresets: (...args: unknown[]) => listPresets(...args),
        createPreset: (...args: unknown[]) => createPreset(...args),
        deletePreset: vi.fn(),
        reportPreview: (...args: unknown[]) => reportPreview(...args),
    },
    memberGroups: {listGroups: () => Promise.resolve([YOUTH, ACTIVE])},
}))

vi.mock('@/composables/useSession', async () => {
    const {ref} = await import('vue')
    return {useSession: () => ({loaded: ref(true)})}
})

async function settle(wrapper: Awaited<ReturnType<typeof mountSuspended>>) {
    await new Promise(resolve => setTimeout(resolve, 0))
    await wrapper.vm.$nextTick()
}

async function mountLoaded() {
    const wrapper = await mountSuspended(ReportView)
    await settle(wrapper)
    return wrapper
}

/**
 * A saved filter is a question asked again: it has to come back with every user type and every
 * group it was saved with, and it has to reach the server in a shape the server accepts.
 */
describe('ReportView presets', () => {
    beforeEach(() => {
        listPresets.mockReset()
        createPreset.mockReset()
        listPresets.mockResolvedValue([BOTH])
        createPreset.mockResolvedValue(BOTH)
    })

    it('names every user type and every group that still exists', async () => {
        const wrapper = await mountLoaded()

        const label = wrapper.findComponent(ReportPresetList).text()
        expect(label).toContain('Mitglied')
        expect(label).toContain('Team')
        expect(label).toContain('Jugend')
        expect(label).toContain('Aktive')
    })

    it('restores both selections, leaving out a group deleted since', async () => {
        const wrapper = await mountLoaded()

        wrapper.findComponent(ReportPresetList).vm.$emit('apply', BOTH)
        await settle(wrapper)

        const filters = wrapper.findComponent(ReportFilters)
        expect(filters.props('selectedUserTypes')).toEqual(['MEMBER', 'TEAM'])
        expect(filters.props('selectedGroupIds')).toEqual([String(YOUTH.id), String(ACTIVE.id)])
        expect(filters.props('selectedPeriod')).toBe('quarter')
        expect(filters.props('selectedRounding')).toBe('round')
    })

    it('asks about now, whatever point in time was on screen', async () => {
        const wrapper = await mountLoaded()
        const filters = wrapper.findComponent(ReportFilters)
        filters.vm.$emit('update:selectedYear', new Date().getFullYear() - 3)
        await settle(wrapper)

        wrapper.findComponent(ReportPresetList).vm.$emit('apply', BOTH)
        await settle(wrapper)

        expect(filters.props('selectedYear')).toBe(new Date().getFullYear())
    })

    it('sends every selected user type and group when saving', async () => {
        const wrapper = await mountLoaded()
        const filters = wrapper.findComponent(ReportFilters)
        filters.vm.$emit('update:selectedUserTypes', ['MEMBER', 'GUARDIAN'])
        filters.vm.$emit('update:selectedGroupIds', [String(YOUTH.id), String(ACTIVE.id)])
        filters.vm.$emit('update:presetName', 'Mein Filter')
        await settle(wrapper)

        await (filters.props('savePreset') as () => Promise<void>)()

        expect(createPreset).toHaveBeenCalledWith({
            name: 'Mein Filter',
            userTypes: ['MEMBER', 'GUARDIAN'],
            groupIds: [YOUTH.id, ACTIVE.id],
            period: 'month',
            rounding: 'exact',
            caregiverKey: null,
        })
    })
})

describe('ReportView billing', () => {
    beforeEach(() => {
        listPresets.mockResolvedValue([])
        reportPreview.mockReset()
        reportPreview.mockResolvedValue({filterLabel: '', members: [], sessions: [], monthlySummaries: [], childrenPerCaregiver: 10, firstGroupCaregivers: 2})
    })

    it('takes team and managers as caregivers and sends the caregiver key with the preview', async () => {
        const wrapper = await mountLoaded()
        const filters = wrapper.findComponent(ReportFilters)

        filters.vm.$emit('update:billing', true)
        await settle(wrapper)
        expect(filters.props('selectedUserTypes')).toEqual(['TEAM', 'MANAGER'])

        filters.vm.$emit('update:participants', true)
        filters.vm.$emit('update:childrenPerCaregiver', 6)
        await settle(wrapper)
        filters.vm.$emit('preview')
        await settle(wrapper)

        const params = reportPreview.mock.calls[0]?.[0] as URLSearchParams
        expect(params.get('billing')).toBe('true')
        expect(params.get('childrenPerCaregiver')).toBe('6')
        expect(params.get('firstGroupCaregivers')).toBe('2')
        expect(params.get('participants')).toBe('true')
        expect(params.getAll('childTypes')).toEqual(['MEMBER'])
        expect(params.getAll('userTypes')).toEqual(['TEAM', 'MANAGER'])
    })

    it('restores the caregiver key a preset was saved with', async () => {
        listPresets.mockResolvedValue([{
            ...BOTH,
            caregiverKey: {childTypes: ['MEMBER'], childGroupIds: [YOUTH.id, DELETED_GROUP_ID], childrenPerCaregiver: 6, firstGroupCaregivers: 3, listParticipants: true},
        }])
        const wrapper = await mountLoaded()

        wrapper.findComponent(ReportPresetList).vm.$emit('apply', (await listPresets())[0])
        await settle(wrapper)

        const filters = wrapper.findComponent(ReportFilters)
        expect(filters.props('billing')).toBe(true)
        expect(filters.props('childGroupIds')).toEqual([String(YOUTH.id)])
        expect(filters.props('childrenPerCaregiver')).toBe(6)
        expect(filters.props('firstGroupCaregivers')).toBe(3)
        expect(filters.props('participants')).toBe(true)
        expect(wrapper.findComponent(ReportPresetList).text()).toContain('Betreuerschlüssel 6:1, erste Gruppe 3')
    })
})

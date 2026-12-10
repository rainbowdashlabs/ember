/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {describe, expect, it, vi} from 'vitest'
import type {EventGroupDetail} from '@/api/generated/schema'
import EventFeePanel from '../eventdetailview/EventFeePanel.vue'
import EventGroupFeesPanel from './EventGroupFeesPanel.vue'

vi.mock('@/composables/usePermissions', () => ({usePermissions: () => ({isModuleEnabled: () => true})}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({stationTimezone: {value: 'Europe/Berlin'}})}))

function part(eventId: number, name: string, startTime: string, calledOff = false) {
    return {eventId, name, startTime, endTime: startTime, calledOff, accepted: 0, places: null, required: true, setId: 1, tookPlace: false}
}

/** The fees of an event group, one panel per part. */
describe('EventGroupFeesPanel', () => {
    it('shows the group\'s own fee first, then the fee panel of each part on its day in the station, leaving out a called-off part', async () => {
        const detail = {eventGroup: {id: 4, details: {name: 'Zeltlager'}}, parts: [
            part(11, 'Anreise', '2026-07-03T22:30:00Z'),
            part(12, 'Abschluss', '2026-07-05T08:00:00Z'),
            part(13, 'Ausflug', '2026-07-04T08:00:00Z', true),
        ]} as unknown as EventGroupDetail
        const panel = await mountSuspended(EventGroupFeesPanel, {props: {detail}, global: {stubs: {EventFeePanel: true}}})

        const [group, ...fees] = panel.findAllComponents(EventFeePanel)
        expect(group!.props('eventGroupId')).toBe(4)
        expect(group!.props('heading')).toBe('Teilnahmebeitrag der Terminreihe')
        expect(fees.map(fee => [fee.props('eventId'), fee.props('date')])).toEqual([[11, '2026-07-04'], [12, '2026-07-05']])
        expect(fees[0]!.props('heading')).toBe('Teilnahmebeitrag für Anreise')
    })
})

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {ref} from 'vue'
import {describe, expect, it} from 'vitest'
import ViaGroupBadges from './ViaGroupBadges.vue'
import {STATION_GROUPS} from '@/composables/useStationGroups'
import type {FederationGroupSummary} from '@/api/generated/schema'

const groups = [{uid: 'a', name: 'Kreis Nord'}, {uid: 'b', name: 'Kreis Süd'}] as FederationGroupSummary[]
const stubs = {'font-awesome-icon': true}

/** A shared item shows the groups it came through, under the names the station knows them by. */
describe('ViaGroupBadges', () => {
    it('draws a badge per known group and leaves out a group the station does not know', () => {
        const wrapper = mount(ViaGroupBadges, {props: {viaGroups: ['b', 'gone'], groups}, global: {stubs}})

        const badges = wrapper.findAll('[data-testid="federation-group-badge"]')
        expect(badges.map(badge => badge.text())).toEqual(['Kreis Süd'])
    })

    it('draws nothing for an item that came through no group', () => {
        const wrapper = mount(ViaGroupBadges, {props: {viaGroups: null, groups}, global: {stubs}})

        expect(wrapper.find('[data-testid="via-group-badges"]').exists()).toBe(false)
    })

    it('takes the groups a view hands down', () => {
        const wrapper = mount(ViaGroupBadges, {
            props: {viaGroups: ['a']},
            global: {stubs, provide: {[STATION_GROUPS as symbol]: ref(groups)}},
        })

        expect(wrapper.text()).toContain('Kreis Nord')
    })
})

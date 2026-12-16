/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import FederationGroupsHelp from './FederationGroupsHelp.vue'
import FederationGroupHelp from './FederationGroupHelp.vue'
import FederationPartnerHelp from './FederationPartnerHelp.vue'
import DiscoveryHelp from './DiscoveryHelp.vue'

const request = vi.fn()

vi.mock('@/api/client', () => ({
    default: {get: (...args: unknown[]) => request(...args), post: (...args: unknown[]) => request(...args)},
}))

/** Whether anything asked the server about federation groups, which an article never does. */
function askedForGroups(): boolean {
    return request.mock.calls.some(call => String(call[0]).includes('federation'))
}

/** The help articles about federation groups show the real panels with sample data and ask the server nothing about groups. */
describe('federation group help articles', () => {
    it('show the groups page with a running handover and an open request', async () => {
        const article = await mountSuspended(FederationGroupsHelp)

        expect(article.find('[data-testid="group-0b1e3f6a-2c4d-4e8f-9a1b-3c5d7e9f1a2b"]').exists()).toBe(true)
        expect(article.text()).toContain('Übergabe läuft')
        expect(article.find('[data-testid="group-waiting"]').exists()).toBe(true)
        expect(askedForGroups()).toBe(false)
    })

    it('show the group page with every pair state and the managers panels', async () => {
        const article = await mountSuspended(FederationGroupHelp)

        expect(article.find('[data-testid="pair-paired"]').exists()).toBe(true)
        expect(article.find('[data-testid="pair-paused"]').exists()).toBe(true)
        expect(article.find('[data-testid="pair-not-paired"]').exists()).toBe(true)
        expect(article.find('[data-testid="group-handover"]').exists()).toBe(true)
        expect(article.findAll('[data-testid="member-menu-sample"] button')).toHaveLength(3)
        expect(askedForGroups()).toBe(false)
    })

    it('show the groups holding a pair and the group entries of the directory', async () => {
        const partner = await mountSuspended(FederationPartnerHelp)
        const directory = await mountSuspended(DiscoveryHelp)

        expect(partner.findAll('[data-testid="partner-groups"] a')).toHaveLength(2)
        expect(partner.findAll('[data-testid="partner-leave-group-sample"] button')).toHaveLength(2)
        expect(directory.findAll('[data-testid="discovery-help-groups"] li')).toHaveLength(4)
        expect(directory.text()).toContain('Nur mit Einladung')
        expect(directory.text()).toContain('Angefragt')
        expect(askedForGroups()).toBe(false)
    })
})

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import BoardSettingsHelp from '../boards/BoardSettingsHelp.vue'
import EventEditHelp from '../events/EventEditHelp.vue'
import KnowledgeBaseHelp from '../knowledge/KnowledgeBaseHelp.vue'
import LendingOfferHelp from '../inventory/LendingOfferHelp.vue'
import FederatedBoardsHelp from '../boards/FederatedBoardsHelp.vue'
import GroupBadgeHelp from './GroupBadgeHelp.vue'
import {SAMPLE_GROUP_UID} from '../federationGroupSamples'
import TemplateEditHelp from '../events/TemplateEditHelp.vue'
import UpcomingHelp from '../events/UpcomingHelp.vue'
import FederatedEventDetailHelp from '../events/FederatedEventDetailHelp.vue'
import NewsEditHelp from '../news/EditHelp.vue'
import FederatedNewsHelp from '../news/FederatedDetailHelp.vue'
import LendingProductHelp from '../inventory/LendingProductHelp.vue'
import ProtocolHelp from '../protocol/ProtocolHelp.vue'
import CatalogListHelp from '../quiz/CatalogListHelp.vue'

const groupsApi = vi.hoisted(() => ({overview: vi.fn(), detail: vi.fn()}))
vi.mock('@/api/federationGroups', () => groupsApi)

/**
 * The help pages show the share pickers, badges and filters with the sample groups and their members, and ask
 * the server nothing for them.
 */
describe('federation group help', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    async function shown(component: Parameters<typeof mountSuspended>[0]) {
        const page = await mountSuspended(component)
        await flushPromises()
        expect(groupsApi.overview).not.toHaveBeenCalled()
        expect(groupsApi.detail).not.toHaveBeenCalled()
        return page
    }

    it('shows the appointment picker with a picked group and its members', async () => {
        const page = await shown(EventEditHelp)

        const group = page.get(`[data-testid="group-target-${SAMPLE_GROUP_UID}"]`)
        expect(group.find('[data-testid="group-target-members"] [data-testid^="group-member-"]').exists()).toBe(true)
    })

    it('marks a group not meant for wiki shares in the wiki picker', async () => {
        const page = await shown(KnowledgeBaseHelp)

        expect(page.find('[data-testid="group-not-intended"]').exists()).toBe(true)
    })

    it('shows a group with its own decision in the lending picker', async () => {
        const page = await shown(LendingOfferHelp)

        expect(page.get('[data-testid="group-target-list"]').text()).toContain('Wie die Entscheidung oben')
    })

    it('lists a board group target', async () => {
        const page = await shown(BoardSettingsHelp)

        expect(page.get('[data-testid="board-group-targets"]').find(`[data-testid="group-target-${SAMPLE_GROUP_UID}"]`).exists()).toBe(true)
    })

    it('marks a partner board with the group it came through', async () => {
        const page = await shown(FederatedBoardsHelp)

        expect(page.findAll('[data-testid="federation-group-badge"]').length).toBeGreaterThan(0)
    })

    it('shows the group filter with one group chosen', async () => {
        const page = await shown(GroupBadgeHelp)

        expect(page.get('[data-testid="group-filter"]').findAll('[aria-pressed="true"]')).toHaveLength(1)
    })

    it.each([
        ['the template', TemplateEditHelp],
        ['the upcoming appointments', UpcomingHelp],
        ['a partner appointment', FederatedEventDetailHelp],
        ['the news editor', NewsEditHelp],
        ['a partner news entry', FederatedNewsHelp],
        ['a partner product', LendingProductHelp],
        ['the test protocols', ProtocolHelp],
        ['the quiz catalogs', CatalogListHelp],
    ])('shows the help of %s without asking for groups', async (_name, component) => {
        await shown(component)
    })
})

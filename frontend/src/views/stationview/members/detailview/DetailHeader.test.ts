/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import DetailHeader from './DetailHeader.vue'

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({canManageMembers: () => true}),
}))

function header(canEdit: boolean, editsCaredFields: boolean) {
    return mountSuspended(DetailHeader, {
        props: {memberId: 7, canEdit, editsCaredFields, formerSuccess: false, deleteSuccess: false},
    })
}

/** Who reaches the edit view from a member's page, and who may mark the member former or delete their data. */
describe('DetailHeader', () => {
    it('offers editing and the member management actions to whoever edits members', async () => {
        const wrapper = await header(true, false)

        expect(wrapper.find('[data-testid="member-edit"]').exists()).toBe(true)
        expect(wrapper.text()).toContain('Als ehemalig markieren')
        expect(wrapper.text()).toContain('Daten löschen')
    })

    it('offers a caretaker editing and nothing of the member management', async () => {
        const wrapper = await header(false, true)

        expect(wrapper.find('[data-testid="member-edit"]').exists()).toBe(true)
        expect(wrapper.findAll('button')).toHaveLength(2)
    })

    it('offers a reader who writes nothing no editing at all', async () => {
        const wrapper = await header(false, false)

        expect(wrapper.find('[data-testid="member-edit"]').exists()).toBe(false)
        expect(wrapper.findAll('button')).toHaveLength(1)
    })
})

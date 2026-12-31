/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import {RowAction, RowState, type MatchedMember} from '@/api/generated/schema'
import PreviewStep from './PreviewStep.vue'
import type {MemberPreview} from './memberImport'
import {openRows, type RowDrafts} from './rowChoices'

const hans: MatchedMember = {uid: 'hans', name: 'Hans Müller', email: 'hans@example.test', former: false, joinDate: null, answers: {'7': 'Pollen'}}
const helga: MatchedMember = {uid: 'helga', name: 'Helga Müller', email: null, former: false, joinDate: null, answers: {}}

function row(at: number, firstName: string, candidates: MatchedMember[], extra: Partial<MemberPreview> = {}): MemberPreview {
    return {
        firstName,
        lastName: 'Müller',
        email: '',
        group: '',
        joinDate: null,
        profileFields: {'7': 'Nüsse'},
        contacts: [],
        row: at,
        ignored: false,
        match: {
            state: candidates.length ? RowState.POSSIBLE : RowState.NEW,
            action: candidates.length ? null : RowAction.CREATE,
            actions: candidates.length ? [RowAction.UPDATE, RowAction.CREATE, RowAction.SKIP] : [RowAction.CREATE, RowAction.SKIP],
            candidates,
            byAddress: false,
            sameMemberRows: [],
            known: [],
        },
        ...extra,
    }
}

function preview(members: MemberPreview[], drafts: RowDrafts = {}, overwrite = false) {
    return mount(PreviewStep, {
        props: {
            preview: {members, warnings: []},
            title: 'Vorschau',
            fieldLabel: (id: string) => (id === '7' ? 'Allergien' : id),
            drafts,
            waiting: openRows(members, drafts),
            overwrite,
        },
    })
}

/** The preview of a member import, in which every row shows whom it means and what the import does with it. */
describe('PreviewStep', () => {
    it('shows the open rows and settles them on request', async () => {
        const wrapper = preview([row(0, 'H.', [hans]), row(1, 'M.', [hans, helga]), row(2, 'Neu', [])])

        expect(wrapper.find('[data-testid="open-rows"]').text()).toContain('2 Zeilen')
        await wrapper.find('[data-testid="settle-update"]').trigger('click')
        await wrapper.find('[data-testid="settle-skip"]').trigger('click')

        expect(wrapper.emitted('settleOpen')).toEqual([[RowAction.UPDATE], [RowAction.SKIP]])
    })

    it('asks for the member where the row could mean several', async () => {
        const wrapper = preview([row(1, 'M.', [hans, helga])], {1: {action: RowAction.UPDATE}})

        const member = wrapper.find('select[data-testid="row-member"]')
        await member.setValue('helga')

        expect(wrapper.find('[data-testid="row-open-reason"]').exists()).toBe(true)
        expect(wrapper.emitted('decide')).toEqual([[1, {state: RowState.POSSIBLE, action: RowAction.UPDATE, member: 'helga'}]])
    })

    it('shows the old answer kept unless overwriting is on, and the address of the file beside the member', () => {
        const update = {1: {action: RowAction.UPDATE}}
        const rows = [row(1, 'H.', [hans], {email: 'anders@example.test'})]

        const keeping = preview(rows, update)
        expect(keeping.find('[data-testid="update-change"]').attributes('data-kept')).toBe('true')
        expect(keeping.find('[data-testid="row-other-address"]').text()).toContain('anders@example.test')

        const overwriting = preview(rows, update, true)
        expect(overwriting.find('[data-testid="update-change"]').attributes('data-kept')).toBe('false')
        expect(overwriting.find('[data-testid="update-change"]').text()).toContain('Pollen')
        expect(overwriting.find('[data-testid="update-change"]').text()).toContain('Nüsse')
    })

    it('points out that a deliberate creation may leave a person with two accounts', () => {
        const wrapper = preview([row(0, 'H.', [hans])], {0: {action: RowAction.CREATE}})

        expect(wrapper.find('[data-testid="row-create-hint"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="open-rows"]').exists()).toBe(false)
    })

    it('shows no join date for a former member, whose update writes answers only', () => {
        const former: MatchedMember = {...hans, former: true, joinDate: '2010-01-01'}
        const wrapper = preview([row(1, 'H.', [former], {joinDate: '2012-05-01'})], {1: {action: RowAction.UPDATE}})

        expect(wrapper.findAll('[data-testid="update-change"]')).toHaveLength(1)
    })
})

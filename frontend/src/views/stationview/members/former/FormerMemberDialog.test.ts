/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import type {FormerCheckReport} from '@/api/generated/schema'
import FormerMemberDialog from './FormerMemberDialog.vue'

function dialog(report: FormerCheckReport | null) {
    return mount(FormerMemberDialog, {
        props: {modelValue: true, memberName: 'Lena Weber', report, failure: null, marking: false},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
}

function confirmButton(wrapper: ReturnType<typeof dialog>) {
    return wrapper.findAll('button').find(button => /ehemalig markieren/.test(button.text()))
}

/** The question before marking a member former, with what keeps it from happening and what stays open. */
describe('FormerMemberDialog', () => {
    it('waits for the check before it asks', () => {
        const wrapper = dialog(null)

        expect(confirmButton(wrapper)).toBeUndefined()
        expect(wrapper.text()).toContain('Laden')
    })

    it('lists what keeps the member from leaving instead of asking', () => {
        const wrapper = dialog({canMarkFormer: false, blocks: [{kind: 'INVENTORY', count: 2}, {kind: 'ROLE', count: 0}], points: []})

        expect(confirmButton(wrapper)).toBeUndefined()
        expect(wrapper.findAll('li')).toHaveLength(2)
        expect(wrapper.text()).toContain('2')
    })

    it('warns of what stays open, with amounts only where they came, and still asks', async () => {
        const wrapper = dialog({
            canMarkFormer: true,
            blocks: [],
            points: [
                {kind: 'OPEN_CLAIMS', count: 1, amountCents: 1200, name: null},
                {kind: 'RUNNING_REIMBURSEMENTS', count: 2, amountCents: null, name: null},
                {kind: 'SOLE_ACCOUNT_KEEPER', count: 1, amountCents: null, name: 'Girokonto'},
            ],
        })

        const points = wrapper.find('[data-testid="former-open-points"]')
        expect(points.findAll('li')).toHaveLength(3)
        expect(points.text()).toContain('12,00')
        expect(points.text()).toContain('Laufende Erstattungen: 2')
        expect(points.text()).toContain('Girokonto')
        await confirmButton(wrapper)!.trigger('click')
        expect(wrapper.emitted('confirm')).toHaveLength(1)
    })

    it('shows no warning where nothing stays open', () => {
        const wrapper = dialog({canMarkFormer: true, blocks: [], points: []})

        expect(wrapper.find('[data-testid="former-open-points"]').exists()).toBe(false)
        expect(confirmButton(wrapper)).toBeDefined()
    })
})

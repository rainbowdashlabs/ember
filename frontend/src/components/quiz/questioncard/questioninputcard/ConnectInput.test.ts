/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import ConnectInput from './ConnectInput.vue'

const config = {
    pairs: [{left: 'LF', right: 'Löschfahrzeug'}, {left: 'DLK', right: 'Drehleiter'}],
    distractors: ['RW'],
    distractorSide: 'LEFT',
}

function input(connectPairs: Record<string, string> = {}) {
    return mount(ConnectInput, {
        props: {config, disabled: false, connectPairs, connectLeftOrder: [2, 0, 1], connectRightOrder: [1, 0]},
    })
}

/** Left entries show in the attempt's order, while every line still names the left entry by its config place. */
describe('ConnectInput', () => {
    it('shows the left entries in the given order, distractor included', () => {
        const view = input()

        expect(view.findAll('[data-connect-left]').map(entry => entry.text())).toEqual(['RW', 'LF', 'DLK'])
        expect(view.findAll('[data-connect-right]').map(entry => entry.text())).toEqual(['Drehleiter', 'Löschfahrzeug'])
    })

    it('names the left entry by its config place when a line is drawn', async () => {
        const view = input()

        await view.find('[data-connect-left="1"]').trigger('click')
        await view.find('[data-connect-right="0"]').trigger('click')

        expect(view.emitted('setConnectPair')?.at(-1)).toEqual([0, 'Drehleiter'])
    })

    it('marks the shown entry a stored line belongs to', () => {
        const view = input({'2': 'Drehleiter'})

        expect(view.find('[data-connect-left="0"]').classes()).toContain('border-success')
        expect(view.find('[data-connect-left="1"]').classes()).not.toContain('border-success')
    })
})

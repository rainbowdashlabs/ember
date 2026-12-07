/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import ConnectEntry from './ConnectEntry.vue'
import EntryNumberRow from './EntryNumberRow.vue'
import type {SheetConnect, Written} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const body = {
    kind: 'connect',
    pairs: [{left: 'LF', right: 'Löschfahrzeug'}, {left: 'DLK', right: 'Drehleiter'}],
    left: [{text: 'RW', index: 2}, {text: 'LF', index: 0}, {text: 'DLK', index: 1}],
    right: [{text: 'Drehleiter', index: 1}, {text: 'Löschfahrzeug', index: 0}],
    distractors: ['RW'],
} as unknown as SheetConnect

/** A written number joins the printed left entry, named by its place among the question's left entries. */
describe('ConnectEntry', () => {
    it('offers every printed left entry and keys a joined line by its place', () => {
        const view = mount(ConnectEntry, {props: {body, modelValue: {} as Written}})
        const rows = view.findAllComponents(EntryNumberRow)

        expect(rows.map(row => row.props('label'))).toEqual(['RW', 'LF', 'DLK'])
        rows[1]?.vm.$emit('update:modelValue', 1)

        expect(view.emitted('update:modelValue')?.at(-1)).toEqual([{connections: {'0': 1}}])
    })
})

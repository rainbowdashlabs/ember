/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {nextTick, ref} from 'vue'
import {describe, expect, it, vi} from 'vitest'
import type {ProfileField} from '@/api/generated/schema'
import type {MemberListConfig} from './useMemberListConfig'
import ValueFieldList from './ValueFieldList.vue'

const SIZE = {id: 1, name: 'Schuhgröße', fieldType: 'TEXT', config: {}} as unknown as ProfileField
const PHONE = {id: 2, name: 'Mobilnummer', fieldType: 'TEXT', config: {}} as unknown as ProfileField

const TIM = {id: 7, name: 'Tim Berger'}
const UTE = {id: 8, name: 'Ute Krause'}

/** A list on which only Ute is asked the phone number. */
async function list(offered: ProfileField[], rows = [TIM, UTE]) {
    const change = vi.fn()
    const fields = ref(offered)
    const config = {
        editing: {
            canWrite: (member: {id: number}, field: ProfileField) => field.id === 1 || member.id === 8,
            valueOf: (memberId: number, fieldId: number) => `${memberId}-${fieldId}`,
            isChanged: () => false, problemOf: () => undefined, change,
        },
        writableTabFields: fields,
        table: {rows, visibleColumns: [], sortKey: null, sortDirection: 'asc', filterDialog: null},
    } as unknown as MemberListConfig
    return {wrapper: await mountSuspended(ValueFieldList, {props: {config}}), change, fields}
}

describe('ValueFieldList', () => {
    it('starts with the first field and a box for everybody it is asked of', async () => {
        const {wrapper, change} = await list([SIZE, PHONE])
        const rows = wrapper.findAll('[data-testid="value-field-member"]')

        expect(rows.map(row => row.get('p').text())).toEqual(['Tim Berger', 'Ute Krause'])
        await rows[1]!.get('input').setValue('43')
        expect(change).toHaveBeenCalledWith(8, SIZE, '43')
    })

    it('leaves out whoever is not asked the chosen field', async () => {
        const {wrapper} = await list([SIZE, PHONE])

        await wrapper.get('[data-testid="value-field"]').setValue('2')

        const boxes = wrapper.findAll('[data-testid="value-field-member"] input')
        expect(boxes.map(box => (box.element as HTMLInputElement).value)).toEqual(['8-2'])
    })

    it('distinguishes a list without members from one nobody of is asked the field', async () => {
        expect((await list([PHONE], [])).wrapper.text()).toContain('Keine Mitglieder')
        expect((await list([PHONE], [TIM])).wrapper.text()).toContain('Niemandem in dieser Ansicht')
    })

    it('falls back to a field of the open tab, and shows that there is none', async () => {
        const {wrapper, fields} = await list([SIZE, PHONE])
        await wrapper.get('[data-testid="value-field"]').setValue('2')

        fields.value = [SIZE]
        await nextTick()
        expect(wrapper.findAll('[data-testid="value-field-member"]')).toHaveLength(2)

        fields.value = []
        await nextTick()
        expect(wrapper.find('[data-testid="value-field"]').exists()).toBe(false)
        expect(wrapper.text()).toContain('kein Feld')
    })
})

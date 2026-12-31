/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {stationMembers} from '@/api'
import {FieldType, type BatchRow, type EventBreak, type EventFieldEntry} from '@/api/generated/schema'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import {memberIdsOf} from '@/util/questions'
import BatchEditTable from './BatchEditTable.vue'
import RowSwapControls from './RowSwapControls.vue'

vi.mock('@/api', () => ({
    stationMembers: {listMembers: vi.fn(async () => [{id: 1, name: 'Anna'}, {id: 2, name: 'Ben'}, {id: 3, name: 'Cem'}])},
    memberGroups: {getGroupMembers: vi.fn(async () => [{id: 2, name: 'Ben'}])},
    userTags: {getTagMembers: vi.fn(async () => [{id: 3, name: 'Cem'}])},
}))

function row(day: string): BatchRow {
    return {name: null, startTime: `${day}T16:00:00Z`, endTime: `${day}T18:00:00Z`, fieldValues: {}}
}

function field(name: string, fieldType: FieldType, config = {}): EventFieldEntry {
    return {name, fieldType, config, value: '', overview: false} as EventFieldEntry
}

/** The table with its rows held the way the page holds them, so every change comes back in. */
async function mountTable(fieldDefs: EventFieldEntry[], breaks: EventBreak[] = []) {
    const wrapper: VueWrapper = await mountSuspended(BatchEditTable, {
        props: {
            fieldDefs,
            breaks,
            rows: [row('2026-12-04'), row('2026-12-05')],
            'onUpdate:rows': (rows: BatchRow[]) => wrapper.setProps({rows}),
        },
    })
    await flushPromises()
    return wrapper
}

function offered(wrapper: VueWrapper) {
    return wrapper.findAllComponents(MemberSelectInput).map(select => select.props('members')!.map(member => member.value))
}

function answers(wrapper: VueWrapper, name: string) {
    return (wrapper.props() as {rows: BatchRow[]}).rows.map(entry => memberIdsOf(entry.fieldValues?.[name] ?? ''))
}

/** Filling in the fields of every appointment of a batch. */
describe('BatchEditTable', () => {
    beforeEach(() => vi.clearAllMocks())

    it('offers the members for every row and for all rows at once', async () => {
        const wrapper = await mountTable([field('Ausbilder', FieldType.MEMBER_LIST)])

        expect(offered(wrapper)).toEqual([['1', '2', '3'], ['1', '2', '3'], ['1', '2', '3']])
    })

    it('offers only the members of the group or tag a field is narrowed to', async () => {
        const wrapper = await mountTable([
            field('Gruppe', FieldType.MEMBER_LIST_OF_GROUP, {groupId: 7}),
            field('Tag', FieldType.MEMBER_OF_TAG, {tagId: 8}),
        ])

        expect(offered(wrapper).slice(0, 2)).toEqual([['2'], ['3']])
    })

    it('sets several members for all rows, one pick after the other', async () => {
        const wrapper = await mountTable([field('Ausbilder', FieldType.MEMBER_LIST)])
        const forAll = wrapper.findAllComponents(MemberSelectInput)[0]!

        forAll.vm.$emit('update:selected', ['1'])
        await flushPromises()
        expect(forAll.props('selected')).toEqual(['1'])
        forAll.vm.$emit('update:selected', ['1', '3'])
        await flushPromises()

        expect(answers(wrapper, 'Ausbilder')).toEqual([['1', '3'], ['1', '3']])
    })

    it('reads no members where no field asks for one', async () => {
        await mountTable([field('Ort', FieldType.TEXT)])

        expect(stationMembers.listMembers).not.toHaveBeenCalled()
    })

    /** The day, the name and the place of every row as the page holds them. */
    function content(wrapper: VueWrapper) {
        return (wrapper.props() as {rows: BatchRow[]}).rows
            .map(entry => [entry.startTime.slice(0, 10), entry.name, entry.fieldValues?.Ort])
    }

    async function mountNamedRows() {
        const wrapper = await mountTable([field('Ort', FieldType.TEXT)])
        await wrapper.setProps({rows: [
            {...row('2026-12-04'), name: 'Knoten', fieldValues: {Ort: 'Halle'}},
            {...row('2026-12-05'), name: 'Funk', fieldValues: {Ort: 'Hof'}},
            {...row('2026-12-06'), name: 'Löschen', fieldValues: {Ort: 'Platz'}},
        ]})
        return wrapper
    }

    it('trades the content with the next date while the dates stay', async () => {
        const wrapper = await mountNamedRows()

        await wrapper.findAll('[data-testid="batch-swap-down"]')[0]!.trigger('click')

        expect(content(wrapper)).toEqual([
            ['2026-12-04', 'Funk', 'Hof'], ['2026-12-05', 'Knoten', 'Halle'], ['2026-12-06', 'Löschen', 'Platz'],
        ])
    })

    it('trades the content of a dragged row with the row it is dropped on', async () => {
        const wrapper = await mountNamedRows()

        wrapper.findAllComponents(RowSwapControls)[0]!.vm.$emit('dragStart')
        await wrapper.findAll('[data-testid="batch-row"]')[2]!.trigger('drop')

        expect(content(wrapper)).toEqual([
            ['2026-12-04', 'Löschen', 'Platz'], ['2026-12-05', 'Funk', 'Hof'], ['2026-12-06', 'Knoten', 'Halle'],
        ])
    })

    it('shows a break before the first date after its start and hatches the dates inside it', async () => {
        const wrapper = await mountTable([field('Ort', FieldType.TEXT)],
            [{id: 4, name: 'Ferien', startDate: '2026-12-05', endDate: '2026-12-20', stationId: 's'}])

        const lines = wrapper.findAll('tbody tr')
        expect(lines.map(line => line.attributes('data-testid'))).toEqual(['batch-row', 'batch-break', 'batch-row'])
        expect(lines[1]!.text()).toContain('Ferien · 05.12.2026 - 20.12.2026')
        expect(lines.map(line => line.classes('blocked-hatch'))).toEqual([false, false, true])
    })
})

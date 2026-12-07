/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {FieldType, type AttendanceTemplateField, type EventFieldEntry} from '@/api/generated/schema'
import EventPlaceFields from './EventPlaceFields.vue'
import EventFieldRow from '../EventFieldRow.vue'
import {blankQuestion} from '../eventQuestions'

function mountPlaces(fields: EventFieldEntry[], attendanceFields: AttendanceTemplateField[] = []) {
    const wrapper = mount(EventPlaceFields, {
        props: {
            modelValue: fields,
            attendanceFields,
            'onUpdate:modelValue': (value: EventFieldEntry[]) => wrapper.setProps({modelValue: value}),
        },
    })
    return wrapper
}

const current = (wrapper: ReturnType<typeof mountPlaces>) => wrapper.props('modelValue') as EventFieldEntry[]

/** The place fields of an appointment, edited apart from its other fields. */
describe('EventPlaceFields', () => {
    it('shows only the place fields and offers only places to add', () => {
        const topic = {...blankQuestion(), name: 'Thema'}
        const place = {...blankQuestion(), name: 'Ort', fieldType: FieldType.LOCATION}
        const wrapper = mountPlaces([topic, place])

        expect(wrapper.findAllComponents(EventFieldRow)).toHaveLength(1)
        expect(wrapper.text()).toContain('Treffpunkt')
        expect(wrapper.text()).not.toContain('+ Thema')
    })

    it('adds a meeting point as the calendar location and leaves the other fields where they are', async () => {
        const topic = {...blankQuestion(), name: 'Thema'}
        const wrapper = mountPlaces([topic])

        await wrapper.findAll('button').find(button => button.text().includes('Treffpunkt'))?.trigger('click')

        expect(current(wrapper)[0]).toEqual(topic)
        expect(current(wrapper)[1]).toMatchObject({name: 'Treffpunkt', fieldType: FieldType.LOCATION, config: {calendarLocation: true}})
    })

    /** The sheet's own meeting point is offered in place of the quick one, and taken over tied to the sheet. */
    it('takes a place over from the attendance sheet, tied to it, in place of the quick field of that name', async () => {
        const sheetPoint = {id: 31, templateId: 4, position: 0, name: 'Treffpunkt', fieldType: FieldType.LOCATION, config: {}} as AttendanceTemplateField
        const sheetNote = {id: 32, templateId: 4, position: 1, name: 'Bemerkung', fieldType: FieldType.TEXT, config: {}} as AttendanceTemplateField
        const wrapper = mountPlaces([], [sheetPoint, sheetNote])

        expect(wrapper.find('[data-testid="event-place-from-sheet-32"]').exists()).toBe(false)
        expect(wrapper.findAll('button').filter(button => button.text().includes('Treffpunkt'))).toHaveLength(1)
        await wrapper.get('[data-testid="event-place-from-sheet-31"]').trigger('click')

        expect(current(wrapper)[0]).toMatchObject({
            name: 'Treffpunkt', fieldType: FieldType.LOCATION, attendanceFieldId: 31, config: {calendarLocation: true},
        })
        expect(wrapper.find('[data-testid="event-place-from-sheet-31"]').exists()).toBe(false)
    })

    it('changes and removes a place where it stands in the whole list', async () => {
        const topic = {...blankQuestion(), name: 'Thema'}
        const place = {...blankQuestion(), name: 'Ort', fieldType: FieldType.LOCATION}
        const wrapper = mountPlaces([topic, place])
        const row = wrapper.findComponent(EventFieldRow)

        await row.vm.$emit('update:modelValue', {...place, value: 'Gerätehaus'})
        expect(current(wrapper)[1]).toMatchObject({value: 'Gerätehaus'})

        await wrapper.findComponent(EventFieldRow).vm.$emit('remove')
        expect(current(wrapper)).toEqual([topic])
    })
})

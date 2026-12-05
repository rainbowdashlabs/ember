/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {FieldType, type EventFieldEntry} from '@/api/generated/schema'
import EventPlaceFields from './EventPlaceFields.vue'
import EventFieldRow from '../EventFieldRow.vue'
import {blankQuestion} from '../eventQuestions'

function mountPlaces(fields: EventFieldEntry[]) {
    const wrapper = mount(EventPlaceFields, {
        props: {
            modelValue: fields,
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

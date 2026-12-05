/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import AppointmentsStep from './AppointmentsStep.vue'
import type {DraftPart} from './eventGroupWizard'

const part = (key: string, day: string): DraftPart =>
    ({key, name: key, start: `${day}T08:00`, end: `${day}T16:00`, setIndex: 0, required: false})

function mountStep(parts: DraftPart[]) {
    const wrapper = mount(AppointmentsStep, {
        props: {
            modelValue: parts,
            sets: [{id: null, name: 'Termine', minimum: 1, maximum: null}],
            'onUpdate:modelValue': (value: DraftPart[]) => wrapper.setProps({modelValue: value}),
        },
    })
    return wrapper
}

/** The appointments of a new event group, each row keeping its own appointment. */
describe('AppointmentsStep', () => {
    it('leaves the times of the others alone when the first is removed', async () => {
        const wrapper = mountStep([part('A', '2027-03-01'), part('B', '2027-03-02'), part('C', '2027-03-03')])

        await wrapper.findAll('button').find(button => button.attributes('aria-label') === 'Termin entfernen')?.trigger('click')

        expect(wrapper.props('modelValue')).toEqual([part('B', '2027-03-02'), part('C', '2027-03-03')])
    })

    it('moves the end along when the start of an appointment moves', async () => {
        const wrapper = mountStep([part('A', '2027-03-01')])

        await wrapper.findAll('[data-moment] input').at(0)?.setValue('2027-03-05')

        expect(wrapper.props('modelValue')[0]).toMatchObject({start: '2027-03-05T08:00', end: '2027-03-05T16:00'})
    })
})

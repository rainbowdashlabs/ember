/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import type {SheetLabelling, Written} from '@/api/generated/schema'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import ChoiceEntry from './ChoiceEntry.vue'
import OrderingEntry from './OrderingEntry.vue'
import MarkerEntry from './MarkerEntry.vue'
import MatchingEntry from './MatchingEntry.vue'
import MatchingPicture from './MatchingPicture.vue'
import ZoneEntry from './ZoneEntry.vue'
import ZonePicture from './ZonePicture.vue'
import EntryNumberRow from './EntryNumberRow.vue'

vi.mock('@/api', () => ({quiz: {questionImageUrl: () => '/image', questionPictureUrl: () => '/picture'}}))

const TERMS = [
    {number: 1, text: 'Kupplung', marker: null, id: 't2'},
    {number: 2, text: 'Strahlrohr', marker: null, id: 't1'},
]

function labelling(zones: boolean): SheetLabelling {
    return {
        kind: 'imageLabel',
        zones,
        marks: zones ? [] : [{number: 1, x: 0.2, y: 0.2, placeId: 'p1'}, {number: 2, x: 0.8, y: 0.8, placeId: 'p2'}],
        areas: [],
        terms: TERMS,
    }
}

function lastWritten(wrapper: {emitted: (name: string) => unknown[][] | undefined}): Written {
    return wrapper.emitted('update:modelValue')?.at(-1)?.[0] as Written
}

/** Every entry control writes what was on paper in the terms the server reads it in. */
describe('paper entry controls', () => {
    it('writes ticks as printed positions', async () => {
        const wrapper = shallowMount(ChoiceEntry, {
            props: {
                modelValue: {},
                body: {kind: 'choice', options: [
                    {text: 'Falsch', correct: false, index: 2},
                    {text: 'Richtig', correct: true, index: 0},
                ]},
            },
        })
        wrapper.findAllComponents(CheckboxInput)[1]?.vm.$emit('update:modelValue', true)

        expect(lastWritten(wrapper)).toEqual({ticked: [1]})
    })

    it('writes the number beside each step by its printed position', () => {
        const wrapper = shallowMount(OrderingEntry, {
            props: {modelValue: {order: {'1': 1}}, body: {kind: 'ordering', items: ['Zwei', 'Eins', 'Drei'], order: [1, 0, 2]}},
        })
        wrapper.findAllComponents(EntryNumberRow)[0]?.vm.$emit('update:modelValue', 2)

        expect(lastWritten(wrapper)).toEqual({order: {'1': 1, '0': 2}})
    })

    it('writes the marker number by the term id', () => {
        const wrapper = shallowMount(MarkerEntry, {
            props: {modelValue: {}, body: labelling(false), questionId: 4, hasImage: true},
        })
        wrapper.findAllComponents(EntryNumberRow)[1]?.vm.$emit('update:modelValue', 2)

        expect(lastWritten(wrapper)).toEqual({markers: {t1: 2}})
    })

    it('writes a point on the picture for the picked term and picks the next one', async () => {
        const wrapper = shallowMount(ZoneEntry, {
            props: {modelValue: {}, body: labelling(true), questionId: 4, hasImage: true},
        })
        wrapper.findComponent(ZonePicture).vm.$emit('place', {x: 0.22, y: 0.18}, true)

        expect(lastWritten(wrapper)).toEqual({points: {t2: {x: 0.22, y: 0.18}}})
        await wrapper.setProps({modelValue: lastWritten(wrapper)})
        expect(wrapper.findComponent(ZonePicture).props('pickedTermId')).toBe('t1')
    })

    it('writes the term number under each picture by the picture item id', () => {
        const wrapper = shallowMount(MatchingEntry, {
            props: {
                modelValue: {},
                body: {
                    kind: 'imageMatch',
                    pictures: [{letter: 'A', file: 'k1', term: null, itemId: 'i1'}],
                    terms: [{number: 1, text: 'Ablenker', id: 't3'}, {number: 2, text: 'Kupplung', id: 't1'}],
                },
            },
        })
        wrapper.findComponent(MatchingPicture).vm.$emit('update:modelValue', 2)

        expect(lastWritten(wrapper)).toEqual({letters: {i1: 2}})
    })
})

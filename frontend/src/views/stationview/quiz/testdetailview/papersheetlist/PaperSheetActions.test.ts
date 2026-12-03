/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import type {PaperSheetSummary} from '@/api/generated/schema'
import IconButton from '@/components/button/IconButton.vue'
import PaperSheetActions from './PaperSheetActions.vue'
import {paperSheetColumns, SheetStates, stateOf} from './paperSheetColumns'

function sheet(overrides: Partial<PaperSheetSummary>): PaperSheetSummary {
    return {code: 'K7Q2M4', memberId: 1, printedAt: '2026-03-02T18:00:00Z', attemptId: null, voided: false, ...overrides}
}

function targets(overrides: Partial<PaperSheetSummary>, canConfigure: boolean) {
    const wrapper = shallowMount(PaperSheetActions, {props: {sheet: sheet(overrides), testId: 3, canConfigure}})
    return wrapper.findAllComponents(IconButton).map(button => button.props('to') ?? 'void')
}

/** Each state of a sheet offers what can still be done with it, and voiding only to configurers. */
describe('paper sheet states and actions', () => {
    it('reads the state of a sheet', () => {
        expect(stateOf(sheet({}))).toBe(SheetStates.OPEN)
        expect(stateOf(sheet({attemptId: 4}))).toBe(SheetStates.ENTERED)
        expect(stateOf(sheet({voided: true}))).toBe(SheetStates.VOIDED)
    })

    it('names a blank sheet as blank and a printed one by its person', () => {
        const person = paperSheetColumns(key => key, id => `Person ${id}`).find(column => column.key === 'person')!
        expect(person.value(sheet({memberId: null}))).toBe('quiz.paperSheets.blank')
        expect(person.value(sheet({memberId: 5}))).toBe('Person 5')
    })

    it('opens an open sheet for entering and lets configurers void it', () => {
        expect(targets({}, true)).toEqual([{name: 'quiz-paper-entry', params: {code: 'K7Q2M4'}}, 'void'])
        expect(targets({}, false)).toEqual([{name: 'quiz-paper-entry', params: {code: 'K7Q2M4'}}])
    })

    it('leads an entered sheet to the grading of its attempt and offers no voiding', () => {
        expect(targets({attemptId: 41}, true)).toEqual([{name: 'quiz-test-evaluate', params: {id: 3, attemptId: 41}}])
    })

    it('offers nothing for a voided sheet', () => {
        expect(targets({voided: true}, true)).toEqual([])
    })
})

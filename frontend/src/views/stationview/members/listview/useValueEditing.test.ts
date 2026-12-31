/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {BatchProblem, ErrorResponseWrapper, ProfileField} from '@/api/generated/schema'
import type {ProfileValueChange} from '@/api/memberProfiles'
import type {RosterMember} from './useMemberData'
import {useValueEditing} from './useValueEditing'

const put = vi.hoisted(() => vi.fn())
vi.mock('@/api/client', () => ({default: {put}}))
vi.mock('vue-i18n', () => ({useI18n: () => ({
    t: (key: string, named?: Record<string, unknown>) => named ? `${key} ${JSON.stringify(named)}` : key,
})}))

const SIZE = {id: 1, fieldType: 'TEXT'} as ProfileField
const EXPIRY = {id: 2, name: 'Ablaufdatum', fieldType: 'EXPIRY_DATE'} as ProfileField
const HEADING = {id: 3, fieldType: 'SECTION'} as ProfileField
const FOREIGN = {id: 4, fieldType: 'TEXT'} as ProfileField
const LICENCE = {id: 5, fieldType: 'BOOLEAN'} as ProfileField
const LICENCE_END = {id: 6, fieldType: 'DATE', shownIfFieldId: 5} as ProfileField

function member(id: number): RosterMember {
    return {id} as RosterMember
}

/** Editing over two stored answers, with every field asked of everybody but the member 9. */
async function editing() {
    const answers = new Map([['7:1', '38'], ['8:1', '43']])
    const state = useValueEditing({
        writableFields: async () => ({editsMembers: false, fieldIds: [1, 2, 3, 5, 6]}),
        fields: () => [SIZE, EXPIRY, HEADING, FOREIGN, LICENCE, LICENCE_END],
        isAskedOfMember: (_, asked) => asked.id !== 9,
        members: () => [7, 8, 9].map(member),
        storedAnswer: (memberId, fieldId) => answers.get(`${memberId}:${fieldId}`) ?? '',
        keepAnswer: (memberId, fieldId, answer) => { answers.set(`${memberId}:${fieldId}`, answer) },
    })
    await state.load()
    state.start()
    return {state, answers}
}

function answering(problems: BatchProblem[]) {
    put.mockResolvedValue({data: {problems}})
}

function sent(call = 0): ProfileValueChange[] {
    return (put.mock.calls[call]![1] as {values: ProfileValueChange[]}).values
}

describe('useValueEditing', () => {
    beforeEach(() => {
        put.mockReset()
        answering([])
    })

    it('lets only the fields be written that the reader writes, take an answer and are asked', async () => {
        const {state} = await editing()

        expect(state.offered.value).toBe(true)
        expect(state.canWrite(member(7), SIZE)).toBe(true)
        expect(state.canWrite(member(7), HEADING)).toBe(false)
        expect(state.canWrite(member(7), FOREIGN)).toBe(false)
        expect(state.canWrite(member(9), SIZE)).toBe(false)
    })

    it('opens a field behind another one with its answer and drops what was typed once it hides again', async () => {
        const {state} = await editing()
        expect(state.canWrite(member(7), LICENCE_END)).toBe(false)
        expect(state.writesFieldOf(member(7), LICENCE_END)).toBe(true)

        state.change(7, LICENCE, 'true')
        expect(state.canWrite(member(7), LICENCE_END)).toBe(true)
        expect(state.canWrite(member(8), LICENCE_END)).toBe(false)

        state.change(7, LICENCE_END, '2027-04-01')
        state.change(7, LICENCE, 'false')
        expect(state.canWrite(member(7), LICENCE_END)).toBe(false)
        expect(state.isChanged(7, 6)).toBe(false)
    })

    it('counts what changed and takes a value typed back as no change', async () => {
        const {state} = await editing()

        state.change(7, SIZE, '39')
        state.change(7, EXPIRY, '2027-04-01')
        expect([state.changedValues.value, state.changedMembers.value]).toEqual([2, 1])

        state.change(7, SIZE, '38')
        expect(state.isChanged(7, 1)).toBe(false)
        expect(state.valueOf(7, 2)).toBe('2027-04-01')
    })

    it('sends each value with the answer it replaces and keeps what was stored', async () => {
        const {state, answers} = await editing()
        state.change(7, SIZE, '39')
        state.change(8, SIZE, '')

        await state.save()

        expect(sent()).toEqual([
            {memberId: 7, fieldId: 1, before: '"38"', value: '"39"'},
            {memberId: 8, fieldId: 1, before: '"43"', value: null},
        ])
        expect(state.dirty.value).toBe(false)
        expect(answers.get('7:1')).toBe('39')
        expect(answers.get('8:1')).toBe('')
    })

    it('keeps a refused value changed, with the reason, and stores the others', async () => {
        const {state, answers} = await editing()
        state.change(7, EXPIRY, 'bald')
        state.change(8, SIZE, '44')
        const refusal = {error: 'Bad Request', message: 'Not a day', code: 'M-148'} as ErrorResponseWrapper
        answering([{memberId: 7, fieldId: 2, kind: 'REFUSED', current: null, refusal}])

        await state.save()

        expect(state.isChanged(7, 2)).toBe(true)
        expect(state.problemOf(7, 2)).toContain('Not a day')
        expect(state.changedValues.value).toBe(1)
        expect(state.turnedAway.value.map(entry => [entry.memberId, entry.fieldName])).toEqual([[7, 'Ablaufdatum']])
        expect(answers.get('8:1')).toBe('44')

        state.change(7, EXPIRY, '2027-04-01')
        expect(state.problemOf(7, 2), 'a new value is not the refused one').toBeUndefined()
    })

    it('shows what somebody else stored on a conflict and replaces that with the next save', async () => {
        const {state} = await editing()
        state.change(7, SIZE, '39')
        answering([{memberId: 7, fieldId: 1, kind: 'CONFLICT', current: '"40"', refusal: null}])

        await state.save()
        expect(state.problemOf(7, 1)).toContain('40')
        expect(state.valueOf(7, 1)).toBe('39')

        answering([])
        await state.save()
        expect(sent(1)).toEqual([{memberId: 7, fieldId: 1, before: '"40"', value: '"39"'}])
        expect(state.dirty.value).toBe(false)
    })

    it('keeps a value typed back to the old answer while the save of another one runs', async () => {
        const {state, answers} = await editing()
        state.change(7, SIZE, '39')
        let answer: (response: unknown) => void = () => {}
        put.mockReturnValue(new Promise(resolve => { answer = resolve }))

        const saved = state.save()
        state.change(7, SIZE, '38')
        state.change(8, SIZE, '44')
        state.change(8, SIZE, '43')
        answer({data: {problems: []}})
        await saved

        expect(answers.get('7:1')).toBe('39')
        expect(state.valueOf(7, 1), 'still what was typed last').toBe('38')
        expect(state.isChanged(7, 1)).toBe(true)
        expect(state.isChanged(8, 1), 'never sent and back to what is stored').toBe(false)
    })

    it('sets one value for the ticked members the field is asked of', async () => {
        const {state} = await editing()
        state.toggleTicks([7, 8, 9])
        state.toggleTick(8)

        expect(state.tickedWriting(SIZE).map(ticked => ticked.id)).toEqual([7])
        state.setForTicked(SIZE, '40')

        expect(state.valueOf(7, 1)).toBe('40')
        expect(state.isChanged(8, 1), 'not ticked any more').toBe(false)
        expect(state.isChanged(9, 1), 'not asked').toBe(false)
        expect(put, 'nothing is stored before the save').not.toHaveBeenCalled()
    })

    it('ticks all of the rows on screen, takes them back when all are ticked and forgets them when it ends', async () => {
        const {state} = await editing()
        state.toggleTick(9)
        state.toggleTicks([7, 8])
        expect([...state.ticked.value].sort()).toEqual([7, 8, 9])

        state.toggleTicks([7, 8])
        expect([...state.ticked.value], 'a tick outside the rows stays').toEqual([9])

        state.stop()
        expect(state.ticked.value.size).toBe(0)
    })

    it('sends many members in several requests and keeps what a failed one did not store', async () => {
        const {state} = await editing()
        for (let id = 100; id < 250; id++) state.change(id, SIZE, '40')
        put.mockResolvedValueOnce({data: {problems: []}}).mockRejectedValueOnce(new Error('offline'))

        await state.save()

        expect(put).toHaveBeenCalledTimes(2)
        expect(state.changedValues.value).toBe(50)
        expect(state.failure.value).not.toBeNull()
    })
})

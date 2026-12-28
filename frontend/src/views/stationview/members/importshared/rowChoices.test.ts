/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {FindableBecause, RowAction, RowState, type KnownPerson, type MatchedMember, type RowMatch} from '@/api/generated/schema'
import type {MemberPreview} from './memberImport'
import {
    actionsOf,
    canUpdateOpen,
    choicesOf,
    clashingRows,
    createsDespiteDoubt,
    fieldChanges,
    keepFitting,
    openRows,
    outcome,
    settleOpen,
} from './rowChoices'

function member(uid: string, answers: Record<string, string> = {}): MatchedMember {
    return {uid, name: `Member ${uid}`, email: null, former: false, joinDate: null, answers}
}

function person(accountUid: string, askable = true): KnownPerson {
    return {accountUid, name: `Person ${accountUid}`, because: FindableBecause.SHARED_STATION, through: 'Nachbarwache', askable}
}

function row(at: number, match: Partial<RowMatch>, profileFields: Record<string, string> = {}): MemberPreview {
    return {
        firstName: 'Hans',
        lastName: 'Müller',
        email: '',
        group: '',
        joinDate: null,
        profileFields,
        contacts: [],
        row: at,
        ignored: false,
        match: {
            state: RowState.NEW,
            action: RowAction.CREATE,
            actions: [RowAction.CREATE, RowAction.UPDATE, RowAction.SKIP],
            candidates: [],
            byAddress: false,
            sameMemberRows: [],
            known: [],
            ...match,
        },
    }
}

const possible = (at: number, ...candidates: MatchedMember[]) => row(at, {
    state: RowState.POSSIBLE,
    action: null,
    actions: [RowAction.UPDATE, RowAction.CREATE, RowAction.SKIP],
    candidates,
})

describe('rowChoices', () => {
    it('takes the default of a row nobody decided on', () => {
        const present = row(0, {state: RowState.PRESENT, action: RowAction.UPDATE, actions: [RowAction.UPDATE, RowAction.SKIP], candidates: [member('a')]})

        expect(outcome(present, undefined)).toEqual({action: RowAction.UPDATE, member: member('a'), person: null})
        expect(openRows([present], {})).toEqual([])
    })

    it('keeps a row without a default open until an action is picked', () => {
        const rows = [possible(0, member('a'))]

        expect(openRows(rows, {})).toEqual([0])
        expect(openRows(rows, {0: {action: RowAction.SKIP}})).toEqual([])
    })

    it('needs the member picked where an update could mean several', () => {
        const rows = [possible(0, member('a'), member('b'))]

        expect(openRows(rows, {0: {action: RowAction.UPDATE}})).toEqual([0])
        expect(openRows(rows, {0: {action: RowAction.UPDATE, member: 'b'}})).toEqual([])
        expect(outcome(rows[0]!, {action: RowAction.UPDATE, member: 'b'}).member?.uid).toBe('b')
    })

    it('needs the person picked where several known people could be asked, and never one who cannot be', () => {
        const known = row(0, {
            state: RowState.KNOWN,
            action: null,
            actions: [RowAction.ASK_KNOWN, RowAction.CREATE, RowAction.SKIP],
            known: [person('x'), person('y'), person('z', false)],
        })

        expect(openRows([known], {0: {action: RowAction.ASK_KNOWN}})).toEqual([0])
        expect(outcome(known, {action: RowAction.ASK_KNOWN, account: 'z'}).person).toBeNull()
        expect(openRows([known], {0: {action: RowAction.ASK_KNOWN, account: 'y'}})).toEqual([])
    })

    it('holds two rows open that write to the same member', () => {
        const rows = [possible(0, member('a')), possible(1, member('a'))]
        const drafts = {0: {action: RowAction.UPDATE}, 1: {action: RowAction.UPDATE}}

        expect([...clashingRows(rows, drafts)].sort()).toEqual([0, 1])
        expect(openRows(rows, drafts)).toEqual([0, 1])
        expect(openRows(rows, {...drafts, 1: {action: RowAction.SKIP}})).toEqual([])
    })

    it('leaves struck out rows out of everything', () => {
        const struck = {...possible(0, member('a')), ignored: true}

        expect(openRows([struck], {})).toEqual([])
        expect(choicesOf([struck], {0: {action: RowAction.UPDATE}})).toEqual([])
    })

    it('settles open rows at once, updating only where the row means exactly one member', () => {
        const rows = [possible(0, member('a')), possible(1, member('b'), member('c')), row(2, {})]

        expect(canUpdateOpen(rows, {})).toBe(true)
        const updated = settleOpen(rows, {}, RowAction.UPDATE)
        expect(updated).toEqual({0: {state: RowState.POSSIBLE, action: RowAction.UPDATE}})
        expect(openRows(rows, updated)).toEqual([1])

        const skipped = settleOpen(rows, updated, RowAction.SKIP)
        expect(openRows(rows, skipped)).toEqual([])
        expect(skipped[2]).toBeUndefined()
    })

    it('points out a deliberate creation where the row may be somebody with an account', () => {
        const rows = [possible(0, member('a')), row(1, {})]

        expect(createsDespiteDoubt(rows[0]!, {0: {action: RowAction.CREATE}})).toBe(true)
        expect(createsDespiteDoubt(rows[1]!, {})).toBe(false)
    })

    it('drops picks a fresh preview no longer allows', () => {
        const rows = [possible(0, member('a')), row(1, {})]
        const kept = keepFitting(rows, {
            0: {action: RowAction.UPDATE, member: 'gone'},
            1: {action: RowAction.UPDATE},
            5: {action: RowAction.SKIP},
        })

        expect(kept).toEqual({})
        expect(keepFitting(rows, {1: {state: RowState.NEW, action: RowAction.CREATE}})).toEqual({1: {state: RowState.NEW, action: RowAction.CREATE}})
        expect(keepFitting([possible(1, member('a'))], {1: {state: RowState.NEW, action: RowAction.CREATE}}),
            'a pick made while the row read as new is not carried over to a doubtful reading').toEqual({})
        expect(keepFitting(rows, {0: {action: RowAction.UPDATE, member: 'a'}})).toEqual({0: {action: RowAction.UPDATE, member: 'a'}})
    })

    it('sends a choice for every row decided on, with the member and person where picked', () => {
        const rows = [possible(0, member('a'), member('b')), row(1, {})]

        expect(choicesOf(rows, {0: {action: RowAction.UPDATE, member: 'b'}})).toEqual([
            {row: 0, action: RowAction.UPDATE, member: 'b', account: null},
        ])
    })

    it('shows which answers an update fills, writes over or leaves', () => {
        const preview = row(0, {}, {'1': 'neu', '2': 'gleich', '3': 'gefüllt', '4': ''})
        const target = member('a', {'1': 'alt', '2': 'gleich'})

        expect(fieldChanges(preview, target, false)).toEqual([
            {fieldId: '1', before: 'alt', after: 'neu', kept: true},
            {fieldId: '3', before: null, after: 'gefüllt', kept: false},
        ])
        expect(fieldChanges(preview, target, true)[0]).toEqual({fieldId: '1', before: 'alt', after: 'neu', kept: false})
    })

    it('offers no update where the row means nobody at the station', () => {
        expect(actionsOf(row(0, {}))).toEqual([RowAction.CREATE, RowAction.SKIP])
        expect(actionsOf(possible(1, member('a')))).toContain(RowAction.UPDATE)
    })

    it('names two rows the preview found on one member, and does not offer to update them both', () => {
        const rows = [
            {...possible(0, member('a')), match: {...possible(0, member('a')).match!, state: RowState.PRESENT, sameMemberRows: [1]}},
            {...possible(1, member('a')), match: {...possible(1, member('a')).match!, state: RowState.PRESENT, sameMemberRows: [0]}},
        ]

        expect(openRows(rows, {})).toEqual([0, 1])
        expect(canUpdateOpen(rows, {})).toBe(false)
        expect(settleOpen(rows, {}, RowAction.UPDATE)).toEqual({})
        expect(openRows(rows, {1: {action: RowAction.SKIP}}), 'the other row still needs its own decision').toEqual([0])
        expect(openRows(rows, {0: {action: RowAction.UPDATE}, 1: {action: RowAction.SKIP}})).toEqual([])
    })

    it('reads blank cells as empty and compares trimmed', () => {
        const preview = row(0, {}, {'1': '  ', '2': ' gleich '})

        expect(fieldChanges(preview, member('a', {'2': 'gleich'}), false)).toEqual([])
    })
})

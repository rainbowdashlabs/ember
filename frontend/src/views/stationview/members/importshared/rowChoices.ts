/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {RowAction, RowState, type KnownPerson, type MatchedMember, type RowChoice} from '@/api/generated/schema'
import type {MemberPreview} from './memberImport'

/** What the importer picked for one row in the preview, each part left out where they kept the default. */
export interface RowDraft {
    /** Where the row stood when the pick was made; a pick made for another reading of the row does not carry over. */
    state?: RowState
    action?: RowAction
    /** The member an update writes to, where the row could mean more than one. */
    member?: string
    /** The known person an invitation asks, where the row's name fits more than one. */
    account?: string
}

/** The drafts of a preview, by the row's place in the file. */
export type RowDrafts = Record<number, RowDraft>

/** Why a row still waits for the importer before the import can run. */
export type OpenReason = 'undecided' | 'noMember' | 'noPerson' | 'sameTarget'

/** Where a row stands once the importer's picks and the preview's defaults are put together. */
export interface RowOutcome {
    action: RowAction | null
    /** The member an update writes to, where one is settled. */
    member: MatchedMember | null
    /** The known person an invitation asks, where one is settled. */
    person: KnownPerson | null
}

/** The states in which creating somebody new risks a second account for a person who has one already. */
const DOUBTFUL: ReadonlySet<RowState> = new Set<RowState>([RowState.MAYBE_SAME, RowState.POSSIBLE, RowState.KNOWN, RowState.KNOWN_NOT_ASKABLE])

/**
 * What may be done with a row in the preview. Updating is left out where the row means nobody at the station, since
 * there is no member to pick for it.
 */
export function actionsOf(member: MemberPreview): RowAction[] {
    const match = member.match
    if (!match) return []
    return match.candidates.length ? match.actions : match.actions.filter(action => action !== RowAction.UPDATE)
}

/** The rows the import takes, which are the ones not struck out and carrying a match. */
export function takenRows(members: MemberPreview[]): MemberPreview[] {
    return members.filter(member => !member.ignored && member.match)
}

/** Where a row stands with the given pick, falling back to what the preview chose for it. */
export function outcome(member: MemberPreview, draft: RowDraft | undefined): RowOutcome {
    const match = member.match
    if (!match) return {action: null, member: null, person: null}
    const action = draft?.action ?? match.action ?? null
    if (action === RowAction.UPDATE) {
        const chosen = draft?.member
            ? match.candidates.find(candidate => candidate.uid === draft.member)
            : match.candidates.length === 1 ? match.candidates[0] : undefined
        return {action, member: chosen ?? null, person: null}
    }
    if (action === RowAction.ASK_KNOWN) {
        const askable = match.known.filter(person => person.askable)
        const chosen = draft?.account
            ? askable.find(person => person.accountUid === draft.account)
            : askable.length === 1 ? askable[0] : undefined
        return {action, member: null, person: chosen ?? null}
    }
    return {action, member: null, person: null}
}

/**
 * The rows that update the same member or ask the same person, by their place in the file. The import refuses
 * either, so both rows stay open until one of them is changed or struck out.
 */
export function clashingRows(members: MemberPreview[], drafts: RowDrafts): Set<number> {
    const byTarget = new Map<string, number[]>()
    for (const member of takenRows(members)) {
        const settled = outcome(member, drafts[member.row])
        const target = settled.member ? `member:${settled.member.uid}` : settled.person ? `person:${settled.person.accountUid}` : null
        if (!target) continue
        byTarget.set(target, [...(byTarget.get(target) ?? []), member.row])
    }
    return new Set([...byTarget.values()].filter(rows => rows.length > 1).flat())
}

/** Why the row still waits for the importer, or null where the import can take it as it stands. */
export function openReason(member: MemberPreview, drafts: RowDrafts, clashing: Set<number>): OpenReason | null {
    const draft = drafts[member.row]
    const settled = outcome(member, draft)
    if (!draft?.action && member.match?.sameMemberRows.length) return 'sameTarget'
    if (!settled.action) return 'undecided'
    if (settled.action === RowAction.UPDATE && !settled.member) return 'noMember'
    if (settled.action === RowAction.ASK_KNOWN && !settled.person) return 'noPerson'
    if (clashing.has(member.row)) return 'sameTarget'
    return null
}

/** The rows the import cannot take yet, by their place in the file. */
export function openRows(members: MemberPreview[], drafts: RowDrafts): number[] {
    const clashing = clashingRows(members, drafts)
    return takenRows(members)
        .filter(member => openReason(member, drafts, clashing) !== null)
        .map(member => member.row)
}

/** Whether creating this row anew was picked although it may be somebody who has an account already. */
export function createsDespiteDoubt(member: MemberPreview, drafts: RowDrafts): boolean {
    if (!member.match || !DOUBTFUL.has(member.match.state)) return false
    return outcome(member, drafts[member.row]).action === RowAction.CREATE
}

/**
 * Settles every open row that allows the action at once: skipping where skipping is allowed, updating only
 * where the row means exactly one member, since an update onto a guess is what the preview is there to avoid.
 */
export function settleOpen(members: MemberPreview[], drafts: RowDrafts, action: RowAction): RowDrafts {
    const settled = {...drafts}
    const rows = action === RowAction.UPDATE ? updatableOpen(members, drafts) : openTaking(members, drafts, action)
    for (const member of rows) settled[member.row] = {state: member.match!.state, action}
    return settled
}

/** Whether some open row means exactly one member that no other row writes to, so updating them all is offered. */
export function canUpdateOpen(members: MemberPreview[], drafts: RowDrafts): boolean {
    return updatableOpen(members, drafts).length > 0
}

function openTaking(members: MemberPreview[], drafts: RowDrafts, action: RowAction): MemberPreview[] {
    const open = new Set(openRows(members, drafts))
    return takenRows(members).filter(member => open.has(member.row) && actionsOf(member).includes(action))
}

/**
 * The open rows an update settles: those meaning exactly one member, leaving out every member more than one of
 * them or another row already writes to, since updating those would only make the rows clash.
 */
function updatableOpen(members: MemberPreview[], drafts: RowDrafts): MemberPreview[] {
    const candidates = openTaking(members, drafts, RowAction.UPDATE).filter(member => member.match!.candidates.length === 1)
    const writers = new Map<string, number>()
    for (const member of takenRows(members)) {
        const uid = candidates.includes(member)
            ? member.match!.candidates[0]!.uid
            : outcome(member, drafts[member.row]).member?.uid
        if (uid) writers.set(uid, (writers.get(uid) ?? 0) + 1)
    }
    return candidates.filter(member => writers.get(member.match!.candidates[0]!.uid) === 1)
}

/**
 * The picks that still fit a fresh preview. A row read anew may allow other actions or mean other members than
 * before, and a pick that no longer fits would be refused by the import.
 */
export function keepFitting(members: MemberPreview[], drafts: RowDrafts): RowDrafts {
    const kept: RowDrafts = {}
    for (const member of members) {
        const draft = drafts[member.row]
        const match = member.match
        if (!draft || !match) continue
        if (draft.state && draft.state !== match.state) continue
        if (draft.action && !actionsOf(member).includes(draft.action)) continue
        if (draft.member && !match.candidates.some(candidate => candidate.uid === draft.member)) continue
        if (draft.account && !match.known.some(person => person.askable && person.accountUid === draft.account)) continue
        kept[member.row] = draft
    }
    return kept
}

/** The picks as the import takes them, one for every row the importer decided on. */
export function choicesOf(members: MemberPreview[], drafts: RowDrafts): RowChoice[] {
    return takenRows(members)
        .filter(member => drafts[member.row]?.action)
        .map(member => {
            const draft = drafts[member.row]!
            return {row: member.row, action: draft.action!, member: draft.member ?? null, account: draft.account ?? null}
        })
}

/** What an update does to one answer: the answer kept, written over or filled in. */
export interface FieldChange {
    fieldId: string
    before: string | null
    after: string
    /** Whether the member keeps what they have, because the import only fills empty answers. */
    kept: boolean
}

/** What an update writes to the member's answers, leaving out answers the file holds unchanged. */
export function fieldChanges(member: MemberPreview, target: MatchedMember, overwrite: boolean): FieldChange[] {
    return Object.entries(member.profileFields)
        .map(([fieldId, after]) => [fieldId, after.trim()] as const)
        .filter(([, after]) => after !== '')
        .map(([fieldId, after]) => {
            const before = target.answers[fieldId]?.trim() || null
            return {fieldId, before, after, kept: before !== null && !overwrite}
        })
        .filter(change => change.before !== change.after)
}

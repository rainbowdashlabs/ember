/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, shallowRef} from 'vue'
import {useI18n} from 'vue-i18n'
import {BatchProblemKind, type BatchProblem, type ProfileField, type UpdateFields} from '@/api/generated/schema'
import {inRequests, storeProfileValues, type ProfileValueChange} from '@/api/memberProfiles'
import {describeFailure, type Failure} from '@/util/failure'
import {answerText, isWrittenType} from '@/util/questions'
import {decodeMergedValues, hiddenByDependency, profileKey} from '@/util/profileFields'
import type {RosterMember} from './useMemberData'

type EditedField = Pick<ProfileField, 'id' | 'name' | 'fieldType'>

/** One changed cell: whose answer to which field, and what it is to become. */
interface ValueEdit {
    memberId: number
    field: EditedField
    value: string
}

/** What the edit mode needs of the list it works on. */
export interface ValueEditingSources {
    /** Which fields the reader writes, absent on a list nothing is edited in. */
    writableFields?: () => Promise<UpdateFields>
    /** Every field the reader reads, among them those others are only shown behind. */
    fields: () => readonly ProfileField[]
    isAskedOfMember: (fieldId: number, member: RosterMember) => boolean
    /** Everybody on the list, whatever tab or filter stands. */
    members: () => readonly RosterMember[]
    /** An answer as plain text, empty where there is none. */
    storedAnswer: (memberId: number, fieldId: number) => string
    /** Takes over what the server holds for an answer now. */
    keepAnswer: (memberId: number, fieldId: number, answer: string) => void
}

function cellKey(memberId: number, fieldId: number): string {
    return `${memberId}:${fieldId}`
}

/**
 * Editing the answers of many members in the member list: what was changed and not saved yet, and why a value was
 * turned away.
 *
 * <p>The changes are held apart from the answers, so sorting, filters and tabs keep working on what is stored and a
 * row never moves while it is typed into. A value the server turns away stays changed and carries the reason.
 */
export function useValueEditing(sources: ValueEditingSources) {
    const {t} = useI18n()

    const writable = shallowRef<ReadonlySet<number>>(new Set())
    const active = ref(false)
    const saving = ref(false)
    const failure = ref<Failure | null>(null)
    const edits = ref<Map<string, ValueEdit>>(new Map())
    const problems = ref<Map<string, string>>(new Map())
    /** The members one value is set for at once. Ticks stand across tabs and filters, as the changes do. */
    const ticked = ref<Set<number>>(new Set())

    const offered = computed(() => writable.value.size > 0)
    const dirty = computed(() => edits.value.size > 0)
    const changedValues = computed(() => edits.value.size)
    const changedMembers = computed(() => new Set([...edits.value.values()].map(edit => edit.memberId)).size)

    /** Every value turned away with its reason, wherever its cell is, since a filter or a tab may hide it. */
    const turnedAway = computed(() => [...problems.value].flatMap(([key, reason]) => {
        const edit = edits.value.get(key)
        return edit ? [{key, memberId: edit.memberId, fieldName: edit.field.name, reason}] : []
    }))

    /** Reads what the reader writes. Where that fails the list stays as it is and the edit mode is not offered. */
    async function load() {
        try {
            const fields = await sources.writableFields?.()
            writable.value = new Set(fields?.fieldIds ?? [])
        } catch (e) {
            failure.value = {...describeFailure(e, t), message: t('membersList.edit.unreadable')}
        }
    }

    function writesField(field: EditedField): boolean {
        return writable.value.has(field.id) && isWrittenType(field.fieldType)
    }

    /** Whether the reader writes a field of a member, even where it is hidden behind another answer for now. */
    function writesFieldOf(member: RosterMember, field: EditedField): boolean {
        return writesField(field) && sources.isAskedOfMember(field.id, member)
    }

    /** Whether a field is hidden for a member behind another one, going by the answers as they are changed here. */
    function hides(member: RosterMember, fieldId: number): boolean {
        const dependent = sources.fields().find(field => field.id === fieldId)
        if (dependent?.shownIfFieldId == null) return false
        const asked = sources.fields().filter(field => sources.isAskedOfMember(field.id, member))
        return hiddenByDependency(dependent, asked, field => valueOf(member.id, field.id))
    }

    function canWrite(member: RosterMember, field: EditedField): boolean {
        return writesFieldOf(member, field) && !hides(member, field.id)
    }

    function valueOf(memberId: number, fieldId: number): string {
        return edits.value.get(cellKey(memberId, fieldId))?.value ?? sources.storedAnswer(memberId, fieldId)
    }

    function isChanged(memberId: number, fieldId: number): boolean {
        return edits.value.has(cellKey(memberId, fieldId))
    }

    function problemOf(memberId: number, fieldId: number): string | undefined {
        return problems.value.get(cellKey(memberId, fieldId))
    }

    /**
     * Changes a cell; back to the stored answer, it is no change any more. While a save runs the stored answer is
     * about to be another one, so the change stays until the save has settled. Changes to fields it hides are dropped,
     * since nobody would see them being saved.
     */
    function change(memberId: number, field: EditedField, value: string) {
        const key = cellKey(memberId, field.id)
        problems.value.delete(key)
        if (!saving.value && value === sources.storedAnswer(memberId, field.id)) edits.value.delete(key)
        else edits.value.set(key, {memberId, field, value})
        dropHidden(memberId, field.id)
    }

    function dropHidden(memberId: number, controllerId: number) {
        const member = sources.members().find(candidate => candidate.id === memberId)
        if (!member) return
        for (const dependent of sources.fields().filter(field => field.shownIfFieldId === controllerId)) {
            if (!hides(member, dependent.id)) continue
            edits.value.delete(cellKey(memberId, dependent.id))
            problems.value.delete(cellKey(memberId, dependent.id))
        }
    }

    /** The ticked members whose answer to a field the reader writes. */
    function tickedWriting(field: EditedField): RosterMember[] {
        return sources.members().filter(member => ticked.value.has(member.id) && canWrite(member, field))
    }

    /** Puts one value into a field of every ticked member it is asked of, as if typed into each cell. */
    function setForTicked(field: EditedField, value: string) {
        for (const member of tickedWriting(field)) change(member.id, field, value)
    }

    function toggleTick(memberId: number) {
        if (!ticked.value.delete(memberId)) ticked.value.add(memberId)
    }

    /** Takes back every tick, also those on rows a tab or a filter hides. */
    function untickAll() {
        ticked.value.clear()
    }

    /** Ticks every one of these members, or none of them where all are ticked already. */
    function toggleTicks(memberIds: readonly number[]) {
        const all = memberIds.every(id => ticked.value.has(id))
        for (const id of memberIds) {
            if (all) ticked.value.delete(id)
            else ticked.value.add(id)
        }
    }

    /** Drops the changes that come to what is stored by now. */
    function dropSettled() {
        for (const [key, {memberId, field, value}] of edits.value) {
            if (value === sources.storedAnswer(memberId, field.id)) edits.value.delete(key)
        }
    }

    function start() {
        failure.value = null
        active.value = true
    }

    function discard() {
        edits.value.clear()
        problems.value.clear()
        failure.value = null
    }

    function stop() {
        discard()
        untickAll()
        active.value = false
    }

    function asDocument(answer: string): string | null {
        return answer === '' ? null : JSON.stringify(answer)
    }

    function pendingChanges(): ProfileValueChange[] {
        return [...edits.value.values()].map(({memberId, field, value}) => ({
            memberId,
            fieldId: field.id,
            before: asDocument(sources.storedAnswer(memberId, field.id)),
            value: asDocument(value),
        }))
    }

    /** An answer as the server holds it, a JSON document, as plain text. */
    function plainAnswer(fieldId: number, document: string | null): string {
        const read = decodeMergedValues([{fieldId, value: document}]).get(profileKey(fieldId, 'STATION'))
        return read === undefined || read === 'null' ? '' : read
    }

    function reasonFor(problem: BatchProblem, field: EditedField): string {
        if (problem.kind === BatchProblemKind.REFUSED) {
            return describeFailure({statusCode: 400, data: problem.refusal}, t).message
        }
        const current = plainAnswer(problem.fieldId, problem.current)
        return current === ''
            ? t('membersList.edit.conflictEmptied')
            : t('membersList.edit.conflict', {
                value: answerText(field.fieldType, current, {yes: t('common.yes'), no: t('common.no')}),
            })
    }

    /**
     * Takes over what became of the values sent: a stored one is no change any more, unless it was typed into again
     * meanwhile. On a conflict the answer stored by somebody else becomes the one the next save replaces, so saving
     * again is a decision made with that answer in view.
     */
    function settle(sent: readonly ProfileValueChange[], turnedAway: readonly BatchProblem[]) {
        const problemByCell = new Map(turnedAway.map(problem => [cellKey(problem.memberId, problem.fieldId), problem]))
        for (const {memberId, fieldId, value} of sent) {
            const key = cellKey(memberId, fieldId)
            const edit = edits.value.get(key)
            const problem = problemByCell.get(key)
            if (problem?.kind === BatchProblemKind.CONFLICT) {
                sources.keepAnswer(memberId, fieldId, plainAnswer(fieldId, problem.current))
            }
            if (problem) {
                if (edit && asDocument(edit.value) === value) problems.value.set(key, reasonFor(problem, edit.field))
                continue
            }
            sources.keepAnswer(memberId, fieldId, plainAnswer(fieldId, value))
            problems.value.delete(key)
        }
    }

    /** Saves every change. Where a request fails, what earlier ones stored is kept and the rest stays changed. */
    async function save() {
        if (saving.value) return
        saving.value = true
        failure.value = null
        try {
            for (const values of inRequests(pendingChanges())) settle(values, await storeProfileValues(values))
        } catch (e) {
            failure.value = describeFailure(e, t)
        } finally {
            saving.value = false
            dropSettled()
        }
    }

    return {
        active, offered, dirty, saving, failure, changedValues, changedMembers, turnedAway,
        load, start, stop, discard, save, change,
        writesField, writesFieldOf, hides, canWrite, valueOf, isChanged, problemOf,
        ticked, toggleTick, toggleTicks, untickAll, tickedWriting, setForTicked,
    }
}

export type ValueEditing = ReturnType<typeof useValueEditing>

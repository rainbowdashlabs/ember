/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, shallowRef} from 'vue'
import {fieldSuggestions, profileFields} from '@/api'
import type {FieldSuggestionView} from '@/api/generated/schema'

/**
 * The suggested answers of one member's form: which of its read-only questions take one, and which
 * suggestions are open.
 *
 * <p>Read for the member and for a guardian alike, through the member's own form, because that is what
 * defines whether the audience the member belongs to may suggest. The guardian's profile page reads the
 * questions as they are defined and would not know.
 */
export function useFieldSuggestions() {
    const suggestable = shallowRef<ReadonlySet<number>>(new Set())
    const open = shallowRef<FieldSuggestionView[]>([])
    const memberId = ref<number | null>(null)

    /**
     * Reads the member's suggestions. Where either half cannot be read, nothing is offered: an offer shown
     * beside a waiting suggestion that could not be read would replace it unseen.
     */
    async function load(member: number) {
        memberId.value = member
        suggestable.value = new Set()
        open.value = []
        const [fields, suggestions] = await Promise.all([
            profileFields.getMemberFields(member),
            fieldSuggestions.listOpenOf(member),
        ])
        if (memberId.value !== member) return
        open.value = suggestions
        suggestable.value = new Set(fields
            .filter(field => field.origin === 'STATION' && field.suggestable)
            .map(field => field.id))
    }

    async function reload() {
        if (memberId.value !== null) await load(memberId.value)
    }

    /** Whether the member may suggest a new answer to this station question. */
    function takesSuggestion(fieldId: number, origin: string | undefined): boolean {
        return (origin ?? 'STATION') === 'STATION' && suggestable.value.has(fieldId)
    }

    /** The open suggestion for this station question, if one waits. */
    function openFor(fieldId: number, origin: string | undefined): FieldSuggestionView | undefined {
        if ((origin ?? 'STATION') !== 'STATION') return undefined
        return open.value.find(suggestion => suggestion.fieldId === fieldId)
    }

    return {load, reload, takesSuggestion, openFor, memberId}
}

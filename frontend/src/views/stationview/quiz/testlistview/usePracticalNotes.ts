/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref} from 'vue'
import {quiz} from '@/api'

/** Where the reader's practical part of a test stands: still to do, or done. */
export type PracticalState = 'open' | 'complete'

/**
 * The state of the practical part of the tests the reader handed in, for the hint in the test list.
 *
 * <p>Each test is asked about once, however often the list reloads; a test without a practical part
 * keeps no state. A test whose note cannot be read shows no hint and is asked about again with the
 * next load, since a missing hint costs less than a list that fails over it. Asked for another person,
 * a member in the reader's care, everything asked so far is dropped and asked anew for them.
 */
export function usePracticalNotes() {
    const states = ref<Record<number, PracticalState>>({})
    let asked = new Set<number>()
    let askedFor: number | null = null

    async function askAbout(testId: number, memberId: number | null) {
        asked.add(testId)
        try {
            const note = await quiz.getPracticalNote(testId, memberId)
            if (note && askedFor === memberId) {
                states.value = {...states.value, [testId]: note.complete ? 'complete' : 'open'}
            }
        } catch {
            asked.delete(testId)
        }
    }

    /** Asks about every test not asked about yet, for the reader or the member in their care named. */
    async function load(testIds: number[], memberId: number | null = null) {
        if (memberId !== askedFor) {
            askedFor = memberId
            asked = new Set()
            states.value = {}
        }
        await Promise.all(testIds.filter(testId => !asked.has(testId)).map(testId => askAbout(testId, memberId)))
    }

    function stateOf(testId: number): PracticalState | null {
        return states.value[testId] ?? null
    }

    return {load, stateOf}
}

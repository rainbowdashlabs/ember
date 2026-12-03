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
 * next load, since a missing hint costs less than a list that fails over it.
 */
export function usePracticalNotes() {
    const states = ref<Record<number, PracticalState>>({})
    const asked = new Set<number>()

    async function askAbout(testId: number) {
        asked.add(testId)
        try {
            const note = await quiz.getPracticalNote(testId)
            if (note) states.value = {...states.value, [testId]: note.complete ? 'complete' : 'open'}
        } catch {
            asked.delete(testId)
        }
    }

    /** Asks about every test not asked about yet. */
    async function load(testIds: number[]) {
        await Promise.all(testIds.filter(testId => !asked.has(testId)).map(askAbout))
    }

    function stateOf(testId: number): PracticalState | null {
        return states.value[testId] ?? null
    }

    return {load, stateOf}
}

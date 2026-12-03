/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref} from 'vue'
import {quiz} from '@/api'
import type {RunAttempt} from '@/api/generated/schema'

/**
 * The quiz attempts that count entries of a protocol run, so each member of the run can lead to the
 * grading of their test.
 *
 * <p>Only read for whoever may read test results. A refusal or a failure, as with the quiz module
 * switched off, leaves the links out rather than failing the run page.
 */
export function useRunAttempts(canReadResults: () => boolean) {
    const attempts = ref<RunAttempt[]>([])

    async function load(runId: number) {
        if (!canReadResults()) return
        try {
            attempts.value = await quiz.listRunAttempts(runId)
        } catch {
            attempts.value = []
        }
    }

    /** The attempt of a station member that counts their entry in the run, null where none does. */
    function attemptOf(memberId: number): RunAttempt | null {
        return attempts.value.find(attempt => attempt.memberId === memberId) ?? null
    }

    return {load, attemptOf}
}

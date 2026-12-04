/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, type Ref} from 'vue'
import {shiftIsHeld} from '@/util/modifierKeys'

/** What a take-back needs to know about a piece: its name and the box it remembers. */
export interface TakeBackPiece {
    id: number
    name: string
    lastContainerId?: number | null
}

/** State of a take-back that asks about the last box where there is one. */
export interface TakeBackState<T extends TakeBackPiece> {
    /** True while the question is open. */
    show: Ref<boolean>
    /** The piece being taken back, or `null` while nothing is asked. */
    target: Ref<T | null>
    /** Takes the piece back, asking first where it remembers a box. */
    request: (piece: T) => Promise<void>
    /** Answers the open question: into the box, forget it, or `null` where none was offered. */
    confirm: (backToLastBox: boolean | null) => Promise<void>
}

/**
 * Taking a piece back from its member, with the one question a take-back may ask: whether it goes into
 * the box it lay in before it was handed out.
 *
 * <p>A piece that remembers no box is taken back at once, as it always was, and nothing is answered
 * about a box. One that remembers a box opens the question with "back into it" preselected; unticked,
 * the box is forgotten. Shift skips the question and takes that default.
 *
 * @param takeBack the write, with the piece and the answer: `true` into its last box, `false` to forget
 *                 that box, `null` where nothing was asked
 */
export function useTakeBack<T extends TakeBackPiece>(
    takeBack: (piece: T, backToLastBox: boolean | null) => Promise<void>,
): TakeBackState<T> {
    const show = ref(false)
    const target = ref<T | null>(null) as Ref<T | null>

    async function request(piece: T) {
        if (piece.lastContainerId == null) {
            await takeBack(piece, null)
            return
        }
        if (shiftIsHeld()) {
            await takeBack(piece, true)
            return
        }
        target.value = piece
        show.value = true
    }

    async function confirm(backToLastBox: boolean | null) {
        const piece = target.value
        show.value = false
        target.value = null
        if (piece) await takeBack(piece, backToLastBox)
    }

    return {show, target, request, confirm}
}

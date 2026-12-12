/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref} from 'vue'

/**
 * The state of the dialog of a text picked by a condition ({@code IfDialog.vue}) for an editor whose texts are
 * edited somewhere the dialog cannot sit, such as the blocks of a letter: which `if` is open, and where the
 * saved one goes.
 */
export function useIfDialog() {
    const open = ref(false)
    const source = ref<string | null>(null)
    let put: ((token: string) => void) | null = null

    /**
     * @param from   what stands between the parentheses of the `if` being changed, or null for a new one
     * @param target puts the saved `if` in, given its token
     */
    function start(from: string | null, target: (token: string) => void) {
        source.value = from
        put = target
        open.value = true
    }

    /** @param token the token of the `if` the dialog saved */
    function save(token: string) {
        put?.(token)
    }

    return {open, source, start, save}
}

/**
 * @param token the token of a placeholder
 * @returns what stands between the parentheses where it is an `if`, or null for any other placeholder
 */
export function ifSourceOf(token: string): string | null {
    return /^if\(([\s\S]*)\)$/.exec(token)?.[1] ?? null
}

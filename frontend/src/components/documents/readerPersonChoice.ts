/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, watch, type ComputedRef, type Ref} from 'vue'
import type {ReaderPerson} from '@/composables/useReaderPeople'

/**
 * Which of the reader's people a screen shows: the reader at first, and whoever was chosen after that for as
 * long as they are among the people. A preferred person, such as the one a page was left for, is switched to as
 * soon as they turn up among the people, which happens after the reader since the members in their care load
 * later; a person picked by hand before that keeps the screen.
 *
 * @param people the reader and the members in their care
 * @param preferred the member id to start on where they are in the reader's care
 * @return the chosen person's member id, null until the people are known
 */
export function useReaderPersonChoice(
    people: ComputedRef<ReaderPerson[]>,
    preferred: number | null = null,
): {selected: Ref<number | null>} {
    const selected = ref<number | null>(null)
    let pending = preferred
    let lastAutomatic: number | null = null

    function choose(id: number | null) {
        lastAutomatic = id
        selected.value = id
    }

    watch(people, list => {
        if (selected.value !== lastAutomatic) pending = null
        const wanted = list.find(person => person.id === pending)
        if (wanted) {
            pending = null
            choose(wanted.id)
            return
        }
        if (!list.some(person => person.id === selected.value)) choose(list[0]?.id ?? null)
    }, {immediate: true})
    return {selected}
}

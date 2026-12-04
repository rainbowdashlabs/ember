/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, watch, type ComputedRef, type Ref} from 'vue'
import {inventoryContainers} from '@/api'

/** The box a piece remembers from being handed out, and whether taking it back puts it there. */
export interface LastBoxState {
    /** The path of the remembered box, or `null` while none is known. */
    path: Readonly<Ref<string | null>>
    /** Whether the piece goes back into that box; preselected wherever one is remembered. */
    backToLastBox: Ref<boolean>
    /**
     * What a take-back sends: `true` into the box, `false` to forget it, `null` where no box is offered,
     * which keeps the memory. While the path still loads the preselected yes stands.
     */
    answer: ComputedRef<boolean | null>
}

/**
 * Follows the box a piece remembers and loads its path, so a take-back can offer "back into it".
 *
 * <p>The choice is preselected whenever the piece remembers a box. Where its path cannot be read, the
 * box is not offered and nothing is answered about it, since nobody could see what it would do. The
 * choice follows the piece at once, so a question skipped with shift already reads the preselected
 * answer.
 *
 * @param lastContainerId the remembered box of the piece in question, `null` where it remembers none
 */
export function useLastBox(lastContainerId: () => number | null | undefined): LastBoxState {
    const path = ref<string | null>(null)
    const backToLastBox = ref(false)
    const offered = ref(false)

    watch(lastContainerId, async containerId => {
        path.value = null
        offered.value = containerId != null
        backToLastBox.value = containerId != null
        if (containerId == null) return
        try {
            const loaded = await inventoryContainers.getContainerPath(containerId)
            if (lastContainerId() === containerId) path.value = loaded.display
        } catch {
            if (lastContainerId() === containerId) offered.value = false
        }
    }, {immediate: true, flush: 'sync'})

    const answer = computed(() => {
        if (!offered.value) return null
        return path.value === null ? true : backToLastBox.value
    })

    return {path, backToLastBox, answer}
}

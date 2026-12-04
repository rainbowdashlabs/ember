/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, watch} from 'vue'
import type {InventoryFieldDefinition} from '@/api/generated/schema'
import {layOutFieldValues} from './detailview/itemMetadata'

/** Where the fields of a form come from, what the piece already holds and which kind is chosen. */
export interface KindFieldsSource {
    /** The fields under the given kind, or under no kind for null. */
    load: (artId: number | null) => Promise<InventoryFieldDefinition[]>
    /** What the piece has stored per key; empty for a piece not created yet. */
    stored: () => Record<string, unknown>
    /** The existing kind chosen in the form, or null. */
    artId: () => number | null
    /** A kind only typed into the picker, or empty. */
    artDraft: () => string
    /** Whether the form is open, which is when a change of kind lays the fields out anew. */
    active: () => boolean
}

/**
 * The custom fields of a piece's form, laid out for the kind chosen in it.
 *
 * <p>Choosing another kind reads the fields again, so the new kind's fields show before anything is
 * saved. What was typed stays under the keys both field sets share, and new fields show what the
 * piece already stores. A kind only typed into the picker does not exist yet and has no fields, so
 * the form is laid out under no kind for it.
 *
 * <p>{@code ready} holds only once the fields of the kind now chosen have arrived. A form must not
 * save before: it sends the values of the fields it shows, and with none shown the save would clear
 * every value the piece holds under a field that is still defined. Only the answer to the last
 * request counts, so a slow answer for a kind chosen earlier cannot replace the one chosen since.
 */
export function useKindFields(source: KindFieldsSource) {
    const defs = ref<InventoryFieldDefinition[]>([])
    const values = ref<Record<string, unknown>>({})
    const ready = ref(false)
    const loading = ref(false)
    const failed = ref(false)
    const requests = {latest: 0, kind: undefined as number | null | undefined}

    /** The kind the fields are laid out for: none while a new kind is only typed. */
    const chosenKind = computed(() => (source.artDraft() ? null : source.artId()))

    /** Reads the fields under the chosen kind and lays the values out along them. */
    async function layOut() {
        const kind = chosenKind.value
        const ticket = ++requests.latest
        requests.kind = kind
        ready.value = false
        loading.value = true
        failed.value = false
        try {
            const loaded = await source.load(kind)
            if (ticket !== requests.latest) return
            defs.value = loaded
            values.value = layOutFieldValues(loaded, values.value, source.stored())
            ready.value = true
        } catch {
            if (ticket !== requests.latest) return
            defs.value = []
            failed.value = true
        } finally {
            if (ticket === requests.latest) loading.value = false
        }
    }

    /** Forgets what was typed and the fields shown, for a form opened afresh. */
    function reset() {
        values.value = {}
        defs.value = []
        ready.value = false
        requests.kind = undefined
    }

    watch(chosenKind, kind => {
        if (source.active() && kind !== requests.kind) void layOut()
    })

    return {defs, values, ready, loading, failed, layOut, reset}
}

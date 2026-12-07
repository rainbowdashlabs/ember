/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {inject, provide, readonly, ref, watch, type InjectionKey, type Ref} from 'vue'
import {kindDocumentCounts} from '@/api/inventoryDocuments'

const KEY: InjectionKey<Readonly<Ref<Readonly<Record<number, number>>>>> = Symbol('kindDocumentCounts')

/**
 * Reads how many documents each kind of an inventory has, as the reader sees them, and hands the counts to every
 * list of kinds below. A count that cannot be read leaves the signs away, since they only point at documents
 * the piece pages show anyway.
 *
 * @param inventoryId the inventory, read again whenever it changes
 * @returns the counts by kind, and a way to read them again after documents changed
 */
export function provideKindDocumentCounts(inventoryId: () => number) {
    const counts = ref<Record<number, number>>({})
    let latest = 0
    async function reload() {
        const asked = ++latest
        const read = await kindDocumentCounts(inventoryId()).catch(() => ({}))
        if (asked === latest) counts.value = read
    }
    watch(inventoryId, reload, {immediate: true})
    const shown = readonly(counts)
    provide(KEY, shown)
    return {counts: shown, reload}
}

/** @returns how many documents each kind has, by kind; empty where no page above reads them */
export function useKindDocumentCounts(): Readonly<Ref<Readonly<Record<number, number>>>> {
    return inject(KEY, ref({}))
}

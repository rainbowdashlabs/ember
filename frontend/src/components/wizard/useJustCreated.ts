/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, type Ref} from 'vue'
import {useRoute, useRouter, type RouteLocationRaw} from 'vue-router'
import {withoutKey} from '@/util/record'

/** The query a creation wizard opens the new thing's editor with. */
const CREATED_QUERY = {created: '1'}

/**
 * Where a creation wizard sends the reader once the thing exists: its editor, marked as just created.
 *
 * @param params the editor's address parameters, `{id}` unless its route names the id otherwise
 */
export function justCreatedLocation(name: string, id: number, params: Record<string, number> = {id}): RouteLocationRaw {
    return {name, params, query: CREATED_QUERY}
}

/**
 * Whether the editor was opened by a creation wizard for the thing it just made, which then shows a
 * note and offers what usually comes next.
 *
 * <p>The mark is taken off the address at once, so a reload or a later save does not show the note
 * again.
 */
export function useJustCreated(): Ref<boolean> {
    const route = useRoute()
    const router = useRouter()
    const justCreated = ref(route.query.created === CREATED_QUERY.created)
    if (justCreated.value) void router.replace({query: withoutKey(route.query, 'created')})
    return justCreated
}

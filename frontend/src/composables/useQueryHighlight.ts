/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, nextTick} from 'vue'
import {useRoute} from 'vue-router'

/**
 * The entry of a list the address names, and the jump to it.
 *
 * A link into a long list carries `?<key>=<id>` along, so the reader lands on the entry instead of
 * searching for it. Every entry carries the element id `<key>-<id>`. Call `reveal` once the entries have
 * arrived; when the address names none, or names one the reader cannot see, nothing moves.
 *
 * @param key the query parameter, which is also the prefix of the entries' element ids
 */
export function useQueryHighlight(key: string) {
  const route = useRoute()

  const highlightId = computed<number | null>(() => {
    const raw = route.query[key]
    const id = Number(Array.isArray(raw) ? raw[0] : raw)
    return Number.isInteger(id) && id > 0 ? id : null
  })

  async function reveal() {
    if (highlightId.value === null) return
    await nextTick()
    document.getElementById(`${key}-${highlightId.value}`)
      ?.scrollIntoView({behavior: 'smooth', block: 'center'})
  }

  return {highlightId, reveal}
}

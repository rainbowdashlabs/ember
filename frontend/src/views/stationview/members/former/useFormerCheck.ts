/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {onMounted, ref, watch, type Ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {stationMembers} from '@/api'
import type {FormerCheckReport} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * What marking a member former would meet, as the server reports it: what keeps it from happening and
 * what other parts of the station still hold open. Read once the page is mounted, again whenever another
 * member is shown, and on demand right before the dialog opens, since returning a piece of the
 * inventory on the same page changes it.
 *
 * @param memberId the member
 * @param enabled  whether the reader may mark members former; nothing is asked otherwise
 */
export function useFormerCheck(memberId: Ref<number>, enabled: Ref<boolean>) {
  const {t} = useI18n()
  const report = ref<FormerCheckReport | null>(null)
  const failure = ref<Failure | null>(null)

  async function load() {
    if (!enabled.value) return
    failure.value = null
    try {
      report.value = await stationMembers.formerCheck(memberId.value)
    } catch (e) {
      failure.value = describeFailure(e, t)
    }
  }

  onMounted(load)
  watch(memberId, () => {
    report.value = null
    void load()
  })

  return {report, failure, load}
}

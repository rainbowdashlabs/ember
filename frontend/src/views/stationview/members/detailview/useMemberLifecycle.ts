/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { computed, ref, type Ref } from 'vue'
import type { MemberWithName } from '@/api/generated/schema'
import { stationMembers } from '@/api'
import { useAsyncAction } from '@/composables/useAsyncAction'
import type { Failure } from '@/util/failure'
import { useFormerCheck } from '../former/useFormerCheck'

/**
 * Owns retiring the viewed member: whether they may be marked as a former
 * member at all, as the server's check reports it, plus the mark former and
 * delete actions themselves.
 *
 * @param mayMarkFormer whether the reader may mark members former, so the check is asked at all
 */
export function useMemberLifecycle(
    memberId: Ref<number>,
    member: Ref<MemberWithName | null>,
    mayMarkFormer: Ref<boolean>,
    failure: Ref<Failure | null>,
) {
  const formerSuccess = ref(false)
  const deleteSuccess = ref(false)

  const {report: formerCheck, failure: formerCheckFailure, load: loadFormerCheck} = useFormerCheck(memberId, mayMarkFormer)

  const canMarkFormer = computed(() => formerCheck.value?.canMarkFormer === true && !!member.value)

  const { running: markingFormer, failure: formerFailure, run: markFormer } = useAsyncAction(async () => {
    failure.value = null
    await stationMembers.markFormer(memberId.value)
    formerSuccess.value = true
  })

  const { running: deletingMember, failure: deleteFailure, run: deleteMember } = useAsyncAction(async () => {
    failure.value = null
    await stationMembers.deleteMember(memberId.value)
    deleteSuccess.value = true
  })

  return {
    formerSuccess,
    deleteSuccess,
    formerCheck,
    formerCheckFailure,
    loadFormerCheck,
    canMarkFormer,
    markingFormer,
    formerFailure,
    markFormer,
    deletingMember,
    deleteFailure,
    deleteMember,
  }
}

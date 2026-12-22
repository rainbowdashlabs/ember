/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {quiz} from '@/api'
import {QuizAttemptStatus} from '@/api/quiz'
import {StationPermission, type CombinedResult, type QuizTestAttempt} from '@/api/generated/schema'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useSession} from '@/composables/useSession'
import {describeFailure, type Failure} from '@/util/failure'
import {hasPractical} from '@/components/quiz/practicalresult/practicalResult'

/**
 * What a reviewer can do to one attempt: delete it, so its member starts the test from the beginning, and for a
 * test manager open a handed in one again, so its member changes the answers and hands it in anew. Opening again is
 * kept to test managers because a graded attempt shows its member the solutions. Both ask first, because opening
 * again drops the grades and deleting drops the answers. On a test with a practical part, a test manager also waives
 * that part for the attempt's member or asks it of them again.
 */
const props = defineProps<{
  attempt: QuizTestAttempt
  memberName: string
  /** The attempt's result over theory and practice, used to offer waiving where the test has a practical part. */
  result?: CombinedResult | null
  /** Called once the attempt was opened again, deleted, or its practical part waived or required again. */
  onChanged?: () => void | Promise<void>
}>()

const {t} = useI18n()
const {hasPermission} = useSession()
const failure = ref<Failure | null>(null)

const {show: reopenShow, request: requestReopen, confirm: confirmReopen} = useConfirmAction<QuizTestAttempt>({
  onConfirm: async attempt => { await quiz.reopenAttempt(attempt.id) },
  onSuccess: () => props.onChanged?.(),
  failure,
})

const managesTests = computed(() => hasPermission(StationPermission.TEST_MANAGER))
const waived = computed(() => props.result?.practicalExempt ?? false)
const waivable = computed(() => managesTests.value && !!props.result && (waived.value || hasPractical(props.result)))

async function toggleWaiver() {
  failure.value = null
  try {
    await quiz.setPracticalExemption(props.attempt.testId, props.attempt.memberId, !waived.value)
    await props.onChanged?.()
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

const {show: deleteShow, request: requestDelete, confirm: confirmDelete} = useConfirmAction<QuizTestAttempt>({
  onConfirm: attempt => quiz.deleteAttempt(attempt.id),
  onSuccess: () => props.onChanged?.(),
  failure,
})
</script>

<template>
  <div class="shrink-0" @click.prevent>
    <ActionsMenu :label="t('quiz.attempt.actions')" :test-id="`attempt-actions-${attempt.id}`">
      <DropdownMenuItem v-if="attempt.status !== QuizAttemptStatus.IN_PROGRESS && hasPermission(StationPermission.TEST_MANAGER)"
                        :icon="['fas', 'rotate-left']"
                        data-testid="attempt-reopen" @click="requestReopen(attempt)">
        {{ t('quiz.attempt.reopen') }}
      </DropdownMenuItem>
      <DropdownMenuItem v-if="waivable" :icon="['fas', waived ? 'user-check' : 'user-slash']"
                        data-testid="attempt-waive-practical" @click="toggleWaiver">
        {{ waived ? t('quiz.practical.askAgain') : t('quiz.practical.waive') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'trash']" destructive data-testid="attempt-delete" @click="requestDelete(attempt)">
        {{ t('quiz.attempt.delete') }}
      </DropdownMenuItem>
    </ActionsMenu>
    <FailureAlert :failure="failure"/>
    <ConfirmDeleteModal v-model="reopenShow" neutral :title="t('quiz.attempt.reopen')"
                        :message="t('quiz.attempt.reopenConfirm', {name: memberName})"
                        :confirm-label="t('quiz.attempt.reopen')" confirm-test-id="attempt-reopen-confirm"
                        @confirm="confirmReopen"/>
    <ConfirmDeleteModal v-model="deleteShow" :title="t('quiz.attempt.delete')"
                        :message="t('quiz.attempt.deleteConfirm', {name: memberName})"
                        confirm-test-id="attempt-delete-confirm" @confirm="confirmDelete"/>
  </div>
</template>

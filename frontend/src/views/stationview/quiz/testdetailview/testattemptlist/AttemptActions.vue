/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {quiz} from '@/api'
import {QuizAttemptStatus} from '@/api/quiz'
import {StationPermission, type QuizTestAttempt} from '@/api/generated/schema'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useSession} from '@/composables/useSession'
import type {Failure} from '@/util/failure'

/**
 * What a reviewer can do to one attempt: delete it, so its member starts the test from the beginning, and for a
 * test manager open a handed in one again, so its member changes the answers and hands it in anew. Opening again is
 * kept to test managers because a graded attempt shows its member the solutions. Both ask first, because opening
 * again drops the grades and deleting drops the answers.
 */
const props = defineProps<{
  attempt: QuizTestAttempt
  memberName: string
  /** Called once the attempt was opened again or deleted, so the list reads the attempts anew. */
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

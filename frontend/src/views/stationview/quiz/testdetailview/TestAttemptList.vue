/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import EmptyState from '@/components/feedback/EmptyState.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {QuizAttemptStatus} from '@/api/quiz'
import type {AttemptResult, CombinedResult, QuizTestAttempt} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import {useBreakpoint} from '@/composables/useBreakpoint'
import AttemptListGroup from './testattemptlist/AttemptListGroup.vue'
import AiGradingButton from '@/components/quiz/AiGradingButton.vue'
import {quiz} from '@/api'
import {StationPermission} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'

const props = defineProps<{
  testId: number
  attempts: QuizTestAttempt[]
  members: MemberLike[]
  /** Every attempt's result over theory and practice, where they were read. */
  results?: AttemptResult[]
  /** Whether the reader may free an attempt from the device it was taken on by link. */
  canRelease?: boolean
  /** Called once an attempt was opened again or deleted, so the attempts are read anew. */
  onAttemptsChanged?: () => void | Promise<void>
}>()

const {t} = useI18n()
const {isMobile} = useBreakpoint()
const {hasPermission} = useSession()
const canReview = computed(() => hasPermission(StationPermission.TEST_REVIEW))

const ungradedAttempts = computed(() =>
  props.attempts.filter(a => a.status !== QuizAttemptStatus.GRADED),
)
const resultsById = computed<ReadonlyMap<number, CombinedResult>>(
  () => new Map((props.results ?? []).map(entry => [entry.attemptId, entry.result])),
)

function resultOf(attemptId: number): CombinedResult | null {
  return resultsById.value.get(attemptId) ?? null
}

const gradedAttempts = computed(() =>
  props.attempts.filter(a => a.status === QuizAttemptStatus.GRADED),
)
</script>

<template>
  <div class="space-y-6">
    <SubHeader>{{ t('quiz.attempt.title') }} ({{ attempts.length }})</SubHeader>

    <EmptyState v-if="attempts.length === 0" compact>{{ t('quiz.attempt.noAttempts') }}</EmptyState>

    <AiGradingButton v-if="canReview && ungradedAttempts.length > 0" :start="request => quiz.startTestAiGrading(testId, request)" />

    <AttemptListGroup
      v-if="ungradedAttempts.length > 0"
      :title="`${t('quiz.attempt.groupUngraded')} (${ungradedAttempts.length})`"
      :test-id="testId"
      :attempts="ungradedAttempts"
      :members="members"
      :graded="false"
      :is-mobile="isMobile"
      :result-of="resultOf"
      :can-release="canRelease"
      :can-manage="canReview"
      :on-attempts-changed="onAttemptsChanged"
    />

    <AttemptListGroup
      v-if="gradedAttempts.length > 0"
      :title="`${t('quiz.attempt.groupGraded')} (${gradedAttempts.length})`"
      :test-id="testId"
      :attempts="gradedAttempts"
      :members="members"
      :graded="true"
      :is-mobile="isMobile"
      :result-of="resultOf"
      :can-release="canRelease"
      :can-manage="canReview"
      :on-attempts-changed="onAttemptsChanged"
    />
  </div>
</template>

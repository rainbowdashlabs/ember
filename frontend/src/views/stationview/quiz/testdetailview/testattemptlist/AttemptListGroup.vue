/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import RowLink from '@/components/navigation/RowLink.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import PaperAttemptBadge from '@/components/quiz/PaperAttemptBadge.vue'
import AttemptResultSummary from './AttemptResultSummary.vue'
import {QuizAttemptStatus} from '@/api/quiz'
import type {CombinedResult, QuizTestAttempt} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import {formatDateTime} from '@/util/format'

const props = defineProps<{
  title: string
  testId: number
  attempts: QuizTestAttempt[]
  members: MemberLike[]
  graded: boolean
  isMobile: boolean
  /** The result over theory and practice of an attempt, null where none was read. */
  resultOf?: (attemptId: number) => CombinedResult | null
}>()

const {t} = useI18n()

function memberName(memberId: number): string {
  const m = props.members.find(m => m.id === memberId)
  return m?.name ?? m?.email ?? `#${memberId}`
}

function attemptStatusLabel(status: string): string {
  if (status === QuizAttemptStatus.IN_PROGRESS) return t('quiz.attempt.statusInProgress')
  if (status === QuizAttemptStatus.SUBMITTED) return t('quiz.attempt.statusSubmitted')
  if (status === QuizAttemptStatus.GRADED) return t('quiz.attempt.statusGraded')
  return status
}

function attemptPage(attemptId: number) {
  return {name: 'quiz-test-evaluate', params: {id: props.testId, attemptId}}
}
</script>

<template>
  <div class="space-y-3">
    <SubHeader>{{ title }}</SubHeader>

    <template v-if="isMobile">
      <RowLink
        v-for="attempt in attempts"
        :key="attempt.id"
        :to="attemptPage(attempt.id)"
      >
        <NeutralContainer class="cursor-pointer">
          <div class="space-y-2">
            <div class="flex items-center justify-between">
              <span class="font-medium text-sm">{{ memberName(attempt.memberId) }}</span>
              <SuccessBadge v-if="graded">{{ attemptStatusLabel(attempt.status) }}</SuccessBadge>
              <InfoBadge v-else-if="attempt.status === QuizAttemptStatus.SUBMITTED">{{ attemptStatusLabel(attempt.status) }}</InfoBadge>
              <SecondaryBadge v-else>{{ attemptStatusLabel(attempt.status) }}</SecondaryBadge>
            </div>
            <PaperAttemptBadge v-if="attempt.onPaper"/>
            <AttemptResultSummary v-if="resultOf?.(attempt.id)" :result="resultOf(attempt.id)!"/>
            <div class="flex items-center justify-between text-xs text-(--text-muted)">
              <span>{{ formatDateTime(attempt.startedAt) }}</span>
              <span v-if="graded">
                {{ attempt.totalPoints }}/{{ attempt.maxPoints }} {{ t('quiz.attempt.points') }}
              </span>
            </div>
            <div v-if="graded && attempt.gradedBy" class="text-xs text-(--text-muted)">
              {{ t('quiz.evaluate.gradedBy') }}: {{ memberName(attempt.gradedBy) }}
            </div>
          </div>
        </NeutralContainer>
      </RowLink>
    </template>

    <template v-else>
      <RowLink
        v-for="attempt in attempts"
        :key="attempt.id"
        :to="attemptPage(attempt.id)"
      >
        <NeutralContainer class="cursor-pointer">
          <div class="flex items-center justify-between gap-4">
            <div class="flex items-center gap-2 flex-1">
              <span class="font-medium text-sm">{{ memberName(attempt.memberId) }}</span>
              <SuccessBadge v-if="graded">{{ attemptStatusLabel(attempt.status) }}</SuccessBadge>
              <InfoBadge v-else-if="attempt.status === QuizAttemptStatus.SUBMITTED">{{ attemptStatusLabel(attempt.status) }}</InfoBadge>
              <SecondaryBadge v-else>{{ attemptStatusLabel(attempt.status) }}</SecondaryBadge>
              <PaperAttemptBadge v-if="attempt.onPaper"/>
              <AttemptResultSummary v-if="resultOf?.(attempt.id)" :result="resultOf(attempt.id)!"/>
            </div>
            <div class="flex items-center gap-4 text-xs text-(--text-muted) shrink-0">
              <span>{{ formatDateTime(attempt.startedAt) }}</span>
              <span v-if="attempt.submittedAt">{{ formatDateTime(attempt.submittedAt) }}</span>
              <span v-if="graded" class="font-medium text-sm text-(--text)">
                {{ attempt.totalPoints }}/{{ attempt.maxPoints }} {{ t('quiz.attempt.points') }}
              </span>
              <span v-if="graded && attempt.gradedBy" class="text-xs">
                {{ t('quiz.evaluate.gradedBy') }}: {{ memberName(attempt.gradedBy) }}
              </span>
            </div>
          </div>
        </NeutralContainer>
      </RowLink>
    </template>
  </div>
</template>

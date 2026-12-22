/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import RowLink from '@/components/navigation/RowLink.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import PaperAttemptBadge from '@/components/quiz/PaperAttemptBadge.vue'
import BackgroundCountBadge from '@/components/quiz/BackgroundCountBadge.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {quiz} from '@/api'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import AttemptResultSummary from './AttemptResultSummary.vue'
import AttemptActions from './AttemptActions.vue'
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
  /** Whether the reader may free an attempt from the device it was taken on by link. */
  canRelease?: boolean
  /** Whether the reader may open attempts again and delete them. */
  canManage?: boolean
  /** Called once an attempt was opened again or deleted. */
  onAttemptsChanged?: () => void | Promise<void>
}>()

/** The members whose attempt was freed from its device here, until the list is read again. */
const released = ref(new Set<number>())

function onDevice(attempt: QuizTestAttempt): boolean {
  return attempt.linkBound && attempt.status === QuizAttemptStatus.IN_PROGRESS && !released.value.has(attempt.memberId)
}

/** The member whose release waits for a second press, so a writing phone is not cut off by a stray tap. */
const asking = ref<number | null>(null)

const {running: releasing, failure: releaseFailure, run: release} = useAsyncAction(async (memberId: number) => {
  await quiz.releaseLinkAttempt(props.testId, memberId)
  released.value = new Set([...released.value, memberId])
  asking.value = null
})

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
    <FailureAlert :failure="releaseFailure"/>

    <template v-if="isMobile">
      <RowLink
        v-for="attempt in attempts"
        :key="attempt.id"
        :to="attemptPage(attempt.id)"
      >
        <NeutralContainer class="cursor-pointer" data-testid="attempt-row">
          <div class="space-y-2">
            <div class="flex items-center justify-between">
              <span class="font-medium text-sm">{{ memberName(attempt.memberId) }}</span>
              <SuccessBadge v-if="graded">{{ attemptStatusLabel(attempt.status) }}</SuccessBadge>
              <InfoBadge v-else-if="attempt.status === QuizAttemptStatus.SUBMITTED">{{ attemptStatusLabel(attempt.status) }}</InfoBadge>
              <SecondaryBadge v-else>{{ attemptStatusLabel(attempt.status) }}</SecondaryBadge>
              <AttemptActions v-if="canManage" :attempt="attempt" :member-name="memberName(attempt.memberId)" :result="resultOf?.(attempt.id) ?? null"
                              :on-changed="onAttemptsChanged"/>
            </div>
            <PaperAttemptBadge v-if="attempt.onPaper"/>
            <BackgroundCountBadge v-else-if="attempt.backgroundCount > 0" :count="attempt.backgroundCount"/>
            <div v-if="onDevice(attempt)" class="flex items-center gap-2">
              <SecondaryBadge data-testid="attempt-on-device">{{ t('quiz.testLink.onDevice') }}</SecondaryBadge>
              <SecondaryButton v-if="canRelease" data-testid="attempt-release" :disabled="releasing"
                               @click.stop.prevent="asking === attempt.memberId ? release(attempt.memberId) : asking = attempt.memberId">
                {{ asking === attempt.memberId ? t('quiz.testLink.releaseConfirm') : t('quiz.testLink.release') }}
              </SecondaryButton>
            </div>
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
        <NeutralContainer class="cursor-pointer" data-testid="attempt-row">
          <div class="flex items-center justify-between gap-4">
            <div class="flex items-center gap-2 flex-1">
              <span class="font-medium text-sm">{{ memberName(attempt.memberId) }}</span>
              <SuccessBadge v-if="graded">{{ attemptStatusLabel(attempt.status) }}</SuccessBadge>
              <InfoBadge v-else-if="attempt.status === QuizAttemptStatus.SUBMITTED">{{ attemptStatusLabel(attempt.status) }}</InfoBadge>
              <SecondaryBadge v-else>{{ attemptStatusLabel(attempt.status) }}</SecondaryBadge>
              <PaperAttemptBadge v-if="attempt.onPaper"/>
              <BackgroundCountBadge v-else-if="attempt.backgroundCount > 0" :count="attempt.backgroundCount"/>
              <template v-if="onDevice(attempt)">
                <SecondaryBadge data-testid="attempt-on-device">{{ t('quiz.testLink.onDevice') }}</SecondaryBadge>
                <SecondaryButton v-if="canRelease" data-testid="attempt-release" :disabled="releasing"
                                 @click.stop.prevent="asking === attempt.memberId ? release(attempt.memberId) : asking = attempt.memberId">
                  {{ asking === attempt.memberId ? t('quiz.testLink.releaseConfirm') : t('quiz.testLink.release') }}
                </SecondaryButton>
              </template>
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
              <AttemptActions v-if="canManage" :attempt="attempt" :member-name="memberName(attempt.memberId)" :result="resultOf?.(attempt.id) ?? null"
                              :on-changed="onAttemptsChanged"/>
            </div>
          </div>
        </NeutralContainer>
      </RowLink>
    </template>
  </div>
</template>

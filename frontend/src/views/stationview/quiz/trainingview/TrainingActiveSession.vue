/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import TrainingVerdictBanner from './TrainingVerdictBanner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import type { TrainingGrading } from './trainingAnswer'
import type { SessionScore } from './trainingScore'
import TrainingScoreBadges from './TrainingScoreBadges.vue'
import type { LabelAnswer } from '@/components/quiz/questioncard/questioninputcard/imagelabelinput/imageLabel'
import type { MatchAnswer } from '@/components/quiz/questioncard/questioninputcard/imagematchinput/imageMatch'
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import TrainingQuestionCard from '@/components/quiz/TrainingQuestionCard.vue'
import ReportQuestionModal from './ReportQuestionModal.vue'
import type { QuizQuestion } from '@/api/generated/schema'

const userTfAnswer = defineModel<boolean | null>('userTfAnswer', {required: true})
const userAnswer = defineModel<string>('userAnswer', {required: true})
const userImageLabel = defineModel<LabelAnswer>('userImageLabel', {required: true})
const userImageMatch = defineModel<MatchAnswer>('userImageMatch', {required: true})

defineProps<{
  currentQuestion: QuizQuestion
  currentIndex: number
  questionsTotal: number
  progress: string
  progressPercent: number
  showAnswer: boolean
  userMcSelections: Set<number>
  userOrderItems: number[]
  userConnectPairs: Record<string, string>
  userFillGaps: Record<string, string>
  mcDisplayOrder: number[]
  connectRightOrder: number[]
  connectLeftOrder: number[]
  grading: TrainingGrading
  score: SessionScore
}>()

defineEmits<{
  toggleMcOption: [idx: number]
  reorderItems: [fromIndex: number, toIndex: number]
  setConnectPair: [leftIndex: number, rightValue: string]
  setFillGap: [gapIndex: number, value: string]
  revealAndNext: []
  judge: [known: boolean]
  skip: []
  previous: []
}>()

const { t } = useI18n()

const showReport = ref(false)
</script>

<template>
  <div class="space-y-1">
    <div class="flex justify-between text-sm text-(--text-muted)">
      <span>{{ t('quiz.training.progress', { current: currentIndex + 1, total: questionsTotal }) }}</span>
      <span class="flex items-center gap-3">
        <TrainingScoreBadges :score="score" />
        <span>{{ progress }}</span>
      </span>
    </div>
    <div class="w-full h-2 rounded-full bg-bg-light-accent dark:bg-bg-dark-accent overflow-hidden">
      <div class="h-full rounded-full bg-primary transition-all duration-300" :style="{ width: `${progressPercent}%` }" />
    </div>
  </div>

  <TrainingQuestionCard
    v-model:user-answer="userAnswer"
    v-model:user-tf-answer="userTfAnswer"
    v-model:image-label-answer="userImageLabel"
    v-model:image-match-answer="userImageMatch"
    :question="currentQuestion"
    :show-answer="showAnswer"
    :user-mc-selections="userMcSelections"
    :user-order-items="userOrderItems"
    :user-connect-pairs="userConnectPairs"
    :user-fill-gaps="userFillGaps"
    :mc-display-order="mcDisplayOrder"
    :connect-right-order="connectRightOrder"
    :connect-left-order="connectLeftOrder"
    @toggle-mc-option="(idx: number) => $emit('toggleMcOption', idx)"
    @reorder-items="(from: number, to: number) => $emit('reorderItems', from, to)"
    @set-connect-pair="(left: number, right: string) => $emit('setConnectPair', left, right)"
    @set-fill-gap="(gap: number, value: string) => $emit('setFillGap', gap, value)"
  />

  <TrainingVerdictBanner v-if="showAnswer && grading.verdict" :verdict="grading.verdict" :score="score" />
  <FailureAlert :failure="grading.failure" />

  <ButtonRow v-if="showAnswer && grading.selfGraded && !grading.verdict" align="end">
    <ErrorButton :icon="['fas', 'xmark']" :disabled="grading.judging" data-testid="training-not-known" @click="$emit('judge', false)">
      {{ t('quiz.training.notKnown') }}
    </ErrorButton>
    <SuccessButton :icon="['fas', 'check']" :disabled="grading.judging" data-testid="training-known" @click="$emit('judge', true)">
      {{ t('quiz.training.known') }}
    </SuccessButton>
  </ButtonRow>

  <ButtonRow v-else pair align="end">
    <SecondaryButton :icon="['fas', 'arrow-left']" :disabled="currentIndex === 0" :class="{ 'max-sm:col-span-2': showAnswer }" data-testid="training-previous" @click="$emit('previous')">
      {{ t('quiz.training.previous') }}
    </SecondaryButton>
    <SecondaryButton v-if="!showAnswer" :icon="['fas', 'angles-right']" data-testid="training-skip" @click="$emit('skip')">
      {{ t('quiz.training.skip') }}
    </SecondaryButton>
    <PrimaryButton :key="`${currentIndex}-${showAnswer}`" class="max-sm:col-span-2" data-testid="training-next" @click="$emit('revealAndNext')">
      <template v-if="!showAnswer">
        <font-awesome-icon :icon="['fas', 'eye']" class="mr-1" />
        {{ t('quiz.training.showAnswer') }}
      </template>
      <template v-else-if="currentIndex < questionsTotal - 1">
        {{ t('quiz.training.next') }}
        <font-awesome-icon :icon="['fas', 'arrow-right']" class="ml-1" />
      </template>
      <template v-else>
        {{ t('quiz.training.finish') }}
        <font-awesome-icon :icon="['fas', 'check']" class="ml-1" />
      </template>
    </PrimaryButton>
    <SecondaryButton :icon="['fas', 'flag']" class="max-sm:col-span-2 sm:order-first sm:mr-auto" @click="showReport = true">
      {{ t('quiz.report.action') }}
    </SecondaryButton>
  </ButtonRow>

  <ReportQuestionModal
      v-model="showReport"
      :question-id="currentQuestion.id"
      :question-title="currentQuestion.title"
  />
</template>

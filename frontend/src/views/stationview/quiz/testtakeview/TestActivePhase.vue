/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import InfoButton from '@/components/button/InfoButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import TestQuestionCard from './TestQuestionCard.vue'
import QuestionNumberStrip from './QuestionNumberStrip.vue'
import type { QuizQuestionRead, QuizTestAttemptQuestion } from '@/api/generated/schema'
import type { LabelAnswer } from '@/components/quiz/questioncard/questioninputcard/imagelabelinput/imageLabel'
import type { MatchAnswer } from '@/components/quiz/questioncard/questioninputcard/imagematchinput/imageMatch'

const props = defineProps<{
  sortedQuestions: QuizTestAttemptQuestion[]
  currentIndex: number
  totalQuestions: number
  /** The questions that carry an answer, by question id. */
  answered: ReadonlySet<number>
  /** How many questions were not opened yet; the sheet is handed in only once none is left. */
  unseenCount: number
  /** Set while the sheet is being handed in, so the button shows it works and cannot be pressed twice. */
  submitting?: boolean
  timerDisplay: string
  timerExpired: boolean
  isFirstQuestion: boolean
  /** Whether "next" leads anywhere: a following question, or a question kept for later. */
  canGoNext: boolean
  /** The questions kept for later, by question id. */
  marked: ReadonlySet<number>
  /** Whether the question shown is kept for later. */
  currentMarked: boolean
  questionDetail: QuizQuestionRead
  config: Record<string, unknown>
  answerParsed: Record<string, unknown>
  connectLeftItems: string[]
  connectLeftOrder: number[]
  connectRightItems: string[]
  mcDisplayOrder: number[]
  /** The plain address of the question's picture, where it is not loaded with a session. */
  directImageSrc?: string | null
  /** The plain address of a further picture by its key, where those are not loaded with a session. */
  pictureSrcOf?: ((pictureKey: string) => string) | null
}>()

const emit = defineEmits<{
  navigate: [index: number]
  prev: []
  next: []
  markAndNext: []
  unmark: []
  submit: []
  toggleMCOption: [optionIndex: number]
  setFillBlankGap: [gapIndex: number, value: string]
  setFreeAnswer: [text: string]
  setConnectPair: [leftIndex: number, rightValue: string]
  setImageTextAnswer: [text: string]
  setEnumerationAnswer: [text: string]
  setImageLabelAnswer: [answer: LabelAnswer]
  setImageMatchAnswer: [answer: MatchAnswer]
  setTrueFalse: [value: boolean]
  reorderItems: [fromIndex: number, toIndex: number]
}>()

const { t } = useI18n()
</script>

<template>
  <div class="flex items-center justify-between">
    <span class="text-sm text-(--text-muted)">
      {{ t('quiz.attempt.questionProgress', { current: props.currentIndex + 1, total: props.totalQuestions }) }}
    </span>
    <span v-if="props.timerDisplay" class="text-sm font-mono font-bold" :class="props.timerExpired ? 'text-error' : 'text-(--text)'">
      <font-awesome-icon :icon="['fas', 'clock']" class="mr-1" />
      {{ props.timerDisplay }}
    </span>
  </div>

  <QuestionNumberStrip
    :questions="props.sortedQuestions"
    :current-index="props.currentIndex"
    :answered="props.answered"
    :marked="props.marked"
    @navigate="idx => emit('navigate', idx)"
  />

  <TestQuestionCard
    :question-detail="props.questionDetail"
    :config="props.config"
    :answer-parsed="props.answerParsed"
    :connect-left-items="props.connectLeftItems"
    :connect-left-order="props.connectLeftOrder"
    :direct-image-src="props.directImageSrc ?? null"
    :picture-src-of="props.pictureSrcOf ?? null"
    :connect-right-items="props.connectRightItems"
    :mc-display-order="props.mcDisplayOrder"
    @toggle-m-c-option="(i) => emit('toggleMCOption', i)"
    @set-fill-blank-gap="(i, v) => emit('setFillBlankGap', i, v)"
    @set-free-answer="(v) => emit('setFreeAnswer', v)"
    @set-connect-pair="(i, v) => emit('setConnectPair', i, v)"
    @set-image-text-answer="(v) => emit('setImageTextAnswer', v)"
    @set-enumeration-answer="(v) => emit('setEnumerationAnswer', v)"
    @set-image-label-answer="(v) => emit('setImageLabelAnswer', v)"
    @set-image-match-answer="(v) => emit('setImageMatchAnswer', v)"
    @set-true-false="(v) => emit('setTrueFalse', v)"
    @reorder-items="(f, t2) => emit('reorderItems', f, t2)"
  />

  <ButtonRow align="between">
    <SecondaryButton :icon="['fas', 'chevron-left']" :disabled="props.isFirstQuestion" @click="emit('prev')">
      {{ t('quiz.attempt.prev') }}
    </SecondaryButton>

    <SuccessButton v-if="props.unseenCount === 0" :icon="props.submitting ? ['fas', 'spinner'] : ['fas', 'paper-plane']"
                   :disabled="props.submitting" data-testid="attempt-submit" @click="emit('submit')">
      {{ props.submitting ? t('quiz.attempt.submitting') : t('quiz.attempt.submit') }}
    </SuccessButton>
    <MutedText v-else size="sm" data-testid="submit-after-all-seen">
      {{ t('quiz.attempt.submitAfterAllSeen', {count: props.unseenCount}) }}
    </MutedText>

    <InfoButton v-if="props.currentMarked" :icon="['fas', 'bookmark']" data-testid="attempt-unmark" @click="emit('unmark')">
      {{ t('quiz.attempt.unmark') }}
    </InfoButton>
    <InfoButton v-else :icon="['fas', 'bookmark']" data-testid="attempt-mark" @click="emit('markAndNext')">
      {{ t('quiz.attempt.markAndNext') }}
    </InfoButton>

    <SecondaryButton :disabled="!props.canGoNext" data-testid="attempt-next" @click="emit('next')">
      {{ t('quiz.attempt.next') }}
      <font-awesome-icon :icon="['fas', 'chevron-right']" class="ml-1" />
    </SecondaryButton>
  </ButtonRow>
</template>

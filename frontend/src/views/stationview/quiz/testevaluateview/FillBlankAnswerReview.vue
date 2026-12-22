/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'
import {gapMarks, type Mark} from '@/components/quiz/answerMarks'
import {gapVariants, gapVariantsOf, parseGapText, shownGapAnswer} from '@/components/quiz/gapText'
import BareButton from '@/components/button/BareButton.vue'
import TakeIntoSolutionButton from './TakeIntoSolutionButton.vue'

/**
 * A gap answer as the sentence it fills: every gap holds the word typed or chosen, green when it counts as right and
 * red with the expected word beside it otherwise. A click on a gap marks it right or takes the mark back, which
 * sets the points.
 */
const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  isPartRight: (answerId: number, gapIndex: number) => boolean
  /** Shows the marks without letting them be changed or taken into the solution, for somebody who does not grade. */
  readOnly?: boolean
}>()

const emit = defineEmits<{
  (e: 'toggle-part', answerId: number, gapIndex: number, questionId: number): void
}>()

const {t} = useI18n()

const config = computed<Record<string, unknown>>(() => (props.question.config ?? {}) as Record<string, unknown>)

const parts = computed(() => parseGapText((config.value.text as string) ?? ''))

const correctAnswers = computed<string[]>(() => (config.value.answers as string[]) ?? [])

const gaps = computed<Record<string, string>>(() => {
  if (!props.answer) return {}
  try {
    const parsed = JSON.parse(props.answer.answer || '{}') as Record<string, unknown>
    return (parsed.gaps as Record<string, string>) ?? {}
  } catch {
    return {}
  }
})

/** The marks the grader's rules give each gap; the reviewer's tick decides the points and marks a gap right. */
const marks = computed(() => gapMarks(correctAnswers.value, gaps.value, gapVariantsOf(config.value.text as string | undefined)))

function gapMark(gapIdx: number): Mark {
  if (props.answer && props.isPartRight(props.answer.id, gapIdx)) return 'right'
  return marks.value[gapIdx]?.mark === 'right' ? 'right' : 'wrong'
}

/** Whether a gap counts as right with a word its variants do not hold yet, which could be taken into the solution. */
function isNewRightWord(gapIdx: number, answer: string): boolean {
  const given = (gaps.value[String(gapIdx)] ?? '').trim().toLowerCase()
  if (!given || /[[\]|]/.test(given) || gapMark(gapIdx) !== 'right') return false
  return !gapVariants(answer).some(variant => variant.toLowerCase() === given)
}

function toggle(gapIdx: number) {
  if (props.answer) emit('toggle-part', props.answer.id, gapIdx, props.question.id)
}
</script>

<template>
  <p class="text-sm leading-8" data-testid="gap-review">
    <template v-for="(part, index) in parts" :key="index">
      <span v-if="!part.gap" class="whitespace-pre-wrap">{{ part.text }}</span>
      <span v-else class="inline-flex items-baseline gap-1 mx-0.5">
        <component
          :is="readOnly ? 'span' : BareButton"
          class="rounded border px-1.5 py-0.5 font-medium"
          :class="gapMark(part.number - 1) === 'right' ? 'border-success bg-success/10 text-success' : 'border-error bg-error/10 text-error'"
          :disabled="readOnly ? undefined : !answer"
          :aria-pressed="readOnly ? undefined : gapMark(part.number - 1) === 'right'"
          :title="readOnly ? undefined : t('quiz.evaluate.correct')"
          :data-mark="gapMark(part.number - 1)"
          data-testid="gap-review-gap"
          @click="readOnly || toggle(part.number - 1)"
        >{{ gaps[String(part.number - 1)] || '-' }}</component>
        <TakeIntoSolutionButton v-if="!readOnly && isNewRightWord(part.number - 1, part.answer)" :question-id="question.id"
                                :answer="gaps[String(part.number - 1)]!" :gap-index="part.number - 1" />
        <span v-if="gapMark(part.number - 1) !== 'right'" class="text-xs text-success" data-testid="gap-review-expected">{{ gapVariants(part.answer).join(' / ') || correctAnswers[part.number - 1] || shownGapAnswer(part.answer) }}</span>
      </span>
    </template>
  </p>
</template>

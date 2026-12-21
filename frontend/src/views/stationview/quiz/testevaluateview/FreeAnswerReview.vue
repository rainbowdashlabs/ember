/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import IconButton from '@/components/button/IconButton.vue'
import {QuizQuestionType, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'

const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  /** The points the answer holds now: full points outline the check, none the cross. */
  points?: number
  /** Shows the answer beside the solution without the check and the cross, for somebody who does not grade. */
  readOnly?: boolean
}>()

const emit = defineEmits<{
  'mark-correct': [answerId: number, maxPoints: number]
  'mark-wrong': [answerId: number, maxPoints: number]
}>()

const {t} = useI18n()

const studentText = computed<string>(() => {
  if (!props.answer) return ''
  try {
    const parsed = JSON.parse(props.answer.answer || '{}') as Record<string, unknown>
    return (parsed.text as string) ?? ''
  } catch {
    return ''
  }
})

/** The answers the question was written with: the sample answers of a free answer, the solution of a picture. */
const sampleAnswers = computed<string>(() => {
  const cfg = (props.question.config ?? {}) as Record<string, unknown>
  if (props.question.quizQuestionType === QuizQuestionType.IMAGE_TEXT) return ((cfg.answer as string | undefined) ?? '').trim()
  const list = (cfg.answers as string[]) ?? []
  return list.join(', ')
})

const showSampleAnswers = computed(() =>
  props.question.quizQuestionType === QuizQuestionType.FREE_ANSWER
    || props.question.quizQuestionType === QuizQuestionType.ENUMERATION
    || props.question.quizQuestionType === QuizQuestionType.IMAGE_TEXT && sampleAnswers.value !== '',
)
</script>

<template>
  <div class="space-y-2">
    <div>
      <FieldLabel hint class="mb-1">{{ t('quiz.evaluate.studentAnswer') }}</FieldLabel>
      <p class="text-sm px-3 py-2 rounded border border-bg-light-accent dark:border-bg-dark-accent whitespace-pre-wrap">
        {{ studentText || t('quiz.noAnswer') }}
      </p>
    </div>
    <div v-if="showSampleAnswers">
      <span class="text-xs font-semibold text-success block mb-1">{{ t(props.question.quizQuestionType === QuizQuestionType.IMAGE_TEXT ? 'quiz.evaluate.solution' : 'quiz.evaluate.sampleAnswers') }}</span>
      <p class="text-sm px-3 py-2 rounded border border-success/30 bg-success/10 whitespace-pre-wrap" data-testid="review-sample">
        {{ sampleAnswers || '-' }}
      </p>
    </div>
    <div v-if="props.answer && !props.readOnly" class="flex items-center gap-2">
      <IconButton
        :icon="['fas', 'check']"
        :label="t('quiz.evaluate.markCorrect')"
        class="text-success hover:bg-success/10 rounded px-2 py-1 border-2"
        :class="props.points === props.question.points ? 'border-success' : 'border-transparent'"
        :aria-pressed="props.points === props.question.points"
        data-testid="review-mark-correct"
        @click="emit('mark-correct', props.answer.id, props.question.points)"
      />
      <IconButton
        :icon="['fas', 'xmark']"
        :label="t('quiz.evaluate.markWrong')"
        class="text-error hover:bg-error/10 rounded px-2 py-1 border-2"
        :class="props.points === 0 ? 'border-error' : 'border-transparent'"
        :aria-pressed="props.points === 0"
        data-testid="review-mark-wrong"
        @click="emit('mark-wrong', props.answer.id, props.question.points)"
      />
    </div>
  </div>
</template>

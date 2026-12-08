/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import type {QuestionOrder, QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'
import {indexOrder} from '@/components/quiz/attemptOrder'
import {choiceMarks, markClass} from '@/components/quiz/answerMarks'

const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  /** The order the attempt showed the choices in; the configured order where it gives none. */
  order?: QuestionOrder | null
}>()

const {t} = useI18n()

const options = computed<{ text: string; correct: boolean; index: number }[]>(() => {
  const cfg = (props.question.config ?? {}) as Record<string, unknown>
  const configured = (cfg.options as { text: string; correct: boolean }[]) ?? []
  return indexOrder(props.order?.indices, configured.length)
    .map(index => ({ text: '', correct: false, ...configured[index], index }))
})

const selected = computed<number[]>(() => {
  if (!props.answer) return []
  try {
    const parsed = JSON.parse(props.answer.answer || '{}') as Record<string, unknown>
    return (parsed.selected as number[]) ?? []
  } catch {
    return []
  }
})

function isSelected(index: number): boolean {
  return selected.value.includes(index)
}

const marks = computed(() => {
  const configured = ((props.question.config ?? {}) as Record<string, unknown>).options as {correct?: boolean}[] | undefined
  return choiceMarks(configured ?? [], new Set(selected.value))
})
</script>

<template>
  <div class="space-y-1">
    <div
      v-for="opt in options"
      :key="opt.index"
      class="flex items-center gap-2 px-3 py-1.5 rounded text-xs"
      :class="['border', markClass(marks[opt.index] ?? null) || 'border-bg-light-accent dark:border-bg-dark-accent']"
      :data-mark="marks[opt.index] ?? undefined"
    >
      <font-awesome-icon
        :icon="['fas', isSelected(opt.index) ? 'square-check' : 'square']"
        :class="opt.correct ? 'text-success' : isSelected(opt.index) ? 'text-error' : 'text-(--text-muted)'"
      />
      <span>{{ opt.text }}</span>
      <SuccessBadge v-if="opt.correct" class="ml-auto text-xs">{{ t('quiz.evaluate.correct') }}</SuccessBadge>
    </div>
  </div>
</template>

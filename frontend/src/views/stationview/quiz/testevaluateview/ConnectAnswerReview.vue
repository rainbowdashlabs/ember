/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'
import {distractorSideOf, distractorsOf} from '@/components/quiz/connectEntries'
import {connectMarks, markClass} from '@/components/quiz/answerMarks'

const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
}>()

const pairs = computed<{ left: string; right: string }[]>(() => {
  const cfg = (props.question.config ?? {}) as Record<string, unknown>
  return (cfg.pairs as { left: string; right: string }[]) ?? []
})

const givenPairs = computed<Record<string, string>>(() => {
  if (!props.answer) return {}
  try {
    const parsed = JSON.parse(props.answer.answer || '{}') as Record<string, unknown>
    return (parsed.pairs as Record<string, string>) ?? {}
  } catch {
    return {}
  }
})

function givenFor(index: number): string {
  return givenPairs.value[String(index)] ?? ''
}

const marks = computed(() => connectMarks(pairs.value, givenPairs.value))

const {t} = useI18n()

const config = computed(() => (props.question.config ?? {}) as Record<string, unknown>)
const distractors = computed(() => distractorsOf(config.value))
/** Left distractors follow the pairs among the left entries, so their answers sit at the places after them. */
const leftDistractors = computed(() => distractorSideOf(config.value) === 'LEFT' ? distractors.value : [])
const rightDistractors = computed(() => distractorSideOf(config.value) === 'RIGHT' ? distractors.value : [])
</script>

<template>
  <div class="space-y-1">
    <div
      v-for="(pair, pi) in pairs"
      :key="pi"
      class="flex items-center gap-2 px-3 py-1.5 rounded text-xs border"
      :class="markClass(marks[pi]?.mark === 'right' ? 'right' : 'wrong')"
      :data-mark="marks[pi]?.mark"
    >
      <span class="font-medium">{{ pair.left }}</span>
      <font-awesome-icon :icon="['fas', 'arrow-right']" class="text-(--text-muted)" />
      <span
        :class="marks[pi]?.mark === 'right' ? 'text-success' : 'text-error'"
      >
        {{ givenFor(pi) || '-' }}
      </span>
      <template v-if="marks[pi]?.mark !== 'right'">
        <span class="text-xs text-(--text-muted)">→</span>
        <span class="text-success text-xs">{{ pair.right }}</span>
      </template>
    </div>
    <div
      v-for="(entry, di) in leftDistractors"
      :key="`d${di}`"
      class="flex items-center gap-2 px-3 py-1.5 rounded text-xs border"
      :class="givenFor(pairs.length + di) ? 'border-error/30 bg-error/10' : 'border-success/30 bg-success/10'"
      data-testid="connect-left-distractor-review"
    >
      <span class="font-medium">{{ entry }}</span>
      <font-awesome-icon :icon="['fas', 'arrow-right']" class="text-(--text-muted)" />
      <span :class="givenFor(pairs.length + di) ? 'text-error' : 'text-success'">
        {{ givenFor(pairs.length + di) || t('quiz.questions.config.connectDistractors') }}
      </span>
    </div>
    <p v-if="rightDistractors.length > 0" class="text-xs text-(--text-muted)">
      {{ t('quiz.questions.config.connectDistractors') }}: {{ rightDistractors.join(', ') }}
    </p>
  </div>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import type {QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'
import {markClass} from '@/components/quiz/answerMarks'
import TakeIntoSolutionButton from './TakeIntoSolutionButton.vue'
import {enumerationLines} from './reviewParts'

/**
 * The lines of an enumeration as handed in, each green while it counts as right and red otherwise, and the accepted
 * answers nobody named below, greyed. A click on a line flips its mark, which sets the points.
 */
const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  isPartRight: (answerId: number, index: number) => boolean
}>()

const emit = defineEmits<{
  'toggle-part': [answerId: number, index: number, questionId: number]
}>()

const {t} = useI18n()

const lines = computed(() => enumerationLines(props.answer?.answer))

function right(index: number): boolean {
  return !!props.answer && props.isPartRight(props.answer.id, index)
}

const accepted = computed(() => ((props.question.config ?? {}) as {answers?: string[]}).answers ?? [])

const unnamed = computed(() => {
  const named = new Set(lines.value.filter((_, index) => right(index)).map(line => line.toLowerCase()))
  return accepted.value.filter(answer => !named.has(answer.trim().toLowerCase()))
})

/** An enumeration counted in order takes no further answers: a line beyond its places could never count. */
const takesAnswers = computed(() => !((props.question.config ?? {}) as {orderedRequired?: boolean}).orderedRequired)

function isAccepted(line: string): boolean {
  return accepted.value.some(answer => answer.trim().toLowerCase() === line.toLowerCase())
}

function toggle(index: number) {
  if (props.answer) emit('toggle-part', props.answer.id, index, props.question.id)
}
</script>

<template>
  <div class="space-y-2" data-testid="enumeration-review">
    <p v-if="lines.length === 0" class="text-sm text-(--text-muted)">{{ t('quiz.noAnswer') }}</p>
    <ul v-else class="space-y-1">
      <li v-for="(line, index) in lines" :key="index" class="flex items-center gap-1">
        <BareButton
          class="flex-1 rounded-lg border px-2 py-1 text-left text-sm"
          :class="[markClass(right(index) ? 'right' : 'wrong'), right(index) ? 'text-success' : 'text-error']"
          :aria-pressed="right(index)"
          :aria-label="t('quiz.evaluate.toggleLine', {line})"
          :data-mark="right(index) ? 'right' : 'wrong'"
          data-testid="enumeration-review-line"
          @click="toggle(index)"
        >{{ line }}</BareButton>
        <TakeIntoSolutionButton v-if="takesAnswers && right(index) && !isAccepted(line)" :question-id="question.id" :answer="line" />
      </li>
    </ul>
    <p v-if="unnamed.length > 0" class="text-sm" data-testid="enumeration-review-unnamed">
      <span class="text-xs text-(--text-muted)">{{ t('quiz.evaluate.notNamed') }}:</span>
      <span class="text-(--text-muted)"> {{ unnamed.join(', ') }}</span>
    </p>
  </div>
</template>

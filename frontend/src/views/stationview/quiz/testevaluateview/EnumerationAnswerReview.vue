/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import type {QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'
import {markClass} from '@/components/quiz/answerMarks'
import TakeIntoSolutionButton from './TakeIntoSolutionButton.vue'
import {orderBonusOf} from '@/components/quiz/enumerationMatch'
import {ORDER_PART, enumerationParts, namedPerPart} from './reviewParts'

/**
 * The filled fields of an enumeration as handed in, each green while it counts as right and red otherwise, and the
 * accepted answers no right field names below, greyed. A click on a field flips its mark, which sets the points.
 * Where the order counts, a mark of its own below adds the order points.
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

const lines = computed(() => enumerationParts(props.answer?.answer))
const named = computed(() => namedPerPart(props.question, props.answer?.answer))

function right(index: number): boolean {
  return !!props.answer && props.isPartRight(props.answer.id, index)
}

const accepted = computed(() => ((props.question.config ?? {}) as {answers?: string[]}).answers ?? [])

const unnamed = computed(() => {
  const covered = new Set(lines.value.flatMap((_, index) => right(index) ? named.value[index] ?? [] : []))
  return accepted.value.filter((_, index) => !covered.has(index))
})

/** An enumeration counted in order takes no further answers: a line beyond its places could never count. */
const takesAnswers = computed(() => !((props.question.config ?? {}) as {orderedRequired?: boolean}).orderedRequired)

function namesAnAnswer(index: number): boolean {
  return (named.value[index]?.length ?? 0) > 0
}

const orderBonus = computed(() => orderBonusOf((props.question.config ?? {}) as Record<string, unknown>))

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
        <TakeIntoSolutionButton v-if="takesAnswers && right(index) && !namesAnAnswer(index)" :question-id="question.id" :answer="line" />
      </li>
    </ul>
    <BareButton
      v-if="orderBonus > 0 && answer"
      class="rounded-lg border px-2 py-1 text-left text-sm"
      :class="[markClass(right(ORDER_PART) ? 'right' : 'wrong'), right(ORDER_PART) ? 'text-success' : 'text-error']"
      :aria-pressed="right(ORDER_PART)"
      :data-mark="right(ORDER_PART) ? 'right' : 'wrong'"
      data-testid="enumeration-review-order"
      @click="toggle(ORDER_PART)"
    >
      <AppIcon :icon="['fas', right(ORDER_PART) ? 'check' : 'xmark']" class="mr-1" />{{ t('quiz.evaluate.orderBonus', {points: orderBonus}) }}
    </BareButton>
    <p v-if="unnamed.length > 0" class="text-sm" data-testid="enumeration-review-unnamed">
      <span class="text-xs text-(--text-muted)">{{ t('quiz.evaluate.notNamed') }}:</span>
      <span class="text-(--text-muted)"> {{ unnamed.join(', ') }}</span>
    </p>
  </div>
</template>

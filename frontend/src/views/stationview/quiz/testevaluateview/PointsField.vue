/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import DecimalInput from '@/components/input/number/DecimalInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AiProposal from './AiProposal.vue'
import type {QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'

const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  points: number
  canReview: boolean
}>()

const emit = defineEmits<{
  (e: 'update-points', answerId: number, maxPoints: number, value: number | undefined): void
  (e: 'take-parts', answerId: number, right: number[]): void
}>()

const {t} = useI18n()
const pointsId = useId()

function onUpdate(value: number | undefined) {
  if (!props.answer) return
  emit('update-points', props.answer.id, props.question.points, value)
}
</script>

<template>
  <div class="flex items-center gap-2 pt-2 border-t border-bg-light-accent dark:border-bg-dark-accent flex-wrap">
    <label :for="pointsId" class="text-sm font-medium shrink-0">{{ t('quiz.evaluate.points') }}:</label>
    <div v-if="props.canReview" class="flex items-center gap-1">
      <DecimalInput
        :id="pointsId"
        :model-value="props.points"
        step="0.5"
        class="w-20"
        @update:model-value="onUpdate"
      />
      <MutedText size="sm" class="shrink-0">/ {{ props.question.points }}</MutedText>
    </div>
    <span v-else class="text-sm font-mono">{{ props.points }} / {{ props.question.points }}</span>
  </div>
  <AiProposal
    v-if="props.canReview && props.answer"
    :question="props.question"
    :answer="props.answer"
    :points="props.points"
    class="mt-2"
    @take="value => onUpdate(value)"
    @take-parts="right => props.answer && emit('take-parts', props.answer.id, right)"
  />
</template>

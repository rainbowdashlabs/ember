/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import type {QuizAttemptDetail, QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'
import QuestionEvaluationCard from './QuestionEvaluationCard.vue'
import {orderOf} from '@/components/quiz/attemptOrder'

const props = defineProps<{
  /** The attempt's questions in their places and the order each showed its options in. */
  attempt: Pick<QuizAttemptDetail, 'questions' | 'orders'>
  questionsMap: Map<number, QuizQuestion>
  canReview: boolean
  getAnswer: (questionId: number) => QuizTestAnswer | undefined
  getPoints: (aq: { questionId: number }) => number
  /** Whether the answer holds points somebody decided on; an undecided one outlines neither check nor cross. */
  isDecided?: (aq: { questionId: number }) => boolean
  isPartRight: (answerId: number, gapIndex: number) => boolean
  /** The questions changed after the attempt was handed in, each marked so. */
  changedQuestionIds?: number[]
}>()

const emit = defineEmits<{
  'toggle-part': [answerId: number, gapIndex: number, questionId: number]
  'mark-correct': [answerId: number, maxPoints: number]
  'mark-wrong': [answerId: number, maxPoints: number]
  'update-points': [answerId: number, maxPoints: number, value: number | undefined]
  'take-parts': [answerId: number, right: number[]]
}>()
</script>

<template>
  <div class="space-y-4">
    <template
      v-for="(aq, index) in props.attempt.questions"
      :key="aq.id"
    >
      <QuestionEvaluationCard
        v-if="props.questionsMap.get(aq.questionId)"
        :question="props.questionsMap.get(aq.questionId)!"
        :answer="props.getAnswer(aq.questionId)"
        :order="orderOf(props.attempt.orders, aq.questionId)"
        :index="index"
        :points="props.getPoints(aq)"
        :decided="props.isDecided ? props.isDecided(aq) : true"
        :can-review="props.canReview"
        :is-part-right="props.isPartRight"
        :changed="props.changedQuestionIds?.includes(aq.questionId) ?? false"
        @toggle-part="(answerId, gapIndex, questionId) => emit('toggle-part', answerId, gapIndex, questionId)"
        @mark-correct="(answerId, maxPoints) => emit('mark-correct', answerId, maxPoints)"
        @mark-wrong="(answerId, maxPoints) => emit('mark-wrong', answerId, maxPoints)"
        @update-points="(answerId, maxPoints, value) => emit('update-points', answerId, maxPoints, value)"
        @take-parts="(answerId, right) => emit('take-parts', answerId, right)"
      />
    </template>
  </div>
</template>

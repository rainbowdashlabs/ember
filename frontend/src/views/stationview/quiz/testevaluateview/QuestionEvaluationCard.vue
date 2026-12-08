/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import QuestionExplanation from '@/components/quiz/QuestionExplanation.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import type {QuestionOrder, QuizQuestion, QuizTestAnswer} from '@/api/generated/schema'
import QuestionHeader from './QuestionHeader.vue'
import AnswerReviewSwitch from './AnswerReviewSwitch.vue'
import PointsField from './PointsField.vue'

const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  index: number
  points: number
  canReview: boolean
  isGapCorrect: (answerId: number, gapIndex: number) => boolean
  /** The order the attempt showed the options in, null where it gives none. */
  order?: QuestionOrder | null
}>()

const emit = defineEmits<{
  'toggle-gap': [answerId: number, gapIndex: number, questionId: number]
  'mark-correct': [answerId: number, maxPoints: number]
  'mark-wrong': [answerId: number, maxPoints: number]
  'update-points': [answerId: number, maxPoints: number, value: number | undefined]
}>()
</script>

<template>
  <NeutralContainer>
    <div class="space-y-3">
      <QuestionHeader
        :question="props.question"
        :answer="props.answer"
        :index="props.index"
        :points="props.points"
      />
      <QuestionExplanation :explanation="props.question.explanation" />
      <AnswerReviewSwitch
        :question="props.question"
        :answer="props.answer"
        :order="props.order ?? null"
        :is-gap-correct="props.isGapCorrect"
        @toggle-gap="(answerId, gapIndex, questionId) => emit('toggle-gap', answerId, gapIndex, questionId)"
        @mark-correct="(answerId, maxPoints) => emit('mark-correct', answerId, maxPoints)"
        @mark-wrong="(answerId, maxPoints) => emit('mark-wrong', answerId, maxPoints)"
      />
      <PointsField
        :question="props.question"
        :answer="props.answer"
        :points="props.points"
        :can-review="props.canReview"
        @update-points="(answerId, maxPoints, value) => emit('update-points', answerId, maxPoints, value)"
      />
    </div>
  </NeutralContainer>
</template>

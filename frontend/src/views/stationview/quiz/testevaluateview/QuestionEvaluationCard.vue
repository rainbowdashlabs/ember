/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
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
  /** Whether the points were decided on; while not, neither check nor cross shows as chosen. */
  decided?: boolean
  canReview: boolean
  isPartRight: (answerId: number, gapIndex: number) => boolean
  /** The order the attempt showed the options in, null where it gives none. */
  order?: QuestionOrder | null
  /** Whether the question was changed after the attempt was handed in, so it may differ from what was answered. */
  changed?: boolean
}>()

const {t} = useI18n()

const emit = defineEmits<{
  'toggle-part': [answerId: number, gapIndex: number, questionId: number]
  'mark-correct': [answerId: number, maxPoints: number]
  'mark-wrong': [answerId: number, maxPoints: number]
  'update-points': [answerId: number, maxPoints: number, value: number | undefined]
  'take-parts': [answerId: number, right: number[]]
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
      <InfoBadge v-if="props.changed" data-testid="question-changed-after-hand-in">{{ t('quiz.results.changedAfterHandIn') }}</InfoBadge>
      <QuestionExplanation :explanation="props.question.explanation" />
      <AnswerReviewSwitch
        :question="props.question"
        :answer="props.answer"
        :order="props.order ?? null"
        :points="props.decided === false ? undefined : props.points"
        :is-part-right="props.isPartRight"
        :read-only="!props.canReview"
        @toggle-part="(answerId, gapIndex, questionId) => emit('toggle-part', answerId, gapIndex, questionId)"
        @mark-correct="(answerId, maxPoints) => emit('mark-correct', answerId, maxPoints)"
        @mark-wrong="(answerId, maxPoints) => emit('mark-wrong', answerId, maxPoints)"
      />
      <PointsField
        :question="props.question"
        :answer="props.answer"
        :points="props.points"
        :can-review="props.canReview"
        @update-points="(answerId, maxPoints, value) => emit('update-points', answerId, maxPoints, value)"
        @take-parts="(answerId, right) => emit('take-parts', answerId, right)"
      />
    </div>
  </NeutralContainer>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {QuizQuestionType, type QuestionOrder, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'
import McAnswerReview from './McAnswerReview.vue'
import TrueFalseAnswerReview from './TrueFalseAnswerReview.vue'
import ConnectAnswerReview from './ConnectAnswerReview.vue'
import OrderingAnswerReview from './OrderingAnswerReview.vue'
import FillBlankAnswerReview from './FillBlankAnswerReview.vue'
import FreeAnswerReview from './FreeAnswerReview.vue'
import EnumerationAnswerReview from './EnumerationAnswerReview.vue'
import PictureAnswerReview from './PictureAnswerReview.vue'

const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  isPartRight: (answerId: number, gapIndex: number) => boolean
  /** The points the answer holds now, which decide whether the check or the cross shows as chosen. */
  points?: number
  /** The order the attempt showed the options in, null where it gives none. */
  order?: QuestionOrder | null
  /** Shows the marks without any control, for somebody who does not grade. */
  readOnly?: boolean
}>()

const emit = defineEmits<{
  'toggle-part': [answerId: number, gapIndex: number, questionId: number]
  'mark-correct': [answerId: number, maxPoints: number]
  'mark-wrong': [answerId: number, maxPoints: number]
}>()

const type = computed(() => props.question.quizQuestionType)
</script>

<template>
  <McAnswerReview
    v-if="type === QuizQuestionType.MULTIPLE_CHOICE"
    :question="props.question"
    :answer="props.answer"
    :order="props.order ?? null"
  />
  <TrueFalseAnswerReview
    v-else-if="type === QuizQuestionType.TRUE_FALSE"
    :question="props.question"
    :answer="props.answer"
  />
  <ConnectAnswerReview
    v-else-if="type === QuizQuestionType.CONNECT"
    :question="props.question"
    :answer="props.answer"
  />
  <OrderingAnswerReview
    v-else-if="type === QuizQuestionType.ORDERING"
    :question="props.question"
    :answer="props.answer"
  />
  <FillBlankAnswerReview
    v-else-if="type === QuizQuestionType.FILL_IN_THE_BLANK"
    :question="props.question"
    :answer="props.answer"
    :is-part-right="props.isPartRight"
    :read-only="props.readOnly"
    @toggle-part="(answerId, gapIndex, questionId) => emit('toggle-part', answerId, gapIndex, questionId)"
  />
  <EnumerationAnswerReview
    v-else-if="type === QuizQuestionType.ENUMERATION"
    :question="props.question"
    :answer="props.answer"
    :is-part-right="props.isPartRight"
    :read-only="props.readOnly"
    @toggle-part="(answerId, index, questionId) => emit('toggle-part', answerId, index, questionId)"
  />
  <PictureAnswerReview
    v-else-if="type === QuizQuestionType.IMAGE_LABEL || type === QuizQuestionType.IMAGE_MATCH"
    :question="props.question"
    :answer="props.answer"
    :order="props.order ?? null"
  />
  <FreeAnswerReview
    v-else
    :question="props.question"
    :answer="props.answer"
    :points="props.points"
    :read-only="props.readOnly"
    @mark-correct="(answerId, maxPoints) => emit('mark-correct', answerId, maxPoints)"
    @mark-wrong="(answerId, maxPoints) => emit('mark-wrong', answerId, maxPoints)"
  />
</template>

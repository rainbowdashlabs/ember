/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {quiz} from '@/api'
import {QuizQuestionType, type QuestionOrder, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'
import {inAttemptOrder} from '@/components/quiz/attemptOrder'
import ImageLabelReview from '@/components/quiz/picturereview/ImageLabelReview.vue'
import ImageMatchReview from '@/components/quiz/picturereview/ImageMatchReview.vue'
import {parseLabelAnswer} from '@/components/quiz/questioncard/questioninputcard/imagelabelinput/imageLabel'
import {parseMatchAnswer} from '@/components/quiz/questioncard/questioninputcard/imagematchinput/imageMatch'

/**
 * The answer to a picture question (labelling or matching) held against its solution. A stored answer
 * that cannot be read counts as one with nothing placed.
 */
const props = defineProps<{
  question: QuizQuestion
  answer: QuizTestAnswer | undefined
  /** The order the attempt showed the terms and pictures in; the configured order where it gives none. */
  order?: QuestionOrder | null
}>()

/** The width variant of the picture to label, which is drawn large. */
const PICTURE_SIZE = 1024

const config = computed<Record<string, unknown>>(() =>
  inAttemptOrder(props.question.quizQuestionType, (props.question.config ?? {}) as Record<string, unknown>, props.order ?? null))

const stored = computed<unknown>(() => {
  try {
    return JSON.parse(props.answer?.answer || '{}')
  } catch {
    return null
  }
})

const authSrc = computed(() => props.question.imageUrl ? quiz.questionImageUrl(props.question.id, PICTURE_SIZE) : null)
</script>

<template>
  <ImageLabelReview
    v-if="question.quizQuestionType === QuizQuestionType.IMAGE_LABEL"
    :config="config"
    :answer="parseLabelAnswer(stored)"
    :auth-src="authSrc"
  />
  <ImageMatchReview v-else :config="config" :answer="parseMatchAnswer(stored)"/>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import QuestionExplanation from '@/components/quiz/QuestionExplanation.vue'
import { computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import QuestionInputCard from './questioncard/QuestionInputCard.vue'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {emptyLabelAnswer, type LabelAnswer} from './questioncard/questioninputcard/imagelabelinput/imageLabel'
import {emptyMatchAnswer, type MatchAnswer} from './questioncard/questioninputcard/imagematchinput/imageMatch'
import ImageLabelReview from './picturereview/ImageLabelReview.vue'
import ImageMatchReview from './picturereview/ImageMatchReview.vue'
import {quiz} from '@/api'

const userTfAnswer = defineModel<boolean | null>('userTfAnswer', {required: true})
const userAnswer = defineModel<string>('userAnswer', {required: true})

const props = defineProps<{
  question: QuizQuestion
  showAnswer: boolean
  userMcSelections: Set<number>
  userOrderItems: number[]
  userConnectPairs: Record<string, string>
  userFillGaps: Record<string, string>
  mcDisplayOrder?: number[]
  connectRightOrder?: number[]
  connectLeftOrder?: number[]
  /** See {@code QuestionInputCard.directImageSrc}. */
  directImageSrc?: string | null
  /** See {@code QuestionInputCard.pictureSrcOf}. */
  pictureSrcOf?: ((pictureKey: string) => string) | null
}>()

const emit = defineEmits<{
  toggleMcOption: [idx: number]
  reorderItems: [fromIndex: number, toIndex: number]
  setConnectPair: [leftIndex: number, rightValue: string]
  setFillGap: [gapIndex: number, value: string]
}>()

const { t } = useI18n()

const config = computed<Record<string, unknown>>(() => props.question.config ?? {})

/** Where the terms of a labelling question were put, bound by training to grade it; cleared with each new question. */
const imageLabelAnswer = defineModel<LabelAnswer>('imageLabelAnswer', {default: () => emptyLabelAnswer()})
/** Which term went on which picture of a matching question; bound and cleared the same way. */
const imageMatchAnswer = defineModel<MatchAnswer>('imageMatchAnswer', {default: () => emptyMatchAnswer()})
watch(() => props.question, () => {
  imageLabelAnswer.value = emptyLabelAnswer()
  imageMatchAnswer.value = emptyMatchAnswer()
})

/** The width variant of the picture to label, which the review draws large. */
const LABEL_PICTURE_SIZE = 1024

const labelAuthSrc = computed(() => props.question.imageUrl ? quiz.questionImageUrl(props.question.id, LABEL_PICTURE_SIZE) : null)
</script>

<template>
  <QuestionInputCard
    v-model:tf-answer="userTfAnswer"
    v-model:free-answer="userAnswer"
    v-model:image-label-answer="imageLabelAnswer"
    v-model:image-match-answer="imageMatchAnswer"
    :question="question"
    :config="config"
    :disabled="showAnswer"
    :mc-selections="userMcSelections"
    :fill-gaps="userFillGaps"
    :order-items="userOrderItems"
    :connect-pairs="userConnectPairs"
    :mc-display-order="mcDisplayOrder"
    :connect-right-order="connectRightOrder"
    :connect-left-order="connectLeftOrder"
    :direct-image-src="directImageSrc"
    :picture-src-of="pictureSrcOf"
    :solution-shown="showAnswer"
    @toggle-mc-option="(i: number) => emit('toggleMcOption', i)"
    @set-fill-gap="(gi: number, v: string) => emit('setFillGap', gi, v)"
    @reorder-items="(from: number, to: number) => emit('reorderItems', from, to)"
    @set-connect-pair="(li: number, rv: string) => emit('setConnectPair', li, rv)"
  >
    <template v-if="showAnswer && question.quizQuestionType === QuizQuestionType.FREE_ANSWER">
      <div v-if="(config.answers as string[] | undefined)?.length" class="space-y-1">
        <span class="text-xs text-(--text-muted)">{{ t('quiz.training.sampleAnswer') }}:</span>
        <p v-for="(ans, i) in (config.answers as string[])" :key="i" class="text-sm text-success">{{ ans }}</p>
      </div>
      <SuccessContainer class="text-xs">
        {{ t('quiz.training.checkYourAnswer') }}
      </SuccessContainer>
    </template>

    <div v-if="showAnswer && question.quizQuestionType === QuizQuestionType.IMAGE_TEXT && (config.answer as string)" class="space-y-1">
      <span class="text-xs text-(--text-muted)">{{ t('quiz.training.correctAnswer') }}:</span>
      <p class="text-sm text-success">{{ config.answer as string }}</p>
    </div>

    <ImageLabelReview
      v-if="showAnswer && question.quizQuestionType === QuizQuestionType.IMAGE_LABEL"
      :config="config"
      :answer="imageLabelAnswer"
      :auth-src="labelAuthSrc"
      :direct-src="directImageSrc"
    />
    <ImageMatchReview
      v-if="showAnswer && question.quizQuestionType === QuizQuestionType.IMAGE_MATCH"
      :config="config"
      :answer="imageMatchAnswer"
      :picture-src-of="pictureSrcOf"
    />
    <QuestionExplanation v-if="showAnswer" :explanation="question.explanation" />
  </QuestionInputCard>
</template>

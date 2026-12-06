/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import {QuizQuestionType, type QuizQuestionRead} from '@/api/generated/schema'
import { useI18n } from 'vue-i18n'
import QuestionHeader from './questioninputcard/QuestionHeader.vue'
import MultipleChoiceInput from './questioninputcard/MultipleChoiceInput.vue'
import FillInBlankInput from './questioninputcard/FillInBlankInput.vue'
import OrderingInput from './questioninputcard/OrderingInput.vue'
import ConnectInput from './questioninputcard/ConnectInput.vue'
import ImageLabelInput from './questioninputcard/ImageLabelInput.vue'
import {emptyLabelAnswer, type LabelAnswer} from './questioninputcard/imagelabelinput/imageLabel'
import ImageMatchInput from './questioninputcard/ImageMatchInput.vue'
import {emptyMatchAnswer, type MatchAnswer} from './questioninputcard/imagematchinput/imageMatch'

const tfAnswer = defineModel<boolean | null>('tfAnswer', {required: true})
const freeAnswer = defineModel<string>('freeAnswer', {required: true})
/** Where the terms of a labelling question were put; only that type reads it. */
const imageLabelAnswer = defineModel<LabelAnswer>('imageLabelAnswer', {default: emptyLabelAnswer})
/** Which term was put on which picture of a matching question; only that type reads it. */
const imageMatchAnswer = defineModel<MatchAnswer>('imageMatchAnswer', {default: emptyMatchAnswer})

defineProps<{
  question: QuizQuestionRead
  config: Record<string, unknown>
  disabled: boolean
  mcSelections: Set<number>
  fillGaps: Record<string, string>
  orderItems: number[]
  connectPairs: Record<string, string>
  mcDisplayOrder?: number[]
  connectRightOrder?: number[]
  /** The config places of the left entries of a matching question in the order shown. */
  connectLeftOrder?: number[]
  /**
   * When provided, the question image is rendered with a plain {@code <img>} pointing at this
   * URL instead of going through the authenticated image loader. Used by public surfaces
   * (e.g. the {@code QUIZ_TEASER} page cell) that already receive an absolute public image
   * URL from the server.
   */
  directImageSrc?: string | null
  /**
   * When provided, the further pictures of a question (the pictures to match) are drawn with a plain
   * {@code <img>} from the address this returns for a picture key, for the same public surfaces.
   */
  pictureSrcOf?: ((pictureKey: string) => string) | null
  /**
   * When set, the input of a picture question steps aside, so the review its caller puts in the slot
   * draws the picture once rather than a second time below the disabled input.
   */
  solutionShown?: boolean
}>()

const emit = defineEmits<{
  toggleMcOption: [idx: number]
  setFillGap: [gapIndex: number, value: string]
  reorderItems: [fromIndex: number, toIndex: number]
  setConnectPair: [leftIndex: number, rightValue: string]
}>()

const { t } = useI18n()
</script>

<template>
  <NeutralContainer class="space-y-4">
    <QuestionHeader :question="question" :direct-image-src="directImageSrc" />

    <template v-if="question.quizQuestionType === QuizQuestionType.MULTIPLE_CHOICE">
      <MultipleChoiceInput
        :config="config"
        :disabled="disabled"
        :mc-selections="mcSelections"
        :mc-display-order="mcDisplayOrder"
        @toggle-mc-option="(idx) => emit('toggleMcOption', idx)"
      />
    </template>

    <template v-else-if="question.quizQuestionType === QuizQuestionType.TRUE_FALSE">
      <div class="flex gap-3">
        <SelectionToggleButton
          :selected="tfAnswer === true"
          :disabled="disabled"
          @toggle="!disabled && (tfAnswer = true)"
        >
          {{ t('quiz.attempt.true') }}
        </SelectionToggleButton>
        <SelectionToggleButton
          :selected="tfAnswer === false"
          :disabled="disabled"
          @toggle="!disabled && (tfAnswer = false)"
        >
          {{ t('quiz.attempt.false') }}
        </SelectionToggleButton>
      </div>
    </template>

    <template v-else-if="question.quizQuestionType === QuizQuestionType.FREE_ANSWER || question.quizQuestionType === QuizQuestionType.ENUMERATION || question.quizQuestionType === QuizQuestionType.IMAGE_TEXT">
      <TextAreaInput
        v-model="freeAnswer"
        :aria-label="question.title"
        :rows="4"
        :disabled="disabled"
        class="text-sm"
        :placeholder="t('quiz.attempt.freeAnswerPlaceholder')"
      />
    </template>

    <template v-else-if="question.quizQuestionType === QuizQuestionType.FILL_IN_THE_BLANK">
      <FillInBlankInput
        :config="config"
        :disabled="disabled"
        :fill-gaps="fillGaps"
        @set-fill-gap="(idx, val) => emit('setFillGap', idx, val)"
      />
    </template>

    <template v-else-if="question.quizQuestionType === QuizQuestionType.ORDERING">
      <OrderingInput
        :config="config"
        :disabled="disabled"
        :order-items="orderItems"
        @reorder-items="(from, to) => emit('reorderItems', from, to)"
      />
    </template>

    <template v-else-if="question.quizQuestionType === QuizQuestionType.CONNECT">
      <ConnectInput
        :config="config"
        :disabled="disabled"
        :connect-pairs="connectPairs"
        :connect-right-order="connectRightOrder"
        :connect-left-order="connectLeftOrder"
        @set-connect-pair="(leftIdx, rightVal) => emit('setConnectPair', leftIdx, rightVal)"
      />
    </template>

    <template v-else-if="question.quizQuestionType === QuizQuestionType.IMAGE_LABEL && !solutionShown">
      <ImageLabelInput
        v-model:answer="imageLabelAnswer"
        :question="question"
        :config="config"
        :disabled="disabled"
        :direct-image-src="directImageSrc"
      />
    </template>

    <template v-else-if="question.quizQuestionType === QuizQuestionType.IMAGE_MATCH && !solutionShown">
      <ImageMatchInput
        v-model:answer="imageMatchAnswer"
        :config="config"
        :disabled="disabled"
        :picture-src-of="pictureSrcOf"
      />
    </template>

    <slot />
  </NeutralContainer>
</template>

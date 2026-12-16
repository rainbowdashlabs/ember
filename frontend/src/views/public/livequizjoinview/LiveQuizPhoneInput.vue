/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import TestQuestionCard from '@/views/stationview/quiz/testtakeview/TestQuestionCard.vue'
import { useQuizAnswers } from '@/views/stationview/quiz/testtakeview/useQuizAnswers'
import { useQuizQuestionOptions } from '@/views/stationview/quiz/testtakeview/useQuizQuestionOptions'
import { defaultAnswerFor } from '@/views/stationview/quiz/testtakeview/quizAnswerDefaults'
import type { QuestionOrder, QuizQuestionView, QuizTestAttemptQuestion } from '@/api/generated/schema'

/**
 * A question of a type without tiles on the phone: the same input a test shows for it, laid out for a phone, and
 * a button that sends the answer once. Nothing is saved before that.
 */
const props = defineProps<{
  question: QuizQuestionView
  order: QuestionOrder | null
  busy: boolean
  imageSrc: string | null
  pictureSrcOf: (pictureKey: string) => string
}>()

const emit = defineEmits<{
  answer: [json: string]
}>()

const { t } = useI18n()

const questionId = computed(() => props.question.id)
const asked = computed<QuizTestAttemptQuestion>(() => ({ id: 0, attemptId: 0, questionId: props.question.id, sectionId: null, position: 0 }))
const detail = computed(() => props.question)
const orders = computed(() => (props.order ? [props.order] : []))

const { currentConfig, mcDisplayOrder, connectLeftItems, connectLeftOrder, connectRightItems } =
  useQuizQuestionOptions(asked, detail, orders)
const answering = useQuizAnswers(ref<number | null>(null), questionId, async () => undefined)

function start() {
  answering.answers.value.set(props.question.id, defaultAnswerFor(props.question, props.order))
}

watch(questionId, start, { immediate: true })

function send() {
  emit('answer', answering.answers.value.get(props.question.id) ?? defaultAnswerFor(props.question, props.order))
}
</script>

<template>
  <div class="flex flex-col gap-4" data-testid="live-phone-input">
    <TestQuestionCard
      :question-detail="question"
      :config="currentConfig"
      :answer-parsed="answering.currentAnswerParsed.value"
      :connect-left-items="connectLeftItems"
      :connect-left-order="connectLeftOrder"
      :connect-right-items="connectRightItems"
      :mc-display-order="mcDisplayOrder"
      :direct-image-src="imageSrc"
      :picture-src-of="pictureSrcOf"
      @toggle-m-c-option="answering.toggleMCOption"
      @set-fill-blank-gap="answering.setFillBlankGap"
      @set-free-answer="answering.setFreeAnswer"
      @set-connect-pair="answering.setConnectPair"
      @set-image-text-answer="answering.setImageTextAnswer"
      @set-enumeration-answer="answering.setEnumerationAnswer"
      @set-image-label-answer="answering.setImageLabelAnswer"
      @set-image-match-answer="answering.setImageMatchAnswer"
      @set-true-false="answering.setTrueFalse"
      @reorder-items="answering.reorderItems"
    />
    <PrimaryButton :disabled="busy" class="w-full" data-testid="live-phone-send" @click="send">{{ t('quiz.live.phone.send') }}</PrimaryButton>
  </div>
</template>

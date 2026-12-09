/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import QuestionInputCard from '@/components/quiz/questioncard/QuestionInputCard.vue'
import type { QuizQuestionRead } from '@/api/generated/schema'
import { parseLabelAnswer, type LabelAnswer } from '@/components/quiz/questioncard/questioninputcard/imagelabelinput/imageLabel'
import { parseMatchAnswer, type MatchAnswer } from '@/components/quiz/questioncard/questioninputcard/imagematchinput/imageMatch'

const props = defineProps<{
  questionDetail: QuizQuestionRead
  config: Record<string, unknown>
  answerParsed: Record<string, unknown>
  connectLeftItems: string[]
  connectLeftOrder: number[]
  directImageSrc?: string | null
  pictureSrcOf?: ((pictureKey: string) => string) | null
  connectRightItems: string[]
  mcDisplayOrder?: number[]
}>()

const emit = defineEmits<{
  setMCAnswer: [optionIndex: number, isMulti: boolean]
  setFillBlankGap: [gapIndex: number, value: string]
  setFreeAnswer: [text: string]
  setConnectPair: [leftIndex: number, rightValue: string]
  setImageTextAnswer: [text: string]
  setEnumerationAnswer: [text: string]
  setImageLabelAnswer: [answer: LabelAnswer]
  setImageMatchAnswer: [answer: MatchAnswer]
  setTrueFalse: [value: boolean]
  reorderItems: [fromIndex: number, toIndex: number]
}>()

const mcSelections = computed<Set<number>>(() => {
  const selected = (props.answerParsed as { selected?: number[] }).selected ?? []
  return new Set(selected)
})

const tfAnswer = computed<boolean | null>(() => {
  const v = (props.answerParsed as { value?: boolean | null }).value
  return v ?? null
})

const freeAnswer = computed<string>(() => {
  const parsed = props.answerParsed as { text?: string; items?: string[] }
  return parsed.items ? parsed.items.join('\n') : parsed.text ?? ''
})

const fillGaps = computed<Record<string, string>>(() => {
  return (props.answerParsed as { gaps?: Record<string, string> }).gaps ?? {}
})

const orderItems = computed<number[]>(() => {
  const cfgItems = (props.config.items as string[]) ?? []
  const order = (props.answerParsed as { order?: number[] }).order
  if (order && order.length === cfgItems.length) return order
  return cfgItems.map((_, i) => i)
})

const imageLabelAnswer = computed<LabelAnswer>(() => parseLabelAnswer(props.answerParsed))

const imageMatchAnswer = computed<MatchAnswer>(() => parseMatchAnswer(props.answerParsed))

const connectPairs = computed<Record<string, string>>(() => {
  return (props.answerParsed as { pairs?: Record<string, string> }).pairs ?? {}
})

/** Read from the sanitized config's hint where it has one, otherwise by counting correct options. */
const isMultipleCorrect = computed(() => {
  if (props.config.multiSelect !== undefined) return props.config.multiSelect as boolean
  const opts = props.config.options
  if (!Array.isArray(opts)) return false
  return (opts as { correct?: boolean }[]).filter(o => o.correct).length > 1
})

/** The config with the connect items injected, as the shared answer component expects it. */
const effectiveConfig = computed<Record<string, unknown>>(() => {
  const cfg = { ...props.config }
  if (props.connectLeftItems.length > 0) cfg.leftItems = props.connectLeftItems
  if (props.connectRightItems.length > 0) cfg.rightItems = props.connectRightItems
  return cfg
})

function handleToggleMc(idx: number) {
  emit('setMCAnswer', idx, isMultipleCorrect.value)
}

function handleFreeAnswer(text: string) {
  if (props.questionDetail.quizQuestionType === 'IMAGE_TEXT') {
    emit('setImageTextAnswer', text)
  } else if (props.questionDetail.quizQuestionType === 'ENUMERATION') {
    emit('setEnumerationAnswer', text)
  } else {
    emit('setFreeAnswer', text)
  }
}
</script>

<template>
  <QuestionInputCard
    :question="questionDetail"
    :config="effectiveConfig"
    :disabled="false"
    :mc-selections="mcSelections"
    :tf-answer="tfAnswer"
    :free-answer="freeAnswer"
    :fill-gaps="fillGaps"
    :order-items="orderItems"
    :connect-pairs="connectPairs"
    :connect-left-order="connectLeftOrder"
    :direct-image-src="directImageSrc ?? null"
    :picture-src-of="pictureSrcOf ?? null"
    :image-label-answer="imageLabelAnswer"
    :image-match-answer="imageMatchAnswer"
    :mc-display-order="mcDisplayOrder"
    @toggle-mc-option="handleToggleMc"
    @update:tf-answer="(v: boolean | null) => v !== null && emit('setTrueFalse', v)"
    @update:free-answer="handleFreeAnswer"
    @update:image-label-answer="(answer: LabelAnswer) => emit('setImageLabelAnswer', answer)"
    @update:image-match-answer="(answer: MatchAnswer) => emit('setImageMatchAnswer', answer)"
    @set-fill-gap="(gi: number, v: string) => emit('setFillBlankGap', gi, v)"
    @reorder-items="(from: number, to: number) => emit('reorderItems', from, to)"
    @set-connect-pair="(li: number, rv: string) => emit('setConnectPair', li, rv)"
  />
</template>

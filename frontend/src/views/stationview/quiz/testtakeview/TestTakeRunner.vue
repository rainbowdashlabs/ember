/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TestActivePhase from './TestActivePhase.vue'
import TestSubmitModal from './TestSubmitModal.vue'
import { useQuizAnswers } from './useQuizAnswers'
import { useQuizTimer } from './useQuizTimer'
import { useQuizQuestionOptions } from './useQuizQuestionOptions'
import { useBackgroundCount } from './useBackgroundCount'
import { isAnswered } from './answeredQuestions'
import type { TakeSheet, TakeSource } from './takeSource'
import type { QuizQuestionRead } from '@/api/generated/schema'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { describeFailure } from '@/util/failure'

/**
 * Writes one test sheet: question by question with the timer running, answers saved as they are given, and
 * handed in at the end or when the time runs out. Where the sheet comes from and where its answers go is the
 * source's business, so the reader's own session and a device that picked a name on a test link write the same
 * way. Every switch of the page to the background while the sheet is being written is counted.
 *
 * <p>The sheet can only be handed in once every question was opened, so no page of it is left unseen by accident.
 * A sheet opened again counts its answered questions as seen; the rest have to be opened once more.
 *
 * <p>A question can be kept for later. Past the last question, "next" goes through the kept ones in turn until none
 * is left, so a reader returns to what they were unsure of without hunting for it in the row of numbers.
 */
const props = defineProps<{
  source: TakeSource
}>()

const emit = defineEmits<{
  loaded: [sheet: TakeSheet]
}>()

defineSlots<{
  finished(props: { sheet: TakeSheet | null }): unknown
}>()

const { t } = useI18n()

const sheet = ref<TakeSheet | null>(null)
const questionData = ref<Map<number, QuizQuestionRead>>(new Map())

const currentIndex = ref(0)
const submitted = ref(false)
const submitModalOpen = ref(false)
const submitting = ref(false)

const attempt = computed(() => sheet.value?.detail.attempt ?? null)
const sortedQuestions = computed(() =>
  [...(sheet.value?.detail.questions ?? [])].sort((a, b) => a.position - b.position)
)
const currentQuestion = computed(() => sortedQuestions.value[currentIndex.value] ?? null)
const totalQuestions = computed(() => sortedQuestions.value.length)
const isFirstQuestion = computed(() => currentIndex.value === 0)
const isLastQuestion = computed(() => currentIndex.value === totalQuestions.value - 1)

const currentQuestionDetail = computed(() => {
  if (!currentQuestion.value) return null
  return questionData.value.get(currentQuestion.value.questionId) ?? null
})

const attemptId = computed(() => attempt.value?.id ?? null)
const currentQuestionId = computed(() => currentQuestion.value?.questionId ?? null)

const seen = ref<ReadonlySet<number>>(new Set())

function markSeen(questionId: number | null) {
  if (questionId === null || seen.value.has(questionId)) return
  seen.value = new Set([...seen.value, questionId])
}

function answeredOn(questionId: number): boolean {
  return isAnswered(questionData.value.get(questionId)?.quizQuestionType, answers.value.get(questionId), seen.value.has(questionId))
}

const answered = computed<ReadonlySet<number>>(() =>
  new Set(sortedQuestions.value.map(q => q.questionId).filter(answeredOn)))
const marked = ref<ReadonlySet<number>>(new Set())
const reviewing = ref(false)
const currentMarked = computed(() => currentQuestionId.value !== null && marked.value.has(currentQuestionId.value))
const markedIndices = computed(() =>
  sortedQuestions.value.flatMap((q, idx) => marked.value.has(q.questionId) ? [idx] : []))

/** Where "next" leads: the following question, or past the last one the next question kept for later. */
const nextIndex = computed<number | null>(() => {
  const current = currentIndex.value
  if (!reviewing.value && current < totalQuestions.value - 1) return current + 1
  const others = markedIndices.value.filter(idx => idx !== current)
  if (others.length === 0) return current < totalQuestions.value - 1 ? current + 1 : null
  return others.find(idx => idx > current) ?? others[0] ?? null
})

const unseenCount = computed(() => sortedQuestions.value.filter(q => !seen.value.has(q.questionId)).length)
const timeLimit = computed(() => sheet.value?.timeLimit ?? null)
const attemptStartedAt = computed(() => attempt.value?.startedAt ?? null)

const attemptOrders = computed(() => sheet.value?.detail.orders ?? [])
const { currentConfig, mcDisplayOrder, connectLeftItems, connectLeftOrder, connectRightItems } =
  useQuizQuestionOptions(currentQuestion, currentQuestionDetail, attemptOrders)

const {
  answers,
  saveFailure,
  currentAnswerParsed,
  hydrate: hydrateAnswers,
  autoSaveCurrentAnswer,
  saveAll: saveAllAnswers,
  toggleMCOption,
  setFillBlankGap,
  setFreeAnswer,
  setConnectPair,
  setImageTextAnswer,
  setEnumerationAnswer,
  setImageLabelAnswer,
  setImageMatchAnswer,
  setTrueFalse,
  reorderItems,
} = useQuizAnswers(attemptId, currentQuestionId, props.source.saveAnswer)

const { timerDisplay, timerExpired, startTimer, stopTimer } = useQuizTimer(timeLimit, attemptStartedAt, doSubmit)

const writing = computed(() => sheet.value !== null && !submitted.value)
useBackgroundCount(attemptId, writing, id => props.source.countBackground(id))

/** The refusal of an answer written on a sheet that is already handed in. */
const ALREADY_HANDED_IN = 'Q-001'

/** The picture width a question is shown at: large where labels are placed on it, small above the question. */
const HEADER_PICTURE_SIZE = 300
const LABEL_PICTURE_SIZE = 1024

const currentImageSrc = computed(() => {
  const question = currentQuestionDetail.value
  if (!question?.imageUrl || !props.source.imageSrcOf) return null
  const size = question.quizQuestionType === 'IMAGE_LABEL' ? LABEL_PICTURE_SIZE : HEADER_PICTURE_SIZE
  return props.source.imageSrcOf(question.id, size)
})

function navigateToQuestion(index: number) {
  if (index >= 0 && index < totalQuestions.value) {
    autoSaveCurrentAnswer()
    currentIndex.value = index
    markSeen(currentQuestionId.value)
  }
}

function goNext() {
  const next = nextIndex.value
  if (next === null) return
  if (isLastQuestion.value || reviewing.value) reviewing.value = markedIndices.value.some(idx => idx !== currentIndex.value)
  navigateToQuestion(next)
}

function setMarked(questionId: number, keep: boolean) {
  const next = new Set(marked.value)
  if (keep) next.add(questionId)
  else next.delete(questionId)
  marked.value = next
  if (next.size === 0) reviewing.value = false
}

function markAndNext() {
  if (currentQuestionId.value === null) return
  setMarked(currentQuestionId.value, true)
  goNext()
}

function unmark() {
  if (currentQuestionId.value !== null) setMarked(currentQuestionId.value, false)
}

function goPrev() {
  if (!isFirstQuestion.value) navigateToQuestion(currentIndex.value - 1)
}

function confirmSubmit() {
  submitModalOpen.value = true
}

/**
 * Hands the sheet in, but only on top of answers that reached the server.
 *
 * <p>A sheet whose answers are refused as already handed in is shown as handed in: another press, a second tab or
 * the clock got there first, and the answers it holds are the ones the server took.
 *
 * <p>Writing the answers and handing in are two separate acts and the one may not stand in for the
 * other. A sheet used to be handed in whatever the writes had done, because every one of them was
 * caught and dropped, so an attempt could be recorded as sat and answered with nothing.
 */
async function doSubmit() {
  submitModalOpen.value = false
  if (!attempt.value || submitted.value || submitting.value) return
  failure.value = null
  submitting.value = true
  try {
    await saveAllAnswers()
    if (saveFailure.value?.code === ALREADY_HANDED_IN) {
      saveFailure.value = null
      finish()
      return
    }
    if (saveFailure.value) return
    await props.source.submit(attempt.value.id)
    finish()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    submitting.value = false
  }
}

function finish() {
  stopTimer()
  submitted.value = true
}

const { loading, failure } = useAsyncLoader(async () => {
  const loaded = await props.source.load()
  sheet.value = loaded
  questionData.value = loaded.questions
  submitted.value = Boolean(loaded.detail.attempt.submittedAt)
  hydrateAnswers(loaded.detail, loaded.questions)
  sortedQuestions.value.filter(q => answeredOn(q.questionId)).forEach(q => markSeen(q.questionId))
  markSeen(currentQuestionId.value)
  emit('loaded', loaded)
  if (!submitted.value) startTimer()
})
</script>

<template>
  <div class="space-y-6">
    <Spinner v-if="loading" size="lg" />
    <FailureAlert :failure="failure ?? saveFailure"/>

    <slot v-if="!loading && submitted" name="finished" :sheet="sheet"/>

    <TestActivePhase
      v-if="!loading && !submitted && currentQuestionDetail"
      :sorted-questions="sortedQuestions"
      :current-index="currentIndex"
      :total-questions="totalQuestions"
      :answered="answered"
      :unseen-count="unseenCount"
      :submitting="submitting"
      :timer-display="timerDisplay"
      :timer-expired="timerExpired"
      :is-first-question="isFirstQuestion"
      :can-go-next="nextIndex !== null"
      :marked="marked"
      :current-marked="currentMarked"
      :question-detail="currentQuestionDetail"
      :config="currentConfig"
      :answer-parsed="currentAnswerParsed"
      :connect-left-items="connectLeftItems"
      :connect-left-order="connectLeftOrder"
      :connect-right-items="connectRightItems"
      :mc-display-order="mcDisplayOrder"
      :direct-image-src="currentImageSrc"
      :picture-src-of="source.pictureSrcOf ?? null"
      @navigate="navigateToQuestion"
      @prev="goPrev"
      @next="goNext"
      @mark-and-next="markAndNext"
      @unmark="unmark"
      @submit="confirmSubmit"
      @toggle-m-c-option="toggleMCOption"
      @set-fill-blank-gap="setFillBlankGap"
      @set-free-answer="setFreeAnswer"
      @set-connect-pair="setConnectPair"
      @set-image-text-answer="setImageTextAnswer"
      @set-enumeration-answer="setEnumerationAnswer"
      @set-image-label-answer="setImageLabelAnswer"
      @set-image-match-answer="setImageMatchAnswer"
      @set-true-false="setTrueFalse"
      @reorder-items="reorderItems"
    />

    <TestSubmitModal v-model="submitModalOpen" @confirm="doSubmit" />
  </div>
</template>

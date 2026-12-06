/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TestResultSummary from './testtakeview/TestResultSummary.vue'
import TestActivePhase from './testtakeview/TestActivePhase.vue'
import TestSubmitModal from './testtakeview/TestSubmitModal.vue'
import { useQuizAnswers } from './testtakeview/useQuizAnswers'
import { useQuizTimer } from './testtakeview/useQuizTimer'
import { useQuizQuestionOptions } from './testtakeview/useQuizQuestionOptions'
import type { QuizAttemptDetail, QuizQuestionRead, QuizTest } from '@/api/generated/schema'
import { quiz } from '@/api'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { describeFailure } from '@/util/failure'

const { t } = useI18n()
const route = useRoute()
const { loaded } = useSession()

const testId = computed(() => Number(route.params.id))

const attemptDetail = ref<QuizAttemptDetail | null>(null)
const test = ref<QuizTest | null>(null)
const questionData = ref<Map<number, QuizQuestionRead>>(new Map())

const currentIndex = ref(0)
const submitted = ref(false)
const submitModalOpen = ref(false)

const attempt = computed(() => attemptDetail.value?.attempt ?? null)
const attemptQuestions = computed(() => attemptDetail.value?.questions ?? [])
const sortedQuestions = computed(() =>
  [...attemptQuestions.value].sort((a, b) => a.position - b.position)
)
const currentQuestion = computed(() => sortedQuestions.value[currentIndex.value] ?? null)
const totalQuestions = computed(() => sortedQuestions.value.length)
const isFirstQuestion = computed(() => currentIndex.value === 0)
const isLastQuestion = computed(() => currentIndex.value === totalQuestions.value - 1)

const currentQuestionDetail = computed(() => {
  if (!currentQuestion.value) return null
  return questionData.value.get(currentQuestion.value.questionId) ?? null
})

/**
 * Which test is being written, with the part of it after the name, because a reader sitting one test
 * also has its own page open and the two tabs would otherwise read the same. The static wording
 * stands while the sheet is being fetched and where it cannot be fetched.
 */
const pageTitle = computed(() => test.value
    ? t('pages.quiz-test-take.titleNamed', {name: test.value.title})
    : t('pages.quiz-test-take.title'))

const attemptId = computed(() => attempt.value?.id ?? null)
const currentQuestionId = computed(() => currentQuestion.value?.questionId ?? null)
const timeLimit = computed(() => test.value?.timeLimit ?? null)
const attemptStartedAt = computed(() => attempt.value?.startedAt ?? null)

const attemptOrders = computed(() => attemptDetail.value?.orders ?? [])
const { currentConfig, mcDisplayOrder, connectLeftItems, connectLeftOrder, connectRightItems } =
  useQuizQuestionOptions(currentQuestion, currentQuestionDetail, attemptOrders)

const {
  answers,
  saveFailure,
  currentAnswerParsed,
  hydrate: hydrateAnswers,
  autoSaveCurrentAnswer,
  saveAll: saveAllAnswers,
  setMCAnswer,
  setFillBlankGap,
  setFreeAnswer,
  setConnectPair,
  setImageTextAnswer,
  setImageLabelAnswer,
  setImageMatchAnswer,
  setTrueFalse,
  reorderItems,
} = useQuizAnswers(attemptId, currentQuestionId)

const { timerDisplay, timerExpired, startTimer, stopTimer } = useQuizTimer(timeLimit, attemptStartedAt, doSubmit)

function navigateToQuestion(index: number) {
  if (index >= 0 && index < totalQuestions.value) {
    autoSaveCurrentAnswer()
    currentIndex.value = index
  }
}

function goNext() {
  if (!isLastQuestion.value) navigateToQuestion(currentIndex.value + 1)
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
 * <p>Writing the answers and handing in are two separate acts and the one may not stand in for the
 * other. A sheet used to be handed in whatever the writes had done, because every one of them was
 * caught and dropped, so an attempt could be recorded as sat and answered with nothing.
 */
async function doSubmit() {
  submitModalOpen.value = false
  if (!attempt.value || submitted.value) return
  failure.value = null

  await saveAllAnswers()
  if (saveFailure.value) return

  try {
    await quiz.submitAttempt(attempt.value.id)
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  stopTimer()
  submitted.value = true
}

const {loading, failure, reload} = useAsyncLoader(async () => {
  let detail: QuizAttemptDetail
  try {
    const existing = await quiz.getMyAttempt(testId.value)
    if (quiz.hasAttempt(existing)) {
      detail = existing
    } else {
      detail = await quiz.startAttempt(testId.value)
    }
  } catch {
    detail = await quiz.startAttempt(testId.value)
  }
  attemptDetail.value = detail

  if (detail.attempt.submittedAt) {
    submitted.value = true
  }

  const testDetail = await quiz.getTest(testId.value)
  test.value = testDetail.test

  const qMap = new Map<number, QuizQuestionRead>()
  const questionIds = [...new Set(detail.questions.map(q => q.questionId))]
  const questionPromises = questionIds.map(async (qId) => {
    try {
      const q = await quiz.getQuestion(qId)
      qMap.set(qId, q)
    } catch { void 0 }
  })
  await Promise.all(questionPromises)
  questionData.value = qMap

  hydrateAnswers(detail, qMap)

  if (!submitted.value) {
    startTimer()
  }
}, {autoLoad: loaded.value})

watch(loaded, (isLoaded) => {
  if (isLoaded) reload()
})
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-test-take.subtitle')">
    <div class="space-y-6 max-w-3xl">
      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure ?? saveFailure"/>

      <TestResultSummary v-if="!loading && submitted" :test-id="testId" :on-paper="attemptDetail?.attempt.onPaper ?? false" />

      <TestActivePhase
        v-if="!loading && !submitted && currentQuestionDetail"
        :sorted-questions="sortedQuestions"
        :current-index="currentIndex"
        :total-questions="totalQuestions"
        :answers="answers"
        :timer-display="timerDisplay"
        :timer-expired="timerExpired"
        :is-first-question="isFirstQuestion"
        :is-last-question="isLastQuestion"
        :question-detail="currentQuestionDetail"
        :config="currentConfig"
        :answer-parsed="currentAnswerParsed"
        :connect-left-items="connectLeftItems"
        :connect-left-order="connectLeftOrder"
        :connect-right-items="connectRightItems"
        :mc-display-order="mcDisplayOrder"
        @navigate="navigateToQuestion"
        @prev="goPrev"
        @next="goNext"
        @submit="confirmSubmit"
        @set-m-c-answer="setMCAnswer"
        @set-fill-blank-gap="setFillBlankGap"
        @set-free-answer="setFreeAnswer"
        @set-connect-pair="setConnectPair"
        @set-image-text-answer="setImageTextAnswer"
        @set-image-label-answer="setImageLabelAnswer"
        @set-image-match-answer="setImageMatchAnswer"
        @set-true-false="setTrueFalse"
        @reorder-items="reorderItems"
      />

      <TestSubmitModal v-model="submitModalOpen" @confirm="doSubmit" />
    </div>
  </ViewContent>
</template>

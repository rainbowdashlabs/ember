/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {quiz} from '@/api'
import type {QuizQuestion, QuizResultDetail, QuizTestAnswer} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import QuestionEvaluationList from './testevaluateview/QuestionEvaluationList.vue'
import {initialRightParts} from './testevaluateview/reviewParts'
import ResultHeader from './resultdetailview/ResultHeader.vue'

/**
 * One graded test result for the member who wrote it or their guardian: the points, and every question with the
 * answer given, the solution and the points it earned. Nothing here can be changed.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()

const attemptId = computed(() => Number(route.params.attemptId))
const result = ref<QuizResultDetail | null>(null)

const {loading, failure} = useAsyncLoader(async isCurrent => {
  const loaded = await quiz.getResult(attemptId.value)
  if (isCurrent()) result.value = loaded
})

const questionsMap = computed(() => new Map<number, QuizQuestion>(
    (result.value?.questions ?? []).map(question => [question.id, question])))
const attempt = computed(() => ({questions: result.value?.places ?? [], orders: result.value?.orders ?? []}))
const pageTitle = computed(() => result.value?.testTitle ?? t('pages.quiz-result.title'))

function answerOf(questionId: number): QuizTestAnswer | undefined {
  return result.value?.answers.find(answer => answer.questionId === questionId)
}

function pointsOf(place: {questionId: number}): number {
  return answerOf(place.questionId)?.points ?? 0
}

function isPartRight(answerId: number, part: number): boolean {
  const answer = result.value?.answers.find(candidate => candidate.id === answerId)
  const question = answer ? questionsMap.value.get(answer.questionId) : undefined
  return !!answer && !!question && initialRightParts(question, answer.answer).has(part)
}
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-result.subtitle')">
    <Spinner v-if="loading" />
    <FailureAlert v-else-if="failure" :failure="failure" />
    <template v-else-if="result">
      <ResultHeader :result="result" />
      <QuestionEvaluationList
          :attempt="attempt"
          :questions-map="questionsMap"
          :can-review="false"
          :get-answer="answerOf"
          :get-points="pointsOf"
          :is-part-right="isPartRight"
          :changed-question-ids="result.changedQuestionIds"
      />
    </template>
    <div class="flex justify-start">
      <SecondaryButton :icon="['fas', 'arrow-left']" @click="router.push({name: 'quiz-results'})">
        {{ t('quiz.results.back') }}
      </SecondaryButton>
    </div>
  </ViewContent>
</template>

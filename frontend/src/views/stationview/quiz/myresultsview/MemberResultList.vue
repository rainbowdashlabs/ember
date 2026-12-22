/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import RowLink from '@/components/navigation/RowLink.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {quiz} from '@/api'
import type {QuizResultSummary} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import ResultFigures from './ResultFigures.vue'

/** The graded test results of one member, the latest first, each opening into its questions and solutions. */
const props = defineProps<{
  memberId: number
}>()

const {t} = useI18n()

const results = ref<QuizResultSummary[]>([])

const {loading, failure} = useAsyncLoader(async isCurrent => {
  const loaded = await quiz.listResults(props.memberId)
  if (isCurrent()) results.value = loaded
})
</script>

<template>
  <Spinner v-if="loading" />
  <FailureAlert v-else-if="failure" :failure="failure" />
  <div v-else class="space-y-2">
    <RowLink
        v-for="summary in results"
        :key="summary.attempt.id"
        :to="{name: 'quiz-result', params: {attemptId: summary.attempt.id}}"
        data-testid="quiz-result-row"
    >
      <NeutralContainer class="cursor-pointer space-y-1">
        <span class="block font-medium">{{ summary.testTitle }}</span>
        <ResultFigures :summary="summary" />
      </NeutralContainer>
    </RowLink>
    <EmptyState v-if="results.length === 0" data-testid="quiz-results-empty">{{ t('quiz.results.none') }}</EmptyState>
  </div>
</template>

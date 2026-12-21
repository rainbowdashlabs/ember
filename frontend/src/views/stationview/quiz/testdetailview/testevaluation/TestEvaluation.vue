/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import EmptyHint from '@/components/typography/EmptyHint.vue'
import StatTile from '@/components/statistic/StatTile.vue'
import {quiz} from '@/api'
import type {TestStatistics} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {provideQuestionStatistics, sharePercent} from '@/components/quiz/questionStatistics'
import EvaluationCategoryList from './EvaluationCategoryList.vue'
import EvaluationQuestionRow from './EvaluationQuestionRow.vue'
import {questionsOf} from './evaluationFilter'

/**
 * How a test went over all its handed in attempts: a few figures, the catalog categories worst first and the
 * questions most often wrong first. Picking a category narrows the questions to it.
 */
const props = defineProps<{
  testId: number
}>()

const {t} = useI18n()

const statistics = ref<TestStatistics | null>(null)
const selectedCategory = ref<string | null>(null)

const {loading, failure} = useAsyncLoader(async isCurrent => {
  const loaded = await quiz.getTestStatistics(props.testId)
  if (isCurrent()) statistics.value = loaded
})

provideQuestionStatistics(computed(() => new Map(
    (statistics.value?.questions ?? []).map(entry => [entry.question.id, entry.statistics]))))

const categoryNames = computed(() => new Map(
    (statistics.value?.categories ?? []).map(category => [category.categoryId ?? null, category.name ?? null])))
const shownQuestions = computed(() => questionsOf(statistics.value?.questions ?? [], selectedCategory.value))
const anyGraded = computed(() => (statistics.value?.questions ?? []).some(entry => entry.statistics.gradedAnswers > 0))
const ranksCategories = computed(() => anyGraded.value && (statistics.value?.categories.length ?? 0) > 1)
</script>

<template>
  <Spinner v-if="loading" />
  <FailureAlert v-else-if="failure" :failure="failure" />
  <template v-else-if="statistics">
    <div class="grid grid-cols-1 gap-3 sm:grid-cols-3">
      <StatTile :value="statistics.handedIn" :label="t('quiz.evaluation.handedIn')" />
      <StatTile :value="statistics.graded" :label="t('quiz.evaluation.graded')" />
      <StatTile :value="sharePercent(statistics.averageShare)" :label="t('quiz.evaluation.average')" />
    </div>
    <MutedText v-if="statistics.leftOut > 0" tag="p" size="sm" data-testid="evaluation-left-out">
      {{ t('quiz.evaluation.leftOut', {count: statistics.leftOut}) }}
    </MutedText>
    <EmptyHint v-if="statistics.questions.length === 0 && statistics.leftOut === 0" data-testid="evaluation-empty">{{ t('quiz.evaluation.empty') }}</EmptyHint>
    <template v-else-if="statistics.questions.length > 0">
      <EmptyHint v-if="!anyGraded" data-testid="evaluation-grading-pending">{{ t('quiz.evaluation.gradingPending') }}</EmptyHint>
      <EvaluationCategoryList v-if="ranksCategories" v-model="selectedCategory" :categories="statistics.categories" />
      <NeutralContainer>
        <SubHeader>{{ t('quiz.evaluation.questions') }}</SubHeader>
        <ul class="divide-y divide-(--border)">
          <EvaluationQuestionRow
              v-for="entry in shownQuestions"
              :key="entry.question.id"
              :entry="entry"
              :category-name="categoryNames.get(entry.question.categoryId ?? null) ?? null"
          />
        </ul>
      </NeutralContainer>
    </template>
  </template>
</template>

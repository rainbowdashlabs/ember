/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import QuestionHeadline from '@/components/quiz/QuestionHeadline.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import {MIN_ANSWERS} from '@/components/quiz/questionStatistics'
import type {TestQuestionStatistics} from '@/api/generated/schema'
import QuestionStatisticsPanel from '../../catalogdetailview/QuestionStatisticsPanel.vue'
import ShareBar from '@/components/quiz/ShareBar.vue'
import OutcomeBar from './OutcomeBar.vue'

/**
 * One question of a test's evaluation: its share and its right, partly and wrong answers, opening into what was
 * chosen and written. A question with few graded answers is marked, since its share says little yet.
 */
defineProps<{
  entry: TestQuestionStatistics
  /** The name of its catalog category, absent for a question without one. */
  categoryName: string | null
}>()

const {t} = useI18n()

const open = ref(false)
</script>

<template>
  <li class="py-2" data-testid="evaluation-question">
    <div class="flex flex-wrap items-center gap-2">
      <BareButton class="min-w-0 flex-1 text-left hover:underline" :aria-expanded="open" @click="open = !open">
        <QuestionHeadline :question="entry.question" />
      </BareButton>
      <SecondaryBadge v-if="categoryName">{{ categoryName }}</SecondaryBadge>
      <InfoBadge v-if="entry.statistics.gradedAnswers < MIN_ANSWERS" data-testid="evaluation-few-answers">
        {{ t('quiz.evaluation.fewAnswers') }}
      </InfoBadge>
      <OutcomeBar :outcomes="entry.outcomes" />
      <ShareBar :share="entry.statistics.shareRight" />
    </div>
    <QuestionStatisticsPanel v-if="open" :question="entry.question" />
  </li>
</template>

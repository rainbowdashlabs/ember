/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import ShareBar from '@/components/quiz/ShareBar.vue'
import type {QuizResultSummary} from '@/api/generated/schema'
import {formatDate} from '@/util/format'
import {points} from '@/components/quiz/practicalresult/practicalResult'
import AttemptResultSummary from '../testdetailview/testattemptlist/AttemptResultSummary.vue'

/**
 * The figures of a graded result in one line: when it was handed in, the points of the written part with their share
 * as a bar, and the total over theory and practice with the passed mark where the test has them.
 */
const props = withDefaults(defineProps<{
  summary: Pick<QuizResultSummary, 'attempt' | 'result'>
  /** Shows the points larger, at the head of a result. */
  prominent?: boolean
}>(), {prominent: false})

const {t} = useI18n()

const share = computed(() => props.summary.attempt.maxPoints > 0
    ? props.summary.attempt.totalPoints / props.summary.attempt.maxPoints
    : null)
</script>

<template>
  <div class="flex flex-wrap items-center gap-3" data-testid="result-figures">
    <MutedText size="sm">{{ t('quiz.results.handedIn', {date: formatDate(summary.attempt.submittedAt)}) }}</MutedText>
    <span class="tabular-nums" :class="prominent ? 'text-lg font-semibold' : 'text-sm'">
      {{ t('quiz.results.points', {total: points(summary.attempt.totalPoints), max: points(summary.attempt.maxPoints)}) }}
    </span>
    <ShareBar :share="share" />
    <AttemptResultSummary :result="summary.result" />
  </div>
</template>

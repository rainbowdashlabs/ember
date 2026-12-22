/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { measuredShare, sharePercent, shareVariant, useQuestionStatistics } from './questionStatistics'

/**
 * How many of the points a question was answered with in tests, as a small bar beside its difficulty, so the
 * estimate can be held against what happened. Shows nothing until enough graded answers exist.
 */
const props = defineProps<{
  questionId: number
}>()

const { t } = useI18n()

const statistics = useQuestionStatistics(() => props.questionId)
const share = computed(() => measuredShare(statistics.value))
const percent = computed(() => Math.round((share.value ?? 0) * 100))
const colour = computed(() => (share.value === null ? '' : `bg-${shareVariant(share.value)}`))
</script>

<template>
  <span
    v-if="share !== null"
    class="inline-flex items-center gap-1 text-xs text-(--text-muted)"
    :title="t('quiz.statistics.shareTitle', {percent, count: statistics?.gradedAnswers ?? 0})"
    data-testid="question-share"
  >
    <span class="h-1.5 w-10 overflow-hidden rounded-full bg-(--border)">
      <span class="block h-full" :class="colour" :style="{ width: `${percent}%` }" />
    </span>
    {{ sharePercent(share) }}
  </span>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {CombinedResult} from '@/api/generated/schema'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import PassedBadge from '@/components/quiz/practicalresult/PassedBadge.vue'
import {hasPractical, points} from '@/components/quiz/practicalresult/practicalResult'

/**
 * An attempt's result over theory and practice in a row of the attempt list: the total, or that the
 * practice is still open, and whether it was passed once that is decided. A test without a practical
 * part shows only the passed mark of its threshold. Until the theory is graded there is no total and
 * no verdict to show. Where the practical part is waived for the person, a mark shows that instead of the practice.
 */
defineProps<{
  result: CombinedResult
}>()

const {t} = useI18n()
</script>

<template>
  <span class="inline-flex flex-wrap items-center gap-2" data-testid="attempt-result">
    <SecondaryBadge v-if="result.practicalExempt" data-testid="attempt-practical-waived">{{ t('quiz.practical.waived') }}</SecondaryBadge>
    <template v-else-if="hasPractical(result)">
      <InfoBadge v-if="result.practicalOpen">{{ t('quiz.practical.listOpen') }}</InfoBadge>
      <span v-else-if="result.theoryGraded && result.total !== null" class="text-sm font-medium text-(--text)">
        {{ t('quiz.practical.totalShort', {total: points(result.total), max: points(result.max ?? 0)}) }}
      </span>
    </template>
    <PassedBadge v-if="result.theoryGraded && result.passed !== null" :passed="result.passed"/>
  </span>
</template>

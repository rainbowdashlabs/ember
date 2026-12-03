/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {CombinedResult} from '@/api/generated/schema'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import PassedBadge from '@/components/quiz/practicalresult/PassedBadge.vue'
import {points} from '@/components/quiz/practicalresult/practicalResult'

/**
 * Theory, practice and the total of an attempt, the practice shown as open until the run has it. Until
 * the theory is graded there is no total and no verdict, which the total row shows instead.
 */
defineProps<{
  result: CombinedResult
}>()

const {t} = useI18n()
</script>

<template>
  <dl class="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
    <dt class="text-(--text-muted)">{{ t('quiz.practical.theory') }}</dt>
    <dd>{{ points(result.theory) }} / {{ points(result.theoryMax) }}</dd>
    <dt class="text-(--text-muted)">{{ t('quiz.practical.practice') }}</dt>
    <dd>
      <InfoBadge v-if="result.practicalOpen || result.practical === null">{{ t('quiz.practical.open') }}</InfoBadge>
      <template v-else>{{ points(result.practical) }} / {{ points(result.practicalMax ?? 0) }}</template>
    </dd>
    <dt class="text-(--text-muted)">{{ t('quiz.practical.total') }}</dt>
    <dd class="flex flex-wrap items-center gap-2 font-medium">
      <span v-if="!result.theoryGraded" class="text-(--text-muted)" data-testid="theory-ungraded">{{ t('quiz.practical.theoryUngraded') }}</span>
      <span v-else-if="result.total !== null">{{ points(result.total) }} / {{ points(result.max ?? 0) }}</span>
      <span v-else class="text-(--text-muted)">{{ t('quiz.practical.totalOpen', {max: points(result.max ?? 0)}) }}</span>
      <PassedBadge v-if="result.theoryGraded && result.passed !== null" :passed="result.passed"/>
    </dd>
  </dl>
</template>

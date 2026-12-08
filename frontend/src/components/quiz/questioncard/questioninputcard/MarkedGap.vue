/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { markClass, type Mark } from '@/components/quiz/answerMarks'

/** A gap once the solution is shown: the word given, green or red, and beside a wrong or empty one the right word. */
defineProps<{
  number: number
  value: string
  mark: Mark
  expected: string
}>()

const { t } = useI18n()
</script>

<template>
  <span class="inline-flex items-baseline gap-1" data-testid="marked-gap" :data-mark="mark">
    <span class="rounded border px-1 font-medium" :class="markClass(mark)" :aria-label="t('quiz.attempt.fillGapPlaceholder', { n: number })">
      {{ value || '…' }}
    </span>
    <span v-if="mark !== 'right'" class="text-xs font-medium text-success">{{ expected }}</span>
  </span>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { TrainingOutcome, type TrainingVerdict } from '@/api/generated/schema'

/** How an answer in training went, with the box the question moved to. */
const props = defineProps<{
  verdict: TrainingVerdict
}>()

const { t } = useI18n()

const tone = computed(() => {
  if (props.verdict.outcome === TrainingOutcome.RIGHT) return 'border-success bg-success/10 text-success'
  if (props.verdict.outcome === TrainingOutcome.PARTLY) return 'border-info bg-info/10'
  return 'border-error bg-error/10 text-error'
})
const icon = computed(() => {
  if (props.verdict.outcome === TrainingOutcome.RIGHT) return ['fas', 'check']
  if (props.verdict.outcome === TrainingOutcome.PARTLY) return ['fas', 'circle-half-stroke']
  return ['fas', 'xmark']
})
</script>

<template>
  <div class="flex flex-wrap items-center justify-between gap-2 rounded-theme border px-3 py-2 text-sm" :class="tone" data-testid="training-verdict" :data-outcome="verdict.outcome">
    <span class="font-medium">
      <font-awesome-icon :icon="icon" class="mr-1" aria-hidden="true" />{{ t(`quiz.training.outcome.${verdict.outcome}`) }}
    </span>
    <span class="text-xs">{{ t('quiz.training.boxMove', { from: verdict.boxBefore, to: verdict.boxAfter }) }}</span>
  </div>
</template>

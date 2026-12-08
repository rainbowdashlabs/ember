/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { TrainingOutcome, type TrainingVerdict } from '@/api/generated/schema'
import CheeringEmber from './CheeringEmber.vue'
import TrainingBoxTrack from './TrainingBoxTrack.vue'
import { celebrationOf, type SessionScore } from './trainingScore'

/**
 * How an answer in training went, with the box the question moved to. A right answer brings Ember out cheering
 * with the points it earned and the run it extends; a streak milestone makes the banner glow. A wrong answer
 * gives the banner a short shake. The boxes show where the question landed and when it comes back.
 */
const props = defineProps<{
  verdict: TrainingVerdict
  score: SessionScore
}>()

const { t } = useI18n()

const celebration = computed(() => celebrationOf(props.verdict.outcome, props.score.streak))

const tone = computed(() => {
  if (props.verdict.outcome === TrainingOutcome.RIGHT) return 'border-success bg-success/10 text-success verdict-pop'
  if (props.verdict.outcome === TrainingOutcome.PARTLY) return 'border-info bg-info/10 verdict-pop'
  return 'border-error bg-error/10 text-error verdict-shake'
})
const icon = computed(() => {
  if (props.verdict.outcome === TrainingOutcome.RIGHT) return ['fas', 'check']
  if (props.verdict.outcome === TrainingOutcome.PARTLY) return ['fas', 'circle-half-stroke']
  return ['fas', 'xmark']
})
</script>

<template>
  <div
    class="flex flex-wrap items-center justify-between gap-2 rounded-theme border px-3 py-2 text-sm"
    :class="[tone, { 'verdict-glow': celebration === 'milestone' }]"
    data-testid="training-verdict"
    :data-outcome="verdict.outcome"
    :data-celebration="celebration"
  >
    <div class="flex items-center gap-3">
      <CheeringEmber v-if="celebration !== 'none'" :milestone="celebration === 'milestone'" />
      <div class="space-y-0.5">
        <p class="font-medium">
          <font-awesome-icon :icon="icon" class="mr-1" aria-hidden="true" />{{ t(`quiz.training.outcome.${verdict.outcome}`) }}
          <span v-if="score.lastGain > 0" class="verdict-gain ml-2 inline-block font-bold" data-testid="training-gain">
            {{ t('quiz.training.gain', { points: score.lastGain }) }}
          </span>
        </p>
        <p v-if="celebration === 'milestone'" class="font-semibold" data-testid="training-milestone">
          {{ t('quiz.training.streakMilestone', { count: score.streak }) }}
        </p>
      </div>
    </div>
    <TrainingBoxTrack :verdict="verdict" />
  </div>
</template>

<style scoped>
.verdict-pop {
  animation: verdict-pop 0.25s cubic-bezier(0.3, 1.5, 0.5, 1) both;
}

.verdict-shake {
  animation: verdict-shake 0.3s ease-in-out both;
}

.verdict-glow {
  animation: verdict-pop 0.25s cubic-bezier(0.3, 1.5, 0.5, 1) both, verdict-glow 0.8s ease-out 0.1s;
}

.verdict-gain {
  animation: verdict-gain 0.4s cubic-bezier(0.3, 1.6, 0.5, 1) 0.1s both;
}

@keyframes verdict-pop {
  0% { transform: scale(0.92); opacity: 0; }
  100% { transform: scale(1); opacity: 1; }
}

@keyframes verdict-shake {
  0%, 100% { transform: translateX(0); }
  20% { transform: translateX(-6px); }
  40% { transform: translateX(5px); }
  60% { transform: translateX(-3px); }
  80% { transform: translateX(2px); }
}

@keyframes verdict-glow {
  0% { box-shadow: 0 0 0 0 color-mix(in srgb, var(--color-primary) 55%, transparent); }
  100% { box-shadow: 0 0 0 14px transparent; }
}

@keyframes verdict-gain {
  0% { transform: translateY(8px) scale(0.6); opacity: 0; }
  60% { transform: translateY(-4px) scale(1.2); opacity: 1; }
  100% { transform: translateY(0) scale(1); opacity: 1; }
}

@media (prefers-reduced-motion: reduce) {
  .verdict-pop,
  .verdict-shake,
  .verdict-glow,
  .verdict-gain {
    animation: none;
  }
}
</style>

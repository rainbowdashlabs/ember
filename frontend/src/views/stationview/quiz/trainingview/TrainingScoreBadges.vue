/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { SessionScore } from './trainingScore'

/**
 * The session's points and its run of right answers, above the question. Both bump when they change; the flame
 * flickers once the run reaches three.
 */
defineProps<{
  score: SessionScore
}>()

const { t } = useI18n()
</script>

<template>
  <span class="flex items-center gap-2 font-medium" data-testid="training-score">
    <span
      v-if="score.streak > 0"
      :key="`streak-${score.streak}`"
      class="score-bump inline-flex items-center gap-1 text-primary"
      :title="t('quiz.training.streakTitle')"
      data-testid="training-streak"
    >
      <font-awesome-icon :icon="['fas', 'fire']" :class="{ 'streak-flicker': score.streak >= 3 }" aria-hidden="true" />
      {{ score.streak }}
    </span>
    <span :key="`points-${score.points}`" class="score-bump inline-flex items-center gap-1" :title="t('quiz.training.pointsTitle')">
      <font-awesome-icon :icon="['fas', 'star']" class="text-info" aria-hidden="true" />
      {{ score.points }}
    </span>
  </span>
</template>

<style scoped>
.score-bump {
  animation: score-bump 0.3s cubic-bezier(0.3, 1.6, 0.5, 1) both;
}

.streak-flicker {
  animation: streak-flicker 0.9s ease-in-out infinite alternate;
  transform-origin: 50% 100%;
}

@keyframes score-bump {
  0% { transform: scale(1); }
  40% { transform: scale(1.35); }
  100% { transform: scale(1); }
}

@keyframes streak-flicker {
  0% { transform: scale(1) rotate(-4deg); }
  100% { transform: scale(1.15) rotate(4deg); }
}

@media (prefers-reduced-motion: reduce) {
  .score-bump,
  .streak-flicker {
    animation: none;
  }
}
</style>

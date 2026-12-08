/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import { TrainingOutcome, type TrainingVerdict } from '@/api/generated/schema'
import CheeringEmber from './CheeringEmber.vue'
import { sessionScore } from './trainingScore'

/**
 * The end of a training session: how the answers went, as one bar, and how many questions moved up or down.
 * Ember cheers when any answer was right, and the points count up to the session's total beside its longest run.
 */
const props = defineProps<{
  verdicts: TrainingVerdict[]
}>()

defineEmits<{
  restart: []
}>()

const { t } = useI18n()

const counts = computed(() => ({
  right: props.verdicts.filter(verdict => verdict.outcome === TrainingOutcome.RIGHT).length,
  partly: props.verdicts.filter(verdict => verdict.outcome === TrainingOutcome.PARTLY).length,
  wrong: props.verdicts.filter(verdict => verdict.outcome === TrainingOutcome.WRONG).length,
}))
const segments = computed(() => [
  { key: 'right', count: counts.value.right, colour: 'bg-success' },
  { key: 'partly', count: counts.value.partly, colour: 'bg-info' },
  { key: 'wrong', count: counts.value.wrong, colour: 'bg-error' },
].filter(segment => segment.count > 0))
const up = computed(() => props.verdicts.filter(verdict => verdict.boxAfter > verdict.boxBefore).length)
const down = computed(() => props.verdicts.filter(verdict => verdict.boxAfter < verdict.boxBefore).length)
const score = computed(() => sessionScore(props.verdicts))

const COUNT_UP_MS = 600
const shownPoints = ref(0)
let frame: number | null = null

/** Counts the points up from zero, or shows them at once where reduced motion is asked for. */
function countUp() {
  const target = score.value.points
  if (target === 0 || window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) {
    shownPoints.value = target
    return
  }
  const start = performance.now()
  const step = (now: number) => {
    const progress = Math.min((now - start) / COUNT_UP_MS, 1)
    shownPoints.value = Math.round(target * (1 - (1 - progress) ** 3))
    frame = progress < 1 ? requestAnimationFrame(step) : null
  }
  frame = requestAnimationFrame(step)
}

onMounted(countUp)
onUnmounted(() => { if (frame !== null) cancelAnimationFrame(frame) })
</script>

<template>
  <SuccessContainer>
    <div class="text-center space-y-4 py-4">
      <div class="flex justify-center">
        <CheeringEmber v-if="counts.right > 0" milestone size="w-20 h-20" />
        <font-awesome-icon v-else :icon="['fas', 'check']" class="text-4xl" />
      </div>
      <SubHeader>{{ t('quiz.training.finished') }}</SubHeader>
      <div v-if="verdicts.length > 0" class="flex justify-center gap-6 text-lg font-bold" data-testid="training-score-total">
        <span class="inline-flex items-center gap-2">
          <font-awesome-icon :icon="['fas', 'star']" class="text-info" aria-hidden="true" />
          {{ t('quiz.training.pointsTotal', { points: shownPoints }) }}
        </span>
        <span v-if="score.bestStreak > 0" class="inline-flex items-center gap-2 text-primary">
          <font-awesome-icon :icon="['fas', 'fire']" aria-hidden="true" />
          {{ t('quiz.training.bestStreak', { count: score.bestStreak }) }}
        </span>
      </div>
      <div v-if="verdicts.length > 0" class="mx-auto max-w-md space-y-2" data-testid="training-summary">
        <div class="flex h-3 overflow-hidden rounded-full">
          <span v-for="(segment, index) in segments" :key="segment.key" class="summary-segment" :class="segment.colour" :style="{ width: `${(segment.count / verdicts.length) * 100}%`, animationDelay: `${index * 150}ms` }" />
        </div>
        <p class="text-sm">{{ t('quiz.training.summary', counts) }}</p>
        <p class="text-sm text-(--text-muted)">{{ t('quiz.training.moved', { up, down }) }}</p>
      </div>
      <div class="flex justify-center">
        <SecondaryButton :icon="['fas', 'rotate']" @click="$emit('restart')">
          {{ t('quiz.training.restart') }}
        </SecondaryButton>
      </div>
    </div>
  </SuccessContainer>
</template>

<style scoped>
.summary-segment {
  transform: scaleX(0);
  transform-origin: left;
  animation: summary-fill 0.35s ease-out forwards;
}

@keyframes summary-fill {
  to { transform: scaleX(1); }
}

@media (prefers-reduced-motion: reduce) {
  .summary-segment {
    animation: none;
    transform: scaleX(1);
  }
}
</style>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import LayeredEmberLogo from '@/components/display/LayeredEmberLogo.vue'
import { emberGuide } from '@/composables/useEmberLogo'

/**
 * Ember cheering about a right answer: the flame hops and wiggles while sparks burst out around it. A streak
 * milestone sends more sparks further out. With reduced motion asked for, Ember only appears, without moving.
 */
const props = withDefaults(defineProps<{
  milestone?: boolean
  size?: string
}>(), {milestone: false, size: 'w-14 h-14'})

const SPARK_COLOURS = ['bg-primary', 'bg-info', 'bg-success', 'bg-secondary', 'bg-primary-accent']

const logo = emberGuide('cheer')

const sparks = computed(() => {
  const count = props.milestone ? 18 : 10
  const reach = props.milestone ? 56 : 38
  return Array.from({length: count}, (_, index) => {
    const angle = (index / count) * Math.PI * 2 + (index % 2) * 0.3
    const distance = reach * (index % 3 === 0 ? 1 : 0.75)
    return {
      key: index,
      colour: SPARK_COLOURS[index % SPARK_COLOURS.length],
      style: {
        '--spark-x': `${Math.round(Math.cos(angle) * distance)}px`,
        '--spark-y': `${Math.round(Math.sin(angle) * distance)}px`,
        animationDelay: `${(index % 4) * 20}ms`,
      },
    }
  })
})
</script>

<template>
  <div class="cheering-ember relative shrink-0" :class="size" data-testid="cheering-ember" aria-hidden="true">
    <span
      v-for="spark in sparks"
      :key="spark.key"
      class="cheer-spark absolute left-1/2 top-1/2 h-1.5 w-1.5 rounded-full"
      :class="[spark.colour, { 'cheer-spark-big': milestone }]"
      :style="spark.style"
    />
    <div class="cheer-wiggle h-full w-full">
      <LayeredEmberLogo :layers="logo.layers" :active-layers="logo.activeLayers" size="w-full h-full" :pixel-size="128" />
    </div>
  </div>
</template>

<style scoped>
.cheer-wiggle {
  animation: cheer-hop 0.6s cubic-bezier(0.3, 1.6, 0.5, 1) both;
  transform-origin: 50% 90%;
}

.cheer-spark {
  opacity: 0;
  animation: cheer-burst 0.5s ease-out both;
}

.cheer-spark-big {
  height: 0.5rem;
  width: 0.5rem;
  animation-duration: 0.7s;
}

@keyframes cheer-hop {
  0% { transform: scale(0.3) rotate(0deg); opacity: 0; }
  30% { transform: scale(1.15) translateY(-10%) rotate(-10deg); opacity: 1; }
  45% { transform: scale(1) translateY(0) rotate(9deg); }
  60% { transform: rotate(-7deg); }
  75% { transform: rotate(5deg); }
  90% { transform: rotate(-2deg); }
  100% { transform: scale(1) rotate(0deg); opacity: 1; }
}

@keyframes cheer-burst {
  0% { transform: translate(-50%, -50%) scale(0.4); opacity: 1; }
  70% { opacity: 1; }
  100% { transform: translate(calc(-50% + var(--spark-x)), calc(-50% + var(--spark-y))) scale(1); opacity: 0; }
}

@media (prefers-reduced-motion: reduce) {
  .cheer-wiggle {
    animation: none;
  }

  .cheer-spark {
    display: none;
  }
}
</style>

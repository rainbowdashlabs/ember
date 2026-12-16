/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

/**
 * The time left on an open live quiz question, as seconds and a shrinking bar. It counts down from the time the
 * server gave when the state arrived, not from the device's own clock, which may run ahead or behind.
 */
const props = defineProps<{
  /** How long the question stays open, as the server counted it when it sent the state. */
  remainingMillis: number
  /** The whole time of a question, which the bar is measured against. */
  totalSeconds: number
}>()

const TICK_MS = 250

const endsAt = ref(0)
const now = ref(0)
let tick: ReturnType<typeof setInterval> | null = null

function restart() {
  now.value = Date.now()
  endsAt.value = now.value + props.remainingMillis
}

const left = computed(() => Math.max(0, endsAt.value - now.value))
const seconds = computed(() => Math.ceil(left.value / 1000))
const share = computed(() => Math.min(1, left.value / Math.max(1, props.totalSeconds * 1000)))

watch(() => props.remainingMillis, restart)

onMounted(() => {
  restart()
  tick = setInterval(() => { now.value = Date.now() }, TICK_MS)
})

onBeforeUnmount(() => {
  if (tick) clearInterval(tick)
})
</script>

<template>
  <div class="flex items-center gap-4" data-testid="live-countdown">
    <span class="text-4xl font-bold tabular-nums w-16 text-center" data-testid="live-countdown-seconds">{{ seconds }}</span>
    <div class="flex-1 h-3 rounded-full bg-bg-light-accent dark:bg-bg-dark-accent overflow-hidden">
      <div class="h-full bg-primary transition-[width] duration-200" :style="{ width: `${share * 100}%` }"/>
    </div>
  </div>
</template>

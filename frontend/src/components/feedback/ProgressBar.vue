/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'

/**
 * How far something has come, as a bar. The width follows `value` against `max`, clamped to the bar; with a `max`
 * of nothing or below, any value fills it. A `label` names what it measures for screen readers.
 */
const props = withDefaults(defineProps<{
  value: number
  max?: number
  variant?: 'primary' | 'secondary' | 'success' | 'error' | 'info'
  /** The bar's height: the standard one, or a thin one for a line in a table. */
  size?: 'md' | 'sm'
  label?: string
}>(), {max: 100, variant: 'primary', size: 'md', label: undefined})

const percent = computed(() => {
  if (props.max <= 0) return props.value > 0 ? 100 : 0
  return Math.min(100, Math.max(0, props.value / props.max * 100))
})
</script>

<template>
  <div :class="size === 'sm' ? 'h-1.5' : 'h-3'" class="w-full rounded-full bg-bg-light-accent dark:bg-bg-dark-accent overflow-hidden"
       role="progressbar" :aria-valuenow="Math.round(percent)" aria-valuemin="0" aria-valuemax="100" :aria-label="label">
    <div
        :class="{
        'bg-primary': variant === 'primary',
        'bg-secondary': variant === 'secondary',
        'bg-success': variant === 'success',
        'bg-error': variant === 'error',
        'bg-info': variant === 'info',
      }"
        :style="{ width: `${percent}%` }"
        class="h-full rounded-full transition-all duration-300"
    />
  </div>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {RouterLink, type RouteLocationRaw} from 'vue-router'
import type {CalendarBar} from '@/api/generated/schema'
import {useContrastingText} from '@/composables/useContrastingText'

/**
 * One request line as a bar on the calendar, coloured by its status. The letters take the colour the
 * badges use, white or near-black by what the bar's background paints, so they stay readable on every
 * status and in both themes.
 */
const props = defineProps<{
  bar: CalendarBar
  label: string
  /** The request the bar opens, or nothing where the reader may not open it. */
  to?: RouteLocationRaw
}>()

const BAR_CLASS: Record<string, string> = {
  REQUESTED: 'border-2 border-primary bg-(--bg)',
  APPROVED: 'bg-primary/60',
  LENT: 'bg-primary',
  RETURNED: 'bg-bg-light-accent dark:bg-bg-dark-accent',
  DECLINED: 'bg-bg-light-accent dark:bg-bg-dark-accent line-through',
  CLOSED: 'bg-bg-light-accent dark:bg-bg-dark-accent',
}

const el = ref<HTMLElement | null>(null)
const barClass = computed(() => props.bar.overdue ? 'bg-error' : BAR_CLASS[props.bar.status])
const textColor = useContrastingText(el, () => barClass.value)
</script>

<template>
  <div ref="el" class="z-10 min-w-0 rounded-theme text-xs leading-6" :class="barClass"
       :style="textColor ? {color: textColor} : undefined" data-testid="lending-calendar-bar">
    <component :is="to ? RouterLink : 'span'" :to="to" :title="label" :aria-label="label"
               class="row-link block truncate px-1 text-inherit no-underline hover:no-underline">
      {{ bar.partner }} · {{ bar.quantity }}
    </component>
  </div>
</template>

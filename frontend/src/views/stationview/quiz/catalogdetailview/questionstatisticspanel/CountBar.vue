/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'

/** One labelled bar of a statistic: how often something happened out of a total, with the count beside it. */
const props = defineProps<{
  label: string
  count: number
  total: number
  /** The bar's colour class. */
  colour: string
  /** Marks the row, for an option nobody picked or a mark of that kind. */
  marked?: boolean
}>()

const width = computed(() => (props.total > 0 ? Math.round((props.count / props.total) * 100) : 0))
</script>

<template>
  <div class="grid grid-cols-[minmax(0,1fr)_6rem_2.5rem] items-center gap-2 text-sm" :class="marked ? 'text-error' : ''">
    <span class="truncate" :title="label">{{ label }}</span>
    <span class="h-2 overflow-hidden rounded-full bg-(--border)">
      <span class="block h-full" :class="colour" :style="{ width: `${width}%` }" />
    </span>
    <span class="text-right tabular-nums">{{ count }}</span>
  </div>
</template>

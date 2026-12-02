/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
/**
 * The numbered circle that marks a place on a picture. A selected place stands out in the secondary
 * colour, so it can be found again after it was picked in the list.
 */
defineProps<{
  number: number
  selected?: boolean
}>()
</script>

<template>
  <span
      :class="selected ? 'bg-secondary-accent ring-4 ring-secondary/50' : 'bg-primary'"
      class="flex h-7 w-7 items-center justify-center rounded-full border-2 border-white text-xs font-bold text-white shadow-md"
  >{{ number }}</span>
</template>

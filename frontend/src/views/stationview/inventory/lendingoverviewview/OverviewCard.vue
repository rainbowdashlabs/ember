/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
/**
 * One entry of an overview block drawn as a card of its own, framed and lit up on hover. An overdue
 * entry carries the error colour in its text and frame.
 */
defineProps<{
  overdue?: boolean
}>()

defineSlots<{
  default(): unknown
}>()
</script>

<template>
  <li class="rounded-theme border bg-(--bg) p-3 transition-colors hover:border-primary"
      :class="overdue ? 'border-error text-error' : 'border-(--border)'">
    <slot/>
  </li>
</template>

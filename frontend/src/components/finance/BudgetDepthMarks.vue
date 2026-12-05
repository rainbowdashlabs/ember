/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
/**
 * The tinted blocks in front of a budget part, one per level it sits below, darker the deeper, so the plan and the
 * plan against actual table mark parts alike.
 */
defineProps<{
  /** How many budgets the part sits below. */
  depth: number
}>()

/** The tints of the blocks, one per level, darker the deeper; deeper levels start over. */
const LEVEL_TINTS = ['bg-primary/15', 'bg-primary/30', 'bg-primary/45']
</script>

<template>
  <span v-for="level in depth" :key="level" class="w-3 shrink-0 rounded-sm" :class="LEVEL_TINTS[(level - 1) % LEVEL_TINTS.length]"
        data-testid="finance-budget-indent"/>
</template>

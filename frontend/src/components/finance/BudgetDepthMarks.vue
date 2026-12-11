/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
/**
 * The tinted strips in front of a budget part, one per level it sits below, darker the deeper, so the plan and the
 * plan against actual table mark parts alike. They take the whole height of the cell and have no gaps, so the parts
 * of one budget read as one block down the table. The cell is positioned (`relative`) and indents its content with
 * {@link depthIndent}.
 */
defineProps<{
  /** How many budgets the part sits below. */
  depth: number
}>()

/** The tints of the blocks, one per level, darker the deeper; deeper levels start over. */
const LEVEL_TINTS = ['bg-primary/15', 'bg-primary/30', 'bg-primary/45']
</script>

<template>
  <span v-if="depth > 0" class="absolute inset-y-0 left-0 flex" aria-hidden="true">
    <span v-for="level in depth" :key="level" class="w-3" :class="LEVEL_TINTS[(level - 1) % LEVEL_TINTS.length]"
          data-testid="finance-budget-indent"/>
  </span>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import Td from '@/components/table/Td.vue'
import type {SideDeviation} from './budgetDeviation'
import {formatCents} from './money'

/**
 * The three cells of one side in the plan against actual table: the planned amount, the actual amount and the
 * deviation, the deviation green with a plus where it went better than planned and red with a minus where it went
 * worse. A side with nothing planned and nothing taken stays empty; a withheld use leaves the actual amount and the
 * deviation empty.
 */
defineProps<{
  side: SideDeviation
  /** What the cells answer to in a test, each with its column added. */
  testId: string
}>()
</script>

<template>
  <template v-if="side.planned > 0 || (side.actual ?? 0) !== 0">
    <Td align="right" muted class="font-mono whitespace-nowrap" :data-testid="`${testId}-planned`">{{ formatCents(side.planned) }}</Td>
    <Td align="right" class="font-mono whitespace-nowrap" :data-testid="`${testId}-actual`">
      <template v-if="side.actual !== null">{{ formatCents(side.actual) }}</template>
    </Td>
    <Td align="right" class="font-mono font-semibold whitespace-nowrap" :class="(side.deviation ?? 0) < 0 ? 'text-error' : 'text-success'"
        :data-testid="`${testId}-deviation`">
      <template v-if="side.deviation !== null && side.deviation !== 0">{{ side.deviation > 0 ? '+' : '-' }}{{ formatCents(Math.abs(side.deviation)) }}</template>
    </Td>
  </template>
  <template v-else>
    <Td/>
    <Td/>
    <Td/>
  </template>
</template>

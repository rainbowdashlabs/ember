/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import Td from '@/components/table/Td.vue'
import {balanceOf} from './budgets'
import {formatCents} from './money'

/**
 * The three amount cells of a budget plan row: the spending in red with a minus, the income in green with a plus,
 * each left empty where nothing is planned, and the balance where both are planned: income less spending, red with a
 * minus where the station carries the difference, green with a plus where some is left.
 */
const props = defineProps<{
  /** The spending planned, in cents. */
  spending: number
  /** The income expected, in cents. */
  income: number
  /** What the cells answer to in a test, each with its column added. */
  testId: string
}>()

const balance = computed(() => balanceOf({spending: props.spending, income: props.income}))
const showsBalance = computed(() => props.spending > 0 && props.income > 0)
</script>

<template>
  <Td align="right" class="font-mono whitespace-nowrap text-error" :data-testid="`${testId}-spending`">
    <template v-if="spending > 0">-{{ formatCents(spending) }}</template>
  </Td>
  <Td align="right" class="font-mono whitespace-nowrap text-success" :data-testid="`${testId}-income`">
    <template v-if="income > 0">+{{ formatCents(income) }}</template>
  </Td>
  <Td align="right" class="font-mono font-semibold whitespace-nowrap" :class="balance < 0 ? 'text-error' : 'text-success'"
      :data-testid="`${testId}-balance`">
    <template v-if="showsBalance">{{ balance < 0 ? '-' : '+' }}{{ formatCents(Math.abs(balance)) }}</template>
  </Td>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import ProgressBar from '@/components/feedback/ProgressBar.vue'
import type {BudgetUsageLine} from './budgets'
import {formatCents} from './money'

/**
 * How far one side of a budget has come, as a bar: spending in the primary colour turning red once more went out
 * or is ordered than planned, income in green. Above it stand the side's name and what was spent or came in of the
 * plan, and below it what is ordered against it and not paid yet.
 */
const props = defineProps<{
  line: BudgetUsageLine
  testId: string
}>()

const {t} = useI18n()
const variant = computed(() => {
  if (props.line.warning) return 'error'
  return props.line.side === 'income' ? 'success' : 'primary'
})
</script>

<template>
  <div class="min-w-36 space-y-0.5" :data-testid="testId">
    <div class="flex items-baseline justify-between gap-2 text-xs">
      <span class="text-(--text-muted)">{{ t(`finance.budgets.side.${line.side}`) }}</span>
      <span class="font-mono whitespace-nowrap" :class="line.warning ? 'font-semibold text-error' : ''" :data-testid="`${testId}-amounts`">
        {{ formatCents(line.used) }} / {{ formatCents(line.planned) }}
      </span>
    </div>
    <ProgressBar :value="line.used" :max="line.planned" :variant="variant" size="sm" :label="line.text"/>
    <p v-if="line.ordered > 0" class="text-xs text-(--text-muted)" :data-testid="`${testId}-ordered`">
      {{ t('finance.budgets.ordered', {amount: formatCents(line.ordered)}) }}
    </p>
  </div>
</template>

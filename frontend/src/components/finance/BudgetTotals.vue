/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import {formatCents} from './money'
import type {BudgetTotals} from './budgets'

/** What the budgets running today set aside, the top-level ones only, by money coming in and going out. */
defineProps<{
  totals: BudgetTotals
}>()

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="space-y-1" data-testid="finance-budget-totals">
    <p class="font-semibold">{{ t('finance.budgets.totals') }}</p>
    <div class="flex justify-between gap-3">
      <span>{{ t('finance.budgets.totalIncome') }}</span>
      <span class="font-mono" data-testid="finance-budget-total-income">{{ formatCents(totals.income) }}</span>
    </div>
    <div class="flex justify-between gap-3">
      <span>{{ t('finance.budgets.totalExpense') }}</span>
      <span class="font-mono" data-testid="finance-budget-total-expense">{{ formatCents(totals.expense) }}</span>
    </div>
  </NeutralContainer>
</template>

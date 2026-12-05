/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {formatCents} from '@/components/finance/money'
import {budgetUsage, ownBudgetName} from '@/components/finance/budgets'
import BudgetProgress from '@/components/finance/BudgetProgress.vue'
import {formatDate, shiftIsoDate} from '@/util/format'
import type {FinanceOverviewBudget} from '@/api/generated/schema'

/**
 * The budgets of the financial year running today at the top of what the reader sees, the parts they own below a
 * budget they do not see included, each with its spending in red with a minus, its income in green with a plus,
 * the account and the year's days, and a bar per side with what was spent and what came in, overspending in red. The use is left out where the reader may
 * not see it. A link leads to the whole budget plan.
 */
defineProps<{
  budgets: readonly FinanceOverviewBudget[]
}>()

const {t} = useI18n()

function usageOf(budget: FinanceOverviewBudget) {
  return budgetUsage(budget.spending, budget.income, t)
}
</script>

<template>
  <section class="space-y-2" data-testid="finance-overview-budgets">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <SubHeader>{{ t('finance.overview.budgets') }}</SubHeader>
      <AppLink href="/station/finance/budgets" :icon="['fas', 'arrow-right']">{{ t('finance.overview.toBudgets') }}</AppLink>
    </div>
    <div class="grid gap-3 sm:grid-cols-2">
      <NeutralContainer v-for="budget in budgets" :key="budget.id" class="space-y-1" :data-testid="`finance-overview-budget-${budget.id}`">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <span class="font-semibold">{{ budget.categoryName }}<template v-if="ownBudgetName(budget.name, budget.categoryName)">, {{ budget.name }}</template></span>
          <span class="space-x-2 font-mono">
            <span v-if="budget.spending.plannedCents > 0" class="text-error">-{{ formatCents(budget.spending.plannedCents) }}</span>
            <span v-if="budget.income.plannedCents > 0" class="text-success">+{{ formatCents(budget.income.plannedCents) }}</span>
          </span>
        </div>
        <MutedText tag="p" size="sm">
          {{ budget.accountName ?? t('finance.budgets.allAccounts') }}, {{ t('stationPages.cells.financePeriod', {first: formatDate(budget.yearStart), last: formatDate(shiftIsoDate(budget.yearEnd, -1))}) }}
        </MutedText>
        <BudgetProgress v-for="line in usageOf(budget)" :key="line.side" :line="line" :test-id="`finance-overview-budget-usage-${line.side}-${budget.id}`"/>
      </NeutralContainer>
    </div>
  </section>
</template>

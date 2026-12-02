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
import {budgetUsage} from '@/components/finance/budgets'
import {formatDate, shiftIsoDate} from '@/util/format'
import type {FinanceOverviewBudget} from '@/api/generated/schema'

/**
 * The running budgets at the top of what the reader sees, the parts they own below a budget they do not
 * see included, each with its amount and its use in the current period: what an expense budget used and
 * has left, an overspent one marked as a warning, or what an income budget took in and has open. The use
 * is left out where the reader may not see it. A link leads to the whole budget plan.
 */
defineProps<{
  budgets: readonly FinanceOverviewBudget[]
}>()

const {t} = useI18n()

function usageOf(budget: FinanceOverviewBudget) {
  return budgetUsage(budget.usedCents, budget.leftCents, budget.takesIncome, t)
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
          <span class="font-semibold">{{ budget.categoryName }}<template v-if="budget.name">, {{ budget.name }}</template></span>
          <span class="font-mono">{{ formatCents(budget.amountCents) }}</span>
        </div>
        <MutedText tag="p" size="sm">
          {{ budget.accountName ?? t('finance.budgets.stationWide') }}, {{ t('finance.budgets.currentPeriod', {first: formatDate(budget.periodStart), last: formatDate(shiftIsoDate(budget.periodEnd, -1))}) }}
        </MutedText>
        <p v-if="usageOf(budget)" class="text-sm" :class="usageOf(budget)?.warning ? 'font-semibold text-error' : 'text-(--text-muted)'"
           :data-testid="`finance-overview-budget-usage-${budget.id}`">
          {{ usageOf(budget)?.text }}
        </p>
      </NeutralContainer>
    </div>
  </section>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import THead from '@/components/table/THead.vue'
import Th from '@/components/table/Th.vue'
import Td from '@/components/table/Td.vue'
import TRow from '@/components/table/TRow.vue'
import type {BudgetView, FinanceCategory} from '@/api/generated/schema'
import BudgetDeviationCells from './BudgetDeviationCells.vue'
import BudgetDepthMarks from './BudgetDepthMarks.vue'
import {deviationRows, deviationTotals} from './budgetDeviation'
import {budgetTree, ownBudgetName} from './budgets'

/**
 * The budgets of one financial year set the plan against what actually happened: per side what was planned, what was
 * spent or came in, the parts' bookings included, and the deviation, green where it went better than planned and red
 * where it went worse. Parts stand below their budget, marked by a tinted block per level as in the plan. The year's
 * sums stand at the bottom.
 */
const props = defineProps<{
  /** The budgets of the year. */
  budgets: readonly BudgetView[]
  categories: readonly FinanceCategory[]
  /** The year's name, for the hint while nothing is planned. */
  yearLabel: string
}>()

/** The three columns of each side, once for the spending and once for the income. */
const DEVIATION_COLUMNS = ['planned', 'actual', 'deviation', 'planned', 'actual', 'deviation'] as const

const {t} = useI18n()
const rows = computed(() => deviationRows(budgetTree(props.budgets)))
const totals = computed(() => deviationTotals(rows.value))

function categoryOf(view: BudgetView): string {
  return props.categories.find(candidate => candidate.id === view.budget.categoryId)?.name ?? t('finance.budgets.unknownCategory')
}
</script>

<template>
  <EmptyState v-if="rows.length === 0" :message="t('finance.budgets.noneInYear', {year: yearLabel})"/>
  <NeutralContainer v-else class="overflow-x-auto p-0!" data-testid="finance-budget-deviation">
    <table class="w-full text-sm">
      <thead>
        <THead>
          <Th rowspan="2">{{ t('finance.budgets.column.budget') }}</Th>
          <Th colspan="3" align="center">{{ t('finance.budgets.column.spending') }}</Th>
          <Th colspan="3" align="center">{{ t('finance.budgets.column.income') }}</Th>
        </THead>
        <THead>
          <Th v-for="(column, index) in DEVIATION_COLUMNS" :key="index" align="right">
            {{ t(`finance.budgets.deviation.${column}`) }}
          </Th>
        </THead>
      </thead>
      <tbody>
        <TRow v-for="row in rows" :key="row.node.view.budget.id" :data-testid="`finance-budget-deviation-${row.node.view.budget.id}`">
          <Td>
            <div class="flex items-stretch gap-1">
              <BudgetDepthMarks :depth="row.depth"/>
              <div class="flex flex-wrap items-center gap-x-2" :class="row.depth > 0 ? 'pl-1' : ''">
                <span class="font-semibold">{{ categoryOf(row.node.view) }}</span>
                <span v-if="ownBudgetName(row.node.view.budget.name, categoryOf(row.node.view))">{{ row.node.view.budget.name }}</span>
              </div>
            </div>
          </Td>
          <BudgetDeviationCells :side="row.spending" :test-id="`finance-budget-deviation-${row.node.view.budget.id}-spending`"/>
          <BudgetDeviationCells :side="row.income" :test-id="`finance-budget-deviation-${row.node.view.budget.id}-income`"/>
        </TRow>
      </tbody>
      <tfoot class="border-t-2 border-(--border)">
        <TRow class="font-semibold" data-testid="finance-budget-deviation-totals">
          <Td>{{ t('finance.budgets.totals') }}</Td>
          <BudgetDeviationCells :side="totals.spending" test-id="finance-budget-deviation-total-spending"/>
          <BudgetDeviationCells :side="totals.income" test-id="finance-budget-deviation-total-income"/>
        </TRow>
      </tfoot>
    </table>
  </NeutralContainer>
</template>

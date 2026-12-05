/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import THead from '@/components/table/THead.vue'
import Th from '@/components/table/Th.vue'
import Td from '@/components/table/Td.vue'
import type {BudgetView, FinanceCategory} from '@/api/generated/schema'
import type {AudienceChoices} from './audienceChoices'
import BudgetRow from './BudgetRow.vue'
import {formatCents} from './money'
import type {BudgetNode, BudgetTotals} from './budgets'

/**
 * Budgets as one compact table, each followed by its parts, and below them, where given, what the
 * running top-level budgets set aside by money coming in and going out.
 */
defineProps<{
  nodes: readonly BudgetNode[]
  categories: readonly FinanceCategory[]
  choices: AudienceChoices
  today: string
  totals?: BudgetTotals
}>()

const emit = defineEmits<{
  edit: [view: BudgetView]
  addPart: [view: BudgetView]
  remove: [view: BudgetView]
}>()

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="overflow-x-auto p-0!">
    <table class="w-full text-sm">
      <thead>
        <THead>
          <Th>{{ t('finance.budgets.column.budget') }}</Th>
          <Th>{{ t('finance.budgets.column.account') }}</Th>
          <Th>{{ t('finance.budgets.column.runs') }}</Th>
          <Th align="right">{{ t('finance.budgets.column.amount') }}</Th>
          <Th>{{ t('finance.budgets.column.state') }}</Th>
          <Th/>
        </THead>
      </thead>
      <tbody>
        <BudgetRow v-for="node in nodes" :key="node.view.budget.id" :node="node" :categories="categories" :choices="choices" :today="today"
                   @edit="view => emit('edit', view)" @add-part="view => emit('addPart', view)" @remove="view => emit('remove', view)"/>
      </tbody>
      <tfoot v-if="totals" class="border-t-2 border-(--border)" data-testid="finance-budget-totals">
        <tr>
          <Td colspan="6" muted class="pb-0 text-xs">{{ t('finance.budgets.totals') }}</Td>
        </tr>
        <tr class="font-semibold">
          <Td colspan="3">{{ t('finance.budgets.totalIncome') }}</Td>
          <Td align="right" class="font-mono whitespace-nowrap text-success" data-testid="finance-budget-total-income">+{{ formatCents(totals.income) }}</Td>
          <Td colspan="2"/>
        </tr>
        <tr class="font-semibold">
          <Td colspan="3">{{ t('finance.budgets.totalExpense') }}</Td>
          <Td align="right" class="font-mono whitespace-nowrap text-error" data-testid="finance-budget-total-expense">-{{ formatCents(totals.expense) }}</Td>
          <Td colspan="2"/>
        </tr>
      </tfoot>
    </table>
  </NeutralContainer>
</template>

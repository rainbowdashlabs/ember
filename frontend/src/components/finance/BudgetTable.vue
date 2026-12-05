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
import TRow from '@/components/table/TRow.vue'
import type {BudgetView, FinanceCategory} from '@/api/generated/schema'
import type {AudienceChoices} from './audienceChoices'
import BudgetAmounts from './BudgetAmounts.vue'
import BudgetRow from './BudgetRow.vue'
import type {BudgetNode, BudgetTotals} from './budgets'

/**
 * Budgets as one compact table, each followed by its parts, and below them, where given, what the top-level
 * budgets plan together: the spending, the income and what the station carries itself.
 */
defineProps<{
  nodes: readonly BudgetNode[]
  categories: readonly FinanceCategory[]
  choices: AudienceChoices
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
          <Th align="right">{{ t('finance.budgets.column.spending') }}</Th>
          <Th align="right">{{ t('finance.budgets.column.income') }}</Th>
          <Th align="right">{{ t('finance.budgets.column.balance') }}</Th>
          <Th>{{ t('finance.budgets.column.state') }}</Th>
          <Th/>
        </THead>
      </thead>
      <tbody>
        <BudgetRow v-for="node in nodes" :key="node.view.budget.id" :node="node" :categories="categories" :choices="choices"
                   @edit="view => emit('edit', view)" @add-part="view => emit('addPart', view)" @remove="view => emit('remove', view)"/>
      </tbody>
      <tfoot v-if="totals" class="border-t-2 border-(--border)" data-testid="finance-budget-totals">
        <TRow class="font-semibold">
          <Td colspan="2">{{ t('finance.budgets.totals') }}</Td>
          <BudgetAmounts :spending="totals.spending" :income="totals.income" test-id="finance-budget-total"/>
          <Td colspan="2"/>
        </TRow>
      </tfoot>
    </table>
  </NeutralContainer>
</template>

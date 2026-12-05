/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import EmptyState from '@/components/feedback/EmptyState.vue'
import type {BudgetView, FinanceCategory} from '@/api/generated/schema'
import type {AudienceChoices} from './audienceChoices'
import BudgetTable from './BudgetTable.vue'
import {budgetTree, planTotals} from './budgets'

/**
 * The budget plan of one financial year: every budget with its parts, and at the bottom what the top-level budgets
 * plan together. Each row offers what its budget lets the reader do; whoever shows the tree handles the actions.
 */
const props = defineProps<{
  /** The budgets of the year. */
  budgets: readonly BudgetView[]
  categories: readonly FinanceCategory[]
  choices: AudienceChoices
  /** The year's name, for the hint while nothing is planned. */
  yearLabel: string
}>()

const emit = defineEmits<{
  edit: [view: BudgetView]
  addPart: [view: BudgetView]
  remove: [view: BudgetView]
}>()

const {t} = useI18n()
const tree = computed(() => budgetTree(props.budgets))
const totals = computed(() => planTotals(tree.value))
</script>

<template>
  <EmptyState v-if="tree.length === 0" :message="t('finance.budgets.noneInYear', {year: yearLabel})" data-testid="finance-budget-none"/>
  <BudgetTable v-else :nodes="tree" :categories="categories" :choices="choices" :totals="totals"
               @edit="view => emit('edit', view)" @add-part="view => emit('addPart', view)" @remove="view => emit('remove', view)"/>
</template>

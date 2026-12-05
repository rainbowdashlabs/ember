/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import TRow from '@/components/table/TRow.vue'
import Td from '@/components/table/Td.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import {CategoryDirection, type BudgetView, type FinanceCategory} from '@/api/generated/schema'
import {audienceWords, namesSomebody, toRestriction} from '@/components/input/restriction'
import type {AudienceChoices} from './audienceChoices'
import BudgetRow from './BudgetRow.vue'
import {budgetPeriodText, budgetSchedule, budgetUsage, type BudgetNode} from './budgets'
import {formatCents} from './money'

/**
 * One budget as a row of the budget plan, followed by the rows of its parts, each indented one step
 * further: the category and the name with its owners, the account, how it runs and which period runs
 * today, the amount, and where it stands. The amount of an income budget is green with a plus, any other
 * red with a minus, since a category taking money both ways budgets what it pays out. A budget split into parts shows how much of it the running
 * parts take and how much is left, and warns where they take more than there is. A running budget shows
 * how much its bookings used in the current period and how much is left, with an overspent expense
 * budget marked as a warning; an income budget shows what came in and what is still open instead. The
 * use is left out where the server withholds it: from a reader of no account while budgets stay with
 * account readers, and on a budget kept for an account they do not read. Each row offers what its reader
 * may do with it: to change and delete it where the budget allows it, to split a part off where they may
 * split it.
 */
const props = withDefaults(defineProps<{
  node: BudgetNode
  categories: readonly FinanceCategory[]
  /** The groups and tags the owners are named by. */
  choices: AudienceChoices
  /** The day the periods are judged on, as an ISO date. */
  today: string
  /** How many budgets this one is a part of, which sets how far it is indented. */
  depth?: number
}>(), {depth: 0})

const emit = defineEmits<{
  edit: [view: BudgetView]
  addPart: [view: BudgetView]
  remove: [view: BudgetView]
}>()

const {t} = useI18n()
const budget = computed(() => props.node.view.budget)
const category = computed(() => props.categories.find(candidate => candidate.id === budget.value.categoryId))
const takesIncome = computed(() => category.value?.direction === CategoryDirection.INCOME)
const overdrawn = computed(() => props.node.view.freeCents < 0)
const usage = computed(() => props.node.view.period
  ? budgetUsage(props.node.view.usedCents, props.node.view.leftCents, takesIncome.value, t)
  : null)
const owners = computed(() => namesSomebody(toRestriction(props.node.view.owners))
  ? audienceWords(props.node.view.owners, props.choices.groups, props.choices.tags, t)
  : '')
const indent = computed(() => ({paddingLeft: `${props.depth * 1.25}rem`}))
</script>

<template>
  <TRow :data-testid="`finance-budget-${budget.id}`" class="align-top">
    <Td>
      <div :style="indent">
        <div class="min-w-0" :class="depth > 0 ? 'border-l-2 border-(--border) pl-2' : ''">
          <div class="flex flex-wrap items-center gap-x-2 gap-y-1">
            <span class="font-semibold">{{ category?.name ?? t('finance.budgets.unknownCategory') }}</span>
            <span v-if="budget.name">{{ budget.name }}</span>
          </div>
          <p v-if="owners" class="text-xs text-(--text-muted)" :data-testid="`finance-budget-owners-${budget.id}`">
            {{ t('finance.budgets.ownersLine', {owners}) }}
          </p>
        </div>
      </div>
    </Td>
    <Td muted class="text-sm">
      {{ budget.accountId === null ? t('finance.budgets.stationWide') : node.view.accountName ?? t('finance.budgets.someAccount') }}
    </Td>
    <Td class="text-sm">
      <div>{{ budgetSchedule(budget, t) }}</div>
      <div class="text-xs text-(--text-muted)" :data-testid="`finance-budget-period-${budget.id}`">{{ budgetPeriodText(node.view, today, t) }}</div>
    </Td>
    <Td align="right" class="font-mono font-semibold whitespace-nowrap" :class="takesIncome ? 'text-success' : 'text-error'"
        :data-testid="`finance-budget-amount-${budget.id}`">
      {{ takesIncome ? '+' : '-' }}{{ formatCents(budget.amountCents) }}
    </Td>
    <Td class="text-sm">
      <div v-if="usage" :class="usage.warning ? 'font-semibold text-error' : 'text-(--text-muted)'" :data-testid="`finance-budget-usage-${budget.id}`">
        {{ usage.text }}
      </div>
      <div v-if="node.parts.length > 0" :class="overdrawn ? 'font-semibold text-error' : 'text-(--text-muted)'"
           :data-testid="`finance-budget-split-${budget.id}`">
        {{ t('finance.budgets.split', {reserved: formatCents(node.view.reservedCents), free: formatCents(node.view.freeCents)}) }}
      </div>
    </Td>
    <Td align="right">
      <div class="flex justify-end gap-1">
        <IconButton v-if="node.view.mayChange" :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-budget-edit-${budget.id}`"
                    @click="emit('edit', node.view)"/>
        <IconButton v-if="node.view.maySplit" :icon="['fas', 'code-branch']" :label="t('finance.budgets.addPart')"
                    :data-testid="`finance-budget-part-${budget.id}`" @click="emit('addPart', node.view)"/>
        <DeleteButton v-if="node.view.mayChange" :label="t('common.delete')" :data-testid="`finance-budget-remove-${budget.id}`"
                      @click="emit('remove', node.view)"/>
      </div>
    </Td>
  </TRow>
  <BudgetRow v-for="part in node.parts" :key="part.view.budget.id" :node="part" :categories="categories"
             :choices="choices" :today="today" :depth="depth + 1"
             @edit="view => emit('edit', view)" @add-part="view => emit('addPart', view)" @remove="view => emit('remove', view)"/>
</template>

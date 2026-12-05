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
import type {BudgetView, FinanceCategory} from '@/api/generated/schema'
import {audienceWords, namesSomebody, toRestriction} from '@/components/input/restriction'
import type {AudienceChoices} from './audienceChoices'
import BudgetAmounts from './BudgetAmounts.vue'
import BudgetProgress from './BudgetProgress.vue'
import BudgetRow from './BudgetRow.vue'
import {budgetUsage, ownBudgetName, type BudgetNode} from './budgets'
import {formatCents} from './money'

/**
 * One budget as a row of the budget plan, followed by the rows of its parts, each marked by one more tinted block
 * in front for every level it sits below: the category and its own name where that adds something, its owners,
 * the account, the spending planned in red with a minus, the income expected in green with a plus, their balance,
 * and where it stands: a bar per side with what was spent or came in of the plan, the bookings of its parts
 * included, spending beyond the plan in red. Only where its parts plan more than the budget does a warning line
 * appear. The use is left out where the server withholds it:
 * from a reader of no account while budgets stay with account readers, and on a budget kept for an account they do
 * not read. Each row offers what its reader may do with it: to change and delete it where the budget allows it, to
 * split a part off where they may split it.
 */
const props = withDefaults(defineProps<{
  node: BudgetNode
  categories: readonly FinanceCategory[]
  /** The groups and tags the owners are named by. */
  choices: AudienceChoices
  /** How many budgets this one is a part of, which sets how far it is indented. */
  depth?: number
}>(), {depth: 0})

const emit = defineEmits<{
  edit: [view: BudgetView]
  addPart: [view: BudgetView]
  remove: [view: BudgetView]
}>()

/** The tints of the blocks marking how deep a part sits, one per level, darker the deeper. */
const LEVEL_TINTS = ['bg-primary/15', 'bg-primary/30', 'bg-primary/45']

const {t} = useI18n()
const budget = computed(() => props.node.view.budget)
const category = computed(() => props.categories.find(candidate => candidate.id === budget.value.categoryId))
const usage = computed(() => budgetUsage(props.node.view.spending, props.node.view.income, t))
const overplanned = computed(() => [
  {side: 'spending', over: -props.node.view.spending.freeCents},
  {side: 'income', over: -props.node.view.income.freeCents},
].filter(split => split.over > 0))
const owners = computed(() => namesSomebody(toRestriction(props.node.view.owners))
  ? audienceWords(props.node.view.owners, props.choices.groups, props.choices.tags, t)
  : '')
const ownName = computed(() => ownBudgetName(budget.value.name, category.value?.name))
</script>

<template>
  <TRow :data-testid="`finance-budget-${budget.id}`" class="align-top">
    <Td>
      <div class="flex items-stretch gap-1">
        <span v-for="level in depth" :key="level" class="w-3 shrink-0 rounded-sm" :class="LEVEL_TINTS[(level - 1) % LEVEL_TINTS.length]"
              data-testid="finance-budget-indent"/>
        <div class="min-w-0" :class="depth > 0 ? 'pl-1' : ''">
          <div class="flex flex-wrap items-center gap-x-2 gap-y-1">
            <span class="font-semibold">{{ category?.name ?? t('finance.budgets.unknownCategory') }}</span>
            <span v-if="ownName" :data-testid="`finance-budget-name-${budget.id}`">{{ ownName }}</span>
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
    <BudgetAmounts :spending="budget.spendingCents" :income="budget.incomeCents" :test-id="`finance-budget-amount-${budget.id}`"/>
    <Td class="text-sm">
      <div class="space-y-1.5">
        <BudgetProgress v-for="line in usage" :key="line.side" :line="line" :test-id="`finance-budget-usage-${line.side}-${budget.id}`"/>
        <p v-for="split in overplanned" :key="split.side" class="text-xs font-semibold text-error"
           :data-testid="`finance-budget-overplanned-${split.side}-${budget.id}`">
          {{ t(`finance.budgets.overplanned.${split.side}`, {amount: formatCents(split.over)}) }}
        </p>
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
             :choices="choices" :depth="depth + 1"
             @edit="view => emit('edit', view)" @add-part="view => emit('addPart', view)" @remove="view => emit('remove', view)"/>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedText from '@/components/typography/MutedText.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import {CategoryDirection, type BudgetView, type FinanceCategory} from '@/api/generated/schema'
import {audienceWords, namesSomebody, toRestriction} from '@/components/input/restriction'
import type {AudienceChoices} from '@/components/input/audienceChoices'
import CategoryDirectionBadge from './CategoryDirectionBadge.vue'
import BudgetCard from './BudgetCard.vue'
import {budgetPeriodText, budgetSchedule, budgetUsage, type BudgetNode} from './budgets'
import {formatCents} from './money'

/**
 * One budget with its parts indented below it, each again a card of its own: the category and the
 * name, the account, the amount, how it runs and which period runs today. A budget split into parts
 * shows how much of it the running parts take and how much is left, and warns where they take more
 * than there is. A running budget shows how much its bookings used in the current period and how much
 * is left, with an overspent expense budget marked as a warning; an income budget shows what came in
 * and what is still open instead. The use is left out where the server withholds it: from a reader of
 * no account while budgets stay with account readers, and on a budget kept for an account they do not read. Each card offers what its reader may do with it: to change and delete it where the
 * budget allows it, to split a part off where they may split it. Its owners show
 * where the reader sees them.
 */
const props = defineProps<{
  node: BudgetNode
  categories: readonly FinanceCategory[]
  /** The groups and tags the owners are named by. */
  choices: AudienceChoices
  /** The day the periods are judged on, as an ISO date. */
  today: string
}>()

const emit = defineEmits<{
  edit: [view: BudgetView]
  addPart: [view: BudgetView]
  remove: [view: BudgetView]
}>()

const {t} = useI18n()
const budget = computed(() => props.node.view.budget)
const category = computed(() => props.categories.find(candidate => candidate.id === budget.value.categoryId))
const overdrawn = computed(() => props.node.view.freeCents < 0)
const usage = computed(() => props.node.view.period
  ? budgetUsage(props.node.view.usedCents, props.node.view.leftCents, category.value?.direction === CategoryDirection.INCOME, t)
  : null)
const owners = computed(() => namesSomebody(toRestriction(props.node.view.owners))
  ? audienceWords(props.node.view.owners, props.choices.groups, props.choices.tags, t)
  : '')
</script>

<template>
  <div class="space-y-2">
    <NeutralContainer class="space-y-1" :data-testid="`finance-budget-${budget.id}`">
      <div class="flex flex-wrap items-start justify-between gap-2">
        <div class="flex min-w-0 flex-wrap items-center gap-2">
          <span class="font-semibold">{{ category?.name ?? t('finance.budgets.unknownCategory') }}</span>
          <span v-if="budget.name">{{ budget.name }}</span>
          <CategoryDirectionBadge v-if="category" :direction="category.direction"/>
        </div>
        <div class="flex items-center gap-1">
          <span class="px-2 font-mono font-semibold">{{ formatCents(budget.amountCents) }}</span>
          <IconButton v-if="node.view.mayChange" :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-budget-edit-${budget.id}`"
                      @click="emit('edit', node.view)"/>
          <IconButton v-if="node.view.maySplit" :icon="['fas', 'code-branch']" :label="t('finance.budgets.addPart')"
                      :data-testid="`finance-budget-part-${budget.id}`" @click="emit('addPart', node.view)"/>
          <DeleteButton v-if="node.view.mayChange" :label="t('common.delete')" :data-testid="`finance-budget-remove-${budget.id}`"
                        @click="emit('remove', node.view)"/>
        </div>
      </div>
      <MutedText tag="p" size="sm">
        {{ budget.accountId === null ? t('finance.budgets.stationWide') : node.view.accountName ?? t('finance.budgets.someAccount') }}, {{ budgetSchedule(budget, t) }}
      </MutedText>
      <MutedText v-if="owners" tag="p" size="sm" :data-testid="`finance-budget-owners-${budget.id}`">{{ t('finance.budgets.ownersLine', {owners}) }}</MutedText>
      <MutedText tag="p" size="sm" :data-testid="`finance-budget-period-${budget.id}`">{{ budgetPeriodText(node.view, today, t) }}</MutedText>
      <p v-if="usage" class="text-sm" :class="usage.warning ? 'font-semibold text-error' : 'text-(--text-muted)'"
         :data-testid="`finance-budget-usage-${budget.id}`">
        {{ usage.text }}
      </p>
      <p v-if="node.parts.length > 0" class="text-sm" :class="overdrawn ? 'font-semibold text-error' : 'text-(--text-muted)'"
         :data-testid="`finance-budget-split-${budget.id}`">
        {{ t('finance.budgets.split', {reserved: formatCents(node.view.reservedCents), free: formatCents(node.view.freeCents)}) }}
      </p>
    </NeutralContainer>
    <div v-if="node.parts.length > 0" class="ml-4 space-y-2 border-l-2 border-(--border) pl-3 sm:ml-6">
      <BudgetCard v-for="part in node.parts" :key="part.view.budget.id" :node="part" :categories="categories"
                  :choices="choices" :today="today"
                  @edit="view => emit('edit', view)" @add-part="view => emit('addPart', view)" @remove="view => emit('remove', view)"/>
    </div>
  </div>
</template>

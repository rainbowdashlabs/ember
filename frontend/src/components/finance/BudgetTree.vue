/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import type {BudgetView, FinanceCategory} from '@/api/generated/schema'
import BudgetTable from './BudgetTable.vue'
import type {AudienceChoices} from './audienceChoices'
import {budgetTree, runningTotals, splitByState} from './budgets'

/**
 * The budget plan as tables: the budgets running or still to come, each with its parts, then those that have
 * run out, folded away until asked for, and at the bottom what the running top-level budgets set
 * aside. Each row offers what its budget lets the reader do; whoever shows the tree handles the actions.
 */
const props = defineProps<{
  budgets: readonly BudgetView[]
  categories: readonly FinanceCategory[]
  choices: AudienceChoices
  today: string
}>()

const emit = defineEmits<{
  edit: [view: BudgetView]
  addPart: [view: BudgetView]
  remove: [view: BudgetView]
}>()

const {t} = useI18n()
const showExpired = ref(false)
const tree = computed(() => budgetTree(props.budgets))
const sections = computed(() => splitByState(tree.value, props.today))
const totals = computed(() => runningTotals(tree.value, props.categories))
</script>

<template>
  <div class="space-y-4">
    <SubHeader>{{ t('finance.budgets.current') }}</SubHeader>
    <EmptyState v-if="sections.current.length === 0" :message="t('finance.budgets.noneCurrent')"/>
    <BudgetTable v-else :nodes="sections.current" :categories="categories" :choices="choices" :today="today" :totals="totals"
                 @edit="view => emit('edit', view)" @add-part="view => emit('addPart', view)" @remove="view => emit('remove', view)"/>
    <template v-if="sections.expired.length > 0">
      <SecondaryButton :icon="showExpired ? ['fas', 'chevron-up'] : ['fas', 'chevron-down']" data-testid="finance-budget-expired-toggle"
                       @click="showExpired = !showExpired">
        {{ t('finance.budgets.expiredToggle', {count: sections.expired.length}) }}
      </SecondaryButton>
      <BudgetTable v-if="showExpired" :nodes="sections.expired" :categories="categories" :choices="choices" :today="today"
                   @edit="view => emit('edit', view)" @add-part="view => emit('addPart', view)" @remove="view => emit('remove', view)"/>
    </template>
  </div>
</template>

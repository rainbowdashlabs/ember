/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {EventBudget} from '@/api/generated/schema'
import {getEventBudget, type EventBudgetOwner} from '@/api/finance'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import BudgetProgress from './BudgetProgress.vue'
import EventBudgetDialog from './EventBudgetDialog.vue'
import {budgetUsage, ownBudgetName} from './budgets'
import {formatCents} from './money'

/**
 * The budget an appointment or event group spends: its category and name, the account it is kept for, what it plans,
 * and how far it has come where the budget plan shows the reader its use. A part of an event group without a budget of
 * its own shows the group's. Whoever edits appointments chooses the budget here, or takes it off; they are told that a
 * budget is chosen even where they do not see it. Nothing shows to a reader for whom there is nothing to see.
 */
const props = defineProps<{
  owner: EventBudgetOwner
  /** Called with the budget once it is loaded or chosen, for a page that shows it elsewhere too. */
  onLoaded?: (budget: EventBudget) => void
}>()

const {t} = useI18n()
const current = ref<EventBudget | null>(null)
const choosing = ref(false)

const {failure} = useAsyncLoader(async () => {
  current.value = await getEventBudget(props.owner)
  props.onLoaded?.(current.value)
})

const view = computed(() => current.value?.budget ?? null)
const shown = computed(() => current.value !== null && (current.value.linked || current.value.mayChoose))
const name = computed(() => view.value ? ownBudgetName(view.value.budget.name, current.value?.categoryName ?? undefined) : '')
const usage = computed(() => view.value ? budgetUsage(view.value.spending, view.value.income, t) : [])
const useWithheld = computed(() => view.value !== null && view.value.spending.usedCents === null)
const planned = computed(() => {
  const budget = view.value?.budget
  if (!budget) return []
  return [
    {side: 'spending', amount: budget.spendingCents},
    {side: 'income', amount: budget.incomeCents},
  ].filter(entry => entry.amount > 0)
})

function chosen(budget: EventBudget) {
  current.value = budget
  props.onLoaded?.(budget)
}
</script>

<template>
  <div>
    <FailureAlert :failure="failure"/>
    <NeutralContainer v-if="shown && current" class="space-y-3" data-testid="event-budget-panel">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <SubHeader>{{ t('finance.budgets.event.title') }}</SubHeader>
        <SecondaryButton v-if="current.mayChoose" :icon="['fas', 'wallet']" data-testid="event-budget-choose" @click="choosing = true">
          {{ current.linked ? t('finance.budgets.event.change') : t('finance.budgets.event.choose') }}
        </SecondaryButton>
      </div>
      <template v-if="view">
        <div class="space-y-1">
          <p class="flex flex-wrap items-center gap-x-2">
            <span class="font-semibold" data-testid="event-budget-category">{{ current.categoryName }}</span>
            <span v-if="name" data-testid="event-budget-name">{{ name }}</span>
          </p>
          <MutedText tag="p" size="sm" data-testid="event-budget-account">
            {{ view.budget.accountId === null ? t('finance.budgets.event.stationWide') : view.accountName ?? t('finance.budgets.someAccount') }}
          </MutedText>
          <MutedText v-if="current.fromGroup" tag="p" size="sm" data-testid="event-budget-from-group">{{ t('finance.budgets.event.fromGroup') }}</MutedText>
        </div>
        <ul class="space-y-1 text-sm">
          <li v-for="entry in planned" :key="entry.side" class="flex justify-between gap-2" :data-testid="`event-budget-planned-${entry.side}`">
            <span class="text-(--text-muted)">{{ t(`finance.budgets.event.planned.${entry.side}`) }}</span>
            <span class="font-mono">{{ formatCents(entry.amount) }}</span>
          </li>
        </ul>
        <div v-if="usage.length > 0" class="space-y-1.5">
          <BudgetProgress v-for="line in usage" :key="line.side" :line="line" :test-id="`event-budget-usage-${line.side}`"/>
        </div>
        <MutedText v-else-if="useWithheld" tag="p" size="sm" data-testid="event-budget-use-withheld">{{ t('finance.budgets.event.useWithheld') }}</MutedText>
        <Alert v-if="current.sharesCategory" variant="info" data-testid="event-budget-shares">{{ t('finance.budgets.event.sharesCategory') }}</Alert>
      </template>
      <MutedText v-else-if="current.linked" tag="p" size="sm" data-testid="event-budget-hidden">{{ t('finance.budgets.event.hidden') }}</MutedText>
      <MutedText v-else tag="p" size="sm" data-testid="event-budget-none">{{ t(`finance.budgets.event.none.${owner.kind}`) }}</MutedText>
    </NeutralContainer>
    <EventBudgetDialog v-if="current?.mayChoose" v-model="choosing" :owner="owner" :current="current" :on-chosen="chosen"/>
  </div>
</template>

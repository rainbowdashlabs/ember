/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {BudgetView, FinanceAccount, FinanceCategory} from '@/api/generated/schema'
import {localBudgetStore, type BudgetStore} from './budgetStore'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import type {AudienceChoices} from './audienceChoices'
import BudgetTable from './BudgetTable.vue'
import BudgetDialog from './BudgetDialog.vue'
import BudgetTree from './BudgetTree.vue'
import {budgetTree, ownBudgetName, ownedTrees} from './budgets'
import {formatCents} from './money'
import type {FinanceReachView} from '@/components/finance/reach'

/**
 * The budget plan of one financial year with what its reader may do on it: setting a top-level budget aside where `canCreate`
 * allows it, and changing, splitting and deleting budgets where each budget allows it. With
 * `ownedFirst` the budgets the reader owns come first, under a heading of their own, which is where an
 * owner works; a finance manager may split everything and keeps the plan as it is. Deleting a budget
 * takes its parts with it, which the question before it shows.
 */
const props = withDefaults(defineProps<{
  /** What the reader reaches, which tells the funds they keep the books of. */
  reach: FinanceReachView
  budgets: readonly BudgetView[]
  categories: readonly FinanceCategory[]
  /** The accounts the reader can pick for a budget. */
  accounts: readonly FinanceAccount[]
  choices: AudienceChoices
  /** The financial year shown, which a new budget is for. */
  year: number
  /** The year's name as the station writes it, such as 2026 or 2026/27. */
  yearLabel: string
  canCreate?: boolean
  ownedFirst?: boolean
  /** Whether a budget can be given to partner stations from its dialog. */
  givable?: boolean
  /** Where the budgets are kept, the station's own where left out. */
  store?: BudgetStore
  onChanged: () => Promise<void> | void
}>(), {store: () => localBudgetStore()})

const {t} = useI18n()
const dialogOpen = ref(false)
const editing = ref<BudgetView | null>(null)
const parent = ref<BudgetView | null>(null)

const owned = computed(() => props.ownedFirst ? ownedTrees(budgetTree(props.budgets)) : [])
const hasParts = computed(() => editing.value !== null && props.budgets.some(view => view.budget.parentId === editing.value?.budget.id))

function viewOf(id: number | null): BudgetView | null {
  return props.budgets.find(view => view.budget.id === id) ?? null
}

function openDialog(view: BudgetView | null, splitFrom: BudgetView | null) {
  editing.value = view
  parent.value = view ? viewOf(view.budget.parentId) : splitFrom
  dialogOpen.value = true
}

/** The budget about to be deleted as the question shows it: its category, its name where it has one, its amounts. */
function removalLabel(view: BudgetView | null): string {
  if (!view) return ''
  const category = props.categories.find(candidate => candidate.id === view.budget.categoryId)?.name ?? ''
  const amounts = [view.budget.spendingCents > 0 ? `-${formatCents(view.budget.spendingCents)}` : '', view.budget.incomeCents > 0 ? `+${formatCents(view.budget.incomeCents)}` : '']
  return [category, ownBudgetName(view.budget.name, category), ...amounts].filter(part => part).join(', ')
}

const {show: removeOpen, target: removing, requestDelete, confirm: confirmRemove, failure} = useConfirmDelete<BudgetView>({
  onDelete: view => props.store.remove(view.budget.id),
  onSuccess: () => props.onChanged(),
})
</script>

<template>
  <div class="space-y-4">
    <PrimaryButton v-if="canCreate" :icon="['fas', 'plus']" :disabled="categories.length === 0" data-testid="finance-budget-create"
                   @click="openDialog(null, null)">
      {{ t('finance.budgets.create') }}
    </PrimaryButton>
    <FailureAlert :failure="failure"/>
    <section v-if="owned.length > 0" class="space-y-4" data-testid="finance-budgets-owned">
      <SubHeader>{{ t('finance.budgets.owned') }}</SubHeader>
      <BudgetTable :nodes="owned" :categories="categories" :choices="choices"
                   @edit="view => openDialog(view, null)" @add-part="view => openDialog(null, view)" @remove="requestDelete"/>
    </section>
    <BudgetTree :budgets="budgets" :categories="categories" :choices="choices" :year-label="yearLabel"
                @edit="view => openDialog(view, null)" @add-part="view => openDialog(null, view)" @remove="requestDelete"/>
    <BudgetDialog v-model="dialogOpen" :reach="reach" :view="editing" :parent="parent" :has-parts="hasParts" :categories="categories"
                  :accounts="accounts" :choices="choices" :budgets="budgets" :year="year" :on-saved="onChanged"
                  :store="store" :givable="givable"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.budgets.removeConfirm', {budget: removalLabel(removing)})"
                        confirm-test-id="finance-budget-remove-confirm" @confirm="confirmRemove"/>
  </div>
</template>

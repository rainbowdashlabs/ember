/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {BudgetView, FinanceAccount, FinanceCategory} from '@/api/generated/schema'
import {giveBudget} from '@/api/financeFederation'
import {localBudgetStore, type BudgetStore} from './budgetStore'
import BudgetPartnersField from './BudgetPartnersField.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {budgetCategoryChoices, budgetDraft, budgetProblem, budgetRequest, type BudgetDraft} from './budgetDraft'
import {partsExceedFrame, type BudgetSpan} from './budgets'
import {parseEuro} from './money'
import BudgetPeriodFields from './BudgetPeriodFields.vue'
import AudienceField from '@/components/input/AudienceField.vue'
import type {AudienceChoices} from '@/components/input/audienceChoices'

/**
 * Sets a budget aside, splits a part off another, or changes one. A part takes its budget's category
 * or one below it, and its budget's account where that has one; otherwise any account or none. A
 * budget already split into parts keeps its category and account. The owners are named here too. An
 * account the reader cannot list, such as the one of a budget they own, is still offered by its name.
 * What the server would refuse about the amount and the period is shown before saving, and so is a
 * warning where the parts of a budget would set aside more than it holds, for the budget the edited one
 * is a part of as well as for the edited one with its own parts. A finance manager may save it anyway;
 * an owner is refused by the server.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  /** The budget to change, or nothing for a new one. */
  view: BudgetView | null
  /** The budget a new part is split from, or the parent of the budget being changed. */
  parent: BudgetView | null
  /** Whether the budget being changed is split into parts. */
  hasParts: boolean
  categories: readonly FinanceCategory[]
  /** The accounts the reader can pick from. */
  accounts: readonly FinanceAccount[]
  choices: AudienceChoices
  /** Every budget the reader sees, to tell whether the parts would take more than their budget holds. */
  budgets: readonly BudgetView[]
  /** The day a new budget starts on, as an ISO date. */
  today: string
  onSaved: () => Promise<void> | void
  /** Where the budget is kept, the station's own where left out. */
  store?: BudgetStore
  /** Whether the budget can be given to partner stations here. */
  givable?: boolean
}>(), {store: () => localBudgetStore()})

const {t} = useI18n()
const draft = ref<BudgetDraft>(budgetDraft(null, null, props.today))
const givenTo = ref<number[] | null>(null)

const budget = computed(() => props.view?.budget ?? null)
const parentBudget = computed(() => props.parent?.budget ?? null)
const categoryChoices = computed(() => budgetCategoryChoices(props.categories, parentBudget.value, budget.value?.categoryId ?? null))
const accountFixed = computed(() => props.hasParts || parentBudget.value?.accountId != null)
const accountChoices = computed(() => {
  const listed = props.accounts.filter(account => account.id === draft.value.accountId || !account.archived).map(account => ({id: account.id, name: account.name}))
  const current = draft.value.accountId
  if (current === null || listed.some(account => account.id === current)) return listed
  return [{id: current, name: props.view?.accountName ?? props.parent?.accountName ?? t('finance.budgets.someAccount')}, ...listed]
})
const problem = computed(() => budgetProblem(draft.value))

/** The edited budget as it would be saved, or nothing while it cannot be. */
const edited = computed((): BudgetSpan | null => {
  const cents = parseEuro(draft.value.amount)
  if (problem.value || cents === null) return null
  return {amountCents: cents, startsOn: draft.value.startsOn, endsOn: draft.value.endsOn || null}
})

function partsOf(id: number | undefined): BudgetSpan[] {
  return props.budgets.filter(view => view.budget.parentId === id && view.budget.id !== budget.value?.id).map(view => view.budget)
}

const overdrawn = computed(() => {
  const candidate = edited.value
  if (!candidate) return false
  const frame = parentBudget.value
  const overParent = frame !== null && partsExceedFrame(frame, [...partsOf(frame.id), candidate])
  const overOwn = budget.value !== null && partsExceedFrame(candidate, partsOf(budget.value.id))
  return overParent || overOwn
})
const amountError = computed(() => draft.value.amount.trim() !== '' && problem.value === 'amount' ? t('finance.budgets.problem.amount') : '')
const periodProblem = computed(() => problem.value === 'endBeforeStart' ? t('finance.budgets.problem.endBeforeStart') : '')

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const categoryId = computed({get: () => draft.value.categoryId, set: value => { draft.value.categoryId = idOf(value) }})
const accountId = computed({get: () => draft.value.accountId, set: value => { draft.value.accountId = idOf(value) }})

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  if (problem.value) return
  const request = budgetRequest(draft.value, budget.value ? budget.value.parentId : parentBudget.value?.id ?? null)
  const saved = budget.value ? await props.store.update(budget.value.id, request) : await props.store.create(request)
  if (props.givable && givenTo.value !== null) await giveBudget(saved.id, givenTo.value)
  open.value = false
  await props.onSaved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  draft.value = budgetDraft(budget.value, parentBudget.value, props.today, props.view?.owners)
  givenTo.value = null
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <SubHeader>{{ view ? t('finance.budgets.edit') : parent ? t('finance.budgets.addPart') : t('finance.budgets.create') }}</SubHeader>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.budgets.category')" :help="hasParts ? t('finance.budgets.keepsFrame') : undefined">
          <SelectInput v-model="categoryId" :disabled="hasParts" data-testid="finance-budget-category">
            <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
            <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField :label="t('finance.budgets.account')" :help="parentBudget?.accountId != null ? t('finance.budgets.accountOfFrame') : undefined" hint>
          <SelectInput v-model="accountId" :disabled="accountFixed" data-testid="finance-budget-account">
            <option :value="null">{{ t('finance.budgets.stationWide') }}</option>
            <option v-for="account in accountChoices" :key="account.id" :value="account.id">{{ account.name }}</option>
          </SelectInput>
        </LabelledField>
      </div>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.budgets.name')" :help="t('finance.budgets.nameHelp')" hint>
          <TextInput v-model="draft.name" maxlength="200" data-testid="finance-budget-name"/>
        </LabelledField>
        <LabelledField :label="t('finance.budgets.amount')" :help="t('finance.budgets.amountHelp')" :error="amountError">
          <TextInput v-model="draft.amount" inputmode="decimal" autocomplete="off" data-testid="finance-budget-amount"/>
        </LabelledField>
      </div>
      <BudgetPeriodFields v-model="draft"/>
      <AudienceField v-if="store.names" v-model="draft.owners" :choices="choices" :label="t('finance.budgets.owners')"
                     :help="t('finance.budgets.ownersHelp')" :empty-text="t('finance.setup.accounts.nobody')"
                     test-id="finance-budget-owners"/>
      <BudgetPartnersField v-if="givable" v-model="givenTo" :budget-id="budget?.id ?? null"/>
      <p v-if="periodProblem" class="text-sm text-error" role="alert">{{ periodProblem }}</p>
      <Alert v-if="overdrawn" variant="error" data-testid="finance-budget-overdrawn">{{ t('finance.budgets.overdrawn') }}</Alert>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || problem !== null" :icon="['fas', 'floppy-disk']" data-testid="finance-budget-submit" @click="submit">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>

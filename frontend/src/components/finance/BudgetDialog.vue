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
import FundSelect from './FundSelect.vue'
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
import NumberInput from '@/components/input/number/NumberInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {budgetCategoryChoices, budgetDraft, budgetProblem, budgetRequest, plannableSides, plannedCents, type BudgetFormDraft} from './budgetDraft'
import {balanceOf, partsExceedFrame, type BudgetAmounts} from './budgets'
import {formatCents} from './money'
import BudgetOwnersField from './BudgetOwnersField.vue'
import type {AudienceChoices} from './audienceChoices'

/**
 * Plans a budget, splits a part off another, or changes one: its financial year, the spending planned and the
 * income expected, the latter only where the category takes money that way. As the amounts are typed, their balance
 * shows below them. A part takes its budget's year, its category or one below it, and
 * its budget's account where that has one; otherwise any account or none. A budget already split into parts keeps
 * its category, account and year. The owners are named here too. An account the reader cannot list, such as the
 * one of a budget they own, is still offered by its name. What the server would refuse about the amounts is shown
 * before saving, and so is a warning where the parts of a budget would set aside more than it plans on a side, for
 * the budget the edited one is a part of as well as for the edited one with its own parts. A finance manager may
 * save it anyway; an owner is refused by the server.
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
  /** The financial year a new budget is for. */
  year: number
  onSaved: () => Promise<void> | void
  /** Where the budget is kept, the station's own where left out. */
  store?: BudgetStore
  /** Whether the budget can be given to partner stations here. */
  givable?: boolean
}>(), {store: () => localBudgetStore()})

const {t} = useI18n()
const draft = ref<BudgetFormDraft>(budgetDraft(null, null, props.year))
const givenTo = ref<number[] | null>(null)

const budget = computed(() => props.view?.budget ?? null)
const parentBudget = computed(() => props.parent?.budget ?? null)
const categoryChoices = computed(() => budgetCategoryChoices(props.categories, parentBudget.value, budget.value?.categoryId ?? null))
const accountFixed = computed(() => props.hasParts || parentBudget.value?.accountId != null)
const yearFixed = computed(() => props.hasParts || parentBudget.value !== null)
const sides = computed(() => plannableSides(props.categories.find(category => category.id === draft.value.categoryId)))
const accountChoices = computed(() => {
  const listed = props.accounts.filter(account => account.id === draft.value.accountId || !account.archived).map(account => ({id: account.id, name: account.name}))
  const current = draft.value.accountId
  if (current === null || listed.some(account => account.id === current)) return listed
  return [{id: current, name: props.view?.accountName ?? props.parent?.accountName ?? t('finance.budgets.someAccount')}, ...listed]
})
const problem = computed(() => budgetProblem(draft.value, sides.value))

/** The edited budget's amounts as they would be saved, or nothing while it cannot be. */
const edited = computed((): BudgetAmounts | null => problem.value ? null : plannedCents(draft.value, sides.value))

/** The balance of the amounts as typed, income less spending; nothing while a side is not planned. */
const balanceLine = computed(() => {
  const amounts = edited.value
  if (!amounts || amounts.spendingCents === 0 || amounts.incomeCents === 0) return ''
  const balance = balanceOf({spending: amounts.spendingCents, income: amounts.incomeCents})
  return t('finance.budgets.balanceLine', {amount: `${balance < 0 ? '-' : '+'}${formatCents(Math.abs(balance))}`})
})

function partsOf(id: number | undefined): BudgetAmounts[] {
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
const spendingError = computed(() => problem.value === 'spending' ? t('finance.budgets.problem.amount') : '')
const incomeError = computed(() => problem.value === 'income' ? t('finance.budgets.problem.amount') : '')
const yearError = computed(() => problem.value === 'year' ? t('finance.budgets.problem.year') : '')

watch(sides, taken => {
  if (!taken.spending) draft.value.spending = ''
  if (!taken.income) draft.value.income = ''
})
const touched = computed(() => draft.value.spending.trim() !== '' || draft.value.income.trim() !== '')
const emptyProblem = computed(() => touched.value && problem.value === 'empty' ? t('finance.budgets.problem.empty') : '')

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const categoryId = computed({get: () => draft.value.categoryId, set: value => { draft.value.categoryId = idOf(value) }})
/** Whether the budget's account is one of the station's own, whose funds can be chosen; a partner's never is here. */
const ownsAccount = computed(() => props.accounts.some(account => account.id === draft.value.accountId))
watch(ownsAccount, owns => { if (!owns && parentBudget.value?.fundId == null) draft.value.fundId = null })
const accountId = computed({get: () => draft.value.accountId, set: value => { draft.value.accountId = idOf(value) }})

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  if (problem.value) return
  const request = budgetRequest(draft.value, budget.value ? budget.value.parentId : parentBudget.value?.id ?? null, sides.value)
  const saved = budget.value ? await props.store.update(budget.value.id, request) : await props.store.create(request)
  if (props.givable && givenTo.value !== null) await giveBudget(saved.id, givenTo.value)
  open.value = false
  await props.onSaved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  draft.value = budgetDraft(budget.value, parentBudget.value, props.year, props.view?.owners)
  givenTo.value = null
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <SubHeader>{{ view ? t('finance.budgets.edit') : parent ? t('finance.budgets.addPart') : t('finance.budgets.create') }}</SubHeader>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField help-as-hint :label="t('finance.budgets.category')" :help="hasParts ? t('finance.budgets.keepsFrame') : undefined">
          <SelectInput v-model="categoryId" :disabled="hasParts" data-testid="finance-budget-category">
            <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
            <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField help-as-hint :label="t('finance.budgets.account')" :help="parentBudget?.accountId != null ? t('finance.budgets.accountOfFrame') : undefined" hint>
          <SelectInput v-model="accountId" :disabled="accountFixed" data-testid="finance-budget-account">
            <option :value="null">{{ t('finance.budgets.stationWide') }}</option>
            <option v-for="account in accountChoices" :key="account.id" :value="account.id">{{ account.name }}</option>
          </SelectInput>
        </LabelledField>
        <FundSelect v-if="ownsAccount && !hasParts && parentBudget?.fundId == null" v-model="draft.fundId" :account-id="draft.accountId" allow-whole
                    test-id="finance-budget-fund"/>
      </div>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField help-as-hint :label="t('finance.budgets.name')" :help="t('finance.budgets.nameHelp')" hint>
          <TextInput v-model="draft.name" maxlength="200" data-testid="finance-budget-name"/>
        </LabelledField>
        <LabelledField help-as-hint :label="t('finance.budgets.year')" :help="yearFixed ? (hasParts ? t('finance.budgets.keepsFrame') : t('finance.budgets.yearOfFrame')) : undefined"
                       :error="yearError">
          <NumberInput v-model="draft.year" :disabled="yearFixed" data-testid="finance-budget-year"/>
        </LabelledField>
      </div>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField help-as-hint :label="t('finance.budgets.spending')" :help="sides.spending ? t('finance.budgets.spendingHelp') : t('finance.budgets.sideNotTaken')"
                       :error="spendingError">
          <TextInput v-model="draft.spending" inputmode="decimal" autocomplete="off" :disabled="!sides.spending" data-testid="finance-budget-spending"/>
        </LabelledField>
        <LabelledField help-as-hint :label="t('finance.budgets.income')" :help="sides.income ? t('finance.budgets.incomeHelp') : t('finance.budgets.sideNotTaken')"
                       :error="incomeError">
          <TextInput v-model="draft.income" inputmode="decimal" autocomplete="off" :disabled="!sides.income" data-testid="finance-budget-income"/>
        </LabelledField>
      </div>
      <MutedText v-if="balanceLine" tag="p" size="sm" data-testid="finance-budget-balance">{{ balanceLine }}</MutedText>
      <BudgetOwnersField v-if="store.names" v-model="draft.owners" :choices="choices"/>
      <BudgetPartnersField v-if="givable" v-model="givenTo" :budget-id="budget?.id ?? null"/>
      <p v-if="emptyProblem" class="text-sm text-error" role="alert">{{ emptyProblem }}</p>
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

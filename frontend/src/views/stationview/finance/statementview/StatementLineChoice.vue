/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {
    CategoryDirection,
    ClaimDirection,
    StatementAction,
    type FinanceCategory,
    type FinanceFund,
    type FinanceStatementLineView, type FinanceExpectedPayment,
    type StatementClaim,
} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import {STATEMENT_ACTIONS, type StatementChoice} from '@/components/finance/statements'

/**
 * What becomes of one open statement line: paying an open claim, an invoice or dues, going its way and of which at
 * least its amount is left, in full or in part, matched to the booking entered by hand that the server found,
 * booked on a category taking money going its way, or left out. The payee comes from the suggestion and is shown
 * as it is booked.
 */
const choice = defineModel<StatementChoice>({required: true})

const props = defineProps<{
  view: FinanceStatementLineView
  categories: readonly FinanceCategory[]
  /** The open claims of the statement's account the reader may pay with a line. */
  claims: readonly StatementClaim[]
  /** The claims other lines of the review already pay, which this line is not offered. */
  takenClaims?: readonly number[]
  /** The open payments partner stations expect on the statement's account. */
  expected?: readonly FinanceExpectedPayment[]
  /** The funds of the statement's account; a picker shows only with more than one. */
  funds?: readonly FinanceFund[]
}>()

const {t} = useI18n()
const lineId = computed(() => props.view.line.id)
const openFunds = computed(() => (props.funds ?? []).filter(fund => !fund.archived || fund.id === choice.value.fundId))
const fundValue = computed({
  get: () => choice.value.fundId ?? openFunds.value[0]?.id ?? '',
  set: (value: string | number | null | undefined) => { choice.value = {...choice.value, fundId: numberOf(value)} },
})
const income = computed(() => props.view.line.amountCents > 0)
const suggestion = computed(() => props.view.suggestion)

const fittingClaims = computed(() => props.claims.filter(claim =>
  (claim.direction === ClaimDirection.PAYABLE) === !income.value && claim.openCents >= Math.abs(props.view.line.amountCents)
  && (claim.claimId === choice.value.claimId || !(props.takenClaims ?? []).includes(claim.claimId))))
const fittingExpected = computed(() => income.value
  ? (props.expected ?? []).filter(payment => payment.amountCents - payment.paidCents >= props.view.line.amountCents)
  : [])
const categoryChoices = computed(() => props.categories.filter(category => !category.archived
  && (category.direction === CategoryDirection.BOTH
    || category.direction === (income.value ? CategoryDirection.INCOME : CategoryDirection.EXPENSE))))
const actions = computed(() => STATEMENT_ACTIONS.filter(action => {
  if (action === StatementAction.SETTLE) return fittingClaims.value.length > 0
  if (action === StatementAction.EXPECTED) return fittingExpected.value.length > 0
  if (action === StatementAction.LINK) return suggestion.value?.action === StatementAction.LINK
  return true
}))

function numberOf(value: string | number | null | undefined): number | null {
  const parsed = Number(value)
  return value === '' || value === null || value === undefined || Number.isNaN(parsed) ? null : parsed
}

const actionValue = computed({
  get: () => choice.value.action ?? '',
  set: (value: string | number | null | undefined) => {
    choice.value = {...choice.value, action: STATEMENT_ACTIONS.find(action => action === value) ?? null}
  },
})
const claimValue = computed({
  get: () => choice.value.claimId ?? '',
  set: (value: string | number | null | undefined) => { choice.value = {...choice.value, claimId: numberOf(value)} },
})
const expectedValue = computed({
  get: () => choice.value.expectedId ?? '',
  set: (value: string | number | null | undefined) => { choice.value = {...choice.value, expectedId: numberOf(value)} },
})
const categoryValue = computed({
  get: () => choice.value.categoryId ?? '',
  set: (value: string | number | null | undefined) => { choice.value = {...choice.value, categoryId: numberOf(value)} },
})
</script>

<template>
  <div class="grid gap-3 sm:grid-cols-2">
    <LabelledField :label="t('finance.statements.action')">
      <SelectInput v-model="actionValue" :data-testid="`finance-statement-action-${lineId}`">
        <option v-for="action in actions" :key="action" :value="action">{{ t(`finance.statements.actionName.${action}`) }}</option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-if="choice.action === StatementAction.SETTLE" :label="t('finance.statements.claim')">
      <SelectInput v-model="claimValue" :data-testid="`finance-statement-claim-${lineId}`">
        <option value="">{{ t('finance.statements.pickClaim') }}</option>
        <option v-for="claim in fittingClaims" :key="claim.claimId" :value="claim.claimId">
          {{ t(claim.invoiceId === null ? 'finance.statements.claimKind.dues' : 'finance.statements.claimKind.invoice') }}: {{ claim.partyName }}, {{ claim.label }} ({{ t('finance.statements.duesLeft', {amount: formatCents(claim.openCents)}) }})
        </option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-else-if="choice.action === StatementAction.EXPECTED" :label="t('finance.statements.expected')">
      <SelectInput v-model="expectedValue" :data-testid="`finance-statement-expected-${lineId}`">
        <option value="">{{ t('finance.statements.pickExpected') }}</option>
        <option v-for="payment in fittingExpected" :key="payment.id" :value="payment.id">
          {{ payment.reference }}, {{ payment.planName }}, {{ payment.partnerName }} ({{ t('finance.statements.duesLeft', {amount: formatCents(payment.amountCents - payment.paidCents)}) }})
        </option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-else-if="choice.action === StatementAction.BOOK" :label="t('finance.statements.category')">
      <SelectInput v-model="categoryValue" :data-testid="`finance-statement-category-${lineId}`">
        <option value="">{{ t('finance.statements.pickCategory') }}</option>
        <option v-for="category in categoryChoices" :key="category.id" :value="category.id">{{ category.name }}</option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-if="choice.action === StatementAction.BOOK && openFunds.length > 1" :label="t('finance.funds.fund')">
      <SelectInput v-model="fundValue" :data-testid="`finance-statement-fund-${lineId}`">
        <option v-for="fund in openFunds" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
      </SelectInput>
    </LabelledField>
    <MutedText v-else-if="choice.action === StatementAction.LINK && suggestion" tag="p" size="sm" class="self-end"
               :data-testid="`finance-statement-link-${lineId}`">
      {{ t('finance.statements.linkTo', {year: suggestion.bookingYear ?? '', number: suggestion.bookingNumber ?? ''}) }}
    </MutedText>
    <MutedText v-if="choice.action === StatementAction.BOOK && choice.counterpartyName" tag="p" size="sm" class="sm:col-span-2">
      {{ t('finance.statements.bookWith', {name: choice.counterpartyName}) }}
    </MutedText>
  </div>
</template>

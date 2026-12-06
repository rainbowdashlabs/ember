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
    InvoiceDirection,
    StatementAction,
    type FinanceCategory,
    type FinanceDuesEntry, type FinanceFund,
    type FinanceInvoice,
    type FinanceStatementLineView, type FinanceExpectedPayment,
} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import {STATEMENT_ACTIONS, type StatementChoice} from '@/components/finance/statements'

/**
 * What becomes of one open statement line: paid with an open invoice over its amount, paying open dues of which
 * at least its amount is left, in full or in part, matched to the booking entered by hand that the server found,
 * booked on a category taking money going its way, or left out. The payee comes from the suggestion and is shown
 * as it is booked.
 */
const choice = defineModel<StatementChoice>({required: true})

const props = defineProps<{
  view: FinanceStatementLineView
  categories: readonly FinanceCategory[]
  /** The open invoices of the statement's account. */
  invoices: readonly FinanceInvoice[]
  /** The open dues paid into the statement's account. */
  dues: readonly FinanceDuesEntry[]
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

const fittingInvoices = computed(() => props.invoices.filter(invoice => invoice.amountCents !== null
  && (invoice.direction === InvoiceDirection.INCOMING ? -invoice.amountCents : invoice.amountCents) === props.view.line.amountCents))
const fittingDues = computed(() => income.value
  ? props.dues.filter(entry => entry.amountCents - entry.paidCents >= props.view.line.amountCents)
  : [])
const fittingExpected = computed(() => income.value
  ? (props.expected ?? []).filter(payment => payment.amountCents - payment.paidCents >= props.view.line.amountCents)
  : [])
const categoryChoices = computed(() => props.categories.filter(category => !category.archived
  && (category.direction === CategoryDirection.BOTH
    || category.direction === (income.value ? CategoryDirection.INCOME : CategoryDirection.EXPENSE))))
const actions = computed(() => STATEMENT_ACTIONS.filter(action => {
  if (action === StatementAction.PAY) return fittingInvoices.value.length > 0
  if (action === StatementAction.DUES) return fittingDues.value.length > 0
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
const invoiceValue = computed({
  get: () => choice.value.invoiceId ?? '',
  set: (value: string | number | null | undefined) => { choice.value = {...choice.value, invoiceId: numberOf(value)} },
})
const expectedValue = computed({
  get: () => choice.value.expectedId ?? '',
  set: (value: string | number | null | undefined) => { choice.value = {...choice.value, expectedId: numberOf(value)} },
})
const duesValue = computed({
  get: () => choice.value.duesEntryId ?? '',
  set: (value: string | number | null | undefined) => { choice.value = {...choice.value, duesEntryId: numberOf(value)} },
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
    <LabelledField v-if="choice.action === StatementAction.PAY" :label="t('finance.statements.invoice')">
      <SelectInput v-model="invoiceValue" :data-testid="`finance-statement-invoice-${lineId}`">
        <option value="">{{ t('finance.statements.pickInvoice') }}</option>
        <option v-for="invoice in fittingInvoices" :key="invoice.id" :value="invoice.id">
          {{ invoice.counterpartyName }} {{ invoice.invoiceNumber }} ({{ formatCents(invoice.amountCents ?? 0) }})
        </option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-else-if="choice.action === StatementAction.DUES" :label="t('finance.statements.dues')">
      <SelectInput v-model="duesValue" :data-testid="`finance-statement-dues-${lineId}`">
        <option value="">{{ t('finance.statements.pickDues') }}</option>
        <option v-for="entry in fittingDues" :key="entry.id" :value="entry.id">
          {{ entry.memberName }}, {{ entry.planName }} ({{ t('finance.statements.duesLeft', {amount: formatCents(entry.amountCents - entry.paidCents)}) }})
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

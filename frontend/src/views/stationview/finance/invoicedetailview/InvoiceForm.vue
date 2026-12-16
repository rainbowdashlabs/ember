/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import CategorySelect from '@/components/finance/CategorySelect.vue'
import FundSelect from '@/components/finance/FundSelect.vue'
import type {FinanceSource} from '@/components/finance/financeSource'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import PayeeFields from '@/components/finance/PayeeFields.vue'
import InvoiceAmountFields from './InvoiceAmountFields.vue'
import {InvoiceDirection, type Counterparty, type FinanceAccount, type FinanceCategory, type MemberCompletion} from '@/api/generated/schema'
import {invoiceCategories, type InvoiceFormDraft} from '@/components/finance/invoices'
import type {FinanceReachView} from '@/components/finance/reach'

/**
 * What is known about an invoice: whether it was received or sent, the account it is paid from or
 * into, its category, who it is from or to, its number and dates, the amounts and a note. The account
 * is chosen among the ones the reader keeps the books of; the categories follow the direction.
 */
const draft = defineModel<InvoiceFormDraft>({required: true})

const props = defineProps<{
  /** What the reader reaches, which tells the funds they keep the books of. */
  reach: FinanceReachView
  /** The accounts the reader keeps the books of, and the invoice's own where it has one. */
  accounts: readonly FinanceAccount[]
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
  categories: readonly FinanceCategory[]
  members: readonly MemberCompletion[]
  counterparties: readonly Counterparty[]
  /** The category the invoice has now, kept on offer even when archived. */
  currentCategory: number | null
}>()

const {t} = useI18n()
const DIRECTIONS = [InvoiceDirection.INCOMING, InvoiceDirection.OUTGOING]
const categoryChoices = computed(() => invoiceCategories(props.categories, draft.value.direction, props.currentCategory))

const direction = computed({
  get: () => draft.value.direction,
  set: (value: string | number | null | undefined) => {
    const next = DIRECTIONS.find(option => option === value) ?? InvoiceDirection.INCOMING
    const keeps = invoiceCategories(props.categories, next, null).some(choice => choice.id === draft.value.categoryId)
    draft.value = {...draft.value, direction: next, categoryId: keeps ? draft.value.categoryId : null}
  },
})
const accountId = computed({get: () => draft.value.accountId, set: (value: number | null) => { draft.value = {...draft.value, accountId: value} }})
const fundId = computed({get: () => draft.value.fundId, set: (value: number | null) => { draft.value = {...draft.value, fundId: value} }})
const categoryId = computed({get: () => draft.value.categoryId, set: (value: number | null) => { draft.value = {...draft.value, categoryId: value} }})

/** One text field of the draft, written back as a whole new draft. */
function field(key: 'invoiceNumber' | 'invoiceDate' | 'dueDate' | 'note') {
  return computed({get: () => draft.value[key], set: (value: string | undefined) => { draft.value = {...draft.value, [key]: value ?? ''} }})
}

const invoiceNumber = field('invoiceNumber')
const invoiceDate = field('invoiceDate')
const dueDate = field('dueDate')
const note = field('note')
</script>

<template>
  <div class="space-y-4">
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.invoices.direction')">
        <SelectInput v-model="direction" data-testid="finance-invoice-direction">
          <option v-for="option in DIRECTIONS" :key="option" :value="option">{{ t(`finance.invoices.directionName.${option}`) }}</option>
        </SelectInput>
      </LabelledField>
      <LabelledField :label="t('finance.invoices.account')">
        <SelectInput v-model="accountId" data-testid="finance-invoice-account">
          <option :value="null">{{ t('finance.invoices.noAccount') }}</option>
          <option v-for="account in accounts" :key="account.id" :value="account.id">{{ account.name }}</option>
        </SelectInput>
      </LabelledField>
    </div>
    <FundSelect v-model="fundId" :reach="reach" :account-id="accountId" :source="source" kept-only test-id="finance-invoice-fund"/>
    <CategorySelect v-model="categoryId" :choices="categoryChoices" allow-none test-id="finance-invoice-category"/>
    <PayeeFields v-model="draft" :members="members" :counterparties="counterparties" :only-listed="!!source && source.partner !== null"/>
    <div class="grid gap-4 sm:grid-cols-3">
      <LabelledField :label="t('finance.invoices.number')" hint>
        <TextInput v-model="invoiceNumber" maxlength="100" data-testid="finance-invoice-number"/>
      </LabelledField>
      <LabelledField :label="t('finance.invoices.invoiceDate')" hint>
        <DateInput v-model="invoiceDate" data-testid="finance-invoice-date"/>
      </LabelledField>
      <LabelledField :label="t('finance.invoices.dueDate')" hint>
        <DateInput v-model="dueDate" data-testid="finance-invoice-due"/>
      </LabelledField>
    </div>
    <InvoiceAmountFields v-model="draft"/>
    <LabelledField :label="t('finance.invoices.note')" hint>
      <TextAreaInput v-model="note" :rows="2" data-testid="finance-invoice-note"/>
    </LabelledField>
  </div>
</template>

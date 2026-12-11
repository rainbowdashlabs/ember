/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import {invoiceProblem, parsePercent, vatSuggestion, type InvoiceFormDraft} from '@/components/finance/invoices'
import {centsAsInput, parseEuro} from '@/components/finance/money'

/**
 * The amounts of an invoice: the gross amount, the VAT rate in percent and the VAT itself. Changing the
 * gross amount or the rate fills in the VAT they contain, which stays open to be corrected, since an
 * invoice states its own.
 */
const draft = defineModel<InvoiceFormDraft>({required: true})

const {t} = useI18n()
const problem = computed(() => invoiceProblem(draft.value))

/** The draft with the VAT the gross amount and the rate contain, where both can be read. */
function withSuggestedVat(next: InvoiceFormDraft): InvoiceFormDraft {
  const gross = parseEuro(next.amount)
  const rate = parsePercent(next.vatRate)
  if (gross === null || gross <= 0 || rate === null || rate > 1000) return next
  return {...next, vat: centsAsInput(vatSuggestion(gross, rate))}
}

const amount = computed({get: () => draft.value.amount, set: value => { draft.value = withSuggestedVat({...draft.value, amount: value ?? ''}) }})
const vatRate = computed({get: () => draft.value.vatRate, set: value => { draft.value = withSuggestedVat({...draft.value, vatRate: value ?? ''}) }})
const vat = computed({get: () => draft.value.vat, set: value => { draft.value = {...draft.value, vat: value ?? ''} }})
</script>

<template>
  <div class="grid gap-4 sm:grid-cols-3">
    <LabelledField :label="t('finance.invoices.gross')" :error="problem === 'amount' ? t('finance.invoices.problem.amount') : ''">
      <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-invoice-amount"/>
    </LabelledField>
    <LabelledField :label="t('finance.invoices.vatRate')" :error="problem === 'vatRate' ? t('finance.invoices.problem.vatRate') : ''" hint>
      <TextInput v-model="vatRate" inputmode="decimal" autocomplete="off" data-testid="finance-invoice-vat-rate"/>
    </LabelledField>
    <LabelledField help-as-hint :label="t('finance.invoices.vat')" :help="t('finance.invoices.vatHelp')" :error="problem === 'vat' ? t('finance.invoices.problem.vat') : ''" hint>
      <TextInput v-model="vat" inputmode="decimal" autocomplete="off" data-testid="finance-invoice-vat"/>
    </LabelledField>
  </div>
</template>

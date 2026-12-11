/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import type {FinanceCategory, FinanceFund, FinanceInvoice, ReadableAccount} from '@/api/generated/schema'
import {percentAsInput} from '@/components/finance/invoices'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/** What is known about an invoice, for a reader who does not handle it: every field as it stands, nothing to change. */
const props = defineProps<{
  invoice: FinanceInvoice
  categories: readonly FinanceCategory[]
  accounts: readonly ReadableAccount[]
  /** The funds of the invoice's account; its fund is named only where there is more than one. */
  funds?: readonly FinanceFund[]
}>()

const {t} = useI18n()
const facts = computed(() => {
  const invoice = props.invoice
  const money = (cents: number | null) => cents === null ? '' : formatCents(cents)
  return [
    {key: 'direction', label: t('finance.invoices.direction'), value: t(`finance.invoices.directionName.${invoice.direction}`)},
    {key: 'account', label: t('finance.invoices.account'), value: props.accounts.find(readable => readable.account.id === invoice.accountId)?.account.name ?? ''},
    {key: 'fund', label: t('finance.funds.fund'), value: (props.funds?.length ?? 0) > 1 ? props.funds?.find(fund => fund.id === invoice.fundId)?.name ?? '' : ''},
    {key: 'category', label: t('finance.bookings.category'), value: props.categories.find(category => category.id === invoice.categoryId)?.name ?? ''},
    {key: 'payee', label: t('finance.invoices.payee'), value: invoice.counterpartyName},
    {key: 'number', label: t('finance.invoices.number'), value: invoice.invoiceNumber},
    {key: 'invoiceDate', label: t('finance.invoices.invoiceDate'), value: formatDate(invoice.invoiceDate)},
    {key: 'dueDate', label: t('finance.invoices.dueDate'), value: formatDate(invoice.dueDate)},
    {key: 'gross', label: t('finance.invoices.gross'), value: money(invoice.amountCents)},
    {key: 'vatRate', label: t('finance.invoices.vatRate'), value: invoice.vatRatePermille === null ? '' : `${percentAsInput(invoice.vatRatePermille)} %`},
    {key: 'vat', label: t('finance.invoices.vat'), value: money(invoice.vatCents)},
    {key: 'note', label: t('finance.invoices.note'), value: invoice.note},
  ].filter(fact => fact.value !== '')
})
</script>

<template>
  <NeutralContainer data-testid="finance-invoice-facts">
    <dl class="grid gap-x-4 gap-y-1 sm:grid-cols-[auto_1fr]">
      <template v-for="fact in facts" :key="fact.key">
        <dt class="font-medium">{{ fact.label }}</dt>
        <dd :data-testid="`finance-invoice-fact-${fact.key}`" class="whitespace-pre-line">{{ fact.value }}</dd>
      </template>
    </dl>
  </NeutralContainer>
</template>

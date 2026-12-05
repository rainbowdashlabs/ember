/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {InvoiceDirection, type InvoiceLine, type InvoiceReading} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {percentAsInput} from '@/components/finance/invoices'
import {groupedIban} from '@/components/finance/invoiceReading'
import {unitKey} from '@/components/finance/invoiceUnits'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/**
 * An e-invoice drawn like the paper it stands for, from what was read of its XML: who sent it (for an invoice the
 * station issued, who it went to), its number and days, its positions, the totals and where to pay. It fills the
 * place a PDF takes on other invoices, so an invoice that arrived as data alone still reads as an invoice.
 */
const props = defineProps<{
  reading: InvoiceReading
  /** Which way the invoice goes, which decides whether the party read sent it or received it. */
  direction: InvoiceDirection
}>()

const {t} = useI18n()
const lines = computed(() => props.reading.lines)
const outgoing = computed(() => props.direction === InvoiceDirection.OUTGOING)
const partyLine = computed(() => {
  const name = props.reading.partyName
  if (outgoing.value) return name ? t('finance.invoices.document.to', {name}) : t('finance.invoices.document.unknownRecipient')
  return name ?? t('finance.invoices.document.unknownParty')
})
const title = computed(() => props.reading.invoiceNumber
  ? t('finance.invoices.document.title', {number: props.reading.invoiceNumber})
  : t('finance.invoices.document.titleBare'))
const netCents = computed(() => props.reading.amountCents !== null && props.reading.vatCents !== null
  ? props.reading.amountCents - props.reading.vatCents
  : null)

function quantity(line: InvoiceLine): string {
  if (line.quantity === null) return ''
  const amount = line.quantity.replace('.', ',')
  if (line.unit === null) return amount
  const key = unitKey(line.unit)
  return `${amount} ${key ? t(`finance.invoices.units.${key}`) : line.unit}`
}

function money(cents: number | null): string {
  return cents === null ? '' : formatCents(cents)
}
</script>

<template>
  <div class="space-y-4 rounded bg-(--bg) p-4 text-sm shadow-inner" data-testid="finance-einvoice-document">
    <div class="flex flex-wrap items-start justify-between gap-2">
      <SubHeader>{{ partyLine }}</SubHeader>
      <div class="text-right">
        <div class="font-medium">{{ title }}</div>
        <MutedText v-if="reading.invoiceDate" tag="p" size="sm">{{ t('finance.invoices.document.dated', {date: formatDate(reading.invoiceDate)}) }}</MutedText>
        <MutedText v-if="reading.dueDate" tag="p" size="sm">{{ t('finance.invoices.document.due', {date: formatDate(reading.dueDate)}) }}</MutedText>
      </div>
    </div>
    <div v-if="lines.length > 0" class="overflow-x-auto">
      <table class="w-full" data-testid="finance-einvoice-lines">
        <thead>
          <tr class="border-b border-(--border) text-left text-xs text-(--text-muted)">
            <th class="py-1 pr-2 font-medium">{{ t('finance.invoices.document.item') }}</th>
            <th class="py-1 pr-2 text-right font-medium">{{ t('finance.invoices.document.quantity') }}</th>
            <th class="py-1 pr-2 text-right font-medium">{{ t('finance.invoices.document.unitPrice') }}</th>
            <th class="py-1 pr-2 text-right font-medium">{{ t('finance.invoices.document.vat') }}</th>
            <th class="py-1 text-right font-medium">{{ t('finance.invoices.document.net') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(line, index) in lines" :key="index" class="border-b border-(--border) last:border-0">
            <td class="py-1 pr-2">{{ line.name }}</td>
            <td class="py-1 pr-2 text-right whitespace-nowrap">{{ quantity(line) }}</td>
            <td class="py-1 pr-2 text-right font-mono whitespace-nowrap">{{ money(line.unitPriceCents) }}</td>
            <td class="py-1 pr-2 text-right whitespace-nowrap">{{ line.vatRatePermille === null ? '' : `${percentAsInput(line.vatRatePermille)} %` }}</td>
            <td class="py-1 text-right font-mono whitespace-nowrap" :class="(line.netCents ?? 0) < 0 ? 'text-success' : ''">{{ money(line.netCents) }}</td>
          </tr>
        </tbody>
      </table>
    </div>
    <dl class="ml-auto grid max-w-xs grid-cols-2 gap-x-4 gap-y-1" data-testid="finance-einvoice-totals">
      <template v-if="netCents !== null">
        <dt>{{ t('finance.invoices.document.netTotal') }}</dt><dd class="text-right font-mono">{{ formatCents(netCents) }}</dd>
      </template>
      <template v-if="reading.vatCents !== null">
        <dt>{{ t('finance.invoices.document.vatTotal') }}</dt><dd class="text-right font-mono">{{ formatCents(reading.vatCents) }}</dd>
      </template>
      <template v-if="reading.amountCents !== null">
        <dt class="font-medium">{{ t('finance.invoices.document.grossTotal') }}</dt>
        <dd class="text-right font-mono font-medium">{{ formatCents(reading.amountCents) }}</dd>
      </template>
    </dl>
    <MutedText v-if="reading.iban" tag="p" size="sm">
      {{ t('finance.invoices.document.payTo', {iban: groupedIban(reading.iban)}) }}<template v-if="reading.bic"> · BIC {{ reading.bic }}</template>
    </MutedText>
    <MutedText tag="p" size="sm">{{ t('finance.invoices.document.drawn') }}</MutedText>
  </div>
</template>

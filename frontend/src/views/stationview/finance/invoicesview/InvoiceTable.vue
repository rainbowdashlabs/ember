/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import InvoiceStatusBadge from '@/components/finance/InvoiceStatusBadge.vue'
import InvoiceOriginBadge from '@/components/finance/InvoiceOriginBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {InvoiceDirection, InvoiceOrigin, type InvoiceFeatureMark, type InvoiceView} from '@/api/generated/schema'
import {invoiceState, isOverdue} from '@/components/finance/invoices'
import type {DataTableApi} from '@/composables/useDataTable'
import {formatDate} from '@/util/format'

/**
 * The invoices of one tab as a table, each payee a link to the invoice. A received invoice shows an
 * arrow coming in, a sent one an arrow going out, an invoice issued here, for dues or as a receipt is
 * marked so, an uploaded one names who uploaded it where that member is known, and an open invoice past its due date shows that date in red. An invoice another feature
 * issued, such as a rental, carries that feature's label beside its origin, a link to its page where
 * the reader may open it.
 */
const props = withDefaults(defineProps<{
  table: DataTableApi<InvoiceView>
  /** The station's day, to tell an overdue invoice. */
  today: string
  plain?: boolean
  /** The marks of invoices other features issued, by invoice. */
  featureMarks?: Record<number, InvoiceFeatureMark>
}>(), {featureMarks: () => ({})})

const {t} = useI18n()

/** The mark of an invoice another feature issued, as a list of none or one, so the template binds it as a checked local. */
function marksOf(invoiceId: number): InvoiceFeatureMark[] {
  const mark = props.featureMarks[invoiceId]
  return mark ? [mark] : []
}
</script>

<template>
  <RecordTable :table="table" :plain="plain" test-id="finance-invoices" row-test-id="finance-invoice-row">
    <template #cell-direction="{row}">
      <AppIcon v-if="row.invoice.direction === InvoiceDirection.INCOMING" :icon="['fas', 'arrow-left']" class="text-error"
               :aria-label="t(`finance.invoices.directionName.${row.invoice.direction}`)" :data-testid="`finance-invoice-direction-${row.invoice.id}`"/>
      <AppIcon v-else :icon="['fas', 'arrow-right']" class="text-success"
               :aria-label="t(`finance.invoices.directionName.${row.invoice.direction}`)" :data-testid="`finance-invoice-direction-${row.invoice.id}`"/>
    </template>
    <template #cell-dueDate="{row}">
      <span :class="isOverdue(row.invoice, today) ? 'font-semibold text-error' : ''" :data-testid="`finance-invoice-due-${row.invoice.id}`">
        {{ formatDate(row.invoice.dueDate) }}
      </span>
    </template>
    <template #cell-payee="{row}">
      <AppLink :href="`/org/finance/invoices/${row.invoice.id}`" class="font-medium">{{ row.invoice.counterpartyName || row.title }}</AppLink>
    </template>
    <template #cell-origin="{row}">
      <span class="inline-flex flex-wrap items-center gap-1" :data-testid="`finance-invoice-origin-${row.invoice.id}`">
        <InvoiceOriginBadge :origin="row.origin"/>
        <MutedText v-if="row.origin === InvoiceOrigin.UPLOADED && row.uploadedBy" size="sm"
                   :data-testid="`finance-invoice-uploader-${row.invoice.id}`">
          {{ t('finance.invoices.uploadedBy', {name: row.uploadedBy}) }}
        </MutedText>
        <template v-for="mark in marksOf(row.invoice.id)" :key="mark.invoiceId">
          <AppLink v-if="mark.link" :href="mark.link" :icon="['fas', 'link']" class="text-sm"
                   :title="t('finance.invoices.featureMark', {label: mark.label})" :data-testid="`finance-invoice-feature-${row.invoice.id}`">
            {{ mark.label }}
          </AppLink>
          <span v-else class="text-sm" :title="t('finance.invoices.featureMark', {label: mark.label})"
                :data-testid="`finance-invoice-feature-${row.invoice.id}`">{{ mark.label }}</span>
        </template>
      </span>
    </template>
    <template #cell-status="{row}">
      <InvoiceStatusBadge :status="invoiceState(row.invoice)"/>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.invoices.emptyTab')"/>
    </template>
  </RecordTable>
</template>

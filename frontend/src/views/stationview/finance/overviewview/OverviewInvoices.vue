/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import OverviewList from '@/components/finance/OverviewList.vue'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'
import {InvoiceDirection, type FinanceOverviewInvoices} from '@/api/generated/schema'

/**
 * The invoices still waiting for somebody: how many, what the station still has to pay and is still
 * owed on them, and the next few by due date, each a link to its invoice. An invoice still in the
 * inbox may lack its amount and its due date, and shows that it is not checked yet.
 */
defineProps<{
  invoices: FinanceOverviewInvoices
}>()

const {t} = useI18n()
</script>

<template>
  <OverviewList :title="t('finance.overview.invoices')" test-id="finance-overview-invoices"
                :summary="t('finance.overview.invoiceSums', {count: invoices.count, payable: formatCents(invoices.payableCents), receivable: formatCents(invoices.receivableCents)})"
                :items="invoices.next" :item-key="invoice => invoice.id" :href="invoice => `/station/finance/invoices/${invoice.id}`"
                :row-test-id="invoice => `finance-overview-invoice-${invoice.id}`">
    <template #title="{item}">{{ item.counterpartyName || t('finance.overview.invoiceUnnamed') }}</template>
    <template #subline="{item}">
      {{ item.dueDate ? t('finance.overview.dueOn', {date: formatDate(item.dueDate)}) : t('finance.overview.noDueDate') }}
    </template>
    <template #trailing="{item}">
      <span class="font-mono" :class="item.direction === InvoiceDirection.OUTGOING ? 'text-success' : ''">
        {{ item.amountCents === null ? t('finance.overview.notChecked') : formatCents(item.amountCents) }}
      </span>
    </template>
  </OverviewList>
</template>

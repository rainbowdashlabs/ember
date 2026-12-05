/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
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
  <section class="space-y-2" data-testid="finance-overview-invoices">
    <SubHeader>{{ t('finance.overview.invoices') }}</SubHeader>
    <NeutralContainer class="space-y-3">
      <MutedText tag="p" size="sm" data-testid="finance-overview-invoice-sums">
        {{ t('finance.overview.invoiceSums', {count: invoices.count, payable: formatCents(invoices.payableCents), receivable: formatCents(invoices.receivableCents)}) }}
      </MutedText>
      <ul class="divide-y divide-(--border)">
        <li v-for="invoice in invoices.next" :key="invoice.id" class="flex flex-wrap items-center justify-between gap-2 py-2"
            :data-testid="`finance-overview-invoice-${invoice.id}`">
          <div class="min-w-0">
            <AppLink :href="`/station/finance/invoices/${invoice.id}`" class="font-medium">
              {{ invoice.counterpartyName || t('finance.overview.invoiceUnnamed') }}
            </AppLink>
            <MutedText tag="p" size="sm">
              {{ invoice.dueDate ? t('finance.overview.dueOn', {date: formatDate(invoice.dueDate)}) : t('finance.overview.noDueDate') }}
            </MutedText>
          </div>
          <span class="font-mono" :class="invoice.direction === InvoiceDirection.OUTGOING ? 'text-success' : ''">
            {{ invoice.amountCents === null ? t('finance.overview.notChecked') : formatCents(invoice.amountCents) }}
          </span>
        </li>
      </ul>
    </NeutralContainer>
  </section>
</template>

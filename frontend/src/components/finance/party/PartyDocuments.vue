/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import OverviewList from '@/components/finance/OverviewList.vue'
import InvoiceStatusBadge from '@/components/finance/InvoiceStatusBadge.vue'
import type {FinanceDocument} from '@/api/generated/schema'
import {localFinanceSource} from '@/components/finance/financeSource'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/**
 * The documents issued to one member or address book entry, invoices and donation receipts: each with its number,
 * the day it was issued and its amount, an invoice as a link to its page and a receipt to the confirmations.
 */
defineProps<{
  documents: readonly FinanceDocument[]
}>()

const {t} = useI18n()
const source = localFinanceSource()

function hrefOf(document: FinanceDocument): string {
  return document.invoiceId !== null ? source.invoiceHref(document.invoiceId) : '/station/finance/documents'
}
</script>

<template>
  <OverviewList :title="t('finance.party.documents')" test-id="finance-party-documents"
                :summary="t('finance.party.documentSums', {count: documents.length})"
                :items="[...documents]" :item-key="document => document.id" :href="hrefOf"
                :row-test-id="document => `finance-party-document-${document.id}`">
    <template #title="{item}">{{ item.reference }}</template>
    <template #subline="{item}">{{ t(`finance.party.documentKind.${item.kind}`) }} · {{ formatDate(item.issuedOn) }}</template>
    <template #trailing="{item}">
      <InvoiceStatusBadge v-if="item.invoiceStatus" :status="item.invoiceStatus"/>
      <span class="font-mono">{{ formatCents(item.amountCents) }}</span>
    </template>
  </OverviewList>
</template>

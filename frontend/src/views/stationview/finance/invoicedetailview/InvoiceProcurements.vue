/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {InvoiceProcurement} from '@/api/generated/schema'
import {procurement} from '@/api'
import {formatCents} from '@/components/finance/money'

/**
 * The procurements bought on an invoice, each with what it is, who it is for and its price, leading to the
 * procurement page. Nothing shows for an invoice no procurement names.
 */
const props = defineProps<{
  invoiceId: number
}>()

const {t} = useI18n()
const procurements = ref<InvoiceProcurement[]>([])

watch(() => props.invoiceId, async id => {
  procurements.value = await procurement.listInvoiceProcurements(id).catch(() => [])
}, {immediate: true})

function what(entry: InvoiceProcurement): string {
  const parts = [entry.inventoryName, entry.sizeLabel, entry.memberName]
  return parts.filter(part => !!part).join(' · ')
}
</script>

<template>
  <NeutralContainer v-if="procurements.length > 0" class="space-y-2" data-testid="finance-invoice-procurements">
    <SubHeader>{{ t('finance.invoices.procurements') }}</SubHeader>
    <ul class="space-y-1 text-sm">
      <li v-for="entry in procurements" :key="entry.id" class="flex items-center justify-between gap-2 flex-wrap"
          data-testid="finance-invoice-procurement">
        <NuxtLink :to="{name: 'inventory-procurement', query: {entry: entry.id}}" class="underline">{{ what(entry) }}</NuxtLink>
        <span class="text-(--text-muted)">
          {{ entry.priceCents == null ? t('finance.invoices.procurementNoPrice') : formatCents(entry.priceCents) }}
        </span>
      </li>
    </ul>
  </NeutralContainer>
</template>

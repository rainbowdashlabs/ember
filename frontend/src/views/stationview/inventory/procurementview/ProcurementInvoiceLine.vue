/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import InvoiceStatusBadge from '@/components/finance/InvoiceStatusBadge.vue'
import {InvoiceStatus, type ProcurementInvoice} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'

/**
 * The invoice an order was bought on. A reader of the invoice sees where it stands, who it is from with its
 * number and amount, and reaches it in the finances. Anybody else sees where it stands and nothing more, and
 * while it waits in the inbox only that it was handed in. For an invoice covering further orders, their number shows.
 */
const props = defineProps<{
  invoice: ProcurementInvoice
}>()

const {t} = useI18n()

const handedIn = computed(() => !props.invoice.readable && props.invoice.status === InvoiceStatus.INBOX)

const label = computed(() => {
  const parts = [props.invoice.counterpartyName, props.invoice.invoiceNumber]
  if (props.invoice.amountCents != null) parts.push(formatCents(props.invoice.amountCents))
  const named = parts.filter(part => !!part).join(' · ')
  return named || t('procurement.invoiceOpen')
})
</script>

<template>
  <span class="flex items-center gap-2 flex-wrap text-sm" data-testid="procurement-invoice">
    <span>{{ t('procurement.invoice') }}</span>
    <span v-if="handedIn" data-testid="procurement-invoice-handed-in">{{ t('procurement.invoiceHandedIn') }}</span>
    <InvoiceStatusBadge v-else :status="invoice.status"/>
    <NuxtLink v-if="invoice.readable && invoice.id != null" :to="{name: 'finance-invoice', params: {id: invoice.id}}"
              class="underline" data-testid="procurement-invoice-link">{{ label }}</NuxtLink>
    <span v-if="invoice.procurements > 1" class="text-(--text-muted)" data-testid="procurement-invoice-shared">
      {{ t('procurement.invoiceShared', {n: invoice.procurements - 1}) }}
    </span>
  </span>
</template>

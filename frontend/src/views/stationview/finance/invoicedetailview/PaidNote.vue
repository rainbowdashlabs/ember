/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import AppLink from '@/components/navigation/AppLink.vue'
import {InvoiceDirection, type FinanceInvoice} from '@/api/generated/schema'
import {formatDate} from '@/util/format'

/** The day a paid invoice was paid in full, the account it was paid from or, for one sent, paid into and its last booking by its reference where known. */
defineProps<{
  invoice: FinanceInvoice
  accountName: string
  /** The reference of the last booking that paid on it, `2026-0007` or `2026/27-0007`, or nothing while it is not known. */
  booking: string | null
  /** Where the account it was paid from or into is. */
  accountHref?: string
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-2">
    <p>
      <span data-testid="finance-invoice-paid-line">{{ t('finance.payment.paidLine', {date: formatDate(invoice.paidOn)}) }}</span> <template v-if="invoice.accountId !== null"><span>{{ invoice.direction === InvoiceDirection.OUTGOING ? t('finance.payment.intoAccount') : t('finance.payment.fromAccount') }}</span> <AppLink :href="accountHref ?? `/station/finance/accounts/${invoice.accountId}`" data-testid="finance-invoice-paid-account">{{ accountName }}</AppLink></template> <span v-if="booking" data-testid="finance-invoice-paid-booking">{{ t('finance.payment.bookingNumber', {number: booking}) }}</span>
    </p>
  </div>
</template>

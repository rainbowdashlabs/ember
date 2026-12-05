/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import AppLink from '@/components/navigation/AppLink.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {InvoiceDirection, type FinanceInvoice} from '@/api/generated/schema'
import {formatDate} from '@/util/format'

/** The day a paid invoice was paid, the account it was paid from or, for one sent, paid into and the booking by year and number where known, with a button to take the payment back. */
defineProps<{
  invoice: FinanceInvoice
  accountName: string
  /** The booking that paid it by year and number, `2026-0007`, or nothing while it is not known. */
  booking: string | null
  /** Whether the payment may be taken back here. */
  undoable: boolean
  /** Where the account it was paid from or into is. */
  accountHref?: string
}>()

const emit = defineEmits<{
  undo: []
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-2">
    <p>
      <span data-testid="finance-invoice-paid-line">{{ t('finance.payment.paidLine', {date: formatDate(invoice.paidOn)}) }}</span>
      <template v-if="invoice.accountId !== null">
        {{ invoice.direction === InvoiceDirection.OUTGOING ? t('finance.payment.intoAccount') : t('finance.payment.fromAccount') }}
        <AppLink :href="accountHref ?? `/station/finance/accounts/${invoice.accountId}`" data-testid="finance-invoice-paid-account">{{ accountName }}</AppLink>
      </template>
      <span v-if="booking" data-testid="finance-invoice-paid-booking">{{ t('finance.payment.bookingNumber', {number: booking}) }}</span>
    </p>
    <SecondaryButton v-if="undoable" :icon="['fas', 'rotate-left']" data-testid="finance-payment-undo" @click="emit('undo')">
      {{ t('finance.payment.undo') }}
    </SecondaryButton>
  </div>
</template>

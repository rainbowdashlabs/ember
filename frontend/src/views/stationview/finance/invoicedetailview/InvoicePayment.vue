/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import IconButton from '@/components/button/IconButton.vue'
import {InvoiceStatus, type ClaimPaymentLine, type InvoiceView} from '@/api/generated/schema'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {formatCents} from '@/components/finance/money'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {bookingReference} from '@/components/finance/financialYear'
import {formatDate} from '@/util/format'
import PaidNote from './PaidNote.vue'

/**
 * What was paid on an invoice. A paid invoice shows the day, the account it was booked on and its last booking, as on
 * the stamp of the copy; a partly paid one shows what was paid and what is still open. Below, every booking that paid
 * on it is listed with its day, amount and number. Whoever keeps the account's books takes a single payment back
 * after a question, which removes its booking, and with it the stamped copy of an invoice paid in full; a closed
 * year refuses it, and the refusal shows here.
 */
const props = withDefaults(defineProps<{
  view: InvoiceView
  accountName: string
  /** The month the station's financial years start in, which the booking's year is named by. */
  startMonth: number
  /** Whether the reader keeps the books of the invoice's account. */
  keepsBooks: boolean
  onUndone: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

const {t} = useI18n()
const paid = computed(() => props.view.invoice.status === InvoiceStatus.PAID)
const bookingLabel = computed(() => props.view.bookingNumber === null || props.view.bookingYear === null
  ? null
  : bookingReference(props.view.bookingYear, props.view.bookingNumber, props.startMonth))
const openCents = computed(() => Math.max(0, (props.view.invoice.amountCents ?? 0) - props.view.invoice.paidCents))

const {show: undoOpen, request: requestUndo, confirm: confirmUndo, failure} = useConfirmAction<ClaimPaymentLine>({
  onConfirm: payment => props.source.undoClaimPayment(props.view.invoice.accountId ?? 0, props.view.invoice.claimId, payment.bookingId),
  onSuccess: () => props.onUndone(),
})
</script>

<template>
  <NeutralContainer class="space-y-2" data-testid="finance-invoice-paid">
    <PaidNote v-if="paid" :invoice="view.invoice" :account-href="source.accountHref(view.invoice.accountId ?? 0)" :account-name="accountName" :booking="bookingLabel"/>
    <p v-else data-testid="finance-invoice-part-paid">
      {{ t('finance.payment.partLine', {paid: formatCents(view.invoice.paidCents), amount: formatCents(view.invoice.amountCents ?? 0), open: formatCents(openCents)}) }}
    </p>
    <ul class="divide-y divide-(--border)">
      <li v-for="payment in view.payments" :key="payment.bookingId" class="flex items-center justify-between gap-2 py-1"
          :data-testid="`finance-invoice-payment-${payment.bookingId}`">
        <span>{{ formatDate(payment.bookedOn) }} · {{ t('finance.payment.bookingNumber', {number: bookingReference(payment.year, payment.number, startMonth)}) }}</span>
        <span class="flex items-center gap-1">
          <span class="font-mono">{{ formatCents(payment.amountCents) }}</span>
          <IconButton v-if="keepsBooks" :icon="['fas', 'rotate-left']" :label="t('finance.payment.undo')"
                      :data-testid="`finance-payment-undo-${payment.bookingId}`" @click="requestUndo(payment)"/>
        </span>
      </li>
    </ul>
    <FailureAlert :failure="failure"/>
    <ConfirmDeleteModal v-model="undoOpen" :message="t('finance.payment.undoConfirm')" :confirm-label="t('finance.payment.undo')"
                        confirm-test-id="finance-payment-undo-confirm" @confirm="confirmUndo"/>
  </NeutralContainer>
</template>

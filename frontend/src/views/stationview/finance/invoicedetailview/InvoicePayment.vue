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
import type {FinanceInvoice, InvoiceView} from '@/api/generated/schema'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {bookingReference} from '@/components/finance/financialYear'
import PaidNote from './PaidNote.vue'

/**
 * How a paid invoice was paid: the day, the account it was booked on, and the booking by its year and
 * number, written as on the stamp of the copy. Whoever keeps the account's books may take
 * the payment back after a question, which removes the booking and the stamped copy; a closed year
 * refuses it, and the refusal shows here.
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
const bookingLabel = computed(() => props.view.bookingNumber === null || props.view.bookingYear === null
  ? null
  : bookingReference(props.view.bookingYear, props.view.bookingNumber, props.startMonth))

const {show: undoOpen, request: requestUndo, confirm: confirmUndo, failure} = useConfirmAction<FinanceInvoice>({
  onConfirm: invoice => props.source.undoInvoicePayment(invoice.id),
  onSuccess: () => props.onUndone(),
})
</script>

<template>
  <NeutralContainer class="space-y-2" data-testid="finance-invoice-paid">
    <PaidNote :invoice="view.invoice" :account-href="source.accountHref(view.invoice.accountId ?? 0)" :account-name="accountName" :booking="bookingLabel" :undoable="keepsBooks" @undo="requestUndo(view.invoice)"/>
    <FailureAlert :failure="failure"/>
    <ConfirmDeleteModal v-model="undoOpen" :message="t('finance.payment.undoConfirm')" :confirm-label="t('finance.payment.undo')"
                        confirm-test-id="finance-payment-undo-confirm" @confirm="confirmUndo"/>
  </NeutralContainer>
</template>

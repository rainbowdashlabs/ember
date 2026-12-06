/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDuesEntry, FinanceDuesPayment} from '@/api/generated/schema'
import {listDuesPayments, undoDuesPayment} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {bookingReference} from '@/components/finance/financialYear'
import {formatCents} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {formatDate} from '@/util/format'

/**
 * The bookings that paid one member's dues, each with its day, amount and booking number; a payment the partner
 * station collecting the dues booked is shown as booked there. Whoever keeps the
 * books takes a payment back here, which removes its booking.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  entry: FinanceDuesEntry | null
  keepsBooks: boolean
  startMonth: number
  onChanged: () => Promise<void> | void
}>()

const {t} = useI18n()
const payments = ref<FinanceDuesPayment[]>([])

const loader = useAsyncAction(async () => {
  payments.value = props.entry ? await listDuesPayments(props.entry.id) : []
})

const {show: undoOpen, request: requestUndo, confirm: confirmUndo, failure: undoFailure} = useConfirmAction<FinanceDuesPayment>({
  onConfirm: payment => undoDuesPayment(payment.entryId, payment.bookingId),
  onSuccess: async () => {
    await loader.run()
    await props.onChanged()
  },
})

watch(open, isOpen => {
  if (isOpen) void loader.run()
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div v-if="entry" class="space-y-4">
      <SubHeader>{{ t('finance.dues.paymentsTitle', {member: entry.memberName}) }}</SubHeader>
      <FailureAlert :failure="undoFailure"/>
      <AsyncSection :loading="loader.running.value" :failure="loader.failure.value" :empty="payments.length === 0"
                    :empty-message="t('finance.dues.paymentsEmpty')" spinner-size="md">
        <ul class="divide-y divide-(--border)">
          <li v-for="payment in payments" :key="payment.bookingId" class="flex items-center justify-between gap-2 py-2"
              :data-testid="`finance-dues-payment-${payment.bookingId}`">
            <span v-if="payment.reported">{{ formatDate(payment.bookedOn) }} · {{ t('finance.dues.bookedByPartner') }}</span>
            <span v-else>{{ formatDate(payment.bookedOn) }} · {{ t('finance.dues.booking', {number: bookingReference(payment.year, payment.number, startMonth)}) }}</span>
            <span class="flex items-center gap-1">
              <span class="font-mono">{{ formatCents(payment.amountCents) }}</span>
              <IconButton v-if="keepsBooks" :icon="['fas', 'rotate-left']" :label="t('finance.dues.undoPayment')"
                          :data-testid="`finance-dues-payment-undo-${payment.bookingId}`" @click="requestUndo(payment)"/>
            </span>
          </li>
        </ul>
      </AsyncSection>
      <ButtonRow align="end">
        <SecondaryButton @click="open = false">{{ t('common.close') }}</SecondaryButton>
      </ButtonRow>
    </div>
    <ConfirmDeleteModal v-model="undoOpen" :message="t('finance.dues.undoConfirm')" :confirm-label="t('finance.dues.undoPayment')"
                        confirm-test-id="finance-dues-payment-undo-confirm" @confirm="confirmUndo"/>
  </Modal>
</template>

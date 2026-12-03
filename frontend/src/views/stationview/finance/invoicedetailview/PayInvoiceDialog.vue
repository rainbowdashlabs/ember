/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceInvoice} from '@/api/generated/schema'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Pays an open invoice: on the day given, it is booked on the invoice's account with the invoice's
 * category and payee, as spending for an invoice received and as income for one sent. A PDF is kept
 * with a stamp from then on. The purpose starts as the invoice number.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  invoice: FinanceInvoice
  /** The station's day, which the payment is booked on unless another is chosen. */
  today: string
  onPaid: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

const {t} = useI18n()
const paidOn = ref('')
const purpose = ref('')

const {running, failure, run: pay, clearError} = useAsyncAction(async () => {
  await props.source.payInvoice(props.invoice.id, {paidOn: paidOn.value, purpose: purpose.value.trim() || null})
  open.value = false
  await props.onPaid()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  paidOn.value = props.today
  purpose.value = props.invoice.invoiceNumber
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <SubHeader>{{ t('finance.payment.title') }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('finance.payment.hint') }}</MutedText>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.payment.paidOn')">
          <DateInput v-model="paidOn" data-testid="finance-payment-day"/>
        </LabelledField>
        <LabelledField :label="t('finance.bookings.purpose')" hint>
          <TextInput v-model="purpose" maxlength="140" data-testid="finance-payment-purpose"/>
        </LabelledField>
      </div>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'money-bill-wave']" :disabled="running || paidOn === ''" data-testid="finance-payment-submit" @click="pay">
          {{ t('finance.payment.pay') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>

/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {onBeforeUnmount, ref, watch} from 'vue'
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
import {getPaymentCode} from '@/api/finance'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * Pays an open invoice: on the day given, it is booked on the invoice's account with the invoice's
 * category and payee, as spending for an invoice received and as income for one sent. A PDF is kept
 * with a stamp from then on. The purpose starts as the invoice number. Where the payee's IBAN is known, a payment
 * code over the amount and the invoice number shows, so a banking app fills the transfer.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  invoice: FinanceInvoice
  /** The station's day, which the payment is booked on unless another is chosen. */
  today: string
  onPaid: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
  /** Where the payment code of the invoice is drawn, or null where none is offered. */
  codePath?: string | null
}>(), {source: () => localFinanceSource(), codePath: null})

const {t} = useI18n()
const paidOn = ref('')
const purpose = ref('')

const {running, failure, run: pay, clearError} = useAsyncAction(async () => {
  await props.source.payInvoice(props.invoice.id, {paidOn: paidOn.value, purpose: purpose.value.trim() || null})
  open.value = false
  await props.onPaid()
})

const picture = ref<string | null>(null)

function letGo() {
  if (picture.value) URL.revokeObjectURL(picture.value)
  picture.value = null
}

/** Draws the code, and lets it go at once where the dialog has closed by the time it arrives. */
async function drawCode(path: string) {
  const code = await getPaymentCode(path, {amountCents: null, text: props.invoice.invoiceNumber}).catch(() => null)
  if (!code) return
  const address = URL.createObjectURL(code)
  if (!open.value) {
    URL.revokeObjectURL(address)
    return
  }
  letGo()
  picture.value = address
}

watch(open, isOpen => {
  letGo()
  if (!isOpen) return
  clearError()
  paidOn.value = props.today
  purpose.value = props.invoice.invoiceNumber
  if (props.codePath) void drawCode(props.codePath)
}, {immediate: true})

onBeforeUnmount(letGo)
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.payment.title') }}</SubHeader>
        <HintIcon :text="t('finance.payment.hint')"/>
      </div>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.payment.paidOn')">
          <DateInput v-model="paidOn" data-testid="finance-payment-day"/>
        </LabelledField>
        <LabelledField :label="t('finance.bookings.purpose')" hint>
          <TextInput v-model="purpose" maxlength="140" data-testid="finance-payment-purpose"/>
        </LabelledField>
      </div>
      <div v-if="picture" class="flex flex-col items-center gap-2">
        <img :src="picture" :alt="t('finance.payment.codeAlt')" class="h-48 w-48 rounded bg-white p-2" data-testid="finance-payment-code"/>
        <MutedText tag="p" size="sm" class="text-center">{{ t('finance.paymentCode.scan') }}</MutedText>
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

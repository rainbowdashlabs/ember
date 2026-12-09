/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceInvoice} from '@/api/generated/schema'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import FormDialog from '@/components/feedback/FormDialog.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import MoneyInput from '@/components/finance/MoneyInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {useDialogForm} from '@/composables/useDialogForm'
import {usePaymentCodePicture} from '@/composables/usePaymentCodePicture'

/**
 * Pays on an open invoice: on the day given, the amount is booked on the invoice's account with the invoice's
 * category and payee, as spending for an invoice received and as income for one sent. The amount starts as the open
 * rest; less is a part payment. Once the invoice is paid in full, a PDF is kept with a stamp. The purpose starts as
 * the invoice number. Where the payee's IBAN is known, a payment code over the open rest and the invoice number
 * shows, so a banking app fills the transfer.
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
const amountCents = ref<number | null>(null)
const amountInvalid = ref(false)
const openCents = computed(() => Math.max(0, (props.invoice.amountCents ?? 0) - props.invoice.paidCents))

const {picture, draw: drawCode, release} = usePaymentCodePicture(open)

const {running, failure, run: pay} = useDialogForm(open, () => {
  release()
  paidOn.value = props.today
  purpose.value = props.invoice.invoiceNumber
  amountCents.value = openCents.value
  const partlyPaid = props.invoice.paidCents > 0
  if (props.codePath) {
    void drawCode(props.codePath, {amountCents: partlyPaid ? openCents.value : null, text: props.invoice.invoiceNumber}).catch(() => undefined)
  }
}, async () => {
  await props.source.payInvoice(props.invoice.id, {
    paidOn: paidOn.value,
    amountCents: amountCents.value,
    purpose: purpose.value.trim() || null,
  })
}, () => props.onPaid())
</script>

<template>
  <FormDialog v-model="open" :title="t('finance.payment.title')" :hint="t('finance.payment.hint')" :submit-label="t('finance.payment.pay')"
              :submit-icon="['fas', 'money-bill-wave']" :failure="failure" :running="running"
              :disabled="paidOn === '' || amountInvalid || amountCents === null || amountCents <= 0"
              submit-testid="finance-payment-submit" @submit="pay">
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.payment.paidOn')">
        <DateInput v-model="paidOn" data-testid="finance-payment-day"/>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.payment.amount')" :help="t('finance.payment.amountHint')">
        <MoneyInput v-model="amountCents" v-model:invalid="amountInvalid" data-testid="finance-payment-amount"/>
      </LabelledField>
      <LabelledField :label="t('finance.bookings.purpose')" hint>
        <TextInput v-model="purpose" maxlength="140" data-testid="finance-payment-purpose"/>
      </LabelledField>
    </div>
    <div v-if="picture" class="flex flex-col items-center gap-2">
      <img :src="picture" :alt="t('finance.payment.codeAlt')" class="h-48 w-48 rounded bg-white p-2" data-testid="finance-payment-code"/>
      <MutedText tag="p" size="sm" class="text-center">{{ t('finance.paymentCode.scan') }}</MutedText>
    </div>
  </FormDialog>
</template>

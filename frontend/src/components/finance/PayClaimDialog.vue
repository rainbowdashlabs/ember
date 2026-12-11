/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import FormDialog from '@/components/feedback/FormDialog.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PaymentFields from '@/components/finance/PaymentFields.vue'
import {useDialogForm} from '@/composables/useDialogForm'
import {usePaymentCodePicture} from '@/composables/usePaymentCodePicture'

/**
 * Pays on an open item of an account, an invoice, dues or a partner station's dues, through its owner: on the day
 * given, the amount is booked on the item's account with its category and party, money going the item's way. The
 * amount starts as the open rest; less is a part payment. Where a payment code can be drawn, it shows over the open
 * rest, so a banking app fills the transfer.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  /** The account the item is paid on. */
  accountId: number
  /** The item. */
  claimId: number
  /** What is still owed. */
  openCents: number
  /** Whether something was paid on it already, which the payment code then asks for the open rest only. */
  partlyPaid?: boolean
  /** The purpose the payment starts with. */
  purpose: string
  /** A line on what is paid, or nothing. */
  summary?: string
  /** The hint under the title, the one for any open item where left out. */
  hint?: string
  /** The station's day, which the payment is booked on unless another is chosen. */
  today: string
  onPaid: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
  /** Where a payment code is drawn, or null where none is offered. */
  codePath?: string | null
}>(), {partlyPaid: false, summary: '', hint: undefined, source: () => localFinanceSource(), codePath: null})

const {t} = useI18n()
const paidOn = ref('')
const purposeText = ref('')
const amountCents = ref<number | null>(null)
const amountInvalid = ref(false)

const {picture, draw: drawCode, release} = usePaymentCodePicture(open)

const {running, failure, run: pay} = useDialogForm(open, () => {
  release()
  paidOn.value = props.today
  purposeText.value = props.purpose.slice(0, 140)
  amountCents.value = props.openCents
  if (props.codePath) {
    void drawCode(props.codePath, {amountCents: props.partlyPaid ? props.openCents : null, text: props.purpose}).catch(() => undefined)
  }
}, async () => {
  await props.source.payClaim(props.accountId, props.claimId, {
    paidOn: paidOn.value,
    amountCents: amountCents.value,
    purpose: purposeText.value.trim() || null,
  })
}, () => props.onPaid())
</script>

<template>
  <FormDialog v-model="open" :title="t('finance.payment.title')" :hint="hint ?? t('finance.claims.payHint')" :submit-label="t('finance.payment.pay')"
              :submit-icon="['fas', 'money-bill-wave']" :failure="failure" :running="running"
              :disabled="paidOn === '' || amountInvalid || amountCents === null || amountCents <= 0"
              submit-testid="finance-payment-submit" @submit="pay">
    <MutedText v-if="summary" tag="p">{{ summary }}</MutedText>
    <PaymentFields v-model:paid-on="paidOn" v-model:amount-cents="amountCents" v-model:amount-invalid="amountInvalid" v-model:purpose="purposeText"
                   :picture="picture" :test-ids="{day: 'finance-payment-day', amount: 'finance-payment-amount', purpose: 'finance-payment-purpose'}"/>
  </FormDialog>
</template>

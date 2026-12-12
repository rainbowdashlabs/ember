/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDuesEntry} from '@/api/generated/schema'
import {ownLedger} from '@/api/ledger'
import FormDialog from '@/components/feedback/FormDialog.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {duesLeft} from '@/components/finance/dues'
import {formatCents} from '@/components/finance/money'
import PaymentFields from '@/components/finance/PaymentFields.vue'
import {useDialogForm} from '@/composables/useDialogForm'

/**
 * Books a payment on open dues: income on the plan's account and category on the day given, naming the
 * member. The amount opens with what is left; a smaller one is a part payment, and parts add up.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  entry: FinanceDuesEntry | null
  today: string
  onPaid: () => Promise<void> | void
}>()

const {t} = useI18n()
const paidOn = ref('')
const cents = ref<number | null>(null)
const amountInvalid = ref(false)
const purpose = ref('')
const amountError = computed(() => amountInvalid.value || (cents.value !== null && cents.value <= 0) ? t('finance.paymentCode.amountInvalid') : '')

const {running, failure, run: pay} = useDialogForm(open, () => {
  paidOn.value = props.today
  cents.value = props.entry ? duesLeft(props.entry) : null
  purpose.value = props.entry?.planName.slice(0, 140) ?? ''
}, async () => {
  if (!props.entry) return false
  await ownLedger.payDues(props.entry.id, {
    paidOn: paidOn.value,
    amountCents: cents.value,
    purpose: purpose.value.trim() || null,
  })
}, () => props.onPaid())
</script>

<template>
  <FormDialog v-model="open" :ready="entry !== null" :title="t('finance.dues.pay')" :submit-icon="['fas', 'money-bill-wave']"
              :submit-label="t('finance.dues.pay')" :failure="failure" :running="running" :disabled="paidOn === '' || amountError !== ''"
              submit-testid="finance-dues-pay-submit" @submit="pay">
    <MutedText v-if="entry" tag="p">{{ t('finance.dues.summary', {member: entry.memberName, plan: entry.planName, amount: formatCents(duesLeft(entry))}) }}</MutedText>
    <PaymentFields v-model:paid-on="paidOn" v-model:amount-cents="cents" v-model:amount-invalid="amountInvalid" v-model:purpose="purpose"
                   :amount-help="t('finance.dues.payAmountHelp')" :amount-error="amountError"
                   :test-ids="{day: 'finance-dues-paid-on', amount: 'finance-dues-pay-amount', purpose: 'finance-dues-pay-purpose'}"/>
  </FormDialog>
</template>

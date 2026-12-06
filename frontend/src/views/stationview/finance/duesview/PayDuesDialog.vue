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
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {duesLeft} from '@/components/finance/dues'
import {centsAsInput, formatCents, parseEuro} from '@/components/finance/money'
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
const amount = ref('')
const purpose = ref('')
const cents = computed(() => parseEuro(amount.value))
const amountError = computed(() => amount.value.trim() !== '' && (cents.value === null || cents.value <= 0) ? t('finance.paymentCode.amountInvalid') : '')

const {running, failure, run: pay} = useDialogForm(open, () => {
  paidOn.value = props.today
  amount.value = props.entry ? centsAsInput(duesLeft(props.entry)) : ''
  purpose.value = props.entry?.planName.slice(0, 140) ?? ''
}, async () => {
  if (!props.entry) return false
  await ownLedger.payDues(props.entry.id, {
    paidOn: paidOn.value,
    amountCents: amount.value.trim() === '' ? null : cents.value,
    purpose: purpose.value.trim() || null,
  })
}, () => props.onPaid())
</script>

<template>
  <FormDialog v-model="open" :ready="entry !== null" :title="t('finance.dues.pay')" :submit-icon="['fas', 'money-bill-wave']"
              :submit-label="t('finance.dues.pay')" :failure="failure" :running="running" :disabled="paidOn === '' || amountError !== ''"
              submit-testid="finance-dues-pay-submit" @submit="pay">
    <MutedText v-if="entry" tag="p">{{ t('finance.dues.summary', {member: entry.memberName, plan: entry.planName, amount: formatCents(duesLeft(entry))}) }}</MutedText>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.payment.paidOn')">
        <DateInput v-model="paidOn" data-testid="finance-dues-paid-on"/>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.dues.amount')" :help="t('finance.dues.payAmountHelp')" :error="amountError" hint>
        <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-dues-pay-amount"/>
      </LabelledField>
      <LabelledField :label="t('finance.bookings.purpose')" hint class="sm:col-span-2">
        <TextInput v-model="purpose" maxlength="140" data-testid="finance-dues-pay-purpose"/>
      </LabelledField>
    </div>
  </FormDialog>
</template>

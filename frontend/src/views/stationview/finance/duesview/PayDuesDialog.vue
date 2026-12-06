/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDuesEntry} from '@/api/generated/schema'
import {ownLedger} from '@/api/ledger'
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
import {duesLeft} from '@/components/finance/dues'
import {centsAsInput, formatCents, parseEuro} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'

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

const {running, failure, run: pay, clearError} = useAsyncAction(async () => {
  if (!props.entry) return
  await ownLedger.payDues(props.entry.id, {
    paidOn: paidOn.value,
    amountCents: amount.value.trim() === '' ? null : cents.value,
    purpose: purpose.value.trim() || null,
  })
  open.value = false
  await props.onPaid()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  paidOn.value = props.today
  amount.value = props.entry ? centsAsInput(duesLeft(props.entry)) : ''
  purpose.value = props.entry?.planName.slice(0, 140) ?? ''
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div v-if="entry" class="space-y-4">
      <SubHeader>{{ t('finance.dues.pay') }}</SubHeader>
      <MutedText tag="p">{{ t('finance.dues.summary', {member: entry.memberName, plan: entry.planName, amount: formatCents(duesLeft(entry))}) }}</MutedText>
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
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'money-bill-wave']" :disabled="running || paidOn === '' || amountError !== ''" data-testid="finance-dues-pay-submit"
                       @click="pay">
          {{ t('finance.dues.pay') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>

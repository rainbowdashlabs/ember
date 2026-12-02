/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceReimbursement} from '@/api/generated/schema'
import {payReimbursement} from '@/api/finance'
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
import {formatCents} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import MemberPayout from './MemberPayout.vue'

/**
 * Pays an approved reimbursement: the money is booked on its account as spending on the day given, and its
 * receipt is paid. Where it goes shows first, with a payment code for the banking app.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  reimbursement: FinanceReimbursement | null
  today: string
  onPaid: () => Promise<void> | void
}>()

const {t} = useI18n()
const paidOn = ref('')
const purpose = ref('')

const {running, failure, run: pay, clearError} = useAsyncAction(async () => {
  if (!props.reimbursement) return
  await payReimbursement(props.reimbursement.id, {paidOn: paidOn.value, purpose: purpose.value.trim() || null})
  open.value = false
  await props.onPaid()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  paidOn.value = props.today
  purpose.value = props.reimbursement ? t('finance.reimbursements.purpose', {description: props.reimbursement.description}).slice(0, 140) : ''
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div v-if="reimbursement" class="space-y-4">
      <SubHeader>{{ t('finance.reimbursements.payTitle') }}</SubHeader>
      <MutedText tag="p">{{ t('finance.reimbursements.summary', {member: reimbursement.memberName, description: reimbursement.description, amount: formatCents(reimbursement.amountCents)}) }}</MutedText>
      <MemberPayout :reimbursement="reimbursement"/>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.payment.paidOn')">
          <DateInput v-model="paidOn" data-testid="finance-reimbursement-paid-on"/>
        </LabelledField>
        <LabelledField :label="t('finance.bookings.purpose')" hint>
          <TextInput v-model="purpose" maxlength="140" data-testid="finance-reimbursement-purpose"/>
        </LabelledField>
      </div>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'money-bill-wave']" :disabled="running || paidOn === ''" data-testid="finance-reimbursement-pay-submit" @click="pay">
          {{ t('finance.payment.pay') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>

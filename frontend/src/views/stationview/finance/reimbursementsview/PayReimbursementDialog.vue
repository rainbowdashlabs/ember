/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceReimbursement} from '@/api/generated/schema'
import {payReimbursement} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatCents} from '@/components/finance/money'
import {useDialogForm} from '@/composables/useDialogForm'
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

const {running, failure, run: pay} = useDialogForm(open, () => {
  paidOn.value = props.today
  purpose.value = props.reimbursement ? t('finance.reimbursements.purpose', {description: props.reimbursement.description}).slice(0, 140) : ''
}, async () => {
  if (!props.reimbursement) return false
  await payReimbursement(props.reimbursement.id, {paidOn: paidOn.value, purpose: purpose.value.trim() || null})
}, () => props.onPaid())
</script>

<template>
  <FormDialog v-model="open" :ready="reimbursement !== null" :title="t('finance.reimbursements.payTitle')" :submit-icon="['fas', 'money-bill-wave']"
              :submit-label="t('finance.payment.pay')" :failure="failure" :running="running" :disabled="paidOn === ''"
              submit-testid="finance-reimbursement-pay-submit" @submit="pay">
    <template v-if="reimbursement">
      <MutedText tag="p">{{ t('finance.reimbursements.summary', {member: reimbursement.memberName, description: reimbursement.description, amount: formatCents(reimbursement.amountCents)}) }}</MutedText>
      <MemberPayout :reimbursement="reimbursement"/>
    </template>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.payment.paidOn')">
        <DateInput v-model="paidOn" data-testid="finance-reimbursement-paid-on"/>
      </LabelledField>
      <LabelledField :label="t('finance.bookings.purpose')" hint>
        <TextInput v-model="purpose" maxlength="140" data-testid="finance-reimbursement-purpose"/>
      </LabelledField>
    </div>
  </FormDialog>
</template>

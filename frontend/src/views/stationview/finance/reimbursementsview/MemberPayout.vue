/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import {ReimbursementStatus, type FinanceReimbursement} from '@/api/generated/schema'
import {getMemberBank, getReimbursementPayee, invoicePaymentCodePath, memberPaymentCodePath} from '@/api/finance'
import {formatIban} from '@/components/finance/iban'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * Where a reimbursement is paid to: the member's bank details with a payment code for the banking app,
 * filled with the amount and the purpose, a hint that the member has given no bank details, or, for a reader
 * whose request for them is refused, a hint that only those who keep the books see them. For a reimbursement a
 * partner organisation forwarded, the bank details come with it; its payment code is drawn from its receipt once
 * it is approved.
 */
const props = defineProps<{
  reimbursement: FinanceReimbursement
}>()

const {t} = useI18n()
/** Who is paid and where, as the code dialog needs it. */
interface Payout {
  holder: string
  iban: string
}

const bank = ref<Payout | null>(null)
const refused = ref(false)
const codeOpen = ref(false)

const fromPartner = computed(() => props.reimbursement.originRef !== null)
const codePath = computed(() => {
  const memberId = props.reimbursement.memberId
  if (memberId !== null) return memberPaymentCodePath(memberId)
  const invoiceId = props.reimbursement.invoiceId
  return fromPartner.value && invoiceId !== null && props.reimbursement.status === ReimbursementStatus.APPROVED
    ? invoicePaymentCodePath(invoiceId)
    : null
})

async function payoutOf(reimbursement: FinanceReimbursement): Promise<Payout | null> {
  if (reimbursement.originRef !== null) {
    const payee = await getReimbursementPayee(reimbursement.id)
    return payee.iban === null ? null : {holder: payee.name, iban: payee.iban}
  }
  if (reimbursement.memberId === null) return null
  const details = await getMemberBank(reimbursement.memberId)
  return details ? {holder: details.accountHolder, iban: details.iban} : null
}

const {loading} = useAsyncLoader(async () => {
  refused.value = false
  bank.value = await payoutOf(props.reimbursement).catch(() => {
    refused.value = true
    return null
  })
})
</script>

<template>
  <div v-if="!loading" class="space-y-2" data-testid="finance-reimbursement-payout">
    <template v-if="bank">
      <MutedText tag="p" size="sm">{{ t('finance.reimbursements.payTo', {holder: bank.holder}) }}</MutedText>
      <p class="font-mono" data-testid="finance-reimbursement-payout-iban">{{ formatIban(bank.iban) }}</p>
      <MutedText v-if="fromPartner" tag="p" size="sm" data-testid="finance-reimbursement-partner-payee">{{ t('finance.reimbursements.partnerPayee') }}</MutedText>
      <SecondaryButton v-if="codePath" :icon="['fas', 'qrcode']" data-testid="finance-reimbursement-payout-code" @click="codeOpen = true">
        {{ t('finance.paymentCode.open') }}
      </SecondaryButton>
      <PaymentCodeDialog v-if="codePath" v-model="codeOpen" :path="codePath" :payee="bank.holder"
                         :initial-amount-cents="reimbursement.amountCents" :initial-purpose="t('finance.reimbursements.purpose', {description: reimbursement.description})"/>
    </template>
    <Alert v-else-if="fromPartner && refused" variant="error" data-testid="finance-reimbursement-partner-payee-failed">{{ t('finance.reimbursements.partnerPayeeFailed') }}</Alert>
    <Alert v-else-if="fromPartner" variant="info" data-testid="finance-reimbursement-partner-no-bank">{{ t('finance.reimbursements.partnerNoBank') }}</Alert>
    <Alert v-else-if="refused" variant="info" data-testid="finance-reimbursement-bank-hidden">{{ t('finance.reimbursements.bankHidden') }}</Alert>
    <Alert v-else variant="info" data-testid="finance-reimbursement-no-bank">{{ t('finance.reimbursements.noBank') }}</Alert>
  </div>
</template>

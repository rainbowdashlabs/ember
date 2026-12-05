/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import type {FinanceReimbursement, MemberBankDetails} from '@/api/generated/schema'
import {getMemberBank, memberPaymentCodePath} from '@/api/finance'
import {formatIban} from '@/components/finance/accounts'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * Where a reimbursement is paid to: the member's bank details with a payment code for the banking app,
 * filled with the amount and the purpose, a hint that the member has given no bank details, or, for a reader
 * whose request for them is refused, a hint that only those who keep the books see them.
 */
const props = defineProps<{
  reimbursement: FinanceReimbursement
}>()

const {t} = useI18n()
const bank = ref<MemberBankDetails | null>(null)
const refused = ref(false)
const codeOpen = ref(false)

const {loading} = useAsyncLoader(async () => {
  const memberId = props.reimbursement.memberId
  refused.value = false
  bank.value = memberId === null ? null : await getMemberBank(memberId).catch(() => {
    refused.value = true
    return null
  })
})
</script>

<template>
  <div v-if="!loading" class="space-y-2" data-testid="finance-reimbursement-payout">
    <template v-if="bank && reimbursement.memberId !== null">
      <MutedText tag="p" size="sm">{{ t('finance.reimbursements.payTo', {holder: bank.accountHolder}) }}</MutedText>
      <p class="font-mono" data-testid="finance-reimbursement-payout-iban">{{ formatIban(bank.iban) }}</p>
      <SecondaryButton :icon="['fas', 'qrcode']" data-testid="finance-reimbursement-payout-code" @click="codeOpen = true">
        {{ t('finance.paymentCode.open') }}
      </SecondaryButton>
      <PaymentCodeDialog v-model="codeOpen" :path="memberPaymentCodePath(reimbursement.memberId)" :payee="bank.accountHolder"
                         :initial-amount-cents="reimbursement.amountCents" :initial-purpose="t('finance.reimbursements.purpose', {description: reimbursement.description})"/>
    </template>
    <Alert v-else-if="refused" variant="info" data-testid="finance-reimbursement-bank-hidden">{{ t('finance.reimbursements.bankHidden') }}</Alert>
    <Alert v-else variant="info" data-testid="finance-reimbursement-no-bank">{{ t('finance.reimbursements.noBank') }}</Alert>
  </div>
</template>

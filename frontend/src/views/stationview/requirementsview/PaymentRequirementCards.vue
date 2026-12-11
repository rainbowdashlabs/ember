/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import BankTransferLines from '@/components/finance/BankTransferLines.vue'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import {duesLeft} from '@/components/finance/dues'
import {formatCents} from '@/components/finance/money'
import type {FinanceOwnDues} from '@/api/generated/schema'
import {ownDuesPaymentCodePath, reportDuesPaid} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {formatDate} from '@/util/format'

/**
 * The open payments of the reader and those they look after, each with what is left, when it is due and where to pay
 * it: payee, IBAN and purpose to copy, and the payment code a banking app scans. Reporting one as paid takes it off
 * the list; the treasurer confirms it once the money is booked.
 */
defineProps<{
  payments: readonly FinanceOwnDues[]
  onReported: () => Promise<void> | void
}>()

const {t} = useI18n()
const paying = ref<FinanceOwnDues | null>(null)
const codeOpen = ref(false)

function pay(own: FinanceOwnDues) {
  paying.value = own
  codeOpen.value = true
}

const report = useAsyncAction(async (own: FinanceOwnDues, onReported: () => Promise<void> | void) => {
  await reportDuesPaid(own.entry.id, true)
  await onReported()
})
</script>

<template>
  <NeutralContainer v-for="own in payments" :key="`payment-${own.entry.id}`" class="space-y-3"
                    :data-testid="`requirement-payment-${own.entry.id}`">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <span class="flex flex-wrap items-center gap-2">
        <SubHeader>{{ own.entry.planName }}</SubHeader>
        <InfoBadge v-if="own.ward">{{ own.entry.memberName }}</InfoBadge>
      </span>
      <span class="font-mono">{{ formatCents(duesLeft(own.entry)) }}</span>
    </div>
    <MutedText tag="p" size="sm">{{ t('finance.dues.dueOn', {date: formatDate(own.entry.dueOn)}) }}</MutedText>
    <BankTransferLines v-if="own.iban" :payee="own.payee" :iban="own.iban" :purpose="own.purpose"
                       :test-id="`requirement-payment-transfer-${own.entry.id}`"/>
    <FailureAlert :failure="report.failure.value"/>
    <ButtonRow>
      <PrimaryButton v-if="own.iban" :icon="['fas', 'qrcode']" :data-testid="`requirement-payment-code-${own.entry.id}`" @click="pay(own)">
        {{ t('finance.dues.payCode') }}
      </PrimaryButton>
      <SecondaryButton :icon="['fas', 'check']" :disabled="report.running.value" :data-testid="`requirement-payment-done-${own.entry.id}`"
                       @click="report.run(own, onReported)">
        {{ t('requirements.paymentDone') }}
      </SecondaryButton>
    </ButtonRow>
  </NeutralContainer>
  <PaymentCodeDialog v-if="paying" v-model="codeOpen" :path="ownDuesPaymentCodePath(paying.entry.id)" :payee="paying.payee"
                     :initial-amount-cents="duesLeft(paying.entry)" :initial-purpose="paying.purpose"/>
</template>

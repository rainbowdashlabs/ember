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
import TextInput from '@/components/input/text/TextInput.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {FinanceDuesEntry, FinanceDuesPayment} from '@/api/generated/schema'
import {listFederatedDuesPayments, payFederatedDues, undoFederatedDuesPayment} from '@/api/financeFederation'
import type {FinanceSource} from '@/components/finance/financeSource'
import {formatCents, parseEuro} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDate} from '@/util/format'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * The open dues paid into an account a partner station shares, for whoever keeps its books here: a payment is booked
 * with the amount typed, everything left where nothing is typed, and the payments of each entry can be taken back.
 * The plans themselves are set up by the station keeping the account.
 */
const props = defineProps<{
  source: FinanceSource
  /** The partner station keeping the account and the account's public identity. */
  partner: {stationUid: string, accountUid: string}
  accountId: number
  /** The station's day, which a payment is booked on. */
  today: string
  onChanged: () => Promise<void> | void
}>()

const {t} = useI18n()
const entries = ref<FinanceDuesEntry[]>([])
const amounts = ref<Record<number, string>>({})
const payments = ref<Record<number, FinanceDuesPayment[]>>({})

const {reload} = useAsyncLoader(async () => {
  entries.value = await props.source.openDues(props.accountId).catch(() => [])
})

const paying = useAsyncAction(async (entry: FinanceDuesEntry) => {
  const {stationUid, accountUid} = props.partner
  const typed = amounts.value[entry.id] ?? ''
  await payFederatedDues(stationUid, accountUid, entry.id, {
    paidOn: props.today, amountCents: typed.trim() === '' ? null : parseEuro(typed), purpose: null,
  })
  amounts.value = {...amounts.value, [entry.id]: ''}
  await reload()
  await props.onChanged()
})

const showing = useAsyncAction(async (entry: FinanceDuesEntry) => {
  const {stationUid, accountUid} = props.partner
  payments.value = {...payments.value, [entry.id]: await listFederatedDuesPayments(stationUid, accountUid, entry.id)}
})

const undoing = useAsyncAction(async (entry: FinanceDuesEntry, payment: FinanceDuesPayment) => {
  const {stationUid, accountUid} = props.partner
  await undoFederatedDuesPayment(stationUid, accountUid, entry.id, payment.bookingId)
  await showing.run(entry)
  await reload()
  await props.onChanged()
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="finance-partner-dues">
    <div class="flex items-center gap-1">
      <SubHeader>{{ t('finance.federation.duesTitle') }}</SubHeader>
      <HintIcon :text="t('finance.federation.duesHint')"/>
    </div>
    <FailureAlert :failure="paying.failure.value ?? showing.failure.value ?? undoing.failure.value"/>
    <MutedText v-if="entries.length === 0" tag="p" size="sm" data-testid="finance-partner-dues-none">{{ t('finance.federation.duesNone') }}</MutedText>
    <ul v-else class="divide-y divide-(--border)">
      <li v-for="entry in entries" :key="entry.id" class="space-y-2 py-2" :data-testid="`finance-partner-dues-${entry.id}`">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <span class="flex flex-col">
            <span class="font-medium">{{ entry.memberName }}</span>
            <MutedText tag="span" size="sm">
              {{ entry.planName }}, {{ t('finance.federation.duesOpen', {amount: formatCents(entry.amountCents - entry.paidCents), total: formatCents(entry.amountCents)}) }}
            </MutedText>
          </span>
          <span class="flex items-center gap-2">
            <TextInput v-model="amounts[entry.id]" class="w-28" inputmode="decimal" :placeholder="t('finance.federation.duesAmount')"
                       :data-testid="`finance-partner-dues-amount-${entry.id}`"/>
            <SecondaryButton :icon="['fas', 'money-bill-wave']" :disabled="paying.running.value" :data-testid="`finance-partner-dues-pay-${entry.id}`"
                             @click="paying.run(entry)">
              {{ t('finance.federation.duesPay') }}
            </SecondaryButton>
            <IconButton :icon="['fas', 'list']" :label="t('finance.federation.duesPayments')" :data-testid="`finance-partner-dues-payments-${entry.id}`"
                        @click="showing.run(entry)"/>
          </span>
        </div>
        <ul v-if="payments[entry.id]?.length" class="space-y-1 pl-4">
          <li v-for="payment in payments[entry.id]" :key="payment.bookingId" class="flex items-center justify-between gap-2 text-sm">
            <span>{{ formatDate(payment.bookedOn) }}, {{ formatCents(payment.amountCents) }}</span>
            <IconButton :icon="['fas', 'rotate-left']" :label="t('finance.federation.duesUndo')" :disabled="undoing.running.value"
                        :data-testid="`finance-partner-dues-undo-${payment.bookingId}`" @click="undoing.run(entry, payment)"/>
          </li>
        </ul>
      </li>
    </ul>
  </NeutralContainer>
</template>

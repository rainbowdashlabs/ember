/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import DuesStatusBadge from '@/components/finance/DuesStatusBadge.vue'
import {DuesStatus, type FinanceOwnDues} from '@/api/generated/schema'
import BankTransferLines from '@/components/finance/BankTransferLines.vue'
import {duesOverdue} from '@/components/finance/dues'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/**
 * A member's dues, each with what it asks, when it is due and what was paid. Open dues show where to pay
 * them, payee, IBAN and purpose each on a line to copy, and offer the payment code; where the account keeps no IBAN, a hint takes its place. Dues let go show
 * why. Where the plan lets members choose, open dues offer to set what the member pays. Dues of a member the
 * reader looks after carry that member's name. Dues with an invoice offer it as a PDF beside the amount. The fee of
 * an appointment not asked yet shows when it will be, with neither the way to pay it nor a mark as open or overdue.
 * <p>Dues the member reported as paid carry that mark until the payment is booked, and the report can be taken
 * back.
 */
const props = defineProps<{
  dues: readonly FinanceOwnDues[]
  today: string
}>()

const emit = defineEmits<{
  pay: [own: FinanceOwnDues]
  setAmount: [own: FinanceOwnDues]
  download: [own: FinanceOwnDues]
  takeBack: [own: FinanceOwnDues]
}>()

const {t} = useI18n()

/** Whether the fee of an appointment is not asked yet, so it shows when it will be and offers no way to pay. */
function notAsked(own: FinanceOwnDues): boolean {
  return own.entry.status === DuesStatus.OPEN && own.entry.requestedFrom !== null && own.entry.requestedFrom > props.today
}
</script>

<template>
  <ul class="divide-y divide-(--border)">
    <li v-for="own in dues" :key="own.entry.id" class="space-y-1 py-2" :data-testid="`finance-own-dues-${own.entry.id}`">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <div class="flex min-w-0 flex-wrap items-center gap-2">
          <NuxtLink v-if="own.entry.sourceEventId !== null && own.entry.sourceEventDate !== null" class="font-medium"
                    :to="{name: 'event-detail-date', params: {id: own.entry.sourceEventId, date: own.entry.sourceEventDate}}"
                    :data-testid="`finance-own-dues-event-${own.entry.id}`">{{ own.entry.planName }}</NuxtLink>
          <NuxtLink v-else-if="own.entry.sourceGroupId !== null" class="font-medium"
                    :to="{name: 'event-group', params: {eventGroupId: own.entry.sourceGroupId}}"
                    :data-testid="`finance-own-dues-group-${own.entry.id}`">{{ own.entry.planName }}</NuxtLink>
          <span v-else class="font-medium">{{ own.entry.planName }}</span>
          <InfoBadge v-if="own.ward" :data-testid="`finance-own-dues-ward-${own.entry.id}`">{{ own.entry.memberName }}</InfoBadge>
          <InfoBadge v-if="notAsked(own)" :data-testid="`finance-own-dues-not-asked-${own.entry.id}`">
            {{ t('finance.dues.event.notRequested', {date: formatDate(own.entry.requestedFrom ?? '')}) }}
          </InfoBadge>
          <DuesStatusBadge v-else :status="own.entry.status" :overdue="duesOverdue(own.entry, today)" :unregistered="own.entry.unregistered"/>
          <InfoBadge v-if="own.entry.status === DuesStatus.OPEN && own.entry.reportedPaidAt" :data-testid="`finance-own-dues-reported-${own.entry.id}`">
            {{ t('finance.dues.reportedPaid') }}
          </InfoBadge>
        </div>
        <div class="flex items-center gap-2">
          <span class="font-mono">{{ formatCents(own.entry.amountCents) }}</span>
          <IconButton v-if="own.invoice" :icon="['fas', 'file-pdf']" :label="t('finance.dues.ownInvoice', {reference: own.invoice.reference})"
                      :data-testid="`finance-own-dues-invoice-${own.entry.id}`" @click="emit('download', own)"/>
          <IconButton v-if="own.entry.status === DuesStatus.OPEN && own.entry.reportedPaidAt" :icon="['fas', 'rotate-left']"
                      :label="t('finance.dues.takeBackReport')" :data-testid="`finance-own-dues-take-back-${own.entry.id}`"
                      @click="emit('takeBack', own)"/>
          <IconButton v-if="own.mayRaise" :icon="['fas', 'pen']" :label="t('finance.dues.setOwnAmount')"
                      :data-testid="`finance-own-dues-amount-${own.entry.id}`" @click="emit('setAmount', own)"/>
          <SecondaryButton v-if="own.entry.status === DuesStatus.OPEN && own.iban && !notAsked(own)" :icon="['fas', 'qrcode']"
                           :data-testid="`finance-own-dues-pay-${own.entry.id}`" @click="emit('pay', own)">
            {{ t('finance.dues.payCode') }}
          </SecondaryButton>
        </div>
      </div>
      <MutedText tag="p" size="sm">
        {{ t('finance.dues.dueOn', {date: formatDate(own.entry.dueOn)}) }}
        <template v-if="own.entry.paidCents > 0"> · {{ t('finance.dues.paidOf', {paid: formatCents(own.entry.paidCents), amount: formatCents(own.entry.amountCents)}) }}</template>
      </MutedText>
      <template v-if="own.entry.status === DuesStatus.OPEN && !notAsked(own)">
        <BankTransferLines v-if="own.iban" :payee="own.payee" :iban="own.iban" :purpose="own.purpose"
                           :test-id="`finance-own-dues-transfer-${own.entry.id}`"/>
        <p v-else class="text-sm text-warning" :data-testid="`finance-own-dues-no-iban-${own.entry.id}`">{{ t('finance.dues.noIban') }}</p>
      </template>
      <MutedText v-if="own.entry.status === DuesStatus.WAIVED && own.entry.waiveReason" tag="p" size="sm">
        {{ t('finance.dues.waivedBecause', {reason: own.entry.waiveReason}) }}
      </MutedText>
    </li>
  </ul>
</template>

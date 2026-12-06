/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ProgressBar from '@/components/feedback/ProgressBar.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import type {FinanceExpectedPayment} from '@/api/generated/schema'
import {listExpectedPayments, undoExpectedPayment} from '@/api/finance'
import {formatCents} from '@/components/finance/money'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * What partner stations collect on this account: the dues of their members by reference, each with a bar of how far
 * it is paid. A statement line carrying a reference is booked here on import and reported to the partner. Whoever
 * keeps the account's books takes a booking back here, and the partner is told. Shown only while there are any.
 */
const props = defineProps<{
  accountId: number
  keepsBooks: boolean
  onChanged?: () => void
}>()

const {t} = useI18n()
const payments = ref<FinanceExpectedPayment[]>([])
const open = computed(() => payments.value.filter(payment => payment.open))

const {reload} = useAsyncLoader(async () => {
  payments.value = await listExpectedPayments(props.accountId).catch(() => [])
})

interface Undo {
  payment: FinanceExpectedPayment
  bookingId: number
}

const {show: undoOpen, request: requestUndo, confirm: confirmUndo, failure} = useConfirmAction<Undo>({
  onConfirm: async ({payment, bookingId}) => {
    await undoExpectedPayment(props.accountId, payment.id, bookingId)
    await reload()
    props.onChanged?.()
  },
})
</script>

<template>
  <NeutralContainer v-if="payments.length > 0" class="space-y-3" data-testid="finance-account-expected">
    <div class="flex flex-wrap items-baseline justify-between gap-2">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.expected.title') }}</SubHeader>
        <HintIcon :text="t('finance.expected.hint')"/>
      </div>
      <MutedText tag="span" size="sm">{{ t('finance.expected.openCount', {count: open.length}) }}</MutedText>
    </div>
    <FailureAlert :failure="failure"/>
    <ul class="divide-y divide-(--border)">
      <li v-for="payment in payments" :key="payment.id" class="grid gap-1 py-2 sm:grid-cols-[1fr_12rem_auto] sm:items-center"
          :data-testid="`finance-expected-${payment.id}`">
        <span class="flex flex-col">
          <span class="flex flex-wrap items-center gap-2">
            <span class="font-mono">{{ payment.reference }}</span>
            <span>{{ payment.planName }}</span>
            <SecondaryBadge v-if="!payment.open">{{ t('finance.expected.closed') }}</SecondaryBadge>
          </span>
          <MutedText tag="span" size="sm">{{ payment.partnerName }}</MutedText>
        </span>
        <ProgressBar :value="payment.paidCents" :max="payment.amountCents" size="sm" :variant="payment.paidCents >= payment.amountCents ? 'success' : 'primary'"
                     :label="`${formatCents(payment.paidCents)} / ${formatCents(payment.amountCents)}`"/>
        <span class="flex items-center justify-end gap-1">
          <span class="font-mono">{{ formatCents(payment.amountCents) }}</span>
          <template v-if="keepsBooks">
            <IconButton v-for="bookingId in payment.bookingIds" :key="bookingId" :icon="['fas', 'rotate-left']" :label="t('finance.expected.undo')"
                        :data-testid="`finance-expected-undo-${payment.id}-${bookingId}`" @click="requestUndo({payment, bookingId})"/>
          </template>
        </span>
      </li>
    </ul>
    <ConfirmDeleteModal v-model="undoOpen" :message="t('finance.expected.undoConfirm')" :confirm-label="t('finance.expected.undo')"
                        confirm-test-id="finance-expected-undo-confirm" @confirm="confirmUndo"/>
  </NeutralContainer>
</template>

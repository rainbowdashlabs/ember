/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import IconButton from '@/components/button/IconButton.vue'
import ReimbursementStatusBadge from '@/components/finance/ReimbursementStatusBadge.vue'
import {ReimbursementAction, ReimbursementStatus, type FinanceReimbursement} from '@/api/generated/schema'
import {amountWithOpenRest} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/**
 * The reimbursements a member asked for, each with its amount, where it stands and when it was filed, the
 * reason of a rejected one, its receipt while kept, and changing or withdrawing where the server marks it as the
 * member's to do.
 */
defineProps<{
  reimbursements: readonly FinanceReimbursement[]
  /** The station's time zone, which the days are shown in; the reader's own where left out. */
  timezone?: string | null
}>()

const emit = defineEmits<{
  edit: [reimbursement: FinanceReimbursement]
  withdraw: [reimbursement: FinanceReimbursement]
  receipt: [reimbursement: FinanceReimbursement]
}>()

const {t} = useI18n()

</script>

<template>
  <ul class="divide-y divide-(--border)">
    <li v-for="reimbursement in reimbursements" :key="reimbursement.id" class="space-y-1 py-2" :data-testid="`finance-reimbursement-${reimbursement.id}`">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <div class="flex min-w-0 flex-wrap items-center gap-2">
          <span class="font-medium">{{ reimbursement.description }}</span>
          <ReimbursementStatusBadge :status="reimbursement.status"/>
        </div>
        <div class="flex items-center gap-1">
          <span class="px-2 font-mono" :data-testid="`finance-reimbursement-sum-${reimbursement.id}`">{{ amountWithOpenRest(t, reimbursement.amountCents, reimbursement.status === ReimbursementStatus.APPROVED ? reimbursement.paidCents : 0) }}</span>
          <IconButton v-if="reimbursement.invoiceId !== null" :icon="['fas', 'paperclip']" :label="t('finance.reimbursements.showReceipt')"
                      :data-testid="`finance-reimbursement-receipt-${reimbursement.id}`" @click="emit('receipt', reimbursement)"/>
          <template v-if="reimbursement.actions.length > 0">
            <IconButton v-if="reimbursement.actions.includes(ReimbursementAction.EDIT)" :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-reimbursement-edit-${reimbursement.id}`"
                        @click="emit('edit', reimbursement)"/>
            <IconButton v-if="reimbursement.actions.includes(ReimbursementAction.WITHDRAW)" :icon="['fas', 'rotate-left']" :label="t('finance.reimbursements.withdraw')"
                        :data-testid="`finance-reimbursement-withdraw-${reimbursement.id}`" @click="emit('withdraw', reimbursement)"/>
          </template>
        </div>
      </div>
      <MutedText tag="p" size="sm">
        {{ reimbursement.paidOn ? t('finance.reimbursements.paidOn', {date: formatDate(reimbursement.paidOn)}) : t('finance.reimbursements.filedOn', {date: formatDate(reimbursement.createdAt, timezone)}) }}
      </MutedText>
      <MutedText v-if="reimbursement.eventName" tag="p" size="sm" :data-testid="`finance-reimbursement-event-${reimbursement.id}`">
        {{ t('finance.reimbursements.eventLine', {event: reimbursement.eventName}) }}
      </MutedText>
      <MutedText v-if="reimbursement.formerPartner" tag="p" size="sm" :data-testid="`finance-reimbursement-former-partner-${reimbursement.id}`">
        {{ t('finance.reimbursements.atFormerPartnerHint') }}
      </MutedText>
      <p v-if="reimbursement.status === ReimbursementStatus.REJECTED" class="text-sm text-error" :data-testid="`finance-reimbursement-reason-${reimbursement.id}`">
        {{ t('finance.reimbursements.rejectedBecause', {reason: reimbursement.rejectReason}) }}
      </p>
    </li>
  </ul>
</template>

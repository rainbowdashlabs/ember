/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import BorrowerDepositLine from '@/components/lending/BorrowerDepositLine.vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {OwnLoanView} from '@/api/generated/schema'
import {formatDate} from '@/util/format'
import {formatCents} from '@/util/price'
import LendingStatusBadge from '../lendingrequestview/LendingStatusBadge.vue'

/** The head of one of the member's loans: where it stands, its days, what it is for, who borrows and the estimate. */
const props = defineProps<{
  loan: OwnLoanView
}>()

const {t} = useI18n()
const days = computed(() => props.loan.dateFrom === props.loan.dateTo
  ? formatDate(props.loan.dateFrom)
  : `${formatDate(props.loan.dateFrom)} - ${formatDate(props.loan.dateTo)}`)
</script>

<template>
  <div class="space-y-1" data-testid="own-loan-summary">
    <div class="flex flex-wrap items-center gap-2">
      <span class="font-medium">{{ days }}</span>
      <LendingStatusBadge :status="loan.status" :overdue="loan.overdue"/>
    </div>
    <MutedText v-if="loan.occasion" tag="p">{{ loan.occasion }}</MutedText>
    <MutedText tag="p">{{ t('lendingOwn.borrowedBy', {name: loan.borrowerName}) }}</MutedText>
    <p v-if="loan.estimateCents != null" class="text-sm" data-testid="own-loan-estimate">
      {{ t('lendingOwn.estimate', {price: formatCents(loan.estimateCents)}) }}
    </p>
    <BorrowerDepositLine v-if="loan.deposit" :deposit="loan.deposit"/>
  </div>
</template>

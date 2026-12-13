/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {OWN_LENDING_ROUTES} from '@/composables/useInventoryRoutes'
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {OwnLoanView} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'
import {formatCents} from '@/util/price'
import LendingStatusBadge from '../lendingrequestview/LendingStatusBadge.vue'

/** One loan of the member's list of loans: its days, what it is for, where it stands, and whose it is where not theirs. */
const props = defineProps<{
  loan: OwnLoanView
}>()

const {t} = useI18n()
const {sessionInfo} = useSession()

const forSomebodyElse = computed(() => props.loan.borrowerMemberId != null
  && props.loan.borrowerMemberId !== sessionInfo.value?.member?.id)
const days = computed(() => props.loan.dateFrom === props.loan.dateTo
  ? formatDate(props.loan.dateFrom)
  : `${formatDate(props.loan.dateFrom)} - ${formatDate(props.loan.dateTo)}`)
</script>

<template>
  <RouterLink :to="{name: OWN_LENDING_ROUTES.lendingOwnLoan, params: {id: loan.id}}"
              class="row-link flex flex-wrap items-center gap-3 rounded-theme border border-(--border) p-3 text-inherit no-underline
                     hover:border-primary hover:no-underline" data-testid="own-loan-row" :data-loan-id="loan.id">
    <div class="min-w-0 flex-1">
      <p class="font-medium">{{ days }}</p>
      <MutedText v-if="loan.occasion" tag="p">{{ loan.occasion }}</MutedText>
      <MutedText v-if="forSomebodyElse" tag="p" data-testid="own-loan-for">{{ t('lendingOwn.borrowedBy', {name: loan.borrowerName}) }}</MutedText>
    </div>
    <MutedText v-if="loan.estimateCents != null">{{ t('lendingOwn.estimate', {price: formatCents(loan.estimateCents)}) }}</MutedText>
    <MutedText v-if="loan.deposit" data-testid="own-loan-row-deposit">{{ t('lendingOwn.rowDeposit', {amount: formatCents(loan.deposit.cents)}) }}</MutedText>
    <LendingStatusBadge :status="loan.status" :overdue="loan.overdue"/>
  </RouterLink>
</template>

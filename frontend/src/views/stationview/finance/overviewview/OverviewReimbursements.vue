/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import OverviewList from '@/components/finance/OverviewList.vue'
import ReimbursementStatusBadge from '@/components/finance/ReimbursementStatusBadge.vue'
import {formatCents} from '@/components/finance/money'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'
import type {FinanceOverviewReimbursements} from '@/api/generated/schema'

/**
 * Reimbursements waiting for the reader, either to be sorted or to be approved and paid: how many, what they ask
 * back together, and the ones filed first, each a link to the reimbursements page.
 */
defineProps<{
  reimbursements: FinanceOverviewReimbursements
  title: string
  testId: string
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const page = '/station/finance/reimbursements'
</script>

<template>
  <OverviewList :title="title" :test-id="testId"
                :summary="t('finance.overview.reimbursementSums', {count: reimbursements.count, amount: formatCents(reimbursements.totalCents)})"
                :items="reimbursements.first" :item-key="entry => entry.id" :href="() => page"
                :row-test-id="entry => `finance-overview-reimbursement-${entry.id}`"
                :all-href="page" :all-label="t('finance.overview.toReimbursements')">
    <template #title="{item}">{{ item.memberName }}: {{ item.description }}</template>
    <template #subline="{item}">{{ t('finance.reimbursements.filedOn', {date: formatDate(item.createdAt, stationTimezone)}) }}</template>
    <template #trailing="{item}">
      <ReimbursementStatusBadge :status="item.status"/>
      <span class="font-mono">{{ formatCents(item.amountCents) }}</span>
    </template>
  </OverviewList>
</template>

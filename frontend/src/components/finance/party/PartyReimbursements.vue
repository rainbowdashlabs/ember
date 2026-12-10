/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import OverviewList from '@/components/finance/OverviewList.vue'
import ReimbursementStatusBadge from '@/components/finance/ReimbursementStatusBadge.vue'
import type {FinanceReimbursement} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'

/** The reimbursements a member filed that the reader sorts or handles, each a link to the reimbursements page. */
defineProps<{
  reimbursements: readonly FinanceReimbursement[]
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const page = '/station/finance/reimbursements'
</script>

<template>
  <OverviewList :title="t('finance.party.reimbursements')" test-id="finance-party-reimbursements"
                :summary="t('finance.party.reimbursementSums', {count: reimbursements.length})"
                :items="[...reimbursements]" :item-key="entry => entry.id" :href="() => page"
                :row-test-id="entry => `finance-party-reimbursement-${entry.id}`">
    <template #title="{item}">{{ item.description }}</template>
    <template #subline="{item}">{{ t('finance.reimbursements.filedOn', {date: formatDate(item.createdAt, stationTimezone)}) }}</template>
    <template #trailing="{item}">
      <ReimbursementStatusBadge :status="item.status"/>
      <span class="font-mono">{{ formatCents(item.amountCents) }}</span>
    </template>
  </OverviewList>
</template>

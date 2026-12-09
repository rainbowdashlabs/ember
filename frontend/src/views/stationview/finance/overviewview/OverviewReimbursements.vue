/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import ReimbursementStatusBadge from '@/components/finance/ReimbursementStatusBadge.vue'
import {formatCents} from '@/components/finance/money'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'
import type {FinanceOverviewReimbursements} from '@/api/generated/schema'

/**
 * The reimbursements waiting for the reader to approve or pay them: how many, what they ask back together,
 * and the ones filed first, each a link to the reimbursements page.
 */
defineProps<{
  reimbursements: FinanceOverviewReimbursements
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const page = '/station/finance/reimbursements'
</script>

<template>
  <section class="space-y-2" data-testid="finance-overview-reimbursements">
    <SubHeader>{{ t('finance.overview.reimbursements') }}</SubHeader>
    <NeutralContainer class="space-y-3">
      <MutedText tag="p" size="sm" data-testid="finance-overview-reimbursement-sums">
        {{ t('finance.overview.reimbursementSums', {count: reimbursements.count, amount: formatCents(reimbursements.totalCents)}) }}
      </MutedText>
      <ul class="divide-y divide-(--border)">
        <li v-for="reimbursement in reimbursements.first" :key="reimbursement.id" class="flex flex-wrap items-center justify-between gap-2 py-2"
            :data-testid="`finance-overview-reimbursement-${reimbursement.id}`">
          <div class="min-w-0">
            <AppLink :href="page" class="font-medium">
              {{ reimbursement.memberName }}: {{ reimbursement.description }}
            </AppLink>
            <MutedText tag="p" size="sm">
              {{ t('finance.reimbursements.filedOn', {date: formatDate(reimbursement.createdAt, stationTimezone)}) }}
            </MutedText>
          </div>
          <div class="flex items-center gap-2">
            <ReimbursementStatusBadge :status="reimbursement.status"/>
            <span class="font-mono">{{ formatCents(reimbursement.amountCents) }}</span>
          </div>
        </li>
      </ul>
      <AppLink :href="page" data-testid="finance-overview-reimbursements-all">
        {{ t('finance.overview.toReimbursements') }}
      </AppLink>
    </NeutralContainer>
  </section>
</template>

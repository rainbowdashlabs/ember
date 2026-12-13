/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import {computed} from 'vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import type {OwnLoanLine, OwnLoanView} from '@/api/generated/schema'
import OwnLoanSummary from '@/views/stationview/inventory/ownloanview/OwnLoanSummary.vue'
import OwnLoanLines from '@/views/stationview/inventory/ownloanview/OwnLoanLines.vue'

const {t} = useI18n()

const loan = computed<OwnLoanView>(() => ({
  id: 1, status: 'APPROVED', dateFrom: '2026-12-12', dateTo: '2026-12-14', occasion: t('helpCenter.inventoryLendingOwnLoan.sampleOccasion'),
  borrowerMemberId: 1, borrowerName: t('helpCenter.inventoryLendingOwnLoan.sampleName'), estimateCents: 2500,
  createdAt: '2026-12-01T10:00:00Z', canWithdraw: false, overdue: false, deposit: null,
}))
const lines = computed<OwnLoanLine[]>(() => [
  {label: t('helpCenter.inventoryLendingOwnLoan.sampleLine'), quantity: 1,
    price: {dayCents: 1500, weekendCents: 2500, weekCents: null, rentalCents: null, note: null},
    cover: {cents: 2500, parts: [{unit: 'PER_WEEKEND', count: 1, cents: 2500}]}},
])
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryLendingOwnLoan.title')" :subtitle="t('helpCenter.inventoryLendingOwnLoan.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLendingOwnLoan.whatIs')">
      <p>{{ t('helpCenter.inventoryLendingOwnLoan.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingOwnLoan.howTo')">
      <p>{{ t('helpCenter.inventoryLendingOwnLoan.messagesText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwnLoan.withdrawText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwnLoan.documentsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwnLoan.overdueText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwnLoan.invoiceText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwnLoan.depositText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingOwnLoan.exampleTitle')">
      <NeutralContainer class="space-y-4">
        <OwnLoanSummary :loan="loan"/>
        <OwnLoanLines :lines="lines"/>
      </NeutralContainer>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLendingOwnLoan.tip') }}</HelpTip>
  </HelpArticle>
</template>

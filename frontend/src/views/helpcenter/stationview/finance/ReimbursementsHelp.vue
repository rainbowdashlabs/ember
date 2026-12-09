/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import ReimbursementStatusBadge from '@/components/finance/ReimbursementStatusBadge.vue'
import {ReimbursementStatus, type FinanceReimbursement} from '@/api/generated/schema'
import {useDataTable} from '@/composables/useDataTable'
import {reimbursementColumns} from '@/views/stationview/finance/reimbursementsview/reimbursementColumns'
import ReimbursementTable from '@/views/stationview/finance/reimbursementsview/ReimbursementTable.vue'
import {SAMPLE_REIMBURSEMENTS, SAMPLE_SETUPS} from './sampleFinance'

/**
 * The reimbursements page for the people who sort them and keep the books: what it lists, sorting onto an account
 * and fund, approving, paying, returning and rejecting, the payment code for the member's bank, that a second person
 * acts on one's own reimbursement, and who is notified of what. The sample sits in an inert block.
 */
const {t} = useI18n()
const STATUSES: readonly ReimbursementStatus[] = [ReimbursementStatus.SUBMITTED, ReimbursementStatus.ASSIGNED, ReimbursementStatus.APPROVED, ReimbursementStatus.PAID]

function placeName(entry: FinanceReimbursement): string {
  return SAMPLE_SETUPS.find(setup => setup.account.id === entry.accountId)?.account.name ?? ''
}

const table = useDataTable<FinanceReimbursement>({
  id: 'help-finance-reimbursements',
  rows: SAMPLE_REIMBURSEMENTS.filter(entry => STATUSES.includes(entry.status)),
  columns: computed(() => reimbursementColumns(t, placeName)),
  rowKey: entry => entry.id,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeReimbursements.title')" :subtitle="t('helpCenter.financeReimbursements.subtitle')">
    <HelpSection :title="t('helpCenter.financeReimbursements.whatIs')">
      <p>{{ t('helpCenter.financeReimbursements.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.whoText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.ownText') }}</p>
      <div inert class="flex flex-wrap gap-2">
        <ReimbursementStatusBadge v-for="status in STATUSES" :key="status" :status="status"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeReimbursements.howTo')">
      <p>{{ t('helpCenter.financeReimbursements.assignText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.eventText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.forwardText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.partnerText') }}</p>
      <p>{{ t('helpCenter.financeFunds.recordText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.approveText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.payText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.rejectText') }}</p>
      <div inert>
        <ReimbursementTable :table="table" test-id="help-finance-reimbursements" :empty-message="t('finance.reimbursements.empty')"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeReimbursements.receiptTitle')">
      <p>{{ t('helpCenter.financeReimbursements.receiptText') }}</p>
      <p>{{ t('helpCenter.financeReimbursements.noticeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeReimbursements.formerTitle')">
      <p>{{ t('helpCenter.financeReimbursements.formerText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeReimbursements.tip') }}</HelpTip>
  </HelpArticle>
</template>

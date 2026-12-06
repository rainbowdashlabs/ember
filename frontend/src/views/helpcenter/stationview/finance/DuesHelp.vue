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
import RecordTable from '@/components/table/RecordTable.vue'
import DuesStatusBadge from '@/components/finance/DuesStatusBadge.vue'
import {DuesStatus, type FinanceDuesEntry, type FinanceDuesFee, type FinanceDuesPlan} from '@/api/generated/schema'
import {DUES_STATUS_ORDER} from '@/components/finance/dues'
import {useDataTable} from '@/composables/useDataTable'
import {duesEntryColumns, duesFeeColumns, duesPlanColumns} from '@/views/stationview/finance/duesview/duesColumns'
import DuesEntryTable from '@/views/stationview/finance/duesview/DuesEntryTable.vue'
import {SAMPLE_DUES_ENTRIES, SAMPLE_DUES_FEES, SAMPLE_DUES_PLANS, SAMPLE_SETUPS, SAMPLE_TODAY} from './sampleFinance'

/**
 * The dues page for the people who read the accounts dues are paid into: standing fees with their yearly periods,
 * dates, first year, join rule, leavers and reminder; one-off plans with different amounts for groups or tags; the
 * list of who is still missing, what members see, and who is notified of what.
 * The samples sit in inert blocks.
 */
const {t} = useI18n()

function accountName(plan: FinanceDuesPlan): string {
  return SAMPLE_SETUPS.find(setup => setup.account.id === plan.accountId)?.account.name ?? ''
}

const planTable = useDataTable<FinanceDuesPlan>({
  id: 'help-finance-dues-plans',
  rows: [...SAMPLE_DUES_PLANS],
  columns: computed(() => duesPlanColumns(t, accountName)),
  rowKey: plan => plan.id,
})

const feeTable = useDataTable<FinanceDuesFee>({
  id: 'help-finance-dues-fees',
  rows: [...SAMPLE_DUES_FEES],
  columns: computed(() => duesFeeColumns(t)),
  rowKey: fee => fee.id,
})

const missingTable = useDataTable<FinanceDuesEntry>({
  id: 'help-finance-dues-missing',
  rows: SAMPLE_DUES_ENTRIES.filter(entry => entry.status === DuesStatus.OPEN),
  columns: computed(() => duesEntryColumns(t, true)),
  rowKey: entry => entry.id,
})

function keepsBooks(): boolean {
  return true
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeDues.title')" :subtitle="t('helpCenter.financeDues.subtitle')">
    <HelpSection :title="t('helpCenter.financeDues.whatIs')">
      <p>{{ t('helpCenter.financeDues.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeDues.whoText') }}</p>
      <div inert class="flex flex-wrap gap-2">
        <DuesStatusBadge v-for="status in DUES_STATUS_ORDER" :key="status" :status="status"/>
        <DuesStatusBadge :status="DuesStatus.OPEN" overdue/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDues.feeTitle')">
      <p>{{ t('helpCenter.financeDues.feeText') }}</p>
      <div inert>
        <RecordTable :table="feeTable" plain test-id="help-finance-dues-fees"/>
      </div>
      <p>{{ t('helpCenter.financeDues.feeDatesText') }}</p>
      <p>{{ t('helpCenter.financeDues.feeJoinText') }}</p>
      <p>{{ t('helpCenter.financeDues.feeLeaveText') }}</p>
      <p>{{ t('helpCenter.financeDues.feeReminderText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDues.planTitle')">
      <p>{{ t('helpCenter.financeFunds.recordText') }}</p>
      <p>{{ t('helpCenter.financeDues.planText') }}</p>
      <p>{{ t('helpCenter.financeDues.ratesText') }}</p>
      <div inert>
        <RecordTable :table="planTable" plain test-id="help-finance-dues-plans"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDues.missingTitle')">
      <p>{{ t('helpCenter.financeDues.missingText') }}</p>
      <div inert>
        <DuesEntryTable :table="missingTable" :today="SAMPLE_TODAY" :books-of="keepsBooks" link-plans :empty-message="t('finance.dues.missingEmpty')"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDues.memberTitle')">
      <p>{{ t('helpCenter.financeDues.memberText') }}</p>
      <p>{{ t('helpCenter.financeDues.noticeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDues.eventTitle')">
      <p>{{ t('helpCenter.financeDues.eventText') }}</p>
      <p>{{ t('helpCenter.financeDues.eventFollowText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDues.partnerTitle')">
      <p>{{ t('helpCenter.financeDues.partnerText') }}</p>
      <p>{{ t('helpCenter.financeDues.partnerPaidText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeDues.tip') }}</HelpTip>
  </HelpArticle>
</template>
